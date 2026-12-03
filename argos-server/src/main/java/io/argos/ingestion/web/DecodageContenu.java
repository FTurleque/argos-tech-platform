package io.argos.ingestion.web;

import java.io.IOException;
import java.io.InputStream;
import java.util.Locale;
import java.util.zip.GZIPInputStream;
import java.util.zip.ZipException;

import io.argos.commun.Conversions;
import io.argos.ingestion.web.RecuperationRefusee.Motif;

/**
 * Décodage du codage de contenu ({@code Content-Encoding}) d'un corps reçu par le collecteur web. Seul gzip est
 * annoncé et décodé ; un serveur peut l'appliquer sans qu'on le lui demande. La décompression se fait à la lecture,
 * sur le fil appelant : la taille maximale et l'échéance de la récupération portent sur le contenu décompressé.
 */
final class DecodageContenu {

    /** Seul codage annoncé dans {@code Accept-Encoding}. */
    static final String CODAGE_ACCEPTE = "gzip";

    private static final int CODAGE_JOURNALISE_MAX = 40;

    private DecodageContenu() {
    }

    /**
     * @param corps corps tel que reçu
     * @param codage valeur de {@code Content-Encoding}, vide en son absence
     * @param hote hôte interrogé, pour le journal
     * @return le contenu décodé
     * @throws RecuperationRefusee ({@code REPONSE_HTTP}) pour un codage autre que gzip ou identity
     * @throws IOException ({@code ZipException}) si le corps annoncé gzip n'en est pas un
     */
    static InputStream decoder(InputStream corps, String codage, String hote) throws IOException {
        String nom = codage.strip().toLowerCase(Locale.ROOT);
        return switch (nom) {
            case "", "identity" -> corps;
            case CODAGE_ACCEPTE, "x-gzip" -> new GzipBorne(corps);
            default -> throw new RecuperationRefusee(Motif.REPONSE_HTTP,
                    "Codage de contenu « " + Conversions.couper(nom, CODAGE_JOURNALISE_MAX) + " » de " + hote
                            + " non pris en charge.");
        };
    }

    /**
     * {@code GZIPInputStream} enchaîne les membres d'un flux par un appel récursif à {@code read} : une longue suite de
     * membres vides, que le serveur interrogé choisit librement, épuiserait la pile. La profondeur est bornée.
     */
    private static final class GzipBorne extends GZIPInputStream {

        private static final int MEMBRES_VIDES_CONSECUTIFS_MAX = 16;

        private int profondeur;

        GzipBorne(InputStream corps) throws IOException {
            super(corps);
        }

        @Override
        public int read(byte[] tampon, int debut, int longueur) throws IOException {
            if (profondeur >= MEMBRES_VIDES_CONSECUTIFS_MAX) {
                throw new ZipException("trop de membres gzip vides consécutifs");
            }
            profondeur++;
            try {
                return super.read(tampon, debut, longueur);
            } finally {
                profondeur--;
            }
        }
    }
}
