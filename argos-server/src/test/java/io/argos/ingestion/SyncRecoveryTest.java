package io.argos.ingestion;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;

import org.junit.jupiter.api.Test;

import io.quarkus.runtime.StartupEvent;

/** COL-14 : le démarrage refuse un intervalle de marques de vie qui n'est pas plus court que l'expiration. */
class SyncRecoveryTest {

    @Test
    void intervalleAuMoinsEgalALExpirationRefuseAuDemarrage() {
        for (Duration intervalle : new Duration[] {Duration.ofMinutes(30), Duration.ofMinutes(31)}) {
            SyncRecovery reprise = new SyncRecovery();
            reprise.runningExpiry = Duration.ofMinutes(30);
            reprise.intervalleRafraichissement = intervalle;

            IllegalStateException refus = assertThrows(IllegalStateException.class, () -> reprise.onStart(new StartupEvent()));

            assertTrue(refus.getMessage().contains("argos.ingestion.heartbeat-interval"), refus.getMessage());
        }
    }
}
