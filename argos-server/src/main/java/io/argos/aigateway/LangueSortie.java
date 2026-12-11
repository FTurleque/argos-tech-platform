package io.argos.aigateway;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Contrôle déterministe de la langue d'un texte produit par un modèle (IAG-08) : un texte rédigé dans une autre écriture
 * que l'alphabet latin, ou pour l'essentiel en anglais, ou assez long sans marque de français, est rejeté, puisque toutes
 * les consignes exigent le français.
 *
 * <p>Trois règles, appliquées dans cet ordre :
 *
 * <ol>
 *   <li>toute lettre d'une écriture autre que latine (chinois, cyrillique, arabe, grec…) est rejetée, citée ou non : la
 *       règle n'a pas de seuil ;</li>
 *   <li>un texte d'au moins {@value #MOTS_MIN_POUR_JUGER} mots (passages cités compris) doit compter au moins
 *       {@value #MOTS_FRANCAIS_MIN} marqueurs français hors passages cités ;</li>
 *   <li>un texte qui compte au moins {@value #MOTS_ANGLAIS_MIN} marqueurs anglais et plus de marqueurs anglais que
 *       français est rejeté.</li>
 * </ol>
 *
 * <p>Les marqueurs sont des mots outils et des verbes courants propres à une seule des deux langues, et les formes
 * élidées françaises ; ils se comptent hors des passages cités entre guillemets français, guillemets anglais
 * typographiques, guillemets droits ou accents graves (un titre ou un nom d'option repris de la source), et hors des
 * identifiants qui mêlent lettres et autres signes ({@code is-glob}, {@code path-to-regexp}).
 *
 * <p>C'est une heuristique : elle laisse passer un texte de moins de {@value #MOTS_MIN_POUR_JUGER} mots et un texte
 * anglais qui compterait assez de marqueurs français ; elle ne distingue pas le français d'une autre langue à
 * l'alphabet latin et ne juge ni la qualité de la traduction ni la fidélité du texte à sa source.
 */
final class LangueSortie {

    /** Nombre minimal de marqueurs anglais pour qu'un texte puisse être jugé anglais. */
    static final int MOTS_ANGLAIS_MIN = 3;
    /** Nombre de mots à partir duquel un texte doit compter assez de marqueurs français. */
    static final int MOTS_MIN_POUR_JUGER = 6;
    /** Nombre minimal de marqueurs français d'un texte d'au moins {@value #MOTS_MIN_POUR_JUGER} mots. */
    static final int MOTS_FRANCAIS_MIN = 2;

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
            "se", "sa", "ses", "au", "aux", "pas", "ne", "ou", "à", "permet", "sans", "peut", "être", "touche", "ont", "leur",
            "leurs", "mais", "donc", "lors", "depuis", "selon", "aucun", "aucune", "afin", "doit", "peuvent", "où");

    /** Préfixes élidés français : « l'avis », « d'un », « qu'il », « n'est », « s'applique ». */
    private static final Set<String> ELISIONS = Set.of("l'", "d'", "qu'", "n'", "s'", "c'", "j'", "m'");

    private LangueSortie() {
    }

    /** Vrai si le texte est rédigé en alphabet latin et, pour l'essentiel, en français. */
    static boolean francais(String texte) {
        if (texte.codePoints().anyMatch(LangueSortie::lettreHorsAlphabetLatin)) {
            return false;
        }
        String minuscules = texte.toLowerCase(Locale.ROOT).replace('’', '\'');
        int motsTotal = mots(minuscules).size();
        int anglais = 0;
        int francais = 0;
        for (String mot : mots(CITATIONS.matcher(minuscules).replaceAll(" "))) {
            if (MOTS_ANGLAIS.contains(mot)) {
                anglais++;
            } else if (MOTS_FRANCAIS.contains(mot) || elide(mot)) {
                francais++;
            }
        }
        if (motsTotal >= MOTS_MIN_POUR_JUGER && francais < MOTS_FRANCAIS_MIN) {
            return false;
        }
        return anglais < MOTS_ANGLAIS_MIN || anglais <= francais;
    }

    /** Vrai pour une lettre d'une écriture autre que latine ; les signes communs (µ, ª, º) ne comptent pas. */
    private static boolean lettreHorsAlphabetLatin(int pointDeCode) {
        if (!Character.isLetter(pointDeCode)) {
            return false;
        }
        Character.UnicodeScript ecriture = Character.UnicodeScript.of(pointDeCode);
        return ecriture != Character.UnicodeScript.LATIN && ecriture != Character.UnicodeScript.COMMON
                && ecriture != Character.UnicodeScript.INHERITED;
    }

    /** Mots du texte : jetons faits de lettres et d'apostrophes, ponctuation retirée, identifiants écartés. */
    private static List<String> mots(String texte) {
        List<String> mots = new ArrayList<>();
        for (String jeton : ESPACES.split(texte)) {
            String mot = PONCTUATION_AUTOUR.matcher(jeton).replaceAll("");
            if (MOT.matcher(mot).matches()) {
                mots.add(mot);
            }
        }
        return mots;
    }

    private static boolean elide(String mot) {
        int apostrophe = mot.indexOf('\'');
        return apostrophe > 0 && apostrophe < mot.length() - 1 && ELISIONS.contains(mot.substring(0, apostrophe + 1));
    }
}
