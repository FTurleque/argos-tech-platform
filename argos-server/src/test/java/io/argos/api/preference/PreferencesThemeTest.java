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
 * Thème d'affichage choisi par l'utilisateur (AFF-12) : {@code SYSTEME} par défaut, {@code CLAIR} ou {@code SOMBRE},
 * enregistré côté serveur pour le compte et restitué par {@code GET /api/v1/preferences} au portail web comme au desktop
 * (AFF-12-S1) ; toute autre valeur est refusée par 400 {@code DONNEE_INVALIDE} sans toucher au choix enregistré
 * (AFF-12-S5) ; le choix d'un compte ne touche ni celui d'un autre, ni ses autres préférences.
 */
@QuarkusTest
class PreferencesThemeTest {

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
                .when().put("/api/v1/preferences/theme").then().statusCode(statut);
    }

    private static String theme(String utilisateur) {
        return Api.enTantQue(utilisateur).when().get("/api/v1/preferences").then().statusCode(200).extract().path("theme");
    }

    @Test
    void parDefautLeThemeDuSysteme() {
        assertEquals("SYSTEME", theme("ines"));
        Api.enTantQue("ines").when().get("/api/v1/preferences").then().body("themeChoisi", nullValue());
    }

    @Test
    void aff12S1ChoixRetrouveParTousLesClients() {
        Api.enTantQue("ines").contentType(ContentType.JSON).body("{\"theme\":\"SOMBRE\"}")
                .when().put("/api/v1/preferences/theme").then().statusCode(200)
                .body("theme", equalTo("SOMBRE")).body("themeChoisi", equalTo("SOMBRE"));

        assertEquals("SOMBRE", theme("ines"));
        assertEquals("SYSTEME", theme("jules"));
    }

    @Test
    void retourAuThemeDuSystemeEnregistre() {
        choisir("ines", "{\"theme\":\"CLAIR\"}", 200);
        choisir("ines", "{\"theme\":\"SYSTEME\"}", 200);

        Api.enTantQue("ines").when().get("/api/v1/preferences").then()
                .body("theme", equalTo("SYSTEME")).body("themeChoisi", equalTo("SYSTEME"));
    }

    @Test
    void leChoixNeTouchePasLesAutresPreferences() {
        Api.enTantQue("ines").contentType(ContentType.JSON).body("{\"contenu\":\"FAITS_ET_RESUME\"}")
                .when().put("/api/v1/preferences/contenu").then().statusCode(200);
        choisir("ines", "{\"theme\":\"SOMBRE\"}", 200);

        Api.enTantQue("ines").when().get("/api/v1/preferences").then().body("contenu", equalTo("FAITS_ET_RESUME"))
                .body("theme", equalTo("SOMBRE"));
    }

    @Test
    void aff12S5ValeurInconnueOuAbsenteRefusee() {
        choisir("ines", "{\"theme\":\"SOMBRE\"}", 200);
        for (String corps : new String[] {"{\"theme\":\"NOIR\"}", "{\"theme\":\"sombre\"}", "{\"theme\":\"\"}", "{}",
                "{\"theme\":null}"}) {
            Api.enTantQue("ines").contentType(ContentType.JSON).body(corps)
                    .when().put("/api/v1/preferences/theme").then().statusCode(400)
                    .body("code", equalTo("DONNEE_INVALIDE"));
        }

        assertEquals("SOMBRE", theme("ines"), "un refus ne change pas le choix enregistré");
    }

    @Test
    void sansAuthentificationRefuse() {
        given().contentType(ContentType.JSON).body("{\"theme\":\"SOMBRE\"}")
                .when().put("/api/v1/preferences/theme").then().statusCode(401);
    }
}
