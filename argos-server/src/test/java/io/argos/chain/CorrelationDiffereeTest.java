package io.argos.chain;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.PreparedStatement;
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
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Level;

import jakarta.inject.Inject;

import org.awaitility.Awaitility;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.argos.impact.TraitementCorrelations;
import io.argos.ingestion.SourceSynchronizer;
import io.argos.inventory.InventoryService;
import io.argos.inventory.ProjectDirectory;
import io.argos.testsupport.Api;
import io.argos.testsupport.EnParallele;
import io.argos.testsupport.Fixtures;
import io.argos.testsupport.HorlogeReglable;
import io.argos.testsupport.JournalCapture;
import io.argos.testsupport.SimulatedAnalysis;
import io.argos.testsupport.StubServer;
import io.argos.testsupport.TestDb;
import io.micrometer.core.instrument.MeterRegistry;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusMock;
import io.quarkus.test.junit.QuarkusTest;

/**
 * Corrélation différée (COR-14, COR-16) : la synchronisation inscrit les signaux en file avec leur enregistrement, sans
 * attendre leur corrélation ; la tâche {@code impact-correlation} les corrèle, reprend après une panne, isole le signal
 * fautif et garde marqué abandonné celui qui épuise ses tentatives, jusqu'à une nouvelle demande. Les pannes sont
 * provoquées en base, par un déclencheur qui refuse l'écriture d'un impact ou l'inscription dans la file.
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

    @Inject
    MeterRegistry registre;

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

    /** Publie ou modifie un avis sur la bibliothèque du projet, une seconde après la publication précédente. */
    private UUID publier(String avis) {
        assertEquals("SUCCEEDED", synchroniser(avis));
        return baseDeTest.uuid("SELECT id FROM signal WHERE external_id = ?", avis);
    }

    /** Sert une nouvelle version de l'avis à la source simulée et synchronise la source ; renvoie l'état du traitement. */
    private String synchroniser(String avis) {
        return synchroniser(avis, "org.exemple:lib", LIB);
    }

    /** Sert une nouvelle version de l'avis sur ce paquet et synchronise la source ; renvoie l'état du traitement. */
    private String synchroniser(String avis, String paquet, String purl) {
        horlogeDeTest.avancer(Duration.ofSeconds(1));
        String modifie = Instant.parse("2026-11-01T00:00:00Z").plus(Duration.ofHours(++publications)).toString();
        Fixtures.stubOsv(avis, modifie, Fixtures.osv(avis, modifie, "Maven", paquet, purl, "0",
                "1.3." + publications, "ARGOS-" + avis.toUpperCase(Locale.ROOT)));
        return synchronizer.synchronize("OSV").state();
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

    private long tentatives(UUID signal) {
        return baseDeTest.count("SELECT tentatives FROM correlation_attente WHERE signal_id = ?", signal);
    }

    private long abandonne(UUID signal) {
        return baseDeTest.count("SELECT count(*) FROM correlation_attente WHERE signal_id = ? AND abandonne_le IS NOT NULL", signal);
    }

    /** Ligne du signal échue à l'instant courant, non abandonnée, au nombre de tentatives donné. */
    private long echu(UUID signal, int nombreDeTentatives) {
        return baseDeTest.count("SELECT count(*) FROM correlation_attente WHERE signal_id = ? AND tentatives = ?"
                + " AND abandonne_le IS NULL AND prochain_essai_le <= ?::timestamptz", signal, nombreDeTentatives,
                horloge.instant().toString());
    }

    /** Fait échouer {@code fois} passages successifs, chacun après l'échéance du report précédent. */
    private void echouer(int fois) {
        for (int tentative = 1; tentative <= fois; tentative++) {
            passage();
            horlogeDeTest.avancer(Duration.ofHours(7));
        }
    }

    /** Position persistée de la source OSV, {@code "aucun"} avant la première synchronisation réussie. */
    private String curseurOsv() {
        return baseDeTest.string("SELECT coalesce((SELECT position FROM sync_cursor WHERE source_id = 'OSV'), 'aucun')");
    }

    private double abandonsComptes() {
        return registre.get("argos.correlation.abandons").counter().count();
    }

    private double abandonnesEnFile() {
        return registre.get("argos.correlation.file").tag("etat", "abandonnes").gauge().value();
    }

    /** Refuse en base toute inscription dans la file de corrélation, jusqu'à la fermeture. */
    private AutoCloseable fileRefusee() {
        baseDeTest.exec("CREATE FUNCTION panne_file_correlation() RETURNS trigger LANGUAGE plpgsql"
                + " AS 'BEGIN RAISE EXCEPTION ''file de corrélation refusée''; END'");
        baseDeTest.exec("CREATE TRIGGER panne_file_correlation BEFORE INSERT ON correlation_attente FOR EACH ROW"
                + " EXECUTE FUNCTION panne_file_correlation()");
        return () -> baseDeTest.exec("DROP FUNCTION panne_file_correlation() CASCADE");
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
            enCours = EnParallele.lancer(this::passage);
            Awaitility.await().atMost(ATTENTE_MAX)
                    .until(() -> baseDeTest.count("SELECT count(*) FROM pg_locks WHERE NOT granted"), attentes -> attentes >= 1);

            suivant = publier("GHSA-DIFFERE-2");

            assertEquals(1, enFile(suivant), "avis suivant enregistré pendant la corrélation du premier");
            assertFalse(enCours.isDone(), "corrélation toujours en cours");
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

    /**
     * COR-14-S4 : une inscription refusée dans la file fait échouer l'enregistrement et la modification de l'avis ; la
     * synchronisation suivante le reprend et l'inscrit.
     */
    @Test
    void cor14S4MiseEnFileImpossible() throws Exception {
        String curseur = curseurOsv();
        try (AutoCloseable panne = fileRefusee()) {
            assertEquals("FAILED", synchroniser("GHSA-FILE-REFUSEE"));
            assertEquals(curseur, curseurOsv(), "curseur inchangé : l'avis est relu par la synchronisation suivante");
            assertEquals(0, baseDeTest.count("SELECT count(*) FROM signal WHERE external_id = ?", "GHSA-FILE-REFUSEE"),
                    "aucun signal enregistré sans être inscrit dans la file");
        }
        UUID signal = publier("GHSA-FILE-REFUSEE");
        assertEquals(1, enFile(signal), "avis repris par la synchronisation suivante");
        assertEquals(1, passage().correles());
        String version = baseDeTest.string("SELECT current_version_id::text FROM signal WHERE id = ?", signal);
        String curseurApresEnregistrement = curseurOsv();

        try (AutoCloseable panne = fileRefusee()) {
            assertEquals("FAILED", synchroniser("GHSA-FILE-REFUSEE"));
            assertEquals(curseurApresEnregistrement, curseurOsv(), "curseur inchangé");
            assertEquals(version, baseDeTest.string("SELECT current_version_id::text FROM signal WHERE id = ?", signal),
                    "aucune modification enregistrée sans être inscrite dans la file");
            assertEquals(0, enFile(signal));
        }
        publier("GHSA-FILE-REFUSEE");
        assertEquals(1, enFile(signal));
    }

    /** COR-16-S1 et S2 : huit échecs abandonnent le signal, gardé en file, compté, hors des passages suivants. */
    @Test
    void cor16S1S2AbandonGardeCompteEtHorsDesPassages() throws Exception {
        UUID fautif = publier("GHSA-ABANDON");
        double abandonsAvant = abandonsComptes();

        try (AutoCloseable panne = panneSur(fautif); JournalCapture journal = JournalCapture.demarrer()) {
            echouer(8);

            assertEquals(1, abandonne(fautif), "signal gardé en file, marqué abandonné");
            assertEquals(8, tentatives(fautif));
            assertTrue(baseDeTest.string("SELECT derniere_erreur FROM correlation_attente WHERE signal_id = ?", fautif)
                    .startsWith("ErreurBase : "), "motif du dernier échec");
            assertTrue(journal.contient(Level.SEVERE, "corrélation du signal " + fautif + " abandonnée après 8 tentatives"),
                    journal.texte());
            assertEquals(abandonsAvant + 1, abandonsComptes());
            assertEquals(1, abandonnesEnFile());

            for (int passageSansDemande = 1; passageSansDemande <= 3; passageSansDemande++) {
                TraitementCorrelations.Bilan bilan = passage();
                assertEquals(0, bilan.correles() + bilan.reportes() + bilan.abandonnes() + bilan.enErreur());
                horlogeDeTest.avancer(Duration.ofHours(7));
            }
        }

        assertEquals(1, abandonne(fautif), "toujours abandonné sans nouvelle demande");
        assertEquals(8, tentatives(fautif), "aucune nouvelle tentative");
        assertEquals(0, impacts(fautif));
        assertEquals(abandonsAvant + 1, abandonsComptes());
    }

    /** COR-16-S3 : la modification d'un signal abandonné le rend échu, tentatives à zéro ; il est ensuite corrélé. */
    @Test
    void cor16S3SignalAbandonneModifie() throws Exception {
        UUID fautif = publier("GHSA-ABANDON");

        try (AutoCloseable panne = panneSur(fautif)) {
            echouer(8);
            assertEquals(1, abandonne(fautif));

            publier("GHSA-ABANDON");

            assertEquals(1, echu(fautif, 0), "abandon effacé, tentatives remises à zéro");
            assertEquals(1, passage().reportes());
            assertEquals(1, tentatives(fautif), "une tentative sur un compteur remis à zéro");
            assertEquals(0, abandonne(fautif));
        }

        horlogeDeTest.avancer(Duration.ofMinutes(5));
        assertEquals(1, passage().correles());
        assertEquals(1, impacts(fautif));
        assertEquals(0, enFile(fautif));
    }

    /** COR-16-S4 : la modification d'un signal reporté après sept tentatives remet ses tentatives à zéro. */
    @Test
    void cor16S4NouvelleDemandeDUnSignalEnAttente() throws Exception {
        UUID fautif = publier("GHSA-SEPT");

        try (AutoCloseable panne = panneSur(fautif)) {
            echouer(7);
            assertEquals(7, tentatives(fautif));

            publier("GHSA-SEPT");

            assertEquals(1, echu(fautif, 0), "échu au passage suivant, tentatives remises à zéro");
            Instant instantDuPassage = horloge.instant();
            assertEquals(1, passage().reportes(), "reporté, non abandonné");
            assertEquals(0, abandonne(fautif));
            assertEquals(1, baseDeTest.count("SELECT count(*) FROM correlation_attente WHERE signal_id = ? AND tentatives = 1"
                    + " AND prochain_essai_le = ?::timestamptz", fautif,
                    instantDuPassage.plus(Duration.ofMinutes(5)).toString()), "délai de la première tentative");
        }
    }

    /** COR-16-S5 : une modification pendant un passage en échec n'est ni reportée ni abandonnée. */
    @Test
    void cor16S5DemandePendantUnTraitementEnEchec() {
        UUID fautif = publier("GHSA-PENDANT");
        AtomicBoolean modifie = new AtomicBoolean();
        QuarkusMock.installMockForType(new SimulatedAnalysis() {
            @Override
            public List<Suggestion> analyze(UUID signalId, List<UUID> deterministicImpactIds) {
                if (signalId.equals(fautif) && modifie.compareAndSet(false, true)) {
                    publier("GHSA-PENDANT");
                }
                throw new IllegalStateException("corrélation en échec simulée");
            }
        }, SimulatedAnalysis.class);

        TraitementCorrelations.Bilan bilan = passage();

        assertTrue(modifie.get(), "avis modifié pendant le passage");
        assertEquals(0, bilan.correles());
        assertEquals(1, echu(fautif, 0), "ni reporté ni abandonné : échu, tentatives remises à zéro");
    }

    /** COR-16-S5 : une modification pendant le passage qui épuiserait les tentatives n'abandonne pas le signal. */
    @Test
    void cor16S5DemandePendantLaDerniereTentativeSansAbandon() throws Exception {
        UUID fautif = publier("GHSA-DERNIERE");
        try (AutoCloseable panne = panneSur(fautif)) {
            echouer(7);
        }
        assertEquals(7, tentatives(fautif));
        double abandonsAvant = abandonsComptes();
        AtomicBoolean modifie = new AtomicBoolean();
        QuarkusMock.installMockForType(new SimulatedAnalysis() {
            @Override
            public List<Suggestion> analyze(UUID signalId, List<UUID> deterministicImpactIds) {
                if (signalId.equals(fautif) && modifie.compareAndSet(false, true)) {
                    publier("GHSA-DERNIERE");
                }
                throw new IllegalStateException("corrélation en échec simulée");
            }
        }, SimulatedAnalysis.class);

        try (JournalCapture journal = JournalCapture.demarrer()) {
            TraitementCorrelations.Bilan bilan = passage();

            assertTrue(modifie.get(), "avis modifié pendant le passage");
            assertEquals(0, bilan.abandonnes());
            assertEquals(0, abandonne(fautif), "non abandonné");
            assertEquals(1, echu(fautif, 0), "échu, tentatives remises à zéro");
            assertEquals(abandonsAvant, abandonsComptes(), "aucun abandon compté");
            assertTrue(!journal.contient("corrélation du signal " + fautif + " abandonnée"), journal.texte());
        }
    }

    /**
     * Un signal supprimé pendant un passage dont le lot échoue est retiré de la file comme dans le lot, sans erreur
     * imprévue ni report, quand il est repris isolément.
     */
    @Test
    void signalSupprimeReprisIsolementRetireCommeDansLeLot() {
        UUID fautif = publier("GHSA-LOT-FAUTIF");
        UUID supprime = publierHorsInventaire("GHSA-SUPPRIME");
        AtomicBoolean suppression = new AtomicBoolean();
        QuarkusMock.installMockForType(new SimulatedAnalysis() {
            @Override
            public List<Suggestion> analyze(UUID signalId, List<UUID> deterministicImpactIds) {
                if (!signalId.equals(fautif)) {
                    return List.of();
                }
                if (suppression.compareAndSet(false, true)) {
                    supprimer(supprime);
                }
                throw new IllegalStateException("corrélation en échec simulée");
            }
        }, SimulatedAnalysis.class);

        TraitementCorrelations.Bilan bilan = passage();

        assertTrue(suppression.get(), "signal supprimé pendant le passage");
        assertEquals(1, bilan.correles(), "signal supprimé retiré de la file, comme dans le lot");
        assertEquals(1, bilan.reportes(), "seul le signal fautif est reporté");
        // L'échec simulé est retenu deux fois, au lot puis au signal fautif repris seul ; le signal supprimé n'en ajoute aucune.
        assertEquals(2, bilan.erreursImprevues().size(), "erreurs du lot et du signal fautif");
        assertTrue(bilan.erreursImprevues().stream().allMatch(erreur -> erreur instanceof IllegalStateException
                && "corrélation en échec simulée".equals(erreur.getMessage())), "aucune erreur due au signal supprimé");
        assertThrows(IllegalStateException.class, bilan::relancerErreurImprevue);
    }

    /** Publie un avis sur un paquet absent de l'inventaire du projet : le signal n'a aucun impact. */
    private UUID publierHorsInventaire(String avis) {
        assertEquals("SUCCEEDED", synchroniser(avis, "org.exemple:autre", "pkg:maven/org.exemple/autre"));
        return baseDeTest.uuid("SELECT id FROM signal WHERE external_id = ?", avis);
    }

    /** Supprime le signal et ses versions, qui se référencent, dans une même transaction. */
    private void supprimer(UUID signal) {
        try (Connection connexion = baseDeTest.connexionProprietaire()) {
            connexion.setAutoCommit(false);
            for (String suppression : List.of("DELETE FROM signal_version WHERE signal_id = ?", "DELETE FROM signal WHERE id = ?")) {
                try (PreparedStatement requete = connexion.prepareStatement(suppression)) {
                    requete.setObject(1, signal);
                    requete.executeUpdate();
                }
            }
            connexion.commit();
        } catch (SQLException erreur) {
            throw new IllegalStateException("suppression du signal " + signal + " impossible", erreur);
        }
    }
}
