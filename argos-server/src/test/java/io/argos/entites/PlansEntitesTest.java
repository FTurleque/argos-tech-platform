package io.argos.entites;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import jakarta.inject.Inject;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import io.argos.commun.Jdbc;
import io.argos.testsupport.TestDb;
import io.quarkus.test.junit.QuarkusTest;

/**
 * Plans d'exécution des requêtes des entités sur des tables remplies et analysées : la lecture des articles d'un média
 * s'appuie sur l'index {@code (media, collecte_le)} sans parcourir la table, et les suppressions de la conservation
 * (articles de médias échus, rattachements) trouvent leurs lignes par un index (EXP-17-S6).
 */
@QuarkusTest
class PlansEntitesTest {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final Instant LIMITE = Instant.parse("2026-09-01T00:00:00Z");

    @Inject
    TestDb baseDeTest;

    @Inject
    Jdbc jdbc;

    @BeforeEach
    void remplir() {
        baseDeTest.reset();
        baseDeTest.exec("""
                INSERT INTO entite (identifiant, source, type, nom, mis_a_jour_le)
                SELECT 'media:media-' || n, 'media', 'MEDIA', 'Média ' || n, now() FROM generate_series(1, 10) n
                """);
        baseDeTest.exec("""
                INSERT INTO media_article (id, media, cle, titre, collecte_le)
                SELECT gen_random_uuid(), 'media-' || (n % 10 + 1), 'cle-' || n, 'Titre ' || n,
                       CASE WHEN n % 500 = 0 THEN timestamptz '2025-06-01' ELSE timestamptz '2026-12-01' - (n % 60) * interval '1 day' END
                FROM generate_series(1, 30000) n
                """);
        baseDeTest.exec("""
                INSERT INTO entite_article (element_id, entite, indices, rattache_le)
                SELECT id, 'media:media-' || (n % 10 + 1), '{a,b}', now()
                FROM (SELECT id, row_number() OVER () AS n FROM media_article) a
                """);
        baseDeTest.exec("""
                INSERT INTO entite_signalement (id, element_id, entite, media, titre, motif, signale_le)
                SELECT gen_random_uuid(), element_id, entite, 'media-1', 'Titre', 'HORS_SUJET', now()
                FROM entite_article LIMIT 50
                """);
        baseDeTest.exec("ANALYZE");
    }

    /** Sous-requête qui choisit les lignes d'un lot, celle que la suppression remet à PostgreSQL. */
    private static String recherche(String suppression) {
        return suppression.substring(suppression.indexOf("(SELECT") + 1, suppression.lastIndexOf(')'));
    }

    /** Tables volumineuses de la conservation : leur parcours séquentiel est le défaut que le test cherche. */
    private static final Set<String> VOLUMINEUSES = Set.of("media_article", "entite_article");

    private record Plan(Set<String> parcoursSequentiels, Set<String> index, String explication) {

        Set<String> parcoursVolumineux() {
            Set<String> parcours = new TreeSet<>(parcoursSequentiels);
            parcours.retainAll(VOLUMINEUSES);
            return parcours;
        }
    }

    private Plan plan(String sql, Object... parametres) {
        String explication = jdbc.unique("EXPLAIN (FORMAT JSON) " + sql, Jdbc.parametres(parametres),
                resultat -> resultat.getString(1)).orElseThrow();
        Plan plan = new Plan(new TreeSet<>(), new TreeSet<>(), explication);
        try {
            relever(JSON.readTree(explication), plan);
        } catch (JsonProcessingException erreur) {
            throw new IllegalStateException("plan illisible : " + explication, erreur);
        }
        return plan;
    }

    private static void relever(JsonNode noeud, Plan plan) {
        if ("Seq Scan".equals(noeud.path("Node Type").asText())) {
            plan.parcoursSequentiels().add(noeud.path("Relation Name").asText());
        }
        if (noeud.has("Index Name")) {
            plan.index().add(noeud.path("Index Name").asText());
        }
        noeud.forEach(enfant -> relever(enfant, plan));
    }

    /** Les articles d'un média suivi se lisent par l'index (media, collecte_le), sans parcourir media_article. */
    @Test
    void lesArticlesDUnMediaSeLisentParSonIndex() {
        int borne = EvenementsEntites.LIMITE;
        Plan plan = plan(EvenementsEntites.SQL_ARTICLES, new Jdbc.Tableau("text", List.of("media:media-3")), borne,
                new Jdbc.Tableau("text", List.of("media-3")), borne, borne);

        assertEquals(Set.of(), plan.parcoursVolumineux(), plan.explication());
        assertTrue(plan.index().contains("media_article_media_collecte"), plan.index().toString());
    }

    /** Les articles échus se trouvent par l'index de la date de collecte, et leurs rattachements par la clé primaire. */
    @Test
    void lesSuppressionsDeLaConservationEmploientUnIndex() {
        Timestamp limite = Timestamp.from(LIMITE);
        Plan articles = plan(recherche(ConservationArticlesMedias.SUPPRESSION_ARTICLES),
                limite, 5000);
        Plan rattachements = plan(recherche(ConservationArticlesMedias.SUPPRESSION_RATTACHEMENTS),
                limite, 5000);

        assertEquals(Set.of(), articles.parcoursVolumineux(), articles.explication());
        assertTrue(articles.index().contains("media_article_collecte"), articles.index().toString());
        assertEquals(Set.of(), rattachements.parcoursVolumineux(), rattachements.explication());
        assertTrue(rattachements.index().contains("media_article_collecte"), rattachements.index().toString());
    }
}
