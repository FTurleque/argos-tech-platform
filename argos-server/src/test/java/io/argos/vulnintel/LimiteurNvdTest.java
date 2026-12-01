package io.argos.vulnintel;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import io.argos.testsupport.HorlogeReglable;

/** Limiteur de débit vers NVD (COL-16) : fenêtre glissante de 30 secondes, sur horloge simulée. */
class LimiteurNvdTest {

    private static final Instant DEPART = Instant.parse("2026-11-30T10:00:00Z");

    private final HorlogeReglable horloge = new HorlogeReglable(DEPART, ZoneOffset.UTC);

    private static void reserverAccordees(LimiteurNvd limiteur, int nombre) {
        for (int requete = 1; requete <= nombre; requete++) {
            assertEquals(Optional.empty(), limiteur.reserver(), "requête " + requete);
        }
    }

    @Test
    void sansCleLaSixiemeRequeteAttendLaFinDeLaFenetre() {
        LimiteurNvd limiteur = new LimiteurNvd(horloge, LimiteurNvd.SANS_CLE);
        reserverAccordees(limiteur, 1);
        horloge.avancer(Duration.ofSeconds(10));
        reserverAccordees(limiteur, 4);

        assertEquals(Optional.of(DEPART.plusSeconds(30)), limiteur.reserver());
        horloge.regler(DEPART.plusSeconds(30));
        reserverAccordees(limiteur, 1);
        assertEquals(Optional.of(DEPART.plusSeconds(40)), limiteur.reserver(), "les quatre suivantes datent de 10 s");
    }

    @Test
    void avecCleLaCinquanteEtUniemeRequeteEstRefusee() {
        LimiteurNvd limiteur = new LimiteurNvd(horloge, LimiteurNvd.AVEC_CLE);
        reserverAccordees(limiteur, 50);

        assertEquals(Optional.of(DEPART.plusSeconds(30)), limiteur.reserver());
    }

    @Test
    void uneHorlogeReculeeNeBloquePasLeLimiteur() {
        LimiteurNvd limiteur = new LimiteurNvd(horloge, LimiteurNvd.SANS_CLE);
        reserverAccordees(limiteur, 5);
        horloge.regler(DEPART.minus(Duration.ofHours(1)));

        reserverAccordees(limiteur, 5);
    }
}
