package io.argos.signal.web;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

import io.argos.commun.DonneeInvalide;

/**
 * Noms de thème des sources web (WEB-08) et du menu d'« Actualités » (PRF-13) : nettoyage, validation à l'écriture,
 * normalisation à la lecture et noms réservés ({@link #SANS_THEME} et le thème des baromètres de l'emploi).
 */
public final class NomsDeTheme {

    /** Longueur maximale du nom d'un thème, en caractères (décision du porteur du 2026-12-08, question Q-3). */
    public static final int LONGUEUR_MAX = 40;

    /**
     * Entrée du menu d'« Actualités » et valeur du filtre qui désignent les actualités des sources sans thème (PRF-13-S5) :
     * nom réservé, refusé à une source, et qui vaut l'absence de thème (décision du porteur du 2026-12-09).
     */
    public static final String SANS_THEME = "Sans thème";

    /**
     * Thème que la page « Actualités » réserve aux baromètres de l'emploi (EMP-01-S2, décision du porteur du projet du
     * 2026-12-09) : une source web rangée sous ce nom y serait masquée.
     */
    private static final String THEME_RESERVE_EMPLOI = "emploi";

    private static final Pattern BLANCS_DE_BORD = Pattern.compile("^[\\p{Z}\\p{Cf}\\s]+|[\\p{Z}\\p{Cf}\\s]+$");
    private static final Pattern CARACTERES_DE_FORMAT = Pattern.compile("\\p{Cf}");
    private static final Pattern BLANCS_INTERIEURS = Pattern.compile("[\\p{Z}\\s]+");
    private static final String SANS_THEME_CANONIQUE = canonique(SANS_THEME);

    private NomsDeTheme() {
    }

    /**
     * Thème demandé en lecture, normalisé comme à l'écriture ({@link #valide}) pour retrouver le thème rangé ; nul (aucun
     * filtre) s'il est absent ou ne contient que des blancs.
     */
    public static String demande(String theme) {
        String nom = theme == null ? "" : sansBlancsDeBord(theme);
        return nom.isEmpty() ? null : nom;
    }

    /**
     * Vrai si le thème, demandé ou rangé, se confond avec le nom réservé {@link #SANS_THEME} : la comparaison est celle du
     * refus à l'écriture (casse, forme Unicode, caractères de largeur nulle, blancs entre les mots), pour qu'un filtre et
     * un thème rangé qui s'affichent « Sans thème » désignent les actualités des sources sans thème.
     */
    public static boolean estSansTheme(String theme) {
        return theme != null && seConfondAvecSansTheme(theme);
    }

    /**
     * Vrai si le nom se confond à l'œil avec {@link #SANS_THEME} : sans égard à la casse, à la forme Unicode (lettre
     * accentuée composée ou non), aux caractères de largeur nulle ni à la nature et au nombre des blancs entre les mots.
     */
    private static boolean seConfondAvecSansTheme(String nom) {
        return canonique(nom).equals(SANS_THEME_CANONIQUE);
    }

    /**
     * Nom de thème nettoyé de ses blancs de bord (espaces, espaces insécables, caractères de largeur nulle). Un nom
     * vide, de plus de {@value #LONGUEUR_MAX} caractères, qui contient un caractère de contrôle (retour à la ligne,
     * tabulation, caractère nul), ou qui se confond avec le nom réservé {@link #SANS_THEME} ou avec le thème réservé aux
     * baromètres de l'emploi (même comparaison : casse, forme Unicode, caractères de largeur nulle, blancs) est refusé.
     */
    static String valide(String theme) {
        String nom = sansBlancsDeBord(theme);
        if (nom.isEmpty()) {
            throw refus("Le thème ne doit pas être vide.");
        }
        if (nom.codePointCount(0, nom.length()) > LONGUEUR_MAX) {
            throw refus("Le thème ne doit pas dépasser " + LONGUEUR_MAX + " caractères.");
        }
        if (nom.codePoints().anyMatch(Character::isISOControl)) {
            throw refus("Le thème ne doit contenir aucun caractère de contrôle.");
        }
        if (seConfondAvecSansTheme(nom)) {
            throw refus("« " + SANS_THEME + " » est réservé aux sources sans thème : retirez le thème de la source.");
        }
        if (THEME_RESERVE_EMPLOI.equals(canonique(nom))) {
            throw refus("Le thème « " + nom + " » est réservé aux baromètres de l'emploi : choisissez un autre nom.");
        }
        return nom;
    }

    private static String sansBlancsDeBord(String theme) {
        return BLANCS_DE_BORD.matcher(theme).replaceAll("");
    }

    private static String canonique(String theme) {
        String compose = Normalizer.normalize(sansBlancsDeBord(theme), Normalizer.Form.NFC);
        String sansFormat = CARACTERES_DE_FORMAT.matcher(compose).replaceAll("");
        return BLANCS_INTERIEURS.matcher(sansFormat).replaceAll(" ").strip().toLowerCase(Locale.ROOT);
    }

    private static DonneeInvalide refus(String message) {
        return new DonneeInvalide("DONNEE_INVALIDE", message, "theme");
    }
}
