package io.argos.commun.http;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.net.http.HttpHeaders;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;

/** En-tête {@code Retry-After} des sources externes limitées (TMDB, MusicBrainz, France Travail). */
class DelaiReessaiTest {

    private static HttpHeaders entetes(Map<String, List<String>> valeurs) {
        return HttpHeaders.of(valeurs, (nom, valeur) -> true);
    }

    @Test
    void secondesLues() {
        assertEquals(Optional.of(Duration.ofSeconds(30)), DelaiReessai.lire(entetes(Map.of("Retry-After", List.of(" 30 ")))));
    }

    @Test
    void valeurNegativeRameneeAZero() {
        assertEquals(Optional.of(Duration.ZERO), DelaiReessai.lire(entetes(Map.of("Retry-After", List.of("-5")))));
    }

    @Test
    void absentOuIllisibleSansDelai() {
        assertEquals(Optional.empty(), DelaiReessai.lire(entetes(Map.of())));
        assertEquals(Optional.empty(), DelaiReessai.lire(entetes(Map.of("Retry-After",
                List.of("Wed, 21 Oct 2026 07:28:00 GMT")))));
    }
}
