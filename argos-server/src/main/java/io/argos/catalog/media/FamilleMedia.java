package io.argos.catalog.media;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Famille d'un média spécialisé : elle range les articles d'un média suivi dans un thème de la page « Actualités »
 * (décision du porteur F-Q60). Valeur du champ {@code famille} d'une fiche, en minuscules.
 */
public enum FamilleMedia {

    /** Cinéma et séries : thème « Cinéma et séries ». */
    @JsonProperty("cinema")
    CINEMA,

    /** Musique : thème « Musique ». */
    @JsonProperty("musique")
    MUSIQUE
}
