package io.argos.observabilite;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;

import java.util.Map;

import org.junit.jupiter.api.Test;

import io.argos.aigateway.SantePasserelleIa;
import io.argos.ingestion.SanteSources;
import io.argos.testsupport.Api;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.QuarkusTestProfile;
import io.quarkus.test.junit.TestProfile;

/**
 * EXP-15-S4, EXP-19-S2 : une base de données injoignable rend le serveur indisponible ({@code /q/health/ready} répond
 * 503 sans jeton et le contrôle des connexions est {@code DOWN}), alors que les contrôles des dépendances facultatives,
 * lus dans le détail réservé à l'administrateur plateforme, restent {@code UP} (INV-3). La base injoignable est
 * une source de données nommée qui vise un port fermé : le contrôle des sources de
 * données de Quarkus la vérifie comme la base principale.
 */
@QuarkusTest
@TestProfile(BaseInjoignableTest.AvecBaseInjoignable.class)
class BaseInjoignableTest {

    /** Source de données supplémentaire sur un port où aucune base n'écoute. */
    public static class AvecBaseInjoignable implements QuarkusTestProfile {

        @Override
        public Map<String, String> getConfigOverrides() {
            return Map.of("quarkus.datasource.injoignable.db-kind", "postgresql",
                    "quarkus.datasource.injoignable.jdbc.url", "jdbc:postgresql://127.0.0.1:1/injoignable",
                    "quarkus.datasource.injoignable.username", "injoignable",
                    "quarkus.datasource.injoignable.password", "injoignable",
                    "quarkus.datasource.injoignable.devservices.enabled", "false",
                    "quarkus.datasource.injoignable.jdbc.acquisition-timeout", "PT2S");
        }
    }

    /** EXP-15-S4, EXP-19-S2 : disponibilité publique 503 ; le détail, réservé, garde les dépendances facultatives UP. */
    @Test
    void exp15S4BaseInjoignableServeurIndisponible() {
        given().when().get("/q/health/ready").then().statusCode(503)
                .body("status", equalTo("DOWN"))
                .body("checks.status", hasItem("DOWN"))
                .body("checks.name", not(hasItem(SanteSources.NOM)));
        // Première connexion d'alice : son compte devient administrateur plateforme (argos.comptes.admin-plateforme-initial).
        Api.moi("alice").statusCode(200);
        Api.enTantQue("alice").when().get("/q/health/group/" + SanteDetaillee.GROUPE).then().statusCode(200)
                .body("checks.find { it.name == '" + SanteSources.NOM + "' }.status", equalTo("UP"))
                .body("checks.find { it.name == '" + SantePasserelleIa.NOM + "' }.status", equalTo("UP"));
    }
}
