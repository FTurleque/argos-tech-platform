package io.argos.entites;

import java.util.Arrays;
import java.util.Optional;

/**
 * Sources d'identifiant d'une entité (ENT-01-S3) : les sources ouvertes de TMDB et de MusicBrainz, chacune pour un type
 * d'entité, et les fiches locales de l'exploitant (univers, médias).
 */
public enum SourceEntite {
    TMDB_PERSONNE("tmdb-personne", TypeEntite.PERSONNE),
    TMDB_FILM("tmdb-film", TypeEntite.FILM),
    TMDB_COLLECTION("tmdb-collection", TypeEntite.COLLECTION),
    TMDB_SERIE("tmdb-serie", TypeEntite.SERIE),
    TMDB_SOCIETE("tmdb-societe", TypeEntite.SOCIETE),
    TMDB_FOURNISSEUR("tmdb-fournisseur", TypeEntite.PLATEFORME),
    MB_ARTISTE("mb-artiste", TypeEntite.ARTISTE),
    MB_LABEL("mb-label", TypeEntite.LABEL),
    UNIVERS("univers", TypeEntite.UNIVERS),
    MEDIA("media", TypeEntite.MEDIA);

    private final String code;
    private final TypeEntite type;

    SourceEntite(String code, TypeEntite type) {
        this.code = code;
        this.type = type;
    }

    /** Code de la source, partie gauche d'un identifiant {@code <source>:<identifiant>}. */
    public String code() {
        return code;
    }

    /** Type des entités que cette source désigne. */
    public TypeEntite type() {
        return type;
    }

    /** Vrai pour une fiche locale de l'exploitant, dont l'identifiant est un nom en minuscules et tirets. */
    boolean locale() {
        return this == UNIVERS || this == MEDIA;
    }

    /** Vrai pour une source de MusicBrainz, dont l'identifiant est un MBID (UUID en minuscules). */
    public boolean musicale() {
        return this == MB_ARTISTE || this == MB_LABEL;
    }

    /** Source de ce code, vide si aucune ne le porte. */
    static Optional<SourceEntite> depuis(String code) {
        return Arrays.stream(values()).filter(source -> source.code.equals(code)).findFirst();
    }
}
