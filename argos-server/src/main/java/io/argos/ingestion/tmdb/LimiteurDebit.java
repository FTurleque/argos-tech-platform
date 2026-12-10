package io.argos.ingestion.tmdb;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

/**
 * Débit local borné, en jetons : {@code parSeconde} jetons au plus, rendus au rythme de {@code parSeconde} par seconde.
 * Sans jeton, l'appel est refusé tout de suite : aucun sommeil, l'appelant reporte sa requête à un passage suivant.
 */
public final class LimiteurDebit {

    private final Clock horloge;
    private final int parSeconde;
    private double jetons;
    private Instant dernier;

    public LimiteurDebit(Clock horloge, int parSeconde) {
        this.horloge = horloge;
        this.parSeconde = Math.max(1, parSeconde);
        this.jetons = this.parSeconde;
        this.dernier = horloge.instant();
    }

    /** Prend un jeton ; faux si le débit est atteint. */
    public synchronized boolean prendre() {
        Instant maintenant = horloge.instant();
        double ecoule = Math.max(0, Duration.between(dernier, maintenant).toNanos() / 1e9);
        jetons = Math.min(parSeconde, jetons + ecoule * parSeconde);
        dernier = maintenant;
        if (jetons < 1) {
            return false;
        }
        jetons -= 1;
        return true;
    }
}
