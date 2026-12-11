package io.argos.aigateway;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Contrôle déterministe de la langue d'un texte produit par un modèle (IAG-08) : toutes les consignes exigent le
 * français.
 *
 * <p>{@link #nonAnglais} s'applique à tout champ texte : il rejette une lettre d'une écriture autre que latine (chinois,
 * cyrillique, arabe…), citée ou non, sans seuil, puis un texte rédigé pour l'essentiel en anglais (au moins
 * {@value #MOTS_ANGLAIS_MIN} marqueurs anglais et plus de marqueurs anglais que français). Les lettres grecques, qui
 * notent des unités et des grandeurs (µs, Ω), sont admises.
 *
 * <p>{@link #francais} s'applique aux résumés : il ajoute à {@link #nonAnglais} l'exigence d'au moins
 * {@value #MOTS_FRANCAIS_MIN} marqueur français, hors passages cités, dans un texte d'au moins {@value #MOTS_MIN_POUR_JUGER}
 * mots (passages cités compris).
 *
 * <p>Les marqueurs sont des mots outils et des verbes courants propres à une seule des deux langues, et les formes
 * élidées françaises ; ils se comptent hors des passages cités entre guillemets français, guillemets anglais
 * typographiques, guillemets droits ou accents graves (un titre ou un nom d'option repris de la source), et hors des
 * identifiants qui mêlent lettres et autres signes ({@code is-glob}, {@code path-to-regexp}).
 *
 * <p>C'est une heuristique : elle laisse passer un texte de moins de {@value #MOTS_MIN_POUR_JUGER} mots et de moins de
 * {@value #MOTS_ANGLAIS_MIN} marqueurs anglais, ne distingue pas le français d'une autre langue à l'alphabet latin et
 * ne juge ni la qualité de la traduction ni la fidélité du texte à sa source.
 */
final class LangueSortie {

    /** Nombre minimal de marqueurs anglais pour qu'un texte puisse être jugé anglais. */
    static final int MOTS_ANGLAIS_MIN = 3;
    /** Nombre de mots à partir duquel un texte doit compter assez de marqueurs français. */
    static final int MOTS_MIN_POUR_JUGER = 8;
    /** Nombre minimal de marqueurs français d'un résumé d'au moins {@value #MOTS_MIN_POUR_JUGER} mots. */
    static final int MOTS_FRANCAIS_MIN = 1;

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
            "leurs", "mais", "donc", "lors", "depuis", "selon", "aucun", "aucune", "afin", "doit", "peuvent", "où", "avant",
            "après", "contre", "entre", "chez", "comme", "ainsi", "lorsque", "quand", "alors", "aussi", "très", "sera",
            "tous", "toutes", "toute", "nos", "vos", "nous", "vous", "même");

    /** Préfixes élidés français : « l'avis », « d'un », « qu'il », « n'est », « s'applique ». */
    private static final Set<String> ELISIONS = Set.of("l'", "d'", "qu'", "n'", "s'", "c'", "j'", "m'", "jusqu'",
            "lorsqu'", "puisqu'");

    /** Écritures qui ne font pas rejeter une lettre : latine, signes communs et combinants, grecque (unités, grandeurs). */
    private static final Set<Character.UnicodeScript> ECRITURES_ADMISES = Set.of(Character.UnicodeScript.LATIN,
            Character.UnicodeScript.COMMON, Character.UnicodeScript.INHERITED, Character.UnicodeScript.GREEK);

    private LangueSortie() {
    }

    /** Vrai si le texte est un résumé en alphabet latin et, pour l'essentiel, en français. */
    static boolean francais(String texte) {
        if (contientEcritureEtrangere(texte)) {
            return false;
        }
        Comptes comptes = compter(texte);
        return !(comptes.mots() >= MOTS_MIN_POUR_JUGER && comptes.francais() < MOTS_FRANCAIS_MIN)
                && !comptes.predominanceAnglaise();
    }

    /** Vrai si le texte est en alphabet latin et n'est pas, pour l'essentiel, rédigé en anglais. */
    static boolean nonAnglais(String texte) {
        return !contientEcritureEtrangere(texte) && !compter(texte).predominanceAnglaise();
    }

    /** Nombre de mots du texte, passages cités compris, et de marqueurs de chaque langue, passages cités exclus. */
    private record Comptes(int mots, int anglais, int francais) {

        boolean predominanceAnglaise() {
            return anglais >= MOTS_ANGLAIS_MIN && anglais > francais;
        }
    }

    private static Comptes compter(String texte) {
        String minuscules = texte.toLowerCase(Locale.ROOT).replace('’', '\'');
        int anglais = 0;
        int francais = 0;
        for (String mot : mots(CITATIONS.matcher(minuscules).replaceAll(" "))) {
            if (MOTS_ANGLAIS.contains(mot)) {
                anglais++;
            } else if (MOTS_FRANCAIS.contains(mot) || elide(mot)) {
                francais++;
            }
        }
        return new Comptes(mots(minuscules).size(), anglais, francais);
    }

    private static boolean contientEcritureEtrangere(String texte) {
        return texte.codePoints().anyMatch(LangueSortie::lettreHorsAlphabetLatin);
    }

    /** Vrai pour une lettre d'une écriture non admise ; les signes communs (ª, º) et les lettres grecques ne comptent pas. */
    private static boolean lettreHorsAlphabetLatin(int pointDeCode) {
        if (!Character.isLetter(pointDeCode)) {
            return false;
        }
        Character.UnicodeScript ecriture = Character.UnicodeScript.of(pointDeCode);
        return !ECRITURES_ADMISES.contains(ecriture);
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
