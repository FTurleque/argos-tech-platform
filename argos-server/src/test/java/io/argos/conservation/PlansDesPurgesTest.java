package io.argos.conservation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.UUID;

import jakarta.enterprise.inject.Any;
import jakarta.enterprise.inject.Instance;
import jakarta.inject.Inject;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.junit.jupiter.api.Test;

import io.argos.commun.Jdbc;
import io.argos.testsupport.Api;
import io.argos.testsupport.JeuPurges;
import io.argos.testsupport.TestDb;
import io.quarkus.test.junit.QuarkusMock;
import io.quarkus.test.junit.QuarkusTest;

/**
 * Chaque lot de chaque règle de conservation trouve ses lignes par un index (EXP-17-S6) : sur des tables remplies et
 * analysées, dont une faible part des lignes est échue, la recherche des lignes d'un lot (sous-requête de la suppression)
 * n'emploie aucun parcours séquentiel de la table purgée ni des tables de ses gardes, et lit les lignes échues par un
 * index mené par la colonne comparée à la limite. Les sous-requêtes expliquées sont celles des instructions que les
 * règles remettent à la suppression par lots.
 */
@QuarkusTest
class PlansDesPurgesTest {

    private static final Instant LIMITE = Instant.parse("2026-01-01T00:00:00Z");
    private static final int TAILLE_LOT = 5000;
    private static final ObjectMapper JSON = new ObjectMapper();

    /** Règle → tables que son plan ne doit pas parcourir en entier : tables purgées et tables des gardes. */
    private static final Map<String, Set<String>> TABLES = Map.ofEntries(
            Map.entry("refus-acces", Set.of("refus_acces")),
            Map.entry("appels-mcp", Set.of("mcp_appel")),
            Map.entry("appels-ia", Set.of("ia_appel")),
            Map.entry("quotas-ia", Set.of("ia_quota_jour")),
            Map.entry("resumes-ia", Set.of("ia_resume")),
            Map.entry("synchronisations", Set.of("sync_run", "sync_attempt", "ingestion_failure")),
            Map.entry("avis-mis-a-l-ecart", Set.of("ingestion_failure")),
            Map.entry("evenements-exploitation", Set.of("ops_event")),
            Map.entry("echecs-import", Set.of("inventory_import_failure")),
            Map.entry("actualites", Set.of("actualite")),
            Map.entry("opportunites", Set.of("opportunite")),
            Map.entry("versions-avis", Set.of("signal_version", "project_impact")),
            Map.entry("alertes", Set.of("alerte", "resume_element")),
            Map.entry("impacts-resolus", Set.of("project_impact", "project_impact_transition")),
            Map.entry("entites-non-suivies", Set.of("entite")),
            Map.entry("articles-medias", Set.of("media_article", "entite_article")),
            Map.entry("cache-musicbrainz", Set.of("cache_musicbrainz")),
            Map.entry("publications-emploi", Set.of("emploi_publication")));

    /** Règle → index mené par la colonne comparée à la limite, que ses plans doivent employer. */
    private static final Map<String, Set<String>> INDEX_DE_LA_LIMITE = Map.ofEntries(
            Map.entry("refus-acces", Set.of("refus_acces_horodatage_idx")),
            Map.entry("appels-mcp", Set.of("mcp_appel_horodatage_idx")),
            Map.entry("appels-ia", Set.of("ia_appel_horodatage_idx")),
            Map.entry("quotas-ia", Set.of("ia_quota_jour_pkey")),
            Map.entry("resumes-ia", Set.of("ia_resume_cree_le")),
            Map.entry("synchronisations", Set.of("sync_run_terminee")),
            Map.entry("avis-mis-a-l-ecart", Set.of("ingestion_failure_recu")),
            Map.entry("evenements-exploitation", Set.of("ops_event_survenu")),
            Map.entry("echecs-import", Set.of("inventory_import_failure_recu")),
            Map.entry("actualites", Set.of("actualite_recue")),
            Map.entry("opportunites", Set.of("opportunite_date_limite", "opportunite_recue_sans_limite")),
            Map.entry("versions-avis", Set.of("signal_version_collectee")),
            Map.entry("alertes", Set.of("alerte_purgeable")),
            Map.entry("impacts-resolus", Set.of("project_impact_resolus")),
            Map.entry("articles-medias", Set.of("media_article_collecte")),
            Map.entry("cache-musicbrainz", Set.of("cache_musicbrainz_lu")),
            Map.entry("publications-emploi", Set.of("emploi_publication_collecte")));

    /**
     * Index composites des tables d'échec et d'événement : PostgreSQL 18 les lit par saut, et par index seul puisqu'ils
     * portent l'identifiant. Le planificateur choisit alors entre eux et l'index de la colonne comparée selon la carte
     * de visibilité : ils sont retirés le temps d'expliquer les plans, qui jugent ainsi l'index de la limite.
     */
    private static final List<String> INDEX_MASQUANTS = List.of(
            "ingestion_failure_source", "ops_event_source",
            "inventory_import_failure_projet", "inventory_import_failure_depot");

    /** Règles dont les plans ont été relevés, parcours séquentiels et index de la limite inemployés. */
    private record Releve(Set<String> reglesVues, Map<String, Set<String>> parcours,
            Map<String, Set<String>> indexAbsents) {
    }

    /** Instruction par lots remise par une règle, avec les paramètres qui précèdent la taille du lot. */
    private record Lot(String sql, Object[] parametres) {
    }

    /** Suppression par lots qui retient les instructions sans les exécuter. */
    private static final class Enregistreur extends SuppressionParLots {

        private final List<Lot> lots = new ArrayList<>();

        @Override
        public long supprimer(String sql, Object... parametres) {
            lots.add(new Lot(sql, parametres.clone()));
            return 0;
        }
    }

    @Inject
    TestDb baseDeTest;

    @Inject
    JeuPurges jeu;

    @Inject
    Jdbc jdbc;

    @Inject
    @Any
    Instance<RegleConservation> regles;

    @Test
    void exp17S6AucunParcoursSequentielDesTablesPurgees() {
        baseDeTest.reset();
        UUID espace = Api.nouvelEspace("alice", "Espace plans des purges");
        jeu.remplir(espace, List.of(Api.compte("alice"), Api.compte("ines"), Api.compte("jules"), Api.compte("karim")));
        Enregistreur enregistreur = new Enregistreur();
        QuarkusMock.installMockForType(enregistreur, SuppressionParLots.class);

        Releve releve = releverSansIndexMasquants(enregistreur);

        assertEquals(new TreeSet<>(TABLES.keySet()), releve.reglesVues(), "chaque règle déclarée a ses tables vérifiées");
        assertEquals(Map.of(), releve.parcours(), "EXP-17-S6 : parcours séquentiel d'une table purgée ou gardée");
        assertEquals(Map.of(), releve.indexAbsents(), "EXP-17-S6 : index de la colonne comparée à la limite non employé");
    }

    private Releve releverSansIndexMasquants(Enregistreur enregistreur) {
        List<String> definitions = baseDeTest.retirerIndex(INDEX_MASQUANTS);
        try {
            Releve releve = new Releve(new TreeSet<>(), new TreeMap<>(), new TreeMap<>());
            regles.forEach(regle -> relever(regle, enregistreur, releve));
            return releve;
        } finally {
            definitions.forEach(baseDeTest::exec);
        }
    }

    private void relever(RegleConservation regle, Enregistreur enregistreur, Releve releve) {
        enregistreur.lots.clear();
        regle.purger(LIMITE);
        assertFalse(enregistreur.lots.isEmpty(), "aucun lot pour la règle " + regle.nom());
        releve.reglesVues().add(regle.nom());
        Set<String> inutilises = new TreeSet<>(INDEX_DE_LA_LIMITE.getOrDefault(regle.nom(), Set.of()));
        for (Lot lot : enregistreur.lots) {
            Plan plan = plan(lot);
            inutilises.removeAll(plan.index());
            Set<String> sequentiels = new TreeSet<>(plan.parcoursSequentiels());
            sequentiels.retainAll(TABLES.getOrDefault(regle.nom(), Set.of()));
            if (!sequentiels.isEmpty()) {
                releve.parcours().computeIfAbsent(regle.nom(), nom -> new TreeSet<>()).addAll(sequentiels);
            }
        }
        if (!inutilises.isEmpty()) {
            releve.indexAbsents().put(regle.nom(), inutilises);
        }
    }

    /** Tables parcourues séquentiellement et index employés par un plan. */
    private record Plan(Set<String> parcoursSequentiels, Set<String> index) {
    }

    /** Plan de la recherche des lignes d'un lot. */
    private Plan plan(Lot lot) {
        Object[] parametres = Arrays.copyOf(lot.parametres(), lot.parametres().length + 1);
        parametres[lot.parametres().length] = TAILLE_LOT;
        String recherche = lot.sql().substring(lot.sql().indexOf("(SELECT") + 1, lot.sql().lastIndexOf(')'));
        String explication = jdbc.unique("EXPLAIN (FORMAT JSON) " + recherche, Jdbc.parametres(parametres),
                resultat -> resultat.getString(1)).orElseThrow();
        Plan releve = new Plan(new TreeSet<>(), new TreeSet<>());
        try {
            relever(JSON.readTree(explication), releve);
        } catch (JsonProcessingException erreur) {
            throw new IllegalStateException("plan d'exécution illisible : " + explication, erreur);
        }
        return releve;
    }

    private static void relever(JsonNode noeud, Plan releve) {
        if ("Seq Scan".equals(noeud.path("Node Type").asText())) {
            releve.parcoursSequentiels().add(noeud.path("Relation Name").asText());
        }
        if (noeud.has("Index Name")) {
            releve.index().add(noeud.path("Index Name").asText());
        }
        noeud.forEach(enfant -> relever(enfant, releve));
    }
}
