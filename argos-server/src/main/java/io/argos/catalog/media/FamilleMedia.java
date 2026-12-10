package io.argos.catalog.media;

import com.fasterxml.jackson.annotation.JsonValue;

/**
 * Famille d'un média spécialisé : elle range les articles d'un média suivi dans un thème de la page « Actualités »
 * (décision du porteur F-Q60).
 */
public enum FamilleMedia {

    /** Cinéma et séries : thème « Cinéma et séries ». */
    CINEMA("cinema"),

    /** Musique : thème « Musique ». */
    MUSIQUE("musique");

    private final String valeur;

    FamilleMedia(String valeur) {
        this.valeur = valeur;
    }

    /** Valeur du champ {@code famille} d'une fiche. */
    @JsonValue
    public String valeur() {
        return valeur;
    }
}
