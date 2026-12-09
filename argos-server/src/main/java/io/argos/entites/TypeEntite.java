package io.argos.entites;

/** Nature d'une entité suivie ; la source de son identifiant la détermine ({@link SourceEntite#type()}). */
public enum TypeEntite {
    PERSONNE, FILM, COLLECTION, SERIE, SOCIETE, PLATEFORME, UNIVERS, MEDIA, ARTISTE, LABEL;

    /** Vrai pour un artiste ou un label de MusicBrainz, dont les événements sont des parutions. */
    public boolean musical() {
        return this == ARTISTE || this == LABEL;
    }
}
