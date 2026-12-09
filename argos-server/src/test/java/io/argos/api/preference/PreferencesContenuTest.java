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
 * Contenu des éléments de veille choisi par l'utilisateur (IAG-06-S4) : {@code FAITS} par défaut, ou
 * {@code FAITS_ET_RESUME}, enregistré côté serveur pour le compte et restitué par {@code GET /api/v1/preferences} à tout
 * client, web ou desktop ; une valeur inconnue est refusée, jamais devinée ; le choix d'un compte ne touche pas celui d'un
 * autre, ni sa présentation.
 */
@QuarkusTest
class PreferencesContenuTest {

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
                .when().put("/api/v1/preferences/contenu").then().statusCode(statut);
    }

    private static String contenu(String utilisateur) {
        return Api.enTantQue(utilisateur).when().get("/api/v1/preferences").then().statusCode(200).extract().path("contenu");
    }

    @Test
    void parDefautLesFaitsSeuls() {
        assertEquals("FAITS", contenu("ines"));
        Api.enTantQue("ines").when().get("/api/v1/preferences").then().body("contenuChoisi", nullValue());
    }

    @Test
    void iag06S4ChoixRetrouveParTousLesClients() {
        choisir("ines", "{\"contenu\":\"FAITS_ET_RESUME\"}", 200);

        assertEquals("FAITS_ET_RESUME", contenu("ines"));
        Api.enTantQue("ines").when().get("/api/v1/preferences").then().body("contenuChoisi", equalTo("FAITS_ET_RESUME"));
        assertEquals("FAITS", contenu("jules"));
    }

    @Test
    void retourAuxFaitsSeuls() {
        choisir("ines", "{\"contenu\":\"FAITS_ET_RESUME\"}", 200);
        Api.enTantQue("ines").contentType(ContentType.JSON).body("{\"contenu\":\"FAITS\"}")
                .when().put("/api/v1/preferences/contenu").then().statusCode(200).body("contenu", equalTo("FAITS"));

        assertEquals("FAITS", contenu("ines"));
    }

    @Test
    void lePremierChoixNeTouchePasLaPresentation() {
        Api.enTantQue("ines").contentType(ContentType.JSON).body("{\"presentation\":\"PRIORITE\"}")
                .when().put("/api/v1/preferences/presentation").then().statusCode(200);
        choisir("ines", "{\"contenu\":\"FAITS_ET_RESUME\"}", 200);

        Api.enTantQue("ines").when().get("/api/v1/preferences").then().body("presentation", equalTo("PRIORITE"))
                .body("contenu", equalTo("FAITS_ET_RESUME"));
    }

    @Test
    void valeurInconnueOuAbsenteRefusee() {
        choisir("ines", "{\"contenu\":\"faits_et_resume\"}", 200);
        choisir("ines", "{\"contenu\":\"RESUME\"}", 400);
        Api.enTantQue("ines").contentType(ContentType.JSON).body("{\"contenu\":\"\"}")
                .when().put("/api/v1/preferences/contenu").then().statusCode(400).body("code", equalTo("CONTENU_INCONNU"));
        choisir("ines", "{}", 400);
        choisir("ines", "{\"contenu\":null}", 400);

        assertEquals("FAITS_ET_RESUME", contenu("ines"), "un refus ne change pas le choix enregistré");
    }

    @Test
    void sansAuthentificationRefuse() {
        given().contentType(ContentType.JSON).body("{\"contenu\":\"FAITS_ET_RESUME\"}")
                .when().put("/api/v1/preferences/contenu").then().statusCode(401);
    }
}
