package io.argos.api.comptes;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.UUID;

import io.argos.testsupport.TestDb;
import io.restassured.response.Response;

/**
 * Refus opposé à un compte qui n'est pas membre d'un espace : 404 {@code INTROUVABLE}, au corps identique à celui d'une
 * ressource inexistante, et journalisé avec le motif {@code NON_MEMBRE}.
 */
final class RefusIntrouvable {

    private RefusIntrouvable() {
    }

    /** Les deux réponses sont 404 et rien, dans leur corps, ne distingue la ressource existante de l'inexistante. */
    static void verifierIdentique(Response inexistante, Response refusee) {
        assertEquals(404, inexistante.statusCode(), inexistante.asString());
        assertEquals("INTROUVABLE", inexistante.path("code"));
        assertEquals(404, refusee.statusCode(), refusee.asString());
        assertEquals(inexistante.asString(), refusee.asString(), "le corps ne révèle pas que la ressource existe");
    }

    /** Nombre de refus du compte journalisés avec le motif {@code NON_MEMBRE}. */
    static long journalises(TestDb baseDeTest, String compte) {
        return baseDeTest.count("SELECT count(*) FROM refus_acces WHERE motif = 'NON_MEMBRE' AND compte_id = ?",
                UUID.fromString(compte));
    }
}
