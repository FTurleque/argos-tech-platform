package io.argos.api;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import jakarta.inject.Inject;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.argos.catalog.standard.ReferentielEspace;
import io.argos.testsupport.Api;
import io.argos.testsupport.TestDb;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.response.ValidatableResponse;

/**
 * Historique d'un standard et suggestions de l'IA d'un espace paginés au format commun (PERF-06, ARCH-0059) : pages
 * disjointes, total, nombre de suggestions en attente, réponse d'une décision et refus d'une valeur non entière.
 */
@QuarkusTest
class ListesRadarPagineesTest {

    private static final String POSTGRES = "pkg:generic/postgresql";
    private static final String BIBLIO = "pkg:npm/biblio-ui";
    private static final String SPRING = "pkg:maven/org.springframework.boot/spring-boot";

    @Inject
    TestDb baseDeTest;

    @Inject
    ReferentielEspace referentiel;

    private UUID espace;

    @BeforeEach
    void preparer() {
        baseDeTest.reset();
        espace = Api.nouvelEspace("nina", "Radar paginé");
    }

    private String chemin(String suite) {
        return "/api/v1/radar/espaces/" + espace + suite;
    }

    private void enregistrer(String version) {
        Api.enTantQue("nina").contentType(ContentType.JSON)
                .body(Map.of("cle", POSTGRES, "libelle", "PostgreSQL", "statut", "ADOPT", "versionRecommandee", version,
                        "responsable", "DBA", "justification", "Version courante", "dateRevue", "2027-06-30"))
                .put(chemin("/standards")).then().statusCode(200);
    }

    private UUID suggerer(String cle) {
        return referentiel.suggerer(espace, cle, "HOLD", null, "Fin de support atteinte.").orElseThrow();
    }

    private ValidatableResponse decider(UUID suggestion, int taille, String decision) {
        return Api.enTantQue("nina").contentType(ContentType.JSON).queryParam("size", taille)
                .body(Map.of("decision", decision)).post(chemin("/suggestions/" + suggestion + "/decision")).then();
    }

    /** PERF-06-S1 : trois valeurs successives, deux sur la première page, la plus ancienne sur la seconde. */
    @Test
    void perf06S1HistoriqueParPages() {
        List.of("14", "15", "16").forEach(this::enregistrer);

        Api.enTantQue("nina").queryParam("cle", POSTGRES).queryParam("size", 2).get(chemin("/standards/historique"))
                .then().statusCode(200).body("items.versionRecommandee", contains("16", "15"))
                .body("page", equalTo(0)).body("size", equalTo(2)).body("total", equalTo(3));
        Api.enTantQue("nina").queryParam("cle", POSTGRES).queryParam("size", 2).queryParam("page", 1)
                .get(chemin("/standards/historique")).then().statusCode(200)
                .body("items.versionRecommandee", contains("14")).body("total", equalTo(3));
    }

    /** PERF-06-S2 et S3 : en attente d'abord, nombre en attente ; la décision rend la page au même format. */
    @Test
    void perf06S2EtS3SuggestionsParPages() {
        UUID decidee = suggerer(POSTGRES);
        suggerer(BIBLIO);
        suggerer(SPRING);

        decider(decidee, 1, "REJETER").statusCode(200).body("items", hasSize(1)).body("items[0].etat", equalTo("EN_ATTENTE"))
                .body("size", equalTo(1)).body("total", equalTo(3)).body("enAttente", equalTo(2));

        Api.enTantQue("nina").queryParam("size", 2).get(chemin("/suggestions")).then().statusCode(200)
                .body("items.etat", contains("EN_ATTENTE", "EN_ATTENTE"))
                .body("total", equalTo(3)).body("enAttente", equalTo(2));
        Api.enTantQue("nina").queryParam("size", 2).queryParam("page", 1).get(chemin("/suggestions")).then().statusCode(200)
                .body("items.id", contains(decidee.toString())).body("items.etat", contains("REJETEE"));
    }

    /** PERF-06-S4 : valeur non entière refusée par les deux listes et par la décision, qui ne décide rien. */
    @Test
    void perf06S4ValeurNonEntiereRefusee() {
        UUID suggestion = suggerer(POSTGRES);

        for (String suite : List.of("/standards/historique", "/suggestions")) {
            Api.enTantQue("nina").queryParam("cle", POSTGRES).queryParam("page", "abc").get(chemin(suite)).then()
                    .statusCode(400).body("code", equalTo("DONNEE_INVALIDE")).body("attribut", equalTo("page"));
        }
        Api.enTantQue("nina").contentType(ContentType.JSON).queryParam("page", "abc").body(Map.of("decision", "REJETER"))
                .post(chemin("/suggestions/" + suggestion + "/decision")).then().statusCode(400);
        assertEquals("EN_ATTENTE", baseDeTest.string("SELECT etat FROM standard_suggestion WHERE id = ?", suggestion));
    }
}
