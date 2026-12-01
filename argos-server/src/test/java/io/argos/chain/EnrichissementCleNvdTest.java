package io.argos.chain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

import jakarta.inject.Inject;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.argos.ingestion.SourceSynchronizer;
import io.argos.testsupport.Fixtures;
import io.argos.testsupport.HorlogeReglable;
import io.argos.testsupport.JournalCapture;
import io.argos.testsupport.StubServer;
import io.argos.testsupport.TestDb;
import io.argos.vulnintel.TraitementEnrichissements;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusMock;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.QuarkusTestProfile;
import io.quarkus.test.junit.TestProfile;

/** Clé d'API NVD configurée (COL-16-S3) : envoyée à chaque requête, cinquante par fenêtre, jamais journalisée. */
@QuarkusTest
@QuarkusTestResource(StubServer.class)
@TestProfile(EnrichissementCleNvdTest.AvecCle.class)
class EnrichissementCleNvdTest {

    private static final String CLE = "cle-nvd-de-test-4f2a9c";
    private static final Duration FENETRE = Duration.ofSeconds(30);

    /** Serveur démarré avec une clé d'API NVD factice. */
    public static class AvecCle implements QuarkusTestProfile {
        @Override
        public Map<String, String> getConfigOverrides() {
            return Map.of("argos.sources.nvd.api-key", CLE);
        }
    }

    @Inject
    TestDb baseDeTest;

    @Inject
    SourceSynchronizer synchronizer;

    @Inject
    TraitementEnrichissements enrichissements;

    @Inject
    Clock horloge;

    private HorlogeReglable horlogeDeTest;

    @BeforeEach
    void reset() {
        baseDeTest.reset();
        horlogeDeTest = new HorlogeReglable(Instant.now().truncatedTo(ChronoUnit.SECONDS), ZoneId.of("Europe/Paris"));
        QuarkusMock.installMockForType(horlogeDeTest, Clock.class);
    }

    @Test
    void col16S3SoixanteCveAvecCle() {
        for (int rang = 0; rang < 6; rang++) {
            int premier = 6000 + rang * 10;
            String avis = "GHSA-CLE-" + rang;
            String modifie = "2026-11-0" + (rang + 1) + "T00:00:00Z";
            horlogeDeTest.avancer(Duration.ofSeconds(1));
            Fixtures.stubOsv(avis, modifie, Fixtures.osv(avis, modifie, "Maven", "org.exemple:cle" + rang,
                    "pkg:maven/org.exemple/cle" + rang, "0", "1.0.0",
                    IntStream.range(premier, premier + 10).mapToObj(numero -> "CVE-2026-" + numero).toArray(String[]::new)));
            synchronizer.synchronize("OSV");
        }
        // Un refus journalise la source indisponible avec sa pile : la clé ne doit pas y figurer.
        StubServer.programmer("/nvd?cveId=CVE-2026-6059", StubServer.Stub.status(403));
        List<Instant> requetes = new ArrayList<>();

        try (JournalCapture journal = JournalCapture.demarrer()) {
            for (int passage = 0; passage < 5; passage++) {
                enrichissements.enrichirSignauxEchus(horloge.instant());
                while (requetes.size() < StubServer.received("/nvd").size()) {
                    requetes.add(horloge.instant());
                }
                horlogeDeTest.avancer(Duration.ofSeconds(10));
            }
            assertTrue(journal.contient("source NVD indisponible"), journal.texte());
            assertFalse(journal.texte().contains(CLE), "clé absente des journaux");
        }

        assertEquals(60, requetes.size());
        assertTrue(requetes.stream().allMatch(debut -> requetes.stream()
                .filter(autre -> !autre.isBefore(debut) && autre.isBefore(debut.plus(FENETRE))).count() <= 50),
                requetes.toString());
        assertEquals(50, requetes.stream().filter(requetes.get(0)::equals).count(), "première fenêtre pleine");
        assertTrue(StubServer.received("/nvd").stream().allMatch(recue -> recue.headers().entrySet().stream()
                .anyMatch(entete -> entete.getKey().equalsIgnoreCase("apiKey") && entete.getValue().equals(List.of(CLE)))));
        assertEquals(0, baseDeTest.count("SELECT count(*) FROM enrichissement_attente WHERE derniere_erreur LIKE ?", "%" + CLE + "%"));
    }
}
