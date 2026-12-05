package io.argos.regintel;

import java.sql.Connection;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

import javax.sql.DataSource;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.jboss.logging.Logger;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

import io.quarkus.narayana.jta.QuarkusTransaction;
import io.argos.commun.Conversions;
import io.argos.commun.Jdbc;
import io.argos.catalog.dictionnaire.DictionnaireMetier;
import io.argos.catalog.dictionnaire.DictionnaireMetier.DictionnaireEspace;
import io.argos.observabilite.ErreursImprevues;

/**
 * Qualification des textes nouvellement collectés et préparation de leurs fiches, espace par espace
 * (REG-02, REG-03, REG-04 ; DC-1). Traitement de la plateforme, sous l'utilisateur de connexion.
 *
 * <p>Pour chaque espace doté d'un dictionnaire : rattachement déterministe par les règles
 * ({@link Qualification}) ; à défaut, et seulement pour les natures de texte configurées, proposition
 * d'un domaine par l'IA, marquée comme telle avec sa confiance (REG-02-S2), dans la limite de
 * {@code argos.reglementaire.ia.propositions-max} propositions par espace et par collecte. Un texte
 * rattaché à au moins un domaine reçoit une fiche en attente de validation : articles modifiés et date
 * d'effet extraits du texte, liens officiels, résumé demandé à la passerelle IA et marqué « produit par
 * l'IA » (REG-04-S1). Sans IA, la fiche est préparée sans résumé, que l'expert rédige.
 */
@ApplicationScoped
public class PreparationFiches {

    private static final Logger LOG = Logger.getLogger(PreparationFiches.class);

    /** Longueur maximale, en caractères, de la justification de l'IA reprise dans le motif d'un domaine proposé. */
    private static final int JUSTIFICATION_IA_MAX = 450;

    /** Longueur maximale, en caractères, du motif d'un domaine de fiche. */
    private static final int MOTIF_DOMAINE_MAX = 500;

    @Inject
    TextesOfficiels textes;

    @Inject
    DictionnaireMetier dictionnaire;

    @Inject
    AnalyseIa analyseIa;

    @Inject
    DataSource dataSource;

    @Inject
    ObjectMapper json;

    @ConfigProperty(name = "argos.reglementaire.ia.propositions-max")
    int propositionsMax;

    @ConfigProperty(name = "argos.reglementaire.ia.natures")
    Set<String> naturesIa;

    /**
     * Prépare les fiches des textes donnés ; renvoie le nombre de fiches créées. Une erreur imprévue sur un texte est
     * journalisée avec sa cause et n'arrête pas les textes ni les espaces suivants ; la première est relancée une fois
     * tous les textes traités (frontière d'erreur, arc42 §8.5).
     */
    public int preparer(Collection<UUID> idsTextes, Instant maintenant) {
        if (idsTextes.isEmpty()) {
            return 0;
        }
        List<TexteOfficiel> lus = textes.lire(idsTextes);
        List<DictionnaireEspace> dictionnaires = dictionnaire.dictionnaires();
        int creees = 0;
        ErreursImprevues imprevues = new ErreursImprevues();
        for (DictionnaireEspace dictionnaireEspace : dictionnaires) {
            creees += preparerPourEspace(dictionnaireEspace, lus, maintenant, imprevues);
        }
        imprevues.relancer();
        return creees;
    }

    /**
     * Prépare les fiches des textes pour un espace ; renvoie le nombre de fiches créées. Frontière d'erreur d'un texte
     * (arc42 §8.5) : la préparation valide sa propre transaction, une panne d'accès aux données ou de transaction est
     * journalisée et ne compte aucune fiche, une erreur imprévue l'est aussi et retenue ; les textes suivants sont
     * traités.
     */
    private int preparerPourEspace(DictionnaireEspace dictionnaireEspace, List<TexteOfficiel> lus, Instant maintenant,
            ErreursImprevues imprevues) {
        int creees = 0;
        AtomicInteger propositions = new AtomicInteger();
        for (TexteOfficiel texte : lus) {
            boolean creee = imprevues.isolerAvecRepli(LOG, "préparation de la fiche du texte " + texte.identifiant()
                    + " pour l'espace " + dictionnaireEspace.espaceId(),
                    () -> preparerTexte(texte, dictionnaireEspace, maintenant, propositions), erreur -> false);
            if (creee) {
                creees++;
            }
        }
        return creees;
    }

    /** Rattache le texte à ses domaines puis prépare sa fiche ; vrai si une fiche est créée. */
    private boolean preparerTexte(TexteOfficiel texte, DictionnaireEspace dictionnaireEspace, Instant maintenant,
            AtomicInteger propositions) {
        List<Domaine> domaines = domainesParRegles(texte, dictionnaireEspace);
        if (domaines.isEmpty() && propositionIaPossible(texte, dictionnaireEspace, propositions.get())) {
            propositions.incrementAndGet();
            proposerParIa(texte, dictionnaireEspace).ifPresent(domaines::add);
        }
        return !domaines.isEmpty() && preparer(texte, dictionnaireEspace.espaceId(), domaines, maintenant);
    }

    /** Domaines rattachés au texte par les règles du dictionnaire (liste modifiable). */
    private static List<Domaine> domainesParRegles(TexteOfficiel texte, DictionnaireEspace dictionnaireEspace) {
        List<Domaine> domaines = new ArrayList<>();
        for (Qualification.Rattachement rattachement : Qualification.qualifier(texte, dictionnaireEspace)) {
            domaines.add(new Domaine(rattachement.domaine(), "REGLE", null, rattachement.motif()));
        }
        return domaines;
    }

    /** Vrai si l'IA peut encore proposer un domaine pour ce texte dans cet espace, et que sa fiche n'existe pas. */
    private boolean propositionIaPossible(TexteOfficiel texte, DictionnaireEspace dictionnaireEspace, int propositions) {
        return propositions < propositionsMax && natureEligible(texte) && !existe(texte.id(), dictionnaireEspace.espaceId());
    }

    /** Domaine proposé par l'IA, marqué comme tel avec sa confiance (REG-02-S2). */
    private Optional<Domaine> proposerParIa(TexteOfficiel texte, DictionnaireEspace dictionnaireEspace) {
        return analyseIa.proposerDomaine(dictionnaireEspace.espaceId(), texte, dictionnaireEspace.domaines())
                .map(proposition -> new Domaine(proposition.domaine(), "IA", proposition.confiance(),
                        "proposé par l'IA : " + borne(proposition.justification(), JUSTIFICATION_IA_MAX)));
    }

    private boolean natureEligible(TexteOfficiel texte) {
        Set<String> natures = naturesIa.stream().map(nature -> nature.strip().toUpperCase(Locale.ROOT)).collect(Collectors.toSet());
        return texte.nature() != null && natures.contains(texte.nature().toUpperCase(Locale.ROOT));
    }

    record Domaine(String code, String origine, Integer confiance, String motif) {
    }

    /** Crée la fiche du texte pour l'espace si elle n'existe pas ; vrai si elle vient d'être créée. */
    boolean preparer(TexteOfficiel texte, UUID espace, List<Domaine> domaines, Instant maintenant) {
        if (existe(texte.id(), espace)) {
            return false;
        }
        Optional<AnalyseIa.Fiche> produite = analyseIa.preparer(espace, texte);
        Preparation fiche = new Preparation(UUID.randomUUID(), texte, espace, produite, domaines, maintenant);
        return QuarkusTransaction.requiringNew().call(() -> Jdbc.surConnexion(dataSource, "préparation de la fiche impossible",
                connexion -> enregistrer(connexion, fiche)));
    }

    /** Fiche à enregistrer : texte, espace, apport de l'IA, domaines rattachés et instant de la préparation. */
    private record Preparation(UUID id, TexteOfficiel texte, UUID espace, Optional<AnalyseIa.Fiche> produite,
            List<Domaine> domaines, Instant maintenant) {

        String resume() {
            return produite.map(AnalyseIa.Fiche::resume).orElse(null);
        }
    }

    /** Écrit la fiche, ses domaines et son historique ; faux si la fiche du texte existe déjà pour l'espace. */
    private boolean enregistrer(Connection connexion, Preparation fiche) {
        TexteOfficiel texte = fiche.texte();
        String resume = fiche.resume();
        int inserees = Jdbc.modifier(connexion, """
                INSERT INTO fiche_reglementaire (id, texte_id, espace_id, resume, resume_origine, date_effet,
                    date_effet_origine, date_effet_ia, articles_modifies, cree_le, modifie_le)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT (texte_id, espace_id) DO NOTHING
                """, Jdbc.parametres(fiche.id(), texte.id(), fiche.espace(), resume, resume == null ? "AUCUN" : "IA",
                texte.dateEffet(), texte.dateEffet() == null ? null : "TEXTE",
                fiche.produite().map(AnalyseIa.Fiche::dateEffet).orElse(null),
                new Jdbc.Tableau("varchar", texte.articlesModifies()), Conversions.utc(fiche.maintenant()),
                Conversions.utc(fiche.maintenant())));
        if (inserees == 0) {
            return false;
        }
        Jdbc.modifierParLot(connexion, """
                INSERT INTO fiche_domaine (fiche_id, espace_id, domaine, origine, confiance, motif)
                VALUES (?, ?, ?, ?, ?, ?) ON CONFLICT DO NOTHING
                """, fiche.domaines(), domaine -> Jdbc.parametres(fiche.id(), fiche.espace(), domaine.code(), domaine.origine(),
                domaine.confiance(), borne(domaine.motif(), MOTIF_DOMAINE_MAX)));
        historiser(connexion, fiche.id(), fiche.espace(), "PREPARATION", detail(fiche), null, fiche.maintenant());
        return true;
    }

    /** Détail historisé d'une préparation : origine du résumé, date d'effet et domaines rattachés. */
    private static Map<String, Object> detail(Preparation fiche) {
        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("resume", fiche.resume() == null ? "à rédiger par l'expert" : "produit par l'IA");
        detail.put("dateEffet", fiche.texte().dateEffet() == null ? DatesTexte.DATE_A_CONFIRMER
                : fiche.texte().dateEffet().toString());
        detail.put("domaines", fiche.domaines().stream().map(domaine -> {
            Map<String, Object> description = new HashMap<>();
            description.put("code", domaine.code());
            description.put("origine", domaine.origine());
            if (domaine.confiance() != null) {
                description.put("confiance", domaine.confiance());
            }
            return description;
        }).toList());
        return detail;
    }

    private boolean existe(UUID texte, UUID espace) {
        return Jdbc.surConnexion(dataSource, "lecture des fiches impossible", connexion -> Jdbc.unique(connexion,
                "SELECT 1 FROM fiche_reglementaire WHERE texte_id = ? AND espace_id = ?", Jdbc.parametres(texte, espace),
                resultat -> resultat.getInt(1)).isPresent());
    }

    void historiser(Connection connexion, UUID fiche, UUID espace, String action, Map<String, Object> detail, UUID auteur,
            Instant moment) {
        Jdbc.modifier(connexion, """
                INSERT INTO fiche_historique (id, fiche_id, espace_id, action, detail, auteur, le)
                VALUES (?, ?, ?, ?, ?::jsonb, ?, ?)
                """, Jdbc.parametres(UUID.randomUUID(), fiche, espace, action, json(detail), auteur, Conversions.utc(moment)));
    }

    private String json(Map<String, Object> detail) {
        try {
            return json.writeValueAsString(detail);
        } catch (JsonProcessingException serialisation) {
            throw new IllegalStateException("sérialisation de l'historique impossible", serialisation);
        }
    }

    private static String borne(String texte, int max) {
        return Conversions.couper(Objects.toString(texte, ""), max);
    }
}
