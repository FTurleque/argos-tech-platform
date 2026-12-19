package io.argos.api;

import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import jakarta.inject.Inject;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.argos.testsupport.Api;
import io.argos.testsupport.JeuRecherche;
import io.argos.testsupport.TestDb;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.path.json.JsonPath;

/**
 * Dettes de version d'un espace et veille par abonnements paginées au format commun (PERF-04, ARCH-0059) : page par
 * défaut, pages disjointes qui réunissent la liste, total, refus d'une valeur non entière, espace d'un autre
 * utilisateur.
 */
@QuarkusTest
class DettesEtVeillePagineesTest {

    private static final int DETTES = 70;
    private static final int AVIS = 60;
    private static final int AVIS_IMPACTANTS = 3;
    private static final int TAILLE_DEFAUT = 50;
    private static final Instant ORIGINE = Instant.parse("2026-11-01T00:00:00Z");

    @Inject
    TestDb baseDeTest;

    @Inject
    JeuRecherche jeu;

    private UUID espace;
    private UUID projet;

    @BeforeEach
    void preparer() {
        baseDeTest.reset();
        espace = Api.nouvelEspace("lina", "Espace dettes paginées");
        projet = jeu.projet(espace, "Portail");
    }

    private void dettes(int nombre) {
        for (int rang = 0; rang < nombre; rang++) {
            UUID composant = UUID.randomUUID();
            String paquet = "pkg:maven/org.dette/lib-" + rang;
            baseDeTest.exec("INSERT INTO component (id, project_id, package_key, purl, version, import_id)"
                    + " VALUES (?, ?, ?, ?, '1.0', gen_random_uuid())", composant, projet, paquet, paquet + "@1.0");
            // Fins de support groupées par dix : le tri se départage par la technologie puis l'identifiant.
            baseDeTest.exec("INSERT INTO dette_version (id, project_id, workspace_id, component_id, cle, version, cycle,"
                    + " fin_support_le, source, cree_le) VALUES (gen_random_uuid(), ?, ?, ?, ?, '1.0', '1',"
                    + " date '2024-01-01' + ?, 'endoflife', now())", projet, espace, composant, paquet, rang / 10);
        }
    }

    private String cheminDettes() {
        return "/api/v1/radar/espaces/" + espace + "/dettes";
    }

    /** PERF-04-S1 et S5 : 50 dettes par défaut sur 70, puis les 20 autres, sans dette commune. */
    @Test
    void perf04S1DettesParPages() {
        dettes(DETTES);
        JsonPath premiere = Api.enTantQue("lina").when().get(cheminDettes()).then().statusCode(200)
                .body("items", hasSize(TAILLE_DEFAUT)).body("page", equalTo(0)).body("size", equalTo(TAILLE_DEFAUT))
                .body("total", equalTo(DETTES)).extract().jsonPath();
        JsonPath seconde = Api.enTantQue("lina").queryParam("page", 1).when().get(cheminDettes()).then().statusCode(200)
                .body("items", hasSize(DETTES - TAILLE_DEFAUT)).body("total", equalTo(DETTES)).extract().jsonPath();
        Set<String> reunies = new HashSet<>(premiere.getList("items.id", String.class));
        reunies.addAll(seconde.getList("items.id", String.class));
        assertEquals(DETTES, reunies.size(), "pages disjointes qui réunissent toutes les dettes");
        List<String> echeances = premiere.getList("items.finSupport", String.class);
        assertEquals(echeances.stream().sorted().toList(), echeances, "tri par fin de support");
    }

    /** PERF-04-S3 : une valeur non entière est refusée par les deux opérations. */
    @Test
    void perf04S3ValeurNonEntiereRefusee() {
        for (String chemin : List.of(cheminDettes(), "/api/v1/me/watch")) {
            Api.enTantQue("lina").queryParam("page", "abc").when().get(chemin).then().statusCode(400)
                    .body("code", equalTo("DONNEE_INVALIDE")).body("attribut", equalTo("page"));
        }
    }

    /** PERF-04-S4 : un non-membre reçoit 404, sans aucune dette. */
    @Test
    void perf04S4EspaceDUnAutreUtilisateur() {
        dettes(1);
        Api.assurerCompte("marc");
        Api.enTantQue("marc").when().get(cheminDettes()).then().statusCode(404).body("items", equalTo(null));
    }

    /** PERF-04-S2 et S5 : 60 avis retenus par un abonnement, en deux pages disjointes, avec leurs impacts visibles. */
    @Test
    void perf04S2VeilleParAbonnementsParPages() {
        UUID plusRecent = null;
        for (int rang = 0; rang < AVIS; rang++) {
            UUID signal = jeu.signal("GHSA-PAGE-" + rang, "Avis " + rang, "Résumé", "HIGH", ORIGINE.plusSeconds(rang), null);
            // Les avis les plus récents impactent le projet.
            if (rang >= AVIS - AVIS_IMPACTANTS) {
                jeu.impact(signal, projet);
                plusRecent = signal;
            }
        }
        String abonnement = Api.enTantQue("lina").contentType(ContentType.JSON)
                .body(Map.of("scope", "PERSONAL", "filters", List.of(Map.of("type", "SOURCE", "value", "OSV")),
                        "channel", "in_app", "frequency", "daily", "mandatory", false))
                .when().post("/api/v1/subscriptions").then().statusCode(201).extract().path("id");

        JsonPath premiere = Api.enTantQue("lina").queryParam("size", TAILLE_DEFAUT).when().get("/api/v1/me/watch")
                .then().statusCode(200).body("items", hasSize(TAILLE_DEFAUT)).body("page", equalTo(0))
                .body("total", equalTo(AVIS)).extract().jsonPath();
        JsonPath seconde = Api.enTantQue("lina").queryParam("page", 1).queryParam("size", TAILLE_DEFAUT)
                .when().get("/api/v1/me/watch").then().statusCode(200).body("items", hasSize(AVIS - TAILLE_DEFAUT))
                .body("total", equalTo(AVIS)).extract().jsonPath();

        Set<String> reunis = new HashSet<>(premiere.getList("items.signalId", String.class));
        reunis.addAll(seconde.getList("items.signalId", String.class));
        assertEquals(AVIS, reunis.size(), "pages disjointes qui réunissent tous les avis");
        assertEquals(plusRecent.toString(), premiere.getString("items[0].signalId"), "modification la plus récente d'abord");
        assertEquals(List.of(abonnement), premiere.getList("items[0].subscriptions"));
        assertEquals(List.of("Portail"), premiere.getList("items[0].impacts.projectName"));
        assertEquals(List.of(), premiere.getList("items[" + AVIS_IMPACTANTS + "].impacts"));
        assertEquals("GHSA-PAGE-0", seconde.getString("items[" + (AVIS - TAILLE_DEFAUT - 1) + "].externalId"));
    }
}
