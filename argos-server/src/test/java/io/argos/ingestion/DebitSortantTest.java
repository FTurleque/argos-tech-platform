package io.argos.ingestion;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;

import io.argos.testsupport.HorlogeReglable;

/**
 * Débit sortant par seconde d'une source externe (AUD-QUA-43) : les jetons se rendent avec le temps de l'horloge injectée,
 * un appel sans jeton est refusé tout de suite, sans sommeil.
 */
class DebitSortantTest {

    private static final Instant DEPART = Instant.parse("2026-12-15T10:00:00Z");

    @Test
    void auDelaDuDebitLAppelEstRefuseSansAttendre() {
        HorlogeReglable horloge = new HorlogeReglable(DEPART, ZoneOffset.UTC);
        DebitSortant debit = new DebitSortant(horloge, 2);

        assertTrue(debit.prendre());
        assertTrue(debit.prendre());
        assertFalse(debit.prendre(), "le troisième appel de la même seconde est refusé");
    }

    @Test
    void lesJetonsSontRendusAuRythmeDuDebitSansDepasserLeMaximum() {
        HorlogeReglable horloge = new HorlogeReglable(DEPART, ZoneOffset.UTC);
        DebitSortant debit = new DebitSortant(horloge, 2);
        debit.prendre();
        debit.prendre();

        horloge.avancer(Duration.ofMillis(500));
        assertTrue(debit.prendre(), "une demi-seconde rend un jeton à deux par seconde");
        assertFalse(debit.prendre());

        horloge.avancer(Duration.ofMinutes(1));
        assertTrue(debit.prendre());
        assertTrue(debit.prendre());
        assertFalse(debit.prendre(), "une longue pause ne rend pas plus de jetons que le débit");
    }

    @Test
    void unDebitNulOuNegatifVautUnAppelParSeconde() {
        HorlogeReglable horloge = new HorlogeReglable(DEPART, ZoneOffset.UTC);
        DebitSortant debit = new DebitSortant(horloge, 0);

        assertTrue(debit.prendre());
        assertFalse(debit.prendre());
        horloge.avancer(Duration.ofSeconds(1));
        assertTrue(debit.prendre());
    }
}
