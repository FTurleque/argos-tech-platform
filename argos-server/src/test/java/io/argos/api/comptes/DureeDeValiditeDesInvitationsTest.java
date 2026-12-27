package io.argos.api.comptes;

import static io.argos.testsupport.Api.enTantQue;

import java.time.Duration;
import java.util.Map;

import org.junit.jupiter.api.Test;

import io.argos.testsupport.Api;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.QuarkusTestProfile;
import io.quarkus.test.junit.TestProfile;
import io.restassured.http.ContentType;
import io.restassured.response.Response;

/** ACC-29-S4 : l'exploitant règle la durée de validité des invitations par {@code argos.invitations.validite-jours}. */
@QuarkusTest
@TestProfile(DureeDeValiditeDesInvitationsTest.SeptJours.class)
class DureeDeValiditeDesInvitationsTest {

    /** Pose une durée de sept jours, comme le ferait un exploitant. */
    public static class SeptJours implements QuarkusTestProfile {

        @Override
        public Map<String, String> getConfigOverrides() {
            return Map.of("argos.invitations.validite-jours", "7");
        }
    }

    @Test
    void acc29S4DureeRegleeASeptJours() {
        String atelier = Api.creerEspace("alice", "Atelier des sept jours");

        Response rendue = enTantQue("alice").contentType(ContentType.JSON)
                .body(Map.of("email", "sept-jours@argos.test", "role", "LECTEUR"))
                .when().post("/api/v1/espaces/" + atelier + "/invitations");

        rendue.then().statusCode(201);
        EcheanceInvitation.verifier(rendue, Duration.ofDays(7));
    }
}
