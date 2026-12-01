package io.argos.execution;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Duration;

import org.junit.jupiter.api.Test;

/** Délai entre les tentatives d'une unité en échec : doublé à chaque tentative, borné par le délai maximal. */
class DelaiCroissantTest {

    private final DelaiCroissant delai = new DelaiCroissant(Duration.ofMinutes(5), Duration.ofHours(6));

    @Test
    void delaiDoubleAChaqueTentative() {
        assertEquals(Duration.ofMinutes(5), delai.apres(1));
        assertEquals(Duration.ofMinutes(10), delai.apres(2));
        assertEquals(Duration.ofMinutes(80), delai.apres(5));
    }

    @Test
    void delaiBorneParLeMaximumMemeApresDeNombreusesTentatives() {
        assertEquals(Duration.ofHours(6), delai.apres(8));
        assertEquals(Duration.ofHours(6), delai.apres(Integer.MAX_VALUE));
    }
}
