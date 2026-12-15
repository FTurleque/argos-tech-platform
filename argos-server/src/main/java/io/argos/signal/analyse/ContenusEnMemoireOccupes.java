package io.argos.signal.analyse;

import java.time.Duration;

/**
 * Tous les jetons de contenu sont tenus (WEB-12) : la récupération n'a pas été commencée. Même code, même message et
 * même délai conseillé que l'attente d'une place dépassée ; seul le passage planifié de la veille web les distingue,
 * pour s'arrêter au premier refus.
 */
public class ContenusEnMemoireOccupes extends AnalysesOccupees {

    private static final long serialVersionUID = 1L;

    ContenusEnMemoireOccupes(Duration attente) {
        super(attente);
    }
}
