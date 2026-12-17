package io.argos.signal.analyse;

import java.time.Duration;

/**
 * Le travail n'a pas été commencé : aucune place de contenu web n'est libre (WEB-12, WEB-13), ou aucune place d'analyse
 * ne s'est libérée dans le délai d'attente (R-19).
 */
public class AnalysesOccupees extends RuntimeException {

    private static final long serialVersionUID = 1L;

    /** Code stable du refus, exploitable par l'API et l'IHM. */
    public static final String CODE = "ANALYSES_OCCUPEES";

    private static final String MESSAGE = "Trop de contenus web sont en cours d'analyse. Réessayez plus tard.";

    private final long reessayerApresSecondes;

    AnalysesOccupees(Duration attente) {
        this(attente, null);
    }

    AnalysesOccupees(Duration attente, Throwable cause) {
        super(MESSAGE, cause);
        this.reessayerApresSecondes = Math.max(1, attente.toSeconds());
    }

    /** Délai conseillé avant une nouvelle demande, en secondes : celui de l'attente d'une place d'analyse, une au moins. */
    public long reessayerApresSecondes() {
        return reessayerApresSecondes;
    }

    /** Code et message, tels qu'écrits dans le rapport d'une collecte non commencée. */
    public String motifPublic() {
        return CODE + " : " + MESSAGE;
    }
}
