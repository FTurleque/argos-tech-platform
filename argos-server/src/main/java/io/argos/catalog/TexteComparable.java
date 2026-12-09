package io.argos.catalog;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Comparaison de textes des fiches du catalogue et des règles de sélection : sans tenir compte de la casse ni des accents,
 * et par mots entiers.
 */
public final class TexteComparable {

    private static final Pattern DIACRITIQUES = Pattern.compile("\\p{M}+");

    private TexteComparable() {
    }

    /** Texte sans accents, en minuscules, sans espaces de bord ; un texte absent devient vide. */
    public static String normaliser(String texte) {
        String decompose = Normalizer.normalize(texte == null ? "" : texte, Normalizer.Form.NFD);
        return DIACRITIQUES.matcher(decompose).replaceAll("").toLowerCase(Locale.ROOT).strip();
    }

    /**
     * Vrai si le terme figure dans le texte comme mot entier (ni lettre ni chiffre de part et d'autre) ; un terme vide ne
     * correspond jamais.
     *
     * @param texteNormalise texte déjà passé par {@link #normaliser}
     * @param termeNormalise terme déjà passé par {@link #normaliser}
     */
    public static boolean contientMot(String texteNormalise, String termeNormalise) {
        if (termeNormalise.isEmpty()) {
            return false;
        }
        for (int debut = texteNormalise.indexOf(termeNormalise); debut >= 0;
                debut = texteNormalise.indexOf(termeNormalise, debut + 1)) {
            int fin = debut + termeNormalise.length();
            if (!lettreOuChiffreAvant(texteNormalise, debut) && !lettreOuChiffreApres(texteNormalise, fin)) {
                return true;
            }
        }
        return false;
    }

    private static boolean lettreOuChiffreAvant(String texte, int position) {
        return position > 0 && Character.isLetterOrDigit(texte.codePointBefore(position));
    }

    private static boolean lettreOuChiffreApres(String texte, int position) {
        return position < texte.length() && Character.isLetterOrDigit(texte.codePointAt(position));
    }

    /**
     * Vrai si l'un des termes figure dans le texte comme mot entier.
     *
     * @param texteNormalise texte déjà passé par {@link #normaliser}
     * @param termes         termes bruts, normalisés ici
     */
    public static boolean contientUnTerme(String texteNormalise, List<String> termes) {
        return termes.stream().anyMatch(terme -> contientMot(texteNormalise, normaliser(terme)));
    }
}
