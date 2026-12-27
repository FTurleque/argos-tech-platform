package io.argos.chain;

import static org.hamcrest.Matchers.equalTo;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;

import jakarta.inject.Inject;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.argos.ingestion.SourceSynchronizer;
import io.argos.testsupport.Api;
import io.argos.testsupport.Fixtures;
import io.argos.testsupport.HorlogeReglable;
import io.argos.testsupport.JournalCapture;
import io.argos.testsupport.Pannes;
import io.argos.testsupport.StubServer;
import io.argos.testsupport.StubServer.Stub;
import io.argos.testsupport.TestDb;
import io.argos.vulnintel.Enricher;
import io.argos.vulnintel.EnrichmentSource;
import io.argos.vulnintel.NvdSource;
import io.argos.vulnintel.TraitementEnrichissements;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusMock;
import io.quarkus.test.junit.QuarkusTest;

/**
 * Enrichissement par NVD, CISA KEV, FIRST EPSS et CERT-FR (tâche 2.4, COL-04), sur réponses
 * enregistrées de ces sources servies par le serveur simulé, et file d'enrichissement : report et abandon (COL-15),
 * débit vers NVD (COL-16), mise en file et ordre (COL-17). L'horloge est réglable : chaque test part dix minutes après le
 * précédent, hors de la fenêtre du limiteur NVD.
 */
@QuarkusTest
@QuarkusTestResource(StubServer.class)
class EnrichmentTest {

    private static final String LOG4SHELL = "GHSA-jfh8-c2jp-5v3q";
    private static final Duration FENETRE_NVD = Duration.ofSeconds(30);
    private static final int CAPACITE_SANS_CLE = 5;
    private static final AtomicInteger MINUTES = new AtomicInteger();

    @Inject
    TestDb baseDeTest;

    @Inject
    SourceSynchronizer synchronizer;

    @Inject
    Enricher enricher;

    @Inject
    TraitementEnrichissements enrichissements;

    @Inject
    Clock horloge;

    private HorlogeReglable horlogeDeTest;
    private final List<String> interrogees = new ArrayList<>();
    private final Map<String, RuntimeException> echecs = new HashMap<>();
    private int publications;

    @BeforeEach
    void reset() {
        baseDeTest.reset();
        Instant depart = Instant.now().truncatedTo(ChronoUnit.SECONDS).plus(Duration.ofMinutes(MINUTES.addAndGet(10)));
        horlogeDeTest = new HorlogeReglable(depart, ZoneId.of("Europe/Paris"));
        QuarkusMock.installMockForType(horlogeDeTest, Clock.class);
    }

    private UUID collectLog4Shell() {
        Fixtures.stubOsv(LOG4SHELL, "2025-10-22T19:37:02.616807Z", Fixtures.resource("osv/GHSA-jfh8-c2jp-5v3q.json"));
        synchronizer.synchronize("OSV");
        enrichissements.enrichirSignauxEchus(horloge.instant());
        return baseDeTest.uuid("SELECT id FROM signal WHERE external_id = ?", LOG4SHELL);
    }

    /** Publie ou modifie un avis portant ces CVE, une seconde après la publication précédente. */
    private UUID publier(String avis, String corrige, String... cves) {
        horlogeDeTest.avancer(Duration.ofSeconds(1));
        String modifie = Instant.parse("2026-11-01T00:00:00Z").plus(Duration.ofHours(++publications)).toString();
        String paquet = avis.toLowerCase(Locale.ROOT);
        Fixtures.stubOsv(avis, modifie, Fixtures.osv(avis, modifie, "Maven", "org.exemple:" + paquet,
                "pkg:maven/org.exemple/" + paquet, "0", corrige, cves));
        synchronizer.synchronize("OSV");
        return baseDeTest.uuid("SELECT id FROM signal WHERE external_id = ?", avis);
    }

    /** Six signaux à une CVE chacun, de la demande la plus ancienne (CVE-2026-1001) à la plus récente (CVE-2026-1006). */
    private List<UUID> publierSix() {
        return IntStream.rangeClosed(1, 6).mapToObj(rang -> publier("GHSA-ENR-" + rang, "1.0.0", "CVE-2026-100" + rang)).toList();
    }

    /** NVD simulée en mémoire, sans limite de débit : CVE interrogées dans l'ordre, échec programmé par CVE. */
    private void doublerNvd() {
        QuarkusMock.installMockForType(new NvdSource() {
            @Override
            public Optional<Instant> reserver() {
                return Optional.empty();
            }

            @Override
            public List<EnrichmentSource.Finding> lookup(String cve) {
                interrogees.add(cve);
                RuntimeException echec = echecs.get(cve);
                if (echec != null) {
                    throw echec;
                }
                return List.of();
            }
        }, NvdSource.class);
    }

    private long enFile(UUID signal) {
        return baseDeTest.count("SELECT count(*) FROM enrichissement_attente WHERE signal_id = ?", signal);
    }

    private long tentatives(UUID signal) {
        return baseDeTest.count("SELECT tentatives FROM enrichissement_attente WHERE signal_id = ?", signal);
    }

    private long echuA(UUID signal, Instant instant) {
        return baseDeTest.count("SELECT count(*) FROM enrichissement_attente WHERE signal_id = ? AND prochain_essai_le = ?::timestamptz",
                signal, instant.toString());
    }

    /** Ligne du signal échue à l'instant courant, sans tentative. */
    private long echuSansTentative(UUID signal) {
        return baseDeTest.count("SELECT count(*) FROM enrichissement_attente WHERE signal_id = ? AND tentatives = 0"
                + " AND abandonne_le IS NULL AND prochain_essai_le <= ?::timestamptz", signal, horloge.instant().toString());
    }

    @Test
    void col04S1ExploitationAvereeSignaleeParKev() {
        StubServer.programmer("/kev.json", Stub.succes(Fixtures.resource("enrichment/kev-extrait.json")));

        UUID signal = collectLog4Shell();

        assertTrue(enricher.exploited(signal));
        Api.enTantQue("alice").when().get("/api/v1/signals/" + signal)
                .then().statusCode(200)
                .body("exploited", equalTo(true))
                .body("enrichments.find { it.source == 'KEV' }.reference", equalTo("CVE-2021-44228"));
    }

    @Test
    void col04S2NvdRattacheAuSignalExistant() {
        StubServer.programmer("/nvd?cveId=CVE-2021-44228", Stub.succes(Fixtures.resource("enrichment/nvd-CVE-2021-44228.json")));

        UUID signal = collectLog4Shell();

        assertEquals(1, baseDeTest.count("SELECT count(*) FROM signal"));
        assertEquals(1, baseDeTest.count("SELECT count(*) FROM enrichment WHERE source = 'NVD' AND signal_id = '" + signal + "'"));
        String data = baseDeTest.string("SELECT data::text FROM enrichment WHERE source = 'NVD'");
        assertTrue(data.contains("\"baseScore\": 10.0") || data.contains("\"baseScore\":10.0"), data);
    }

    @Test
    void col04S3SourceSecondaireIndisponible() {
        StubServer.programmer("/epss?cve=CVE-2021-44228", Stub.status(503));

        UUID signal = collectLog4Shell();

        assertEquals(1, baseDeTest.count("SELECT count(*) FROM signal"));
        assertEquals(0, baseDeTest.count("SELECT count(*) FROM enrichment WHERE source = 'EPSS'"));
        Api.enTantQue("alice").when().get("/api/v1/signals/" + signal)
                .then().statusCode(200).body("signal.externalId", equalTo(LOG4SHELL));

        assertEquals(1, tentatives(signal));

        // La source répond de nouveau : le passage suivant de la file rattache les données EPSS, sans action manuelle.
        StubServer.programmer("/epss?cve=CVE-2021-44228", Stub.succes(Fixtures.resource("enrichment/epss-CVE-2021-44228.json")));
        TraitementEnrichissements.Bilan bilan = enrichissements.enrichirSignauxEchus(horloge.instant().plus(Duration.ofHours(1)));

        assertEquals(1, bilan.enrichis());
        assertEquals(1, baseDeTest.count("SELECT count(*) FROM enrichment WHERE source = 'EPSS'"));
        assertEquals(0, baseDeTest.count("SELECT count(*) FROM enrichissement_attente"));
    }

    /** COL-04-S4 : la synchronisation n'interroge aucune source secondaire ; le signal attend dans la file. */
    @Test
    void col04S4EnregistrementSansAttenteDesSourcesSecondaires() {
        Fixtures.stubOsv(LOG4SHELL, "2025-10-22T19:37:02.616807Z", Fixtures.resource("osv/GHSA-jfh8-c2jp-5v3q.json"));

        SourceSynchronizer.SyncReport rapport = synchronizer.synchronize("OSV");

        assertEquals("SUCCEEDED", rapport.state());
        assertTrue(StubServer.received("/nvd").isEmpty(), "aucun appel NVD pendant la synchronisation");
        assertTrue(StubServer.received("/epss").isEmpty(), "aucun appel EPSS pendant la synchronisation");
        assertEquals(1, baseDeTest.count("SELECT count(*) FROM enrichissement_attente"));
    }

    /** Le rattrapage replace en file un signal à CVE resté sans aucun enrichissement. */
    @Test
    void leRattrapageReplaceEnFileUnSignalSansEnrichissement() {
        Fixtures.stubOsv(LOG4SHELL, "2025-10-22T19:37:02.616807Z", Fixtures.resource("osv/GHSA-jfh8-c2jp-5v3q.json"));
        synchronizer.synchronize("OSV");
        baseDeTest.exec("DELETE FROM enrichissement_attente");

        assertEquals(1, enricher.retryMissing(horloge.instant(), 10));
        assertEquals(0, enricher.retryMissing(horloge.instant(), 10), "déjà en file");
        assertEquals(1, baseDeTest.count("SELECT count(*) FROM enrichissement_attente"));
    }

    // ------------------------------------------------------------------ erreurs, report et abandon (COL-15)

    /** COL-15-S1 : le signal en tête de file échoue sur une erreur imprévue ; les autres signaux du passage sont enrichis. */
    @Test
    void col15S1ErreurImprevueReporteeSansBloquerLesAutres() {
        List<UUID> signaux = publierSix();
        doublerNvd();
        echecs.put("CVE-2026-1006", new IllegalArgumentException("erreur imprévue simulée"));
        Instant passage = horloge.instant();

        TraitementEnrichissements.Bilan bilan = enrichissements.enrichirSignauxEchus(passage);

        assertEquals(4, bilan.enrichis());
        assertEquals(1, bilan.reportes());
        assertThrows(IllegalArgumentException.class, bilan::relancerErreurImprevue, "passage en échec visible");
        UUID fautif = signaux.get(5);
        assertEquals(1, tentatives(fautif));
        assertEquals(1, echuA(fautif, passage.plus(Duration.ofMinutes(5))), "prochaine échéance 5 minutes après le passage");
        assertTrue(baseDeTest.string("SELECT derniere_erreur FROM enrichissement_attente WHERE signal_id = ?", fautif)
                .startsWith("IllegalArgumentException : "));
        assertEquals(1, enrichissements.enrichirSignauxEchus(passage).enrichis(), "le sixième signal au passage suivant");
    }

    /** COL-15-S2 : une panne d'accès aux données sur un signal compte une tentative, sans arrêter le passage. */
    @Test
    void col15S2PanneReporteeSansArreterLePassage() {
        List<UUID> signaux = publierSix();
        doublerNvd();
        echecs.put("CVE-2026-1006", Pannes.baseInjoignable());
        Instant passage = horloge.instant();

        TraitementEnrichissements.Bilan bilan = enrichissements.enrichirSignauxEchus(passage);

        assertEquals(4, bilan.enrichis());
        assertEquals(1, bilan.reportes());
        assertDoesNotThrow(bilan::relancerErreurImprevue);
        assertEquals(1, tentatives(signaux.get(5)));
        assertEquals(1, echuA(signaux.get(5), passage.plus(Duration.ofMinutes(5))));
    }

    /** COL-15-S3 et S4 : huit échecs abandonnent le signal ; seule une modification de l'avis le reprend. */
    @Test
    void col15S3S4AbandonPersistantPuisRepriseALaModification() {
        UUID signal = publier("GHSA-ABANDON", "1.0.0", "CVE-2026-2001");
        doublerNvd();
        echecs.put("CVE-2026-2001", new IllegalStateException("erreur persistante simulée"));
        try (JournalCapture journal = JournalCapture.demarrer()) {
            for (int tentative = 1; tentative <= 8; tentative++) {
                horlogeDeTest.avancer(Duration.ofHours(7));
                enrichissements.enrichirSignauxEchus(horloge.instant());
            }
            assertTrue(journal.contient("enrichissement du signal " + signal + " abandonné après 8 tentatives"), journal.texte());
        }
        assertEquals(1, baseDeTest.count("SELECT count(*) FROM enrichissement_attente"
                + " WHERE signal_id = ? AND tentatives = 8 AND abandonne_le IS NOT NULL", signal));

        horlogeDeTest.avancer(Duration.ofHours(7));
        TraitementEnrichissements.Bilan apresAbandon = enrichissements.enrichirSignauxEchus(horloge.instant());
        assertEquals(0, enricher.retryMissing(horloge.instant(), 10), "le rattrapage ignore un signal abandonné");
        assertEquals(0, apresAbandon.enrichis() + apresAbandon.reportes() + apresAbandon.abandonnes());
        assertEquals(8, interrogees.size());

        publier("GHSA-ABANDON", "1.1.0", "CVE-2026-2001");

        assertEquals(1, baseDeTest.count("SELECT count(*) FROM enrichissement_attente"
                + " WHERE signal_id = ? AND tentatives = 0 AND abandonne_le IS NULL AND prochain_essai_le <= ?::timestamptz",
                signal, horloge.instant().toString()));
    }

    /**
     * COL-04 bornée par COL-15 : une source secondaire toujours indisponible est retentée sept fois, avec un délai doublé
     * depuis 5 minutes, puis le signal est abandonné à la huitième tentative, même si la source répond ensuite ; une
     * modification de l'avis reprend l'enrichissement.
     */
    @Test
    void col04SourceToujoursIndisponibleRetenteeJusquALAbandon() {
        String requeteEpss = "/epss?cve=CVE-2021-44228";
        StubServer.programmer(requeteEpss, Stub.status(503));
        UUID signal = publier("GHSA-EPSS-ABSENTE", "1.0.0", "CVE-2021-44228");
        Duration delai = Duration.ofMinutes(5);
        for (int tentative = 1; tentative <= 7; tentative++) {
            assertEquals(1, enrichissements.enrichirSignauxEchus(horloge.instant()).reportes());
            assertEquals(tentative, tentatives(signal));
            assertEquals(1, echuA(signal, horloge.instant().plus(delai)), "délai après la tentative " + tentative);
            horlogeDeTest.avancer(delai);
            delai = delai.multipliedBy(2);
        }

        assertEquals(1, enrichissements.enrichirSignauxEchus(horloge.instant()).abandonnes());

        assertEquals(1, baseDeTest.count("SELECT count(*) FROM enrichissement_attente WHERE signal_id = ? AND tentatives = 8"
                + " AND abandonne_le IS NOT NULL AND derniere_erreur = 'sources indisponibles : EPSS'", signal));
        StubServer.programmer(requeteEpss, Stub.succes(Fixtures.resource("enrichment/epss-CVE-2021-44228.json")));
        horlogeDeTest.avancer(Duration.ofHours(7));
        assertEquals(0, enricher.retryMissing(horloge.instant(), 10), "le rattrapage ignore un signal abandonné");
        assertEquals(0, enrichissements.enrichirSignauxEchus(horloge.instant()).enrichis(), "aucune reprise après l'abandon");
        assertEquals(8, StubServer.received(requeteEpss).size());

        publier("GHSA-EPSS-ABSENTE", "1.1.0", "CVE-2021-44228");

        assertEquals(1, enrichissements.enrichirSignauxEchus(horloge.instant()).enrichis());
        assertEquals(1, baseDeTest.count("SELECT count(*) FROM enrichment WHERE source = 'EPSS' AND signal_id = ?", signal));
    }

    /** COL-15 : une modification pendant un passage en échec ne reporte pas le signal (même garde que COR-16-S5). */
    @Test
    void signalModifiePendantUnPassageEnEchecResteEchu() {
        UUID signal = publier("GHSA-PENDANT", "1.0.0", "CVE-2026-2101");
        AtomicBoolean modifie = new AtomicBoolean();
        QuarkusMock.installMockForType(new NvdSource() {
            @Override
            public Optional<Instant> reserver() {
                return Optional.empty();
            }

            @Override
            public List<EnrichmentSource.Finding> lookup(String cve) {
                if (modifie.compareAndSet(false, true)) {
                    publier("GHSA-PENDANT", "1.1.0", "CVE-2026-2101");
                }
                throw new IllegalStateException("erreur simulée");
            }
        }, NvdSource.class);

        TraitementEnrichissements.Bilan bilan = enrichissements.enrichirSignauxEchus(horloge.instant());

        assertTrue(modifie.get(), "avis modifié pendant le passage");
        assertEquals(1, bilan.reportes());
        assertEquals(1, echuSansTentative(signal), "demande arrivée pendant le passage : échu, sans délai de report");
    }

    /** COL-16 : une modification pendant un passage différé par le débit NVD ne diffère pas le signal (garde de COR-16-S5). */
    @Test
    void signalModifiePendantUnPassageDiffereResteEchu() {
        UUID signal = publier("GHSA-DIFFERE", "1.0.0", "CVE-2026-2102");
        AtomicBoolean modifie = new AtomicBoolean();
        QuarkusMock.installMockForType(new NvdSource() {
            @Override
            public Optional<Instant> reserver() {
                if (modifie.compareAndSet(false, true)) {
                    publier("GHSA-DIFFERE", "1.1.0", "CVE-2026-2102");
                }
                return Optional.of(horloge.instant().plus(FENETRE_NVD));
            }

            @Override
            public List<EnrichmentSource.Finding> lookup(String cve) {
                return List.of();
            }
        }, NvdSource.class);

        TraitementEnrichissements.Bilan bilan = enrichissements.enrichirSignauxEchus(horloge.instant());

        assertTrue(modifie.get(), "avis modifié pendant le passage");
        assertEquals(1, bilan.differes());
        assertEquals(1, echuSansTentative(signal), "demande arrivée pendant le passage : échu, sans délai");
    }

    // ------------------------------------------------------------------ mise en file et ordre (COL-17)

    /** COL-17-S1 et S3 : un signal sans CVE n'entre pas en file ; une modification qui lui ajoute une CVE l'y place. */
    @Test
    void col17S1S3SeulsLesSignauxACveEntrentEnFile() {
        UUID signal = publier("GHSA-SANS-CVE", "1.0.0");

        assertEquals(0, enFile(signal));

        publier("GHSA-SANS-CVE", "1.1.0", "CVE-2026-2500");

        assertEquals(1, enFile(signal));
    }

    /** COL-17-S2 : un nouvel avis passe devant l'arriéré. */
    @Test
    void col17S2AvisRecentDevantLArriere() {
        publierSix();
        UUID nouveau = publier("GHSA-NOUVEAU", "1.0.0", "CVE-2026-3000");
        doublerNvd();

        enrichissements.enrichirSignauxEchus(horloge.instant());

        assertEquals("CVE-2026-3000", interrogees.get(0));
        assertEquals(0, enFile(nouveau));
    }

    /** COL-17-S4 : un signal de l'arriéré modifié après les autres est servi avant eux. */
    @Test
    void col17S4SignalDeLArriereModifieServiDabord() {
        publierSix();
        publier("GHSA-ENR-1", "1.1.0", "CVE-2026-1001");
        doublerNvd();

        enrichissements.enrichirSignauxEchus(horloge.instant());

        assertEquals("CVE-2026-1001", interrogees.get(0));
    }

    // ------------------------------------------------------------------ débit vers NVD (COL-16)

    /** COL-16-S1 : douze CVE sans clé, au plus cinq requêtes par fenêtre de 30 s, les différées sans tentative. */
    @Test
    void col16S1DouzeCveRepartiesSurPlusieursFenetres() {
        for (int rang = 0; rang < 3; rang++) {
            int premier = 4000 + rang * 4;
            publier("GHSA-DEBIT-" + rang, "1.0.0",
                    IntStream.range(premier, premier + 4).mapToObj(numero -> "CVE-2026-" + numero).toArray(String[]::new));
        }
        List<Instant> requetes = new ArrayList<>();

        for (int passage = 0; passage < 8; passage++) {
            enrichissements.enrichirSignauxEchus(horloge.instant());
            while (requetes.size() < StubServer.received("/nvd").size()) {
                requetes.add(horloge.instant());
            }
            assertEquals(0, baseDeTest.count("SELECT count(*) FROM enrichissement_attente WHERE tentatives > 0"));
            horlogeDeTest.avancer(Duration.ofSeconds(10));
        }

        assertEquals(12, requetes.size(), "chaque CVE interrogée une seule fois");
        assertEquals(12, StubServer.received("/nvd").stream().map(StubServer.Received::pathAndQuery).distinct().count());
        assertTrue(requetes.stream().allMatch(debut -> requetes.stream()
                .filter(autre -> !autre.isBefore(debut) && autre.isBefore(debut.plus(FENETRE_NVD)))
                .count() <= CAPACITE_SANS_CLE), requetes.toString());
        assertTrue(StubServer.received("/nvd").stream()
                .noneMatch(recue -> recue.headers().keySet().stream().anyMatch("apiKey"::equalsIgnoreCase)), "aucune clé envoyée");
        assertEquals(0, baseDeTest.count("SELECT count(*) FROM enrichissement_attente"));
    }

    /** COL-16-S2 : un refus de NVD pour dépassement de débit reporte le signal comme une source indisponible. */
    @Test
    void col16S2RefusDeNvdTraiteCommeUneIndisponibilite() {
        StubServer.programmer("/nvd?cveId=CVE-2026-5001", Stub.status(429));
        UUID signal = publier("GHSA-REFUS", "1.0.0", "CVE-2026-5001");

        TraitementEnrichissements.Bilan bilan = enrichissements.enrichirSignauxEchus(horloge.instant());

        assertEquals(1, bilan.reportes());
        assertEquals(1, tentatives(signal));
        assertEquals("sources indisponibles : NVD",
                baseDeTest.string("SELECT derniere_erreur FROM enrichissement_attente WHERE signal_id = ?", signal));
    }
}
