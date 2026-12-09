package io.argos.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.Map;

import jakarta.inject.Inject;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.argos.emploi.ReferentielMetiers;
import io.argos.testsupport.Api;
import io.argos.testsupport.JournalCapture;
import io.argos.testsupport.TestDb;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;

/**
 * EMP-09-S2 : aucune ligne de journal ne porte le code d'un métier suivi ni celui d'un territoire, que le suivi aboutisse, soit
 * refusé (métier inconnu, territoire hors de France, équipe), soit supprimé, ou que la page « Actualités » le restitue.
 */
@QuarkusTest
class BarometresJournauxTest {

    private static final String BAROMETRES = "/api/v1/emploi/barometres";
    private static final String METIER = "M1805";
    private static final String METIER_INCONNU = "Z9999";
    private static final String TERRITOIRE = "DEP-69";
    private static final String TERRITOIRE_HORS_DE_FRANCE = "DEP-99";

    @Inject
    TestDb baseDeTest;

    @Inject
    ReferentielMetiers metiers;

    @BeforeEach
    void preparer() {
        baseDeTest.reset();
        baseDeTest.exec("DELETE FROM workspace_preference_utilisateur");
        Api.compte("ines");
        try (InputStream csv = getClass().getClassLoader().getResourceAsStream("fixtures/emploi/rome-test.csv")) {
            metiers.importer(csv, "test-journaux");
        } catch (IOException illisible) {
            throw new UncheckedIOException(illisible);
        }
    }

    @AfterEach
    void nettoyer() {
        baseDeTest.exec("DELETE FROM subscription");
        baseDeTest.exec("DELETE FROM workspace_preference_utilisateur");
    }

    private static int suivre(String codeRome, String territoire) {
        return Api.enTantQue("ines").contentType(ContentType.JSON).body(Map.of("codeRome", codeRome, "territoire", territoire))
                .when().post(BAROMETRES).then().extract().statusCode();
    }

    @Test
    void emp09S2LeJournalNePorteNiMetierNiTerritoire() {
        try (JournalCapture journal = JournalCapture.demarrer()) {
            assertEquals(201, suivre(METIER, TERRITOIRE));
            assertEquals(400, suivre(METIER_INCONNU, TERRITOIRE));
            assertEquals(400, suivre(METIER, TERRITOIRE_HORS_DE_FRANCE));
            Api.enTantQue("ines").queryParam("theme", "Emploi").when().get("/api/v1/me/actualites").then().statusCode(200);
            Api.enTantQue("ines").when().get(BAROMETRES).then().statusCode(200);
            Api.enTantQue("ines").when().delete(BAROMETRES + "/" + METIER + ":" + TERRITOIRE).then().statusCode(204);

            for (String interdit : List.of(METIER, METIER_INCONNU, TERRITOIRE, TERRITOIRE_HORS_DE_FRANCE, "Rhône")) {
                assertFalse(journal.contient(interdit), interdit + " dans le journal : " + journal.texte());
            }
        }
    }
}
