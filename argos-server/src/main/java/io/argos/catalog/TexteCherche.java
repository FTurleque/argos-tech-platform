package io.argos.catalog;

import io.argos.commun.DonneeInvalide;

/**
 * Longueur d'un texte cherché, comptée sans accents (ENT-22) : règle et message communs à toutes les recherches du serveur. Un
 * texte qui se normalise en rien correspondrait à tous les noms.
 */
public final class TexteCherche {

    private static final String PARAMETRE = "q";

    private TexteCherche() {
    }

    /** Phrase d'un refus pour un texte de moins de {@code minimum} caractères sans accents. */
    public static String message(int minimum) {
        return "Le paramètre « q » compte au moins " + minimum + (minimum > 1 ? " caractères" : " caractère")
                + ", accents non comptés.";
    }

    /**
     * Texte comparable de la recherche.
     *
     * @param texte   texte demandé
     * @param minimum nombre minimal de caractères une fois sans accents
     * @throws DonneeInvalide si le texte, sans accents, compte moins de {@code minimum} caractères
     */
    public static String normaliser(String texte, int minimum) {
        String comparable = TexteComparable.normaliser(texte);
        if (comparable.length() < minimum) {
            throw new DonneeInvalide("DONNEE_INVALIDE", message(minimum), PARAMETRE);
        }
        return comparable;
    }
}
