package io.argos.aigateway;

import java.text.Normalizer;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Détection d'une sortie de modèle qui recopie son entrée (IAG-08) : un résumé qui reprend le titre de l'élément, ou
 * l'essentiel de son texte, n'apporte rien de plus que la source et est refusé.
 *
 * <p>Les textes se comparent à la casse, aux accents composés ou décomposés et à la ponctuation près, par suites de
 * {@value #TAILLE_SUITE} mots consécutifs : la sortie est une copie quand au moins {@code PART_REPRISE_MIN} de ses
 * suites figurent dans une même entrée. Une sortie de moins de {@value #MOTS_MIN} mots n'est jamais jugée copie, et une reformulation, dont les suites
 * diffèrent de celles de la source, n'en est pas une.
 */
final class CopieEntree {

    /** Nombre minimal de mots d'une sortie pour qu'elle puisse être jugée copie. */
    static final int MOTS_MIN = 4;
    /** Nombre de mots consécutifs d'une suite comparée. */
    static final int TAILLE_SUITE = 3;
    /** Part minimale des suites de la sortie présentes dans une entrée pour conclure à une copie. */
    private static final double PART_REPRISE_MIN = 0.8;

    private static final Pattern SEPARATEURS = Pattern.compile("[^\\p{L}\\p{N}]+");

    private CopieEntree() {
    }

    /** Vrai si la sortie recopie, à la casse et à la ponctuation près, l'essentiel d'une des entrées. */
    static boolean reprend(String sortie, Collection<String> entrees) {
        List<String> motsSortie = mots(sortie);
        if (motsSortie.size() < MOTS_MIN) {
            return false;
        }
        Set<String> suitesSortie = suites(motsSortie);
        for (String entree : entrees) {
            Set<String> suitesEntree = suites(mots(entree));
            long reprises = suitesSortie.stream().filter(suitesEntree::contains).count();
            if (reprises >= PART_REPRISE_MIN * suitesSortie.size()) {
                return true;
            }
        }
        return false;
    }

    private static List<String> mots(String texte) {
        String compose = Normalizer.normalize(texte, Normalizer.Form.NFC).toLowerCase(Locale.ROOT);
        return SEPARATEURS.splitAsStream(compose).filter(mot -> !mot.isEmpty()).toList();
    }

    private static Set<String> suites(List<String> mots) {
        Set<String> suites = new HashSet<>();
        for (int debut = 0; debut + TAILLE_SUITE <= mots.size(); debut++) {
            suites.add(String.join(" ", mots.subList(debut, debut + TAILLE_SUITE)));
        }
        return suites;
    }
}
