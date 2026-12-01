package io.argos.execution;

import java.time.Duration;

/**
 * Délai avant la tentative suivante d'une unité en échec : {@code initial} × 2^(tentatives - 1), borné par
 * {@code maximal}.
 */
public record DelaiCroissant(Duration initial, Duration maximal) {

    /** Exposant au-delà duquel le délai ne double plus (évite le débordement ; le délai maximal borne déjà). */
    private static final int EXPOSANT_MAX = 20;

    /** Délai à attendre après {@code tentatives} tentatives en échec (à partir de 1). */
    public Duration apres(int tentatives) {
        long facteur = 1L << Math.min(tentatives - 1, EXPOSANT_MAX);
        Duration calcule = initial.multipliedBy(facteur);
        return calcule.compareTo(maximal) > 0 ? maximal : calcule;
    }
}
