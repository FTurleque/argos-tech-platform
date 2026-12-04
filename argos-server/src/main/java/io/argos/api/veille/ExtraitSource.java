package io.argos.api.veille;

import java.util.Optional;

/**
 * Extrait en texte brut du texte d'une source (PRF-11, PRF-11-S4, PRF-11-S7). Le texte est une donnée externe non fiable ;
 * le résultat est destiné à un rendu comme texte, jamais comme HTML.
 */
final class ExtraitSource {

    /** Début du texte d'une source sur lequel l'extrait est pris : borne le travail fait à chaque consultation. */
    private static final int ENTREE_MAX = 20_000;
    private static final String SUSPENSION = "…";

    private ExtraitSource() {
    }

    /**
     * Extrait d'au plus {@code longueurMax} caractères d'un texte Markdown (CommonMark), son HTML compris tel qu'écrit ;
     * vide si la source ne donne aucun texte lisible.
     */
    static Optional<String> extraire(String texte, int longueurMax) {
        if (texte == null || texte.isBlank()) {
            return Optional.empty();
        }
        String debutLu = borne(texte, ENTREE_MAX);
        return coupe(TexteSansBalisage.reduire(debutLu), longueurMax, debutLu.length() < texte.length());
    }

    /** Même extrait pour un texte déjà brut : rien n'y est interprété, seuls les blancs sont réunis. */
    static Optional<String> extraireDuTexteBrut(String texte, int longueurMax) {
        if (texte == null) {
            return Optional.empty();
        }
        String debutLu = borne(texte, ENTREE_MAX);
        return coupe(debutLu.replaceAll("\\s++", " ").strip(), longueurMax, debutLu.length() < texte.length());
    }

    /**
     * Coupe entre deux mots quand c'est possible, sans jamais séparer un caractère ; la suspension signale aussi un texte
     * dont seul le début a été lu.
     */
    private static Optional<String> coupe(String texte, int longueurMax, boolean debutSeul) {
        if (texte.isEmpty()) {
            return Optional.empty();
        }
        boolean tient = texte.codePointCount(0, texte.length()) <= longueurMax - (debutSeul ? 1 : 0);
        if (tient) {
            return Optional.of(debutSeul ? texte + SUSPENSION : texte);
        }
        String debut = borne(texte, longueurMax - 1);
        boolean motEntier = texte.charAt(debut.length()) == ' ';
        int espace = debut.lastIndexOf(' ');
        String garde = motEntier || espace < 1 ? debut : debut.substring(0, espace);
        return Optional.of(garde.stripTrailing() + SUSPENSION);
    }

    private static String borne(String texte, int caracteres) {
        return texte.codePointCount(0, texte.length()) <= caracteres
                ? texte
                : texte.substring(0, texte.offsetByCodePoints(0, caracteres));
    }
}
