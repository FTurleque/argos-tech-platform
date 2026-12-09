package io.argos.ingestion.musicbrainz;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Instant;
import java.util.Optional;

import jakarta.inject.Inject;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.argos.testsupport.TestDb;
import io.quarkus.test.junit.QuarkusTest;

/** Cache des réponses de MusicBrainz en base (ENT-17) : une ligne par identifiant et par ressource, lue sous une limite. */
@QuarkusTest
class CacheMusicBrainzTest {

    private static final String MBID = "11111111-1111-4111-8111-111111111111";
    private static final Instant INSTANT = Instant.parse("2026-12-09T10:00:00Z");

    @Inject
    StockCacheMusicBrainz cache;

    @Inject
    TestDb baseDeTest;

    @BeforeEach
    void preparer() {
        baseDeTest.reset();
    }

    @Test
    void uneReponseEcriteSeRelitEtUneNouvelleEcritureLaRemplace() {
        cache.ecrire(MBID, "identite-artist", "{\"v\":1}", INSTANT);
        cache.ecrire(MBID, "identite-artist", "{\"v\":2}", INSTANT.plusSeconds(60));

        assertEquals(Optional.of("{\"v\":2}"), cache.lire(MBID, "identite-artist", INSTANT));
        assertEquals(1, baseDeTest.count("SELECT count(*) FROM cache_musicbrainz"));
    }

    @Test
    void uneReponseAnterieureALaLimiteNEstPasRendue() {
        cache.ecrire(MBID, "identite-artist", "{}", INSTANT);

        assertEquals(Optional.empty(), cache.lire(MBID, "identite-artist", INSTANT.plusSeconds(1)));
        assertEquals(Optional.empty(), cache.lire(MBID, "identite-label", INSTANT));
    }
}
