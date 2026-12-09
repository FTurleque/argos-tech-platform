package io.argos.entites;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.Optional;

import org.junit.jupiter.api.Test;

/** Dates partielles de MusicBrainz (ENT-13) : complétées au premier jour avec leur précision, comparées par période. */
class DatesMusiqueTest {

    @Test
    void uneDateCompleteGardeLeJour() {
        assertEquals(Optional.of(new DatesMusique.Date(LocalDate.of(1991, 9, 24), "JOUR")), DatesMusique.lire("1991-09-24"));
    }

    @Test
    void uneDatePartielleEstCompleteAuPremierJourAvecSaPrecision() {
        assertEquals(Optional.of(new DatesMusique.Date(LocalDate.of(1992, 11, 1), "MOIS")), DatesMusique.lire("1992-11"));
        assertEquals(Optional.of(new DatesMusique.Date(LocalDate.of(1993, 1, 1), "ANNEE")), DatesMusique.lire("1993"));
    }

    @Test
    void uneDateAbsenteOuIllisibleNEstPasUneDate() {
        for (String illisible : new String[] {"", "  ", "demain", "1992-13", "1992-02-30", "92-11", "1992-11-01T10:00", "0000"}) {
            assertEquals(Optional.empty(), DatesMusique.lire(illisible), illisible);
        }
        assertEquals(Optional.empty(), DatesMusique.lire(null));
    }

    /** La période d'une relation va du premier jour de son début au dernier jour de sa fin, bornes comprises. */
    @Test
    void uneDateEstDansLaPeriodeDUneRelation() {
        assertTrue(DatesMusique.dansLaPeriode("2010-06-01", "2005", "2012"));
        assertTrue(DatesMusique.dansLaPeriode("2005-01-01", "2005", "2012"));
        assertTrue(DatesMusique.dansLaPeriode("2012-12-31", "2005", "2012"));
        assertTrue(DatesMusique.dansLaPeriode("2012", "2005", "2012"), "une année seule vaut son premier jour");
        assertFalse(DatesMusique.dansLaPeriode("2004-12-31", "2005", "2012"));
        assertFalse(DatesMusique.dansLaPeriode("2013-01-01", "2005", "2012"));
        assertFalse(DatesMusique.dansLaPeriode("2012-07-01", "2005-03", "2012-06"));
    }

    @Test
    void uneRelationSansFinCourtEncore() {
        assertTrue(DatesMusique.dansLaPeriode("2026-06-01", "2005", ""));
        assertFalse(DatesMusique.dansLaPeriode("2004-06-01", "2005", ""));
    }

    /** Une édition sans date, ou une relation sans début, n'est jamais dans la période : rien n'est déduit. */
    @Test
    void sansDateOuSansDebutRienNEstDansLaPeriode() {
        assertFalse(DatesMusique.dansLaPeriode("", "2005", "2012"));
        assertFalse(DatesMusique.dansLaPeriode("2010", "", "2012"));
        assertFalse(DatesMusique.dansLaPeriode("2010", "", ""));
    }
}
