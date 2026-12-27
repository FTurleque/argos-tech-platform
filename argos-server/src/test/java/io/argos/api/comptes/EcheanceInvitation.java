package io.argos.api.comptes;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.time.OffsetDateTime;

import io.restassured.response.Response;

/** Durée de validité d'une invitation rendue par l'API (ACC-29). */
final class EcheanceInvitation {

    /** L'échéance vient de l'horloge du serveur, la date de création de celle de la base : égalité à la minute près. */
    private static final Duration TOLERANCE = Duration.ofMinutes(1);

    private EcheanceInvitation() {
    }

    static void verifier(Response invitation, Duration validite) {
        OffsetDateTime creeLe = OffsetDateTime.parse(invitation.path("creeLe"));
        OffsetDateTime expireLe = OffsetDateTime.parse(invitation.path("expireLe"));
        Duration ecart = Duration.between(creeLe.plus(validite), expireLe).abs();
        assertTrue(ecart.compareTo(TOLERANCE) <= 0, "créée le " + creeLe + ", expire le " + expireLe);
    }
}
