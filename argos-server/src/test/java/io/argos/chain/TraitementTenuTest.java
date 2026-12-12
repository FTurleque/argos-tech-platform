package io.argos.chain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import jakarta.inject.Inject;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.argos.ingestion.FeedEntry;
import io.argos.ingestion.SourceSynchronizer;
import io.argos.testsupport.Api;
import io.argos.testsupport.CrashingFeed;
import io.argos.testsupport.EnParallele;
import io.argos.testsupport.Fixtures;
import io.argos.testsupport.HorlogeReglable;
import io.argos.testsupport.JournalCapture;
import io.argos.testsupport.StubServer;
import io.argos.testsupport.Substitution;
import io.argos.testsupport.TestDb;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusMock;
import io.quarkus.test.junit.QuarkusTest;

/**
 * Traitement tenu pendant les lectures longues et écritures du seul propriétaire (COL-14). La lecture lente est simulée
 * par la source de test, qui rappelle la progression en avançant l'horloge au-delà de l'expiration ; l'intervalle des
 * marques de vie est ramené à zéro le temps du test.
 */
@QuarkusTest
@QuarkusTestResource(StubServer.class)
class TraitementTenuTest {

    private static final Duration PAS = Duration.ofMinutes(5);
    private static final long ATTENTE_MAX_SECONDES = 30;

    @Inject
    TestDb baseDeTest;

    @Inject
    SourceSynchronizer synchronizer;

    @Inject
    CrashingFeed source;

    @Inject
    Clock horloge;

    private HorlogeReglable horlogeDeTest;

    @BeforeEach
    void reset() {
        baseDeTest.reset();
        horlogeDeTest = new HorlogeReglable(Instant.now().truncatedTo(ChronoUnit.SECONDS), ZoneId.of("Europe/Paris"));
        QuarkusMock.installMockForType(horlogeDeTest, Clock.class);
        baseDeTest.exec("INSERT INTO source(id, label) VALUES ('CRASHTEST', 'source de test')");
        List<FeedEntry> entrees = List.of(new FeedEntry("GHSA-T1", Instant.parse("2026-11-01T00:00:00Z")));
        source.configure(entrees, List.of(Fixtures.osv("GHSA-T1", "2026-11-01T00:00:00Z", "Maven", "org.exemple:tenu",
                "pkg:maven/org.exemple/tenu", "0", "1.0.0")), -1);
    }

    /** Attend la libération donnée par le test, depuis le fil de la synchronisation. */
    private static void attendre(CountDownLatch liberation) {
        try {
            assertTrue(liberation.await(ATTENTE_MAX_SECONDES, TimeUnit.SECONDS), "lecture jamais libérée");
        } catch (InterruptedException interruption) {
            Thread.currentThread().interrupt();
            throw new AssertionError(interruption);
        }
    }

    /** COL-14-S1 : après quarante minutes de réception, le traitement reste RUNNING et aucun second ne démarre. */
    @Test
    void col14S1LectureLongueGardeLeTraitement() throws InterruptedException, ExecutionException, TimeoutException {
        CountDownLatch longue = new CountDownLatch(1);
        CountDownLatch liberation = new CountDownLatch(1);
        source.pendantLaProchaineLecture(progression -> {
            for (int pas = 0; pas < 8; pas++) {
                horlogeDeTest.avancer(PAS);
                progression.run();
            }
            longue.countDown();
            attendre(liberation);
        });

        try (Substitution intervalle = Substitution.remplacer(synchronizer, "intervalleRafraichissement", Duration.ZERO)) {
            CompletableFuture<SourceSynchronizer.SyncReport> enCours =
                    EnParallele.lancer(() -> synchronizer.synchronize(CrashingFeed.SOURCE_ID));
            assertTrue(longue.await(ATTENTE_MAX_SECONDES, TimeUnit.SECONDS));

            assertEquals("RUNNING", synchronizer.synchronize(CrashingFeed.SOURCE_ID).state(), "lancement planifié ignoré");
            Api.enTantQue("alice").when().post("/api/v1/ops/sources/CRASHTEST/synchronizations").then().statusCode(409);
            assertEquals(1, baseDeTest.count("SELECT count(*) FROM sync_run WHERE source_id = 'CRASHTEST'"));
            assertEquals(1, baseDeTest.count("SELECT count(*) FROM sync_run WHERE state = 'RUNNING' AND heartbeat_at > ?::timestamptz",
                    horloge.instant().minus(PAS).toString()), "marque de vie de moins de cinq minutes");

            liberation.countDown();
            assertEquals("SUCCEEDED", enCours.get(ATTENTE_MAX_SECONDES, TimeUnit.SECONDS).state());
        }
    }

    /**
     * COL-14-S2 : un traitement sans marque de vie est remplacé par un nouveau lancement ; le premier fil, qui reprend,
     * s'arrête sans modifier ni l'état ni le curseur.
     */
    @Test
    void col14S2FilRemplaceSArreteSansRienEcrire() throws InterruptedException, ExecutionException, TimeoutException {
        CountDownLatch commencee = new CountDownLatch(1);
        CountDownLatch liberation = new CountDownLatch(1);
        source.pendantLaProchaineLecture(progression -> {
            commencee.countDown();
            attendre(liberation);
        });
        CompletableFuture<SourceSynchronizer.SyncReport> premier =
                EnParallele.lancer(() -> synchronizer.synchronize(CrashingFeed.SOURCE_ID));
        assertTrue(commencee.await(ATTENTE_MAX_SECONDES, TimeUnit.SECONDS));
        String premierRun = baseDeTest.string("SELECT id::text FROM sync_run WHERE state = 'RUNNING'");
        horlogeDeTest.avancer(Duration.ofHours(2));

        assertEquals("SUCCEEDED", synchronizer.synchronize(CrashingFeed.SOURCE_ID).state());
        String curseur = baseDeTest.string("SELECT position || updated_at FROM sync_cursor WHERE source_id = 'CRASHTEST'");

        try (JournalCapture journal = JournalCapture.demarrer()) {
            liberation.countDown();
            assertEquals("RUNNING", premier.get(ATTENTE_MAX_SECONDES, TimeUnit.SECONDS).state());
            assertTrue(journal.contient("(run " + premierRun + ") : traitement perdu"), journal.texte());
        }

        assertEquals(1, baseDeTest.count("SELECT count(*) FROM sync_run WHERE id = ?::uuid AND state = 'FAILED'"
                + " AND last_error = 'traitement expiré, remplacé par un nouveau lancement'", premierRun));
        assertEquals(1, baseDeTest.count("SELECT count(*) FROM sync_run WHERE state = 'SUCCEEDED'"));
        assertEquals(curseur, baseDeTest.string("SELECT position || updated_at FROM sync_cursor WHERE source_id = 'CRASHTEST'"));
        assertEquals("NOMINAL", baseDeTest.string("SELECT state FROM source WHERE id = 'CRASHTEST'"));
    }

    /** COL-14-S2 : une marque de vie refusée pendant la lecture arrête le fil perdu. */
    @Test
    void col14S2MarqueDeVieRefuseeInterromptLaLecture() {
        source.pendantLaProchaineLecture(progression -> {
            baseDeTest.exec("UPDATE sync_run SET state = 'FAILED' WHERE state = 'RUNNING'");
            progression.run();
        });

        try (Substitution intervalle = Substitution.remplacer(synchronizer, "intervalleRafraichissement", Duration.ZERO)) {
            assertEquals("RUNNING", synchronizer.synchronize(CrashingFeed.SOURCE_ID).state());
        }

        assertEquals(0, baseDeTest.count("SELECT count(*) FROM sync_cursor WHERE source_id = 'CRASHTEST'"));
        assertEquals(0, baseDeTest.count("SELECT count(*) FROM signal WHERE source = 'CRASHTEST'"));
        assertEquals("NOMINAL", baseDeTest.string("SELECT state FROM source WHERE id = 'CRASHTEST'"));
    }
}
