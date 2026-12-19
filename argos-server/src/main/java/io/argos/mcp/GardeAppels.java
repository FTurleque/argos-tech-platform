package io.argos.mcp;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;

import jakarta.annotation.PostConstruct;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.eclipse.microprofile.jwt.JsonWebToken;
import org.jboss.logging.Logger;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

import io.argos.commun.ErreurBase;
import io.argos.commun.securite.Caller;
import io.argos.commun.securite.CallerResolver;
import io.argos.commun.securite.LimiteurDebit;
import io.argos.audit.JournalAppelsMcp;
import io.argos.audit.JournalAppelsMcp.Issue;
import io.argos.audit.JournalRefus;
import io.argos.commun.AccesRefuse;
import io.argos.workspace.InscriptionRefusee;
import io.argos.commun.Introuvable;
import io.quarkiverse.mcp.server.ToolCallException;

/**
 * Chaîne commune à tous les outils MCP (diagramme DC-1) : appelant établi comme pour le portail,
 * limitation de débit, exécution, journal de l'appel et traduction des refus.
 *
 * <ul>
 *   <li>Le jeton OIDC est déjà validé par Quarkus avant l'arrivée de la requête : un appel sans
 *       jeton valide reçoit 401 sans atteindre l'outil (MCP-03-S1). L'appelant et ses espaces sont
 *       établis par le même {@link CallerResolver} que l'API REST (ARCH-0059, SEC-0055).</li>
 *   <li>Une limite atteinte refuse l'appel avec l'erreur {@code LIMITE_DEBIT}, journalisée dans le
 *       journal des refus et dans celui des appels (MCP-06-S1). La limite s'applique après
 *       l'établissement de l'appelant, car le refus est journalisé avec son compte.</li>
 *   <li>Une ressource d'un autre espace est refusée comme introuvable, sans rien révéler, et le refus
 *       est journalisé (MCP-04, ACC-06).</li>
 *   <li>Une panne d'accès aux données répond {@code INDISPONIBLE}, journalisée avec sa cause, sans aucune
 *       donnée partielle (MCP-08-S1).</li>
 *   <li>Une erreur imprévue est journalisée avec sa cause, l'appel inscrit en erreur au journal des appels, puis
 *       l'erreur est relancée : elle n'est pas traduite en {@code INDISPONIBLE} (MCP-08-S2, arc42 §8.5).</li>
 * </ul>
 */
@ApplicationScoped
public class GardeAppels {

    private static final Logger LOG = Logger.getLogger(GardeAppels.class);
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final int LONGUEUR_MAX_PARAMETRES = 2000;

    @Inject
    CallerResolver appelants;

    @ConfigProperty(name = "argos.mcp.debit.requetes-par-minute", defaultValue = "60")
    int requetesParMinute;

    /** Limite de débit des appels d'outils, par compte (MCP-06). */
    LimiteurDebit limiteur;

    @Inject
    JournalAppelsMcp journalAppels;

    @Inject
    JournalRefus journalRefus;

    @Inject
    JsonWebToken jeton;

    @PostConstruct
    void initialiser() {
        limiteur = new LimiteurDebit(requetesParMinute);
    }

    /**
     * Exécute un outil pour l'appelant courant.
     *
     * @param outil      nom de l'outil MCP
     * @param parametres paramètres reçus, journalisés (bornés)
     * @param travail    lecture métier pour l'appelant
     */
    public <T> T appeler(String outil, Map<String, ?> parametres, Function<Caller, T> travail) {
        long debut = System.nanoTime();
        AppelEnCours appel = new AppelEnCours(outil, json(parametres), debut);
        Caller appelant = appelantAdmis(appel);
        return executer(appel, appelant, travail);
    }

    /** Appel d'outil en cours : outil, paramètres journalisés et début ({@link System#nanoTime()}). */
    private record AppelEnCours(String outil, String parametresJson, long debut) {
    }

    /**
     * Appelant courant, authentifié, associé à un compte Argos et sous sa limite de débit ; un refus est journalisé
     * puis signalé au client MCP.
     */
    private Caller appelantAdmis(AppelEnCours appel) {
        Caller appelant;
        try {
            appelant = appelants.current().orElseThrow(() -> new ToolCallException("NON_AUTHENTIFIE : jeton absent ou invalide."));
        } catch (InscriptionRefusee refusee) {
            journalRefus.enregistrer(null, sujet(), ressource(appel.outil()), "INSCRIPTION_SUR_INVITATION");
            journaliser(appel, null, sujet(), Issue.REFUS_ACCES);
            throw new ToolCallException("NON_AUTORISE : aucun compte Argos n'est associé à ce jeton.");
        }
        UUID compte = appelant.accountId();
        if (!limiteur.admettre(compte)) {
            journalRefus.enregistrer(compte, null, ressource(appel.outil()), "LIMITE_DEBIT");
            journaliser(appel, compte, Issue.REFUS_LIMITE);
            throw new ToolCallException("LIMITE_DEBIT : nombre maximal d'appels par minute atteint, réessayez plus tard.");
        }
        return appelant;
    }

    /** Exécute la lecture métier pour l'appelant admis ; son issue est journalisée et ses erreurs traduites. */
    private <T> T executer(AppelEnCours appel, Caller appelant, Function<Caller, T> travail) {
        UUID compte = appelant.accountId();
        try {
            T resultat = travail.apply(appelant);
            journaliser(appel, compte, Issue.SUCCES);
            return resultat;
        } catch (ParametreInvalide invalide) {
            journaliser(appel, compte, Issue.PARAMETRES_INVALIDES);
            throw new ToolCallException("PARAMETRES_INVALIDES : " + invalide.getMessage());
        } catch (AccesRefuse refus) {
            journalRefus.enregistrer(compte, null, ressource(appel.outil()), refus.motif().name());
            journaliser(appel, compte, Issue.REFUS_ACCES);
            throw new ToolCallException("INTROUVABLE : ressource introuvable dans votre périmètre.");
        } catch (Introuvable introuvable) {
            // Ressource inexistante : même réponse qu'un refus, sans entrée au journal des refus.
            journaliser(appel, compte, Issue.INTROUVABLE);
            throw new ToolCallException("INTROUVABLE : ressource introuvable dans votre périmètre.");
        } catch (ErreurBase erreur) {
            LOG.errorf(erreur, "Échec de l'outil MCP %s", appel.outil());
            journaliser(appel, compte, Issue.ERREUR);
            throw new ToolCallException(
                    "INDISPONIBLE : Argos ne peut pas répondre pour le moment ; aucune donnée partielle n'est renvoyée.");
        } catch (RuntimeException imprevue) {
            // Frontière d'erreur (arc42 §8.5) : l'appel est journalisé en erreur avec sa cause, puis l'erreur imprévue est
            // relancée à l'extension MCP, qui répond par une erreur de protocole sans donnée partielle (MCP-08-S2).
            LOG.errorf(imprevue, "Erreur imprévue de l'outil MCP %s", appel.outil());
            journaliser(appel, compte, Issue.ERREUR);
            throw imprevue;
        }
    }

    /** Inscrit au journal des appels l'issue de l'appel d'un compte. */
    private void journaliser(AppelEnCours appel, UUID compte, Issue issue) {
        journaliser(appel, compte, null, issue);
    }

    /** Inscrit au journal des appels l'issue de l'appel, avec le sujet OIDC d'un appelant sans compte. */
    private void journaliser(AppelEnCours appel, UUID compte, String sujetOidc, Issue issue) {
        journalAppels.enregistrer(new JournalAppelsMcp.Appel(compte, sujetOidc, appel.outil(), appel.parametresJson(),
                millisecondes(appel.debut()), issue));
    }

    /** Ressource inscrite au journal des refus : protocole et outil, sans paramètre (ACC-06). */
    static String ressource(String outil) {
        return "MCP tools/call " + outil;
    }

    private String sujet() {
        return Optional.ofNullable(jeton).map(JsonWebToken::getSubject).orElse(null);
    }

    private static long millisecondes(long debutNanos) {
        return (System.nanoTime() - debutNanos) / 1_000_000;
    }

    /**
     * Paramètres sérialisés en JSON, bornés à 2 000 caractères. Chaque texte est tronqué avant la
     * sérialisation : le coût reste borné quelle que soit la taille reçue.
     */
    static String json(Map<String, ?> parametres) {
        Map<String, Object> copie = new LinkedHashMap<>();
        parametres.forEach((cle, valeur) -> {
            if (valeur instanceof CharSequence texte && texte.length() > LONGUEUR_MAX_PARAMETRES) {
                copie.put(cle, texte.subSequence(0, LONGUEUR_MAX_PARAMETRES).toString());
            } else if (valeur != null) {
                copie.put(cle, valeur);
            }
        });
        try {
            String texte = JSON.writeValueAsString(copie);
            if (texte.length() <= LONGUEUR_MAX_PARAMETRES) {
                return texte;
            }
            return JSON.writeValueAsString(Map.of("tronque", true, "extrait", texte.substring(0, LONGUEUR_MAX_PARAMETRES)));
        } catch (JsonProcessingException illisible) {
            return "{\"illisible\":true}";
        }
    }
}
