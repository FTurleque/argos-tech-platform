package io.argos.workspace.preference;

import java.util.Optional;

/**
 * Thème d'affichage que l'utilisateur peut choisir (AFF-12) : celui du système, clair ou sombre. Les valeurs sont celles de
 * la colonne {@code theme} (contrainte {@code workspace_preference_theme_ck}). Le choix n'accorde aucun droit : il décide
 * seulement des couleurs du cadre et de la mise en page, sur le portail web comme sur le desktop.
 */
public enum ThemeAffichage {
    SYSTEME,
    CLAIR,
    SOMBRE;

    /** Thème d'un utilisateur qui n'a rien choisi : celui de son système. */
    public static final ThemeAffichage PAR_DEFAUT = SYSTEME;

    /** Thème désigné exactement par le texte, vide si le texte n'en désigne aucun (AFF-12-S5 : jamais deviné). */
    public static Optional<ThemeAffichage> reconnu(String texte) {
        if (texte == null) {
            return Optional.empty();
        }
        for (ThemeAffichage theme : values()) {
            if (theme.name().equals(texte)) {
                return Optional.of(theme);
            }
        }
        return Optional.empty();
    }
}
