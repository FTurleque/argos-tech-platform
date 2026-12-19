package io.argos.architecture;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import jakarta.enterprise.inject.Any;
import jakarta.enterprise.inject.Instance;
import jakarta.inject.Inject;

import org.junit.jupiter.api.Test;

import io.argos.conservation.RegleConservation;
import io.argos.testsupport.TestDb;
import io.quarkus.test.junit.QuarkusTest;

/**
 * Complétude de la conservation des données (EXP-17, DATA-0056) : chaque table du schéma est classée, soit parmi les
 * tables de journal, d'échec ou d'historique, avec la règle qui la purge ou la raison de son exclusion, soit parmi les
 * données de référence ou de travail. Une table ajoutée par une migration sans être classée fait échouer le test.
 */
@QuarkusTest
class ConservationCompleteTest {

    private static final String EXCLUE = "exclue : ";

    /** Tables de journal, d'échec ou d'historique : règle de conservation, ou raison de l'exclusion. */
    static final Map<String, String> JOURNAUX_ET_HISTORIQUES = Map.ofEntries(
            Map.entry("refus_acces", "refus-acces"),
            Map.entry("mcp_appel", "appels-mcp"),
            Map.entry("ia_appel", "appels-ia"),
            Map.entry("ia_quota_jour", "quotas-ia"),
            Map.entry("ia_resume", "resumes-ia"),
            Map.entry("sync_run", "synchronisations"),
            Map.entry("sync_attempt", "synchronisations"),
            Map.entry("ingestion_failure", "avis-mis-a-l-ecart"),
            Map.entry("ops_event", "evenements-exploitation"),
            Map.entry("inventory_import_failure", "echecs-import"),
            Map.entry("actualite", "actualites"),
            Map.entry("actualite_source", "actualites"),
            Map.entry("actualite_impact", "actualites"),
            Map.entry("opportunite", "opportunites"),
            Map.entry("activite_compteur", EXCLUE + "purgée par PurgeActivite (13 mois)"),
            Map.entry("activite_jalon", EXCLUE + "purgée par PurgeActivite (13 mois)"),
            Map.entry("signal_version", "versions-avis"),
            Map.entry("alerte", "alertes"),
            Map.entry("resume_element", "alertes"),
            Map.entry("project_impact", "impacts-resolus"),
            Map.entry("project_impact_transition", EXCLUE + "historique métier supprimé avec son impact"),
            Map.entry("standard_historique", EXCLUE + "historique métier supprimé avec son standard"),
            Map.entry("fiche_historique", EXCLUE + "historique métier supprimé avec sa fiche"),
            Map.entry("reg_collecte_jour", EXCLUE + "état de collecte d'un jour, rejouable par l'administrateur"),
            Map.entry("cache_musicbrainz", "cache-musicbrainz"),
            Map.entry("entite", "entites-non-suivies"),
            Map.entry("entite_evenement", EXCLUE + "supprimé avec son entité"),
            Map.entry("entite_evenement_historique", EXCLUE + "historique métier supprimé avec son événement"),
            Map.entry("entite_article", "articles-medias"),
            Map.entry("entite_signalement", EXCLUE + "supprimé avec son entité ; garde le titre de l'article signalé"),
            Map.entry("media_article", "articles-medias"),
            Map.entry("entite_lien", EXCLUE + "supprimé avec son entité, parent ou enfant"),
            Map.entry("entite_disponibilite", EXCLUE + "supprimé avec son entité ; une offre disparue est retirée par la collecte"),
            Map.entry("entite_video", EXCLUE + "supprimé avec son entité"),
            Map.entry("emploi_publication", "publications-emploi"));

    /**
     * Données de référence, de configuration ou de travail : leur taille ne croît pas avec l'historique seul. Les files
     * {@code enrichissement_attente} et {@code correlation_attente} tiennent au plus une ligne par signal, supprimée avec
     * lui. {@code sujet_statistique} tient une ligne par sujet publié, remplacée à chaque recalcul quotidien : un agrégat
     * dont la taille est celle du catalogue.
     */
    static final Set<String> DONNEES_DE_REFERENCE = Set.of("flyway_schema_history", "compte", "espace", "appartenance",
            "invitation", "source", "sync_cursor", "signal", "signal_alias", "signal_package", "enrichment",
            "enrichissement_attente", "correlation_attente", "project", "inventory", "component", "component_occurrence",
            "project_repository", "repository_inventory", "subscription", "subscription_opt_out",
            "workspace_preference_utilisateur", "workspace_vue", "source_web", "standard_technologie",
            "standard_suggestion", "radar_parametres", "cycle_vie_produit", "cycle_vie", "dette_version", "ia_prompt",
            "activite_collecte", "suivi_profil", "suivi_rappels", "source_profil", "domaine_metier", "expert_domaine",
            "regle_dictionnaire", "reg_parametres", "texte_officiel", "reg_source", "fiche_reglementaire", "fiche_domaine",
            "sujet_statistique", "rome_metier", "rome_appellation");

    @Inject
    TestDb baseDeTest;

    @Inject
    @Any
    Instance<RegleConservation> regles;

    @Test
    void chaqueTableDuSchemaEstClassee() {
        Set<String> classees = new TreeSet<>(JOURNAUX_ET_HISTORIQUES.keySet());
        classees.addAll(DONNEES_DE_REFERENCE);
        assertEquals(new TreeSet<>(baseDeTest.tablesDuSchema()), classees,
                "table ni classée parmi les journaux et historiques, ni parmi les données de référence (ou classée sans exister)");
        Set<String> communes = new HashSet<>(JOURNAUX_ET_HISTORIQUES.keySet());
        communes.retainAll(DONNEES_DE_REFERENCE);
        assertEquals(Set.of(), communes, "table classée deux fois");
    }

    @Test
    void chaqueRegleCiteeEstDeclareeEtChaqueRegleDeclareeEstCitee() {
        Set<String> declarees = new TreeSet<>();
        regles.forEach(regle -> declarees.add(regle.nom()));
        Set<String> citees = new TreeSet<>();
        JOURNAUX_ET_HISTORIQUES.values().stream().filter(valeur -> !valeur.startsWith(EXCLUE)).forEach(citees::add);
        assertEquals(declarees, citees);
    }
}
