package io.argos.ingestion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.argos.ingestion.SourceFactice.Erreur;
import io.argos.ingestion.SourceFactice.Motif;
import io.argos.testsupport.HorlogeReglable;

/**
 * Suivi de l'état d'une source autour d'un appel (invariant RS-2 de {@code mutualiser-clients-sources-externes}) : un motif
 * {@code LOCAL} ne change rien, {@code ABSENCE} compte une réussite, {@code ECHEC} un échec journalisé ; l'erreur est relancée
 * telle quelle.
 */
class EtatSourceTest {

    private static final Instant DEPART = Instant.parse("2026-12-15T10:00:00Z");

    private HorlogeReglable horloge;
    private SourceFactice.Etat etat;
    private List<Motif> journal;

    @BeforeEach
    void preparer() {
        horloge = new HorlogeReglable(DEPART, ZoneOffset.UTC);
        etat = new SourceFactice.Etat();
        journal = new ArrayList<>();
    }

    private Erreur echouer(Motif motif) {
        Erreur erreur = new Erreur(motif, "factice : " + motif, null, Duration.ofSeconds(2));
        Erreur relancee = assertThrows(Erreur.class, () -> etat.suivre(horloge, () -> {
            throw erreur;
        }, journal::add));
        assertSame(erreur, relancee);
        return relancee;
    }

    @Test
    void unResultatCompteUneReussiteEtRemetLesEchecsAZero() {
        etat.echec(Motif.DELAI);
        horloge.avancer(Duration.ofMinutes(1));

        assertEquals("lu", etat.suivre(horloge, () -> "lu", journal::add));

        assertEquals(Optional.of(DEPART.plus(Duration.ofMinutes(1))), etat.derniereReussite());
        assertEquals(0, etat.echecsConsecutifs());
        assertEquals(Optional.of(Motif.DELAI), etat.derniereErreur(), "la dernière erreur reste visible");
        assertEquals(List.of(), journal);
    }

    @Test
    void unMotifLocalNeChangeRien() {
        assertEquals(Duration.ofSeconds(2), echouer(Motif.NON_CONFIGUREE).reessayerApres());

        assertEquals(Optional.empty(), etat.derniereReussite());
        assertEquals(Optional.empty(), etat.derniereErreur());
        assertEquals(0, etat.echecsConsecutifs());
        assertEquals(List.of(), journal);
    }

    @Test
    void uneAbsenceEstUneReponseDeLaSource() {
        etat.echec(Motif.DELAI);

        echouer(Motif.INTROUVABLE);

        assertEquals(Optional.of(DEPART), etat.derniereReussite());
        assertEquals(0, etat.echecsConsecutifs());
        assertEquals(List.of(), journal);
    }

    @Test
    void unEchecEstCompteEtJournalise() {
        echouer(Motif.DELAI);
        echouer(Motif.REPONSE_INVALIDE);

        assertEquals(Optional.of(Motif.REPONSE_INVALIDE), etat.derniereErreur());
        assertEquals(2, etat.echecsConsecutifs());
        assertEquals(Optional.empty(), etat.derniereReussite());
        assertEquals(List.of(Motif.DELAI, Motif.REPONSE_INVALIDE), journal);
    }

    @Test
    void uneAutreErreurPasseSansToucherLEtat() {
        assertThrows(IllegalArgumentException.class, () -> etat.suivre(horloge, () -> {
            throw new IllegalArgumentException("factice");
        }, journal::add));

        assertEquals(Optional.empty(), etat.derniereReussite());
        assertEquals(0, etat.echecsConsecutifs());
    }

    /** Motif d'une autre source que la source factice. */
    enum MotifAutreSource implements MotifSource {
        PANNE;

        @Override
        public NatureEchec nature() {
            return NatureEchec.ECHEC;
        }
    }

    @Test
    void lErreurDUneAutreSourceEstRelanceeTelleQuelleSansChangerLEtat() {
        ErreurSource etrangere = new ErreurSource("autre : panne", null, null) {
            private static final long serialVersionUID = 1L;

            @Override
            public MotifSource motif() {
                return MotifAutreSource.PANNE;
            }
        };

        ErreurSource relancee = assertThrows(ErreurSource.class, () -> etat.suivre(horloge, () -> {
            throw etrangere;
        }, journal::add));

        assertSame(etrangere, relancee);
        assertEquals(0, etat.echecsConsecutifs());
        assertEquals(Optional.empty(), etat.derniereReussite());
        assertEquals(List.of(), journal);
    }
}
