package io.argos.commun.http;

import java.io.IOException;
import java.time.Duration;

/** Corps de réponse HTTP dont la lecture dépasse l'échéance donnée : la lecture est interrompue et le flux fermé. */
public class LectureTropLongue extends IOException {

    private static final long serialVersionUID = 1L;

    public LectureTropLongue(Duration echeance) {
        super("lecture de la réponse au-delà de " + echeance.toMillis() + " ms");
    }
}
