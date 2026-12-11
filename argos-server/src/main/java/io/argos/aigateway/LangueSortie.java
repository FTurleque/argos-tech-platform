package io.argos.aigateway;

import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Contrôle déterministe de la langue d'un texte produit par un modèle (IAG-08) : un texte rédigé pour l'essentiel en
 * anglais est rejeté, puisque toutes les consignes exigent le français.
 *
 * <p>Le contrôle compte les mots marqueurs anglais et français du texte (mots outils et verbes courants, chacun propre
 * à une seule des deux langues, et formes élidées françaises), hors des passages cités entre guillemets français,
 * guillemets anglais typographiques, guillemets droits ou accents graves (un titre ou un nom d'option repris de la source), et hors des
 * identifiants qui mêlent lettres et autres signes ({@code is-glob}, {@code path-to-regexp}) : il rejette un
 * texte qui contient au moins {@value #MOTS_ANGLAIS_MIN} marqueurs anglais et plus de marqueurs anglais que de marqueurs
 * français. C'est une heuristique : elle laisse passer une phrase anglaise trop courte pour atteindre le seuil, ou
 * placée entre guillemets, et ne juge ni la qualité de la traduction ni la fidélité du texte à sa source.
 */
final class LangueSortie {

    /** Nombre minimal de marqueurs anglais pour qu'un texte puisse être jugé anglais. */
    static final int MOTS_ANGLAIS_MIN = 3;

    private static final Pattern ESPACES = Pattern.compile("\\s+");
    /** Ponctuation autour d'un mot : « (the », « l'avis, ». */
    private static final Pattern PONCTUATION_AUTOUR = Pattern.compile("^[^\\p{L}']+|[^\\p{L}']+$");
    /** Mot fait de lettres et d'apostrophes ; tout autre jeton est un identifiant ({@code is-glob}, {@code node:fs}). */
    private static final Pattern MOT = Pattern.compile("[\\p{L}']+");
    /** Passages cités : entre « », entre “ ”, entre guillemets droits ou entre accents graves. */
    private static final Pattern CITATIONS = Pattern.compile("«[^»]*»|“[^”]*”|\"[^\"]*\"|`[^`]*`");

    /** Marqueurs anglais, qui ne sont pas des mots français. */
    private static final Set<String> MOTS_ANGLAIS = Set.of("the", "and", "is", "are", "was", "were", "of", "to", "in",
            "for", "with", "that", "this", "these", "those", "it", "its", "be", "been", "by", "from", "which", "can", "could",
            "should", "would", "may", "has", "have", "not", "allows", "when", "if", "into", "affected", "users");

    /** Marqueurs français, qui ne sont pas des mots anglais. */
    private static final Set<String> MOTS_FRANCAIS = Set.of("le", "la", "les", "un", "une", "des", "du", "de", "et", "est",
            "sont", "en", "dans", "pour", "par", "sur", "avec", "qui", "que", "ce", "cette", "ces", "il", "elle", "ils",
            "se", "sa", "ses", "au", "aux", "pas", "ne", "ou", "à", "permet", "sans", "peut", "être", "touche");

    /** Préfixes élidés français : « l'avis », « d'un », « qu'il », « n'est », « s'applique ». */
    private static final Set<String> ELISIONS = Set.of("l'", "d'", "qu'", "n'", "s'", "c'", "j'", "m'");

    private LangueSortie() {
    }

    /** Vrai si le texte n'est pas, pour l'essentiel, rédigé en anglais. */
    static boolean francais(String texte) {
        int anglais = 0;
        int francais = 0;
        String horsCitations = CITATIONS.matcher(texte).replaceAll(" ");
        for (String jeton : ESPACES.split(horsCitations.toLowerCase(Locale.ROOT).replace('’', '\''))) {
            String mot = PONCTUATION_AUTOUR.matcher(jeton).replaceAll("");
            if (!MOT.matcher(mot).matches()) {
                continue;
            }
            if (MOTS_ANGLAIS.contains(mot)) {
                anglais++;
            } else if (MOTS_FRANCAIS.contains(mot) || elide(mot)) {
                francais++;
            }
        }
        return anglais < MOTS_ANGLAIS_MIN || anglais <= francais;
    }

    private static boolean elide(String mot) {
        int apostrophe = mot.indexOf('\'');
        return apostrophe > 0 && apostrophe < mot.length() - 1 && ELISIONS.contains(mot.substring(0, apostrophe + 1));
    }
}
