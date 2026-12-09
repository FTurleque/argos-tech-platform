package io.argos.api.preference;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.UUID;

import jakarta.inject.Inject;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.argos.testsupport.Api;
import io.argos.testsupport.TestDb;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;

/**
 * Présentation de « Ma veille » choisie par l'utilisateur (PRF-14-S3) : {@code DATE} par défaut ou {@code PRIORITE},
 * enregistrée côté serveur pour le compte et restituée par {@code GET /api/v1/preferences} à tout client, web ou desktop ;
 * une valeur inconnue est refusée, jamais devinée ; le choix d'un compte ne touche pas celui d'un autre.
 */
@QuarkusTest
class PreferencesPresentationTest {

    @Inject
    TestDb baseDeTest;

    @BeforeEach
    void reinitialiser() {
        for (String utilisateur : new String[] {"ines", "jules"}) {
            UUID compte = Api.compte(utilisateur);
            baseDeTest.exec("DELETE FROM workspace_preference_utilisateur WHERE compte_id = ?", compte);
        }
    }

    private static void choisir(String utilisateur, String corps, int statut) {
        Api.enTantQue(utilisateur).contentType(ContentType.JSON).body(corps)
                .when().put("/api/v1/preferences/presentation").then().statusCode(statut);
    }

    private static String presentation(String utilisateur) {
        return Api.enTantQue(utilisateur).when().get("/api/v1/preferences").then().statusCode(200).extract()
                .path("presentation");
    }

    @Test
    void parDefautParDate() {
        assertEquals("DATE", presentation("ines"));
        Api.enTantQue("ines").when().get("/api/v1/preferences").then().body("presentationChoisie", nullValue());
    }

    @Test
    void prf14S3PreferenceRetrouveeParTousLesClients() {
        choisir("ines", "{\"presentation\":\"PRIORITE\"}", 200);

        // Un autre client du même compte (web, desktop) lit les préférences et retrouve le choix.
        assertEquals("PRIORITE", presentation("ines"));
        Api.enTantQue("ines").when().get("/api/v1/preferences").then().body("presentationChoisie", equalTo("PRIORITE"));
        assertEquals("DATE", presentation("jules"));
    }

    @Test
    void retourALaDate() {
        choisir("ines", "{\"presentation\":\"PRIORITE\"}", 200);
        Api.enTantQue("ines").contentType(ContentType.JSON).body("{\"presentation\":\"DATE\"}")
                .when().put("/api/v1/preferences/presentation").then().statusCode(200)
                .body("presentation", equalTo("DATE"));

        assertEquals("DATE", presentation("ines"));
    }

    @Test
    void valeurInconnueOuAbsenteRefusee() {
        choisir("ines", "{\"presentation\":\"priorite\"}", 200);
        choisir("ines", "{\"presentation\":\"GRAVITE\"}", 400);
        Api.enTantQue("ines").contentType(ContentType.JSON).body("{\"presentation\":\"\"}")
                .when().put("/api/v1/preferences/presentation").then().statusCode(400)
                .body("code", equalTo("PRESENTATION_INCONNUE"));
        choisir("ines", "{}", 400);
        choisir("ines", "{\"presentation\":null}", 400);

        assertEquals("PRIORITE", presentation("ines"),
                "un refus ne change pas le choix enregistré");
    }

    @Test
    void sansAuthentificationRefuse() {
        given().contentType(ContentType.JSON).body("{\"presentation\":\"PRIORITE\"}")
                .when().put("/api/v1/preferences/presentation").then().statusCode(401);
    }
}
