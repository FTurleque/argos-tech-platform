package io.argos.ingestion.web;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

import java.time.Duration;
import java.util.List;

import org.junit.jupiter.api.Test;

/** Troncature des causes avant le journal (WEB-03). */
class DefensesReponseTest {

    private static final Duration GARDE_CONTRE_UN_BLOCAGE = Duration.ofSeconds(10);

    @Test
    void causeAuxMessagesCourtsRendueTelleQuelle() {
        Exception courte = new IllegalArgumentException("court", new IllegalStateException());
        assertSame(courte, DefensesReponse.causeBornee(courte));
    }

    /** Java admet une chaîne de causes refermée sur elle-même : l'appelant, boucle d'événements comprise, revient. */
    @Test
    void cycleDeCausesSansBlocage() {
        for (String message : List.of("court", "z".repeat(ChaineDesCauses.REPRIS_MAX * 2))) {
            Exception premiere = new Exception(message);
            Exception seconde = new Exception(message, premiere);
            premiere.initCause(seconde);
            assertTimeoutPreemptively(GARDE_CONTRE_UN_BLOCAGE,
                    () -> assertNotNull(DefensesReponse.causeBornee(premiere)));
        }
    }
}
