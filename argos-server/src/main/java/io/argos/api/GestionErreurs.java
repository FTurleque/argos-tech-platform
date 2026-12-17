package io.argos.api;

import java.util.regex.Pattern;

import jakarta.inject.Inject;
import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.core.Response.Status;

import org.jboss.resteasy.reactive.RestResponse;
import org.jboss.resteasy.reactive.server.ServerExceptionMapper;

import io.argos.commun.securite.LimiteDebitAtteinte;
import io.argos.audit.JournalRefus;
import io.argos.commun.AccesRefuse;
import io.argos.workspace.Compte;
import io.argos.commun.DonneeInvalide;
import io.argos.workspace.InscriptionRefusee;
import io.argos.commun.Introuvable;
import io.argos.commun.MotifRefus;
import io.argos.commun.RegleViolee;
import io.argos.signal.analyse.AnalysesOccupees;
import io.argos.workspace.subscription.SubscriptionRejectedException;

/**
 * Traduction des refus et erreurs du domaine en réponses HTTP.
 *
 * <ul>
 *   <li>non-membre ou ressource inexistante : 404, qui ne révèle pas l'existence de la ressource (Q-4) ;</li>
 *   <li>membre au rôle insuffisant : 403 (ACC-03-S2) ;</li>
 *   <li>limite de débit atteinte : 429 avec l'en-tête {@code Retry-After} ;</li>
 *   <li>aucune place d'analyse libre pour un contenu web (R-19), ou places de contenu web ouvertes aux demandes toutes prises
 *   (WEB-12, WEB-13) : 503 avec l'en-tête {@code Retry-After} ;</li>
 *   <li>chaque refus d'accès et chaque refus pour limite de débit est journalisé dans {@code audit} (ACC-06).</li>
 * </ul>
 */
public class GestionErreurs {

    /** Début du chemin de la suppression d'un baromètre, sans son identifiant (métier et territoire, éventuellement encodés). */
    private static final Pattern BAROMETRE_DANS_LE_CHEMIN = Pattern.compile("(/?api/v1/emploi/barometres/)[^/]+");

    @Inject
    UtilisateurCourant utilisateur;

    @Inject
    JournalRefus journal;

    @ServerExceptionMapper
    public RestResponse<Erreur> accesRefuse(AccesRefuse erreur, ContainerRequestContext requete) {
        journal.enregistrer(utilisateur.compteResolu().map(Compte::id).orElse(null), utilisateur.sujet(),
                ressource(requete), erreur.motif().name());
        if (erreur.motif() == MotifRefus.NON_MEMBRE) {
            return RestResponse.status(Status.NOT_FOUND, new Erreur("INTROUVABLE", erreur.getMessage()));
        }
        return RestResponse.status(Status.FORBIDDEN, new Erreur("INTERDIT", erreur.getMessage()));
    }

    @ServerExceptionMapper
    public RestResponse<Erreur> inscriptionRefusee(InscriptionRefusee erreur, ContainerRequestContext requete) {
        journal.enregistrer(null, utilisateur.sujet(), ressource(requete), "INSCRIPTION_SUR_INVITATION");
        return RestResponse.status(Status.FORBIDDEN, new Erreur("INSCRIPTION_SUR_INVITATION", erreur.getMessage()));
    }

    /** Ressource absente pour le compte courant, sans refus d'accès à un espace : non journalisée. */
    @ServerExceptionMapper
    public RestResponse<Erreur> introuvable(Introuvable erreur) {
        return RestResponse.status(Status.NOT_FOUND, new Erreur("INTROUVABLE", erreur.getMessage()));
    }

    @ServerExceptionMapper
    public RestResponse<Erreur> regleViolee(RegleViolee erreur) {
        return RestResponse.status(Status.CONFLICT, new Erreur(erreur.code(), erreur.getMessage()));
    }

    /** Demande d'abonnement refusée : attribut manquant ou invalide (ABO-01-S1, ABO-02-S2). */
    @ServerExceptionMapper
    public RestResponse<Erreur> abonnementRefuse(SubscriptionRejectedException erreur) {
        return RestResponse.status(Status.BAD_REQUEST, new Erreur("ABONNEMENT_INVALIDE", erreur.getMessage(), erreur.attribute()));
    }

    /** Donnée invalide, y compris une adresse de veille web refusée (WEB-01-S2, WEB-03-S1). */
    @ServerExceptionMapper
    public RestResponse<Erreur> donneeInvalide(DonneeInvalide erreur) {
        return RestResponse.status(Status.BAD_REQUEST, new Erreur(erreur.code(), erreur.getMessage(), erreur.attribut()));
    }

    /** Limite de débit atteinte : refus journalisé (motif {@code LIMITE_DEBIT}), réponse 429. */
    @ServerExceptionMapper
    public RestResponse<Erreur> limiteDebit(LimiteDebitAtteinte erreur, ContainerRequestContext requete) {
        journal.enregistrer(utilisateur.compteResolu().map(Compte::id).orElse(null), utilisateur.sujet(),
                ressource(requete), "LIMITE_DEBIT");
        return RestResponse.ResponseBuilder.create(Status.TOO_MANY_REQUESTS, new Erreur("LIMITE_DEBIT", erreur.getMessage()))
                .header("Retry-After", "60").build();
    }

    /** Capacité d'analyse occupée (R-19) : ce n'est pas un refus d'accès, il n'est pas inscrit au journal des refus. */
    @ServerExceptionMapper
    public RestResponse<Erreur> analysesOccupees(AnalysesOccupees erreur) {
        return RestResponse.ResponseBuilder
                .create(Status.SERVICE_UNAVAILABLE, new Erreur(AnalysesOccupees.CODE, erreur.getMessage()))
                .header("Retry-After", Long.toString(erreur.reessayerApresSecondes())).build();
    }

    /**
     * Méthode et chemin seulement : ni paramètre de requête ni corps (ACC-06). Le chemin de la suppression d'un baromètre porte
     * son métier et son territoire : il est écrit sous la forme de son gabarit (EMP-09).
     */
    private static String ressource(ContainerRequestContext requete) {
        return ressource(requete.getMethod(), requete.getUriInfo().getPath());
    }

    static String ressource(String methode, String chemin) {
        return methode + " " + BAROMETRE_DANS_LE_CHEMIN.matcher(chemin).replaceFirst("$1{barometre}");
    }
}
