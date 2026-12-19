package io.argos.api.comptes;

import static io.argos.testsupport.Api.moi;
import static org.hamcrest.Matchers.equalTo;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Map;

import jakarta.inject.Inject;

import io.argos.testsupport.TestDb;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.QuarkusTestProfile;
import io.quarkus.test.junit.TestProfile;
import org.junit.jupiter.api.Test;

/**
 * ACC-02-S5 : l'exploitant pose {@code argos.comptes.inscription=ouverte}, valeur que le serveur ne connaît plus ; une
 * personne authentifiée sans invitation, qui n'est pas l'administrateur plateforme initial, reçoit le refus
 * {@code INSCRIPTION_SUR_INVITATION} et aucun compte n'est créé.
 *
 * <p>{@code quentin} n'apparaît dans aucun autre test : son compte n'existe pas avant ce test, les comptes étant
 * conservés d'un test à l'autre.
 */
@QuarkusTest
@TestProfile(InscriptionSurInvitationSeuleTest.ReglageOuvert.class)
class InscriptionSurInvitationSeuleTest {

    /** Pose le réglage d'inscription retiré, comme le ferait un exploitant. */
    public static class ReglageOuvert implements QuarkusTestProfile {

        @Override
        public Map<String, String> getConfigOverrides() {
            return Map.of("argos.comptes.inscription", "ouverte");
        }
    }

    @Inject
    TestDb baseDeTest;

    /** ACC-02-S5 : refus 403 sans invitation et aucun compte créé. */
    @Test
    void reglageOuvertNeDispenseDePasDInvitation() {
        assertEquals(0, baseDeTest.count("SELECT count(*) FROM compte WHERE email = 'quentin@argos.test'"));
        assertEquals(0, baseDeTest.count("SELECT count(*) FROM invitation WHERE lower(email) = 'quentin@argos.test'"));

        moi("quentin").statusCode(403).body("code", equalTo("INSCRIPTION_SUR_INVITATION"));

        assertEquals(0, baseDeTest.count("SELECT count(*) FROM compte WHERE email = 'quentin@argos.test'"));
    }
}
