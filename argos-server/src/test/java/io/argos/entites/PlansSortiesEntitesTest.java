package io.argos.entites;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.IntStream;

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
 * Plans d'exécution de la lecture des liens, des sorties et des disponibilités d'entités suivies sur des tables remplies et
 * analysées (C-Q13) : le dépliage d'une personne lit ses liens par leur clé primaire, les sorties et les disponibilités se
 * lisent par les index de leurs entités, sans parcourir une table volumineuse. Classe distincte de {@code PlansEntitesTest}
 * : un autre jeu de données ne doit pas changer le plan des articles qu'elle mesure.
 */
@QuarkusTest
class PlansSortiesEntitesTest {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final Set<String> VOLUMINEUSES = Set.of("entite_lien", "entite_evenement", "entite_disponibilite");

    @Inject
    TestDb baseDeTest;

    @Inject
    Jdbc jdbc;

    @BeforeEach
    void remplir() {
        baseDeTest.reset();
        baseDeTest.exec("""
                INSERT INTO entite (identifiant, source, type, nom, mis_a_jour_le)
                SELECT 'tmdb-film:' || n, 'tmdb-film', 'FILM', 'Film ' || n, now() FROM generate_series(1, 20000) n
                """);
        baseDeTest.exec("""
                INSERT INTO entite (identifiant, source, type, nom, mis_a_jour_le)
                SELECT 'tmdb-personne:' || n, 'tmdb-personne', 'PERSONNE', 'Personne ' || n, now()
                FROM generate_series(1, 2000) n
                """);
        baseDeTest.exec("""
                INSERT INTO entite_lien (parent, enfant, fonction, observe_le)
                SELECT 'tmdb-personne:' || (n % 2000 + 1), 'tmdb-film:' || n,
                       (ARRAY['INTERPRETATION', 'REALISATION', 'SCENARIO'])[n % 3 + 1], now()
                FROM generate_series(1, 20000) n
                """);
        baseDeTest.exec("""
                INSERT INTO entite_evenement (id, entite, pays, type_sortie, date_sortie, statut, observe_le)
                SELECT gen_random_uuid(), 'tmdb-film:' || n, (ARRAY['FR', 'US', 'BE'])[n % 3 + 1], 'SALLE',
                       date '2026-01-01' + n % 300, 'ANNONCE', now()
                FROM generate_series(1, 20000) n
                """);
        baseDeTest.exec("""
                INSERT INTO entite_disponibilite (id, entite, pays, fournisseur, offre, plateforme, repere_le, vu_le)
                SELECT gen_random_uuid(), 'tmdb-film:' || n, (ARRAY['FR', 'US', 'BE'])[n % 3 + 1], n % 50, 'FLATRATE',
                       'Plateforme', now(), now()
                FROM generate_series(1, 20000) n
                """);
        baseDeTest.exec("ANALYZE");
    }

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

    private static Jdbc.Tableau films(int nombre) {
        return new Jdbc.Tableau("text", IntStream.rangeClosed(1, nombre).mapToObj(rang -> "tmdb-film:" + rang).toList());
    }

    /** Le dépliage d'une personne lit ses liens par la clé primaire (parent, enfant, fonction), sans parcourir la table. */
    @Test
    void lesLiensDUnParentSeLisentParLeurCle() {
        Plan plan = plan(LiensEntites.SQL_ENFANTS, new Jdbc.Tableau("text", List.of("tmdb-personne:42")),
                new Jdbc.Tableau("text", List.of("REALISATION", "SCENARIO")), LiensEntites.LIMITE);

        assertEquals(Set.of(), plan.parcoursVolumineux(), plan.explication());
        assertTrue(plan.index().contains("entite_lien_pkey"), plan.index().toString());
    }

    /** Les sorties et les disponibilités des entités suivies se lisent par les index des entités, sans parcourir la table. */
    @Test
    void lesSortiesEtLesDisponibilitesSeLisentParEntite() {
        Plan sorties = plan(EvenementsEntites.SQL_SORTIES, films(20), "FR", EvenementsEntites.LIMITE);
        Plan disponibilites = plan(EvenementsEntites.SQL_DISPONIBILITES, films(20), "FR", EvenementsEntites.LIMITE);

        assertEquals(Set.of(), sorties.parcoursVolumineux(), sorties.explication());
        assertTrue(sorties.index().contains("entite_evenement_entite_pays_type_uk"), sorties.index().toString());
        assertEquals(Set.of(), disponibilites.parcoursVolumineux(), disponibilites.explication());
        assertTrue(disponibilites.index().contains("entite_disponibilite_cle_uk"), disponibilites.index().toString());
    }
}
