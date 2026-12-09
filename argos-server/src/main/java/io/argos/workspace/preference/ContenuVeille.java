package io.argos.workspace.preference;

import java.util.Locale;
import java.util.Optional;

/**
 * Contenu des éléments de veille que l'utilisateur peut choisir (IAG-06) : les faits de la source seuls, ou les faits avec
 * un résumé en français produit par l'IA. Les valeurs sont celles de la colonne {@code contenu_veille} (contrainte
 * {@code workspace_preference_contenu_ck}). Le choix n'accorde aucun droit : il décide seulement si un résumé est lu et
 * demandé pour le compte.
 */
public enum ContenuVeille {
    FAITS,
    FAITS_ET_RESUME;

    /** Contenu d'un utilisateur qui n'a rien choisi : aucun résumé, aucun appel au modèle (IAG-06-S4). */
    public static final ContenuVeille PAR_DEFAUT = FAITS;

    /** Contenu désigné par le texte (casse et blancs de bord indifférents), vide si le texte n'en désigne aucun. */
    public static Optional<ContenuVeille> reconnu(String texte) {
        if (texte == null) {
            return Optional.empty();
        }
        String normalise = texte.strip().toUpperCase(Locale.ROOT);
        for (ContenuVeille contenu : values()) {
            if (contenu.name().equals(normalise)) {
                return Optional.of(contenu);
            }
        }
        return Optional.empty();
    }
}
