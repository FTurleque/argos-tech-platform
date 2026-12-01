package io.argos.chain;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import jakarta.inject.Inject;

import org.awaitility.Awaitility;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.argos.impact.TraitementCorrelations;
import io.argos.ingestion.SourceSynchronizer;
import io.argos.inventory.InventoryService;
import io.argos.inventory.ProjectDirectory;
import io.argos.testsupport.Api;
import io.argos.testsupport.Fixtures;
import io.argos.testsupport.HorlogeReglable;
import io.argos.testsupport.JournalCapture;
import io.argos.testsupport.SimulatedAnalysis;
import io.argos.testsupport.StubServer;
import io.argos.testsupport.TestDb;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusMock;
import io.quarkus.test.junit.QuarkusTest;

/**
 * Corrélation différée (COR-14) : la synchronisation met les signaux en file sans attendre leur corrélation, la tâche
 * {@code impact-correlation} les corrèle, reprend après une panne et isole le signal fautif. La panne est provoquée en
 * base, par un déclencheur qui refuse l'écriture d'un impact.
 */
@QuarkusTest
@QuarkusTestResource(StubServer.class)
class CorrelationDiffereeTest {

    private static final String LIB = "pkg:maven/org.exemple/lib";
    private static final Duration ATTENTE_MAX = Duration.ofSeconds(30);

    @Inject
    TestDb baseDeTest;

    @Inject
    ProjectDirectory projects;

    @Inject
    InventoryService inventories;

    @Inject
    SourceSynchronizer synchronizer;

    @Inject
    TraitementCorrelations correlations;

    @Inject
    Clock horloge;

    private HorlogeReglable horlogeDeTest;
    private int publications;

    @BeforeEach
    void reset() {
        baseDeTest.reset();
        horlogeDeTest = new HorlogeReglable(Instant.now().truncatedTo(ChronoUnit.SECONDS), ZoneId.of("Europe/Paris"));
        QuarkusMock.installMockForType(horlogeDeTest, Clock.class);
        UUID espace = Api.nouvelEspace("alice", "Espace A");
        UUID projet = projects.create(espace, "app", null, null);
        inventories.importSbom(projet, Fixtures.cyclonedx("1.6", Instant.now().minus(2, ChronoUnit.DAYS).toString(),
                List.<String[]>of(new String[] {"c0", LIB + "@1.2.0"}), List.of("c0")).getBytes(StandardCharsets.UTF_8), "ci");
    }

    /** Publie un avis sur la bibliothèque du projet, une seconde après la publication précédente. */
    private UUID publier(String avis) {
        horlogeDeTest.avancer(Duration.ofSeconds(1));
        String modifie = Instant.parse("2026-11-01T00:00:00Z").plus(Duration.ofHours(++publications)).toString();
        Fixtures.stubOsv(avis, modifie, Fixtures.osv(avis, modifie, "Maven", "org.exemple:lib", LIB, "0",
                "1.3." + publications, "ARGOS-" + avis.toUpperCase(Locale.ROOT)));
        assertEquals("SUCCEEDED", synchronizer.synchronize("OSV").state());
        return baseDeTest.uuid("SELECT id FROM signal WHERE external_id = '" + avis + "'");
    }

    private TraitementCorrelations.Bilan passage() {
        return correlations.correlerSignauxEchus(horloge.instant());
    }

    private long impacts(UUID signal) {
        return baseDeTest.count("SELECT count(*) FROM project_impact WHERE signal_id = ?", signal);
    }

    private long enFile(UUID signal) {
        return baseDeTest.count("SELECT count(*) FROM correlation_attente WHERE signal_id = ?", signal);
    }

    /** Refuse en base l'écriture de tout impact du signal, jusqu'à la fermeture. */
    private AutoCloseable panneSur(UUID signal) {
        baseDeTest.exec("CREATE FUNCTION panne_correlation() RETURNS trigger LANGUAGE plpgsql"
                + " AS 'BEGIN RAISE EXCEPTION ''panne simulée''; END'");
        baseDeTest.exec("CREATE TRIGGER panne_correlation BEFORE INSERT ON project_impact FOR EACH ROW"
                + " WHEN (NEW.signal_id = '" + signal + "'::uuid) EXECUTE FUNCTION panne_correlation()");
        return () -> baseDeTest.exec("DROP FUNCTION panne_correlation() CASCADE");
    }

    /** COR-14-S1 : une corrélation bloquée n'empêche pas la synchronisation d'enregistrer l'avis suivant. */
    @Test
    void cor14S1SynchronisationSansAttenteDeLaCorrelation()
            throws SQLException, InterruptedException, ExecutionException, TimeoutException {
        UUID premier = publier("GHSA-DIFFERE-1");
        assertEquals(1, enFile(premier));
        assertEquals(0, impacts(premier), "aucune corrélation sur le fil de la synchronisation");

        CompletableFuture<TraitementCorrelations.Bilan> enCours;
        UUID suivant;
        try (Connection verrou = baseDeTest.connexionProprietaire(); Statement requete = verrou.createStatement()) {
            verrou.setAutoCommit(false);
            requete.execute("LOCK TABLE project_impact IN ACCESS EXCLUSIVE MODE");
            enCours = CompletableFuture.supplyAsync(this::passage);
            Awaitility.await().atMost(ATTENTE_MAX)
                    .until(() -> baseDeTest.count("SELECT count(*) FROM pg_locks WHERE NOT granted"), attentes -> attentes >= 1);

            suivant = publier("GHSA-DIFFERE-2");

            assertEquals(1, enFile(suivant), "avis suivant enregistré pendant la corrélation du premier");
            assertTrue(!enCours.isDone(), "corrélation toujours en cours");
            verrou.rollback();
        }

        assertEquals(1, enCours.get(ATTENTE_MAX.toSeconds(), TimeUnit.SECONDS).correles());
        assertEquals(1, passage().correles(), "au passage suivant");
        assertEquals(1, impacts(premier));
        assertEquals(1, impacts(suivant));
        assertEquals(0, baseDeTest.count("SELECT count(*) FROM correlation_attente"));
    }

    /** COR-14-S2 : la panne d'un signal le reporte sans bloquer les autres ; il est corrélé une fois la base rétablie. */
    @Test
    void cor14S2PanneRepriseSansAction() throws Exception {
        UUID fautif = publier("GHSA-PANNE");
        UUID autre = publier("GHSA-SAIN");

        try (AutoCloseable panne = panneSur(fautif)) {
            TraitementCorrelations.Bilan bilan = passage();

            assertEquals(1, bilan.correles());
            assertEquals(1, bilan.reportes());
            assertDoesNotThrow(bilan::relancerErreurImprevue);
            assertEquals(1, impacts(autre));
            assertEquals(0, impacts(fautif));
            assertEquals(1, baseDeTest.count("SELECT count(*) FROM correlation_attente WHERE signal_id = ? AND tentatives = 1"
                    + " AND prochain_essai_le = ?::timestamptz", fautif, horloge.instant().plus(Duration.ofMinutes(5)).toString()));
        }

        horlogeDeTest.avancer(Duration.ofMinutes(5));

        assertEquals(1, passage().correles());
        assertEquals(1, impacts(fautif));
        assertEquals(0, baseDeTest.count("SELECT count(*) FROM correlation_attente"));
    }

    /** COR-14-S3 : la file, persistée, est relue ; une corrélation rejouée ne crée aucun impact en double (COR-07). */
    @Test
    void cor14S3FilePersisteeRelueSansDoublon() {
        UUID signal = publier("GHSA-REDEMARRAGE");
        assertEquals(1, enFile(signal), "demande persistée, relue par tout passage ultérieur");

        assertEquals(1, passage().correles());
        baseDeTest.exec("INSERT INTO correlation_attente (signal_id, demande_le, prochain_essai_le)"
                + " VALUES (?, ?::timestamptz, ?::timestamptz)", signal, horloge.instant().toString(), horloge.instant().toString());
        assertEquals(1, passage().correles());

        assertEquals(1, impacts(signal));
    }

    /** Frontière « file de corrélation » : l'erreur imprévue d'un signal est reportée puis relancée. */
    @Test
    void erreurImprevueDUnSignalReporteePuisRelancee() {
        UUID fautif = publier("GHSA-IMPREVU");
        UUID autre = publier("GHSA-SAIN");
        QuarkusMock.installMockForType(new SimulatedAnalysis() {
            @Override
            public List<Suggestion> analyze(UUID signalId, List<UUID> deterministicImpactIds) {
                if (signalId.equals(fautif)) {
                    throw new IllegalArgumentException("analyse défaillante simulée");
                }
                return List.of();
            }
        }, SimulatedAnalysis.class);

        TraitementCorrelations.Bilan bilan = passage();

        assertEquals(1, bilan.correles());
        assertEquals(1, bilan.reportes());
        assertThrows(IllegalArgumentException.class, bilan::relancerErreurImprevue);
        assertEquals(0, enFile(autre));
        assertEquals(1, enFile(fautif));
    }

    /** Huit échecs abandonnent le signal, journalisé ; sa prochaine modification le remet en file. */
    @Test
    void abandonApresHuitTentativesPuisRepriseALaModification() throws Exception {
        UUID fautif = publier("GHSA-ABANDON");

        try (AutoCloseable panne = panneSur(fautif); JournalCapture journal = JournalCapture.demarrer()) {
            for (int tentative = 1; tentative <= 8; tentative++) {
                passage();
                horlogeDeTest.avancer(Duration.ofHours(7));
            }

            assertEquals(0, enFile(fautif));
            assertTrue(journal.contient("corrélation du signal " + fautif + " abandonnée après 8 tentatives"), journal.texte());
        }

        publier("GHSA-ABANDON");

        assertEquals(1, enFile(fautif));
    }
}
