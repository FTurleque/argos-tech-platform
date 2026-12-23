package io.argos.architecture.exemples;

import java.io.IOException;
import java.io.InputStream;

import io.argos.commun.http.LectureBornee;

/**
 * Lecture sans échéance passée par référence de méthode, contre laquelle {@code LectureSousEcheanceTest} vérifie que sa
 * règle la refuse. Jamais exécutée.
 */
public final class LectureSansEcheanceParReference {

    /** Lecture d'un corps sous une taille maximale. */
    @FunctionalInterface
    public interface LectureDeCorps {
        byte[] lire(InputStream flux, long tailleMax) throws IOException;
    }

    private LectureSansEcheanceParReference() {
    }

    public static LectureDeCorps lecture() {
        return LectureBornee::octets;
    }
}
