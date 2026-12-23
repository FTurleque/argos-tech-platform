package io.argos.commun.http;

import java.io.IOException;
import java.time.Duration;

/**
 * Corps de réponse HTTP dont la lecture dépasse l'échéance donnée, ou dont la source se tait aussi longtemps que le délai
 * donné : la lecture est interrompue et le flux fermé.
 */
public class LectureTropLongue extends IOException {

    private static final long serialVersionUID = 1L;

    public LectureTropLongue(Duration echeance) {
        this("lecture de la réponse au-delà de " + echeance.toMillis() + " ms");
    }

    private LectureTropLongue(String message) {
        super(message);
    }

    /** Source qui n'envoie aucun octet pendant {@code delai}. */
    static LectureTropLongue sansOctetRecu(Duration delai) {
        return new LectureTropLongue("aucun octet reçu pendant " + delai.toMillis() + " ms");
    }
}
