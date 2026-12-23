package io.argos.architecture.exemples;

import java.io.IOException;
import java.io.InputStream;

import io.argos.commun.http.LectureBornee;

/**
 * Lecture d'une réponse sans échéance, contre laquelle {@code LectureSousEcheanceTest} vérifie que sa règle la refuse.
 * Jamais exécutée.
 */
public final class LectureSansEcheance {

    private LectureSansEcheance() {
    }

    public static byte[] lire(InputStream flux) throws IOException {
        return LectureBornee.octets(flux, 1_024);
    }
}
