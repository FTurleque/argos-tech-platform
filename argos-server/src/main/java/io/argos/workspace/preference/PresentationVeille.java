package io.argos.workspace.preference;

import java.util.Locale;
import java.util.Optional;

/**
 * Présentation de « Ma veille » que l'utilisateur peut choisir (PRF-14) : par date, ou par priorité. Les valeurs sont celles
 * de la colonne {@code presentation_veille} (contrainte {@code workspace_preference_presentation_ck}).
 */
public enum PresentationVeille {
    DATE,
    PRIORITE;

    /** Présentation d'un utilisateur qui n'a rien choisi. */
    public static final PresentationVeille PAR_DEFAUT = DATE;

    /** Présentation désignée par le texte (casse et blancs de bord indifférents), vide si le texte n'en désigne aucune. */
    public static Optional<PresentationVeille> reconnue(String texte) {
        if (texte == null) {
            return Optional.empty();
        }
        String normalise = texte.strip().toUpperCase(Locale.ROOT);
        for (PresentationVeille presentation : values()) {
            if (presentation.name().equals(normalise)) {
                return Optional.of(presentation);
            }
        }
        return Optional.empty();
    }
}
