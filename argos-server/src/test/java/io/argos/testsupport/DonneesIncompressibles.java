package io.argos.testsupport;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Random;
import java.util.zip.GZIPOutputStream;

/** Contenus incompressibles pour les tests de taille : les mêmes octets à chaque exécution, et leur forme gzip. */
public final class DonneesIncompressibles {

    /** Graine fixe : les données « aléatoires » des tests sont les mêmes à chaque exécution. */
    private static final long GRAINE = 20_261_207L;

    private DonneesIncompressibles() {
    }

    /** Octets pseudo-aléatoires, que gzip ne réduit pas. */
    public static byte[] octets(int nombre) {
        byte[] hasard = new byte[nombre];
        new Random(GRAINE).nextBytes(hasard);
        return hasard;
    }

    /** Forme gzip de {@code corps}. */
    public static byte[] enGzip(byte[] corps) throws IOException {
        ByteArrayOutputStream compresse = new ByteArrayOutputStream();
        try (GZIPOutputStream sortie = new GZIPOutputStream(compresse)) {
            sortie.write(corps);
        }
        return compresse.toByteArray();
    }
}
