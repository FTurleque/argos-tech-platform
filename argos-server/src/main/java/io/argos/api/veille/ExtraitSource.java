package io.argos.api.veille;

import java.util.Optional;

import io.argos.signal.TexteSource;

/**
 * Extrait en texte brut du texte d'une source (PRF-11, PRF-11-S4, PRF-11-S7). Le texte est une donnée externe non fiable ;
 * le résultat est destiné à un rendu comme texte, jamais comme HTML.
 */
final class ExtraitSource {

    private ExtraitSource() {
    }

    /**
     * Extrait d'au plus {@code longueurMax} caractères d'un texte d'avis déjà réduit ({@link TexteSource#reduire}) ; vide
     * si le texte réduit est vide. Une suspension finale du texte réduit est gardée quand le texte tient en entier.
     */
    static Optional<String> extraireDuTexteReduit(String reduit, int longueurMax) {
        if (reduit == null) {
            return Optional.empty();
        }
        return coupe(reduit, longueurMax, false);
    }

    /** Même extrait pour un texte déjà brut : rien n'y est interprété, seuls les blancs sont réunis. */
    static Optional<String> extraireDuTexteBrut(String texte, int longueurMax) {
        if (texte == null) {
            return Optional.empty();
        }
        String debutLu = TexteSource.debut(texte, TexteSource.ENTREE_MAX);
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
            return Optional.of(debutSeul ? texte + TexteSource.SUSPENSION : texte);
        }
        String debut = TexteSource.debut(texte, longueurMax - 1);
        boolean motEntier = texte.charAt(debut.length()) == ' ';
        int espace = debut.lastIndexOf(' ');
        String garde = motEntier || espace < 1 ? debut : debut.substring(0, espace);
        return Optional.of(garde.stripTrailing() + TexteSource.SUSPENSION);
    }
}
