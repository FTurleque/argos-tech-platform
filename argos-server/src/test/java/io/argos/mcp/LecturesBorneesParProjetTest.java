package io.argos.mcp;

import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import jakarta.inject.Inject;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.argos.impact.ImpactsDUnProjet;
import io.argos.testsupport.Api;
import io.argos.testsupport.JeuImpacts;
import io.argos.testsupport.JeuImpacts.Rangs;
import io.argos.testsupport.Mcp;
import io.argos.testsupport.TestDb;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.path.json.JsonPath;
import io.restassured.response.ExtractableResponse;
import io.restassured.response.Response;

/**
 * Lectures d'impacts par projet bornées (PERF-05) sur un projet de 1 000 impacts actifs : décompte par niveau de
 * {@code get_project_context} agrégé par la base, alertes de {@code get_security_alerts} limitées à la lecture, filtre
 * {@code PROJECT} d'un abonnement limité à 100 signaux.
 */
@QuarkusTest
class LecturesBorneesParProjetTest {

    private static final String PREFIXE = "GHSA-BORNE";
    private static final int AVIS = 150;
    private static final int COMPOSANTS = 10;
    /** Impacts actifs du projet : six composants complets (900) et 100 avis sur le septième. */
    private static final int IMPACTS_ACTIFS = 1000;
    private static final int SIGNAUX_PAR_ABONNEMENT = 100;
    private static final int LIMITE_DEMANDEE = 5;

    @Inject
    TestDb baseDeTest;

    @Inject
    JeuImpacts jeu;

    @Inject
    ImpactsDUnProjet impactsDuProjet;

    private UUID espace;
    private UUID projet;

    @BeforeEach
    void preparer() {
        baseDeTest.reset();
        espace = Api.nouvelEspace("nina", "Espace lectures bornées");
        projet = jeu.projet(espace, "Volumineux", COMPOSANTS);
        jeu.avis(PREFIXE, new Rangs(1, AVIS));
        Rangs tous = new Rangs(1, AVIS);
        jeu.impacts(projet, 1, PREFIXE, tous, "OUVERT", "EXACT");
        jeu.impacts(projet, 2, PREFIXE, tous, "CONFIRME", "EXACT");
        jeu.impacts(projet, 3, PREFIXE, tous, "OUVERT", "PROBABLE");
        jeu.impacts(projet, 4, PREFIXE, tous, "OUVERT", "A_VERIFIER");
        jeu.impacts(projet, 5, PREFIXE, tous, "OUVERT", "A_VERIFIER");
        jeu.impacts(projet, 6, PREFIXE, tous, "OUVERT", "A_VERIFIER");
        jeu.impacts(projet, 7, PREFIXE, new Rangs(1, IMPACTS_ACTIFS - 6 * AVIS), "OUVERT", "PROBABLE");
        // Impacts sans activité : jamais comptés ni restitués.
        jeu.impacts(projet, 8, PREFIXE, tous, "RESOLU");
        jeu.impacts(projet, 9, PREFIXE, tous, "ECARTE");
    }

    /** PERF-05-S1 : une ligne par niveau, égale au décompte des seuls impacts ouverts et confirmés. */
    @Test
    void perf05S1DecompteParNiveauInchange() {
        assertEquals(IMPACTS_ACTIFS, baseDeTest.count(
                "SELECT count(*) FROM project_impact WHERE project_id = ? AND state IN ('OUVERT', 'CONFIRME')", projet));
        Map<String, Long> attendu = new LinkedHashMap<>();
        attendu.put("A_VERIFIER", 3L * AVIS);
        attendu.put("EXACT", 2L * AVIS);
        attendu.put("PROBABLE", AVIS + (IMPACTS_ACTIFS - 6L * AVIS));

        assertEquals(attendu, impactsDuProjet.decompteParNiveau(projet, Api.compte("nina"), Set.of(espace)));
        ExtractableResponse<Response> reponse = Mcp.appeler("nina", "get_project_context",
                Map.of("project_id", projet.toString()));
        Map<String, Integer> restitue = reponse.path("result.structuredContent.projets[0].alertesParNiveau");
        assertEquals(Map.of("A_VERIFIER", 3 * AVIS, "EXACT", 2 * AVIS, "PROBABLE", IMPACTS_ACTIFS - 5 * AVIS), restitue,
                reponse.asString());
    }

    /** PERF-05-S2 : les cinq impacts actifs les plus récemment mis à jour, comme sans projet. */
    @Test
    void perf05S2AlertesDUnProjetLimiteesALaLecture() {
        List<UUID> attendus = List.of(
                baseDeTest.uuid("SELECT id FROM project_impact WHERE project_id = ? AND state IN ('OUVERT', 'CONFIRME')"
                        + " ORDER BY updated_at DESC, id LIMIT 1", projet));
        assertEquals(LIMITE_DEMANDEE,
                impactsDuProjet.recents(projet, Api.compte("nina"), Set.of(espace), LIMITE_DEMANDEE).size());

        ExtractableResponse<Response> filtrees = Mcp.appeler("nina", "get_security_alerts",
                Map.of("project_id", projet.toString(), "limit", LIMITE_DEMANDEE));
        ExtractableResponse<Response> globales = Mcp.appeler("nina", "get_security_alerts", Map.of("limit", LIMITE_DEMANDEE));

        assertEquals(LIMITE_DEMANDEE, (int) filtrees.path("result.structuredContent.nombre"), filtrees.asString());
        List<String> identifiants = filtrees.path("result.structuredContent.alertes.impactId");
        assertEquals(attendus.get(0).toString(), identifiants.get(0), "la plus récente d'abord");
        assertEquals(globales.<List<String>>path("result.structuredContent.alertes.impactId"), identifiants,
                "même ordre qu'avec tous les projets de l'appelant");
    }

    /** PERF-05-S3 : 100 signaux retenus, les plus récemment modifiés ; rien pour un projet hors du périmètre. */
    @Test
    void perf05S3FiltreProjetBorne() {
        abonner("nina", projet);
        JsonPath veille = Api.enTantQue("nina").queryParam("size", 200).when().get("/api/v1/me/watch")
                .then().statusCode(200).body("total", equalTo(SIGNAUX_PAR_ABONNEMENT))
                .body("items", hasSize(SIGNAUX_PAR_ABONNEMENT)).extract().jsonPath();
        Set<String> attendus = new HashSet<>();
        for (int rang = 1; rang <= SIGNAUX_PAR_ABONNEMENT; rang++) {
            attendus.add(PREFIXE + "-" + rang);
        }
        assertEquals(attendus, new HashSet<>(veille.getList("items.externalId", String.class)));
        Api.enTantQue("nina").when().get("/api/v1/me/veille").then().statusCode(200);

        Api.assurerCompte("oscar");
        abonner("oscar", projet);
        Api.enTantQue("oscar").when().get("/api/v1/me/watch").then().statusCode(200).body("total", equalTo(0));
    }

    /** Un filtre PROJECT sans identifiant de projet lisible ne retient rien, sans faire échouer la veille. */
    @Test
    void filtreProjetIllisibleSansSignal() {
        abonner("nina", "pas-un-identifiant");

        Api.enTantQue("nina").when().get("/api/v1/me/watch").then().statusCode(200).body("total", equalTo(0));
    }

    private static void abonner(String utilisateur, Object projet) {
        Api.enTantQue(utilisateur).contentType(ContentType.JSON)
                .body(Map.of("scope", "PERSONAL", "filters", List.of(Map.of("type", "PROJECT", "value", projet.toString())),
                        "channel", "in_app", "frequency", "daily", "mandatory", false))
                .when().post("/api/v1/subscriptions").then().statusCode(201);
    }
}
