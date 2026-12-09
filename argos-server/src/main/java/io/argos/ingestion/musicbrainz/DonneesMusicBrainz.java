package io.argos.ingestion.musicbrainz;

import java.util.List;

/**
 * Ce que le client MusicBrainz rend : des données externes non fiables, déjà bornées et nettoyées par
 * {@link LecteurMusicBrainz} (texte brut, au plus {@value #TEXTE_MAX} caractères, identifiants au format MBID, listes
 * bornées). Les données de base de MusicBrainz sont sous licence CC0.
 */
public final class DonneesMusicBrainz {

    /** Longueur maximale d'un texte lu. */
    public static final int TEXTE_MAX = 200;

    private DonneesMusicBrainz() {
    }

    /** Ce que MusicBrainz appelle artiste ou label dans les recherches et les consultations. */
    public enum Genre {
        ARTISTE("artist"), LABEL("label");

        private final String chemin;

        Genre(String chemin) {
            this.chemin = chemin;
        }

        /** Segment d'adresse de la ressource. */
        public String chemin() {
            return chemin;
        }
    }

    /**
     * Artiste ou label trouvé par une recherche ; l'indice de désambiguïsation se compose de ces champs.
     *
     * @param type             type de MusicBrainz (Person, Group, Orchestra…), vide s'il manque
     * @param pays             code pays ISO 3166-1 alpha-2, vide s'il manque
     * @param debut            année de début d'activité, vide si elle manque
     * @param fin              année de fin d'activité, vide si elle manque
     * @param desambiguisation mention de désambiguïsation de MusicBrainz, vide s'il n'y en a pas
     */
    public record Resultat(String mbid, String nom, String type, String pays, String debut, String fin,
            String desambiguisation) {
    }

    /**
     * Identité courante d'un artiste ou d'un label : l'identifiant que MusicBrainz tient aujourd'hui (celui d'une entité
     * fusionnée redirige vers l'entité qui l'a absorbée), son nom et ses autres noms.
     *
     * @param redirige vrai si l'identifiant demandé a été fusionné dans {@code mbid}
     */
    public record Identite(String mbid, String nom, List<String> alias, boolean redirige) {
    }

    /**
     * Groupe de parutions, ce qu'un auditeur appelle un album, un EP ou un single.
     *
     * @param type     {@code ALBUM}, {@code EP} ou {@code SINGLE} ; {@code null} pour un autre type de MusicBrainz
     * @param date     première date de parution, à la précision de MusicBrainz ({@code AAAA}, {@code AAAA-MM} ou
     *                 {@code AAAA-MM-JJ}), vide si elle manque
     * @param artistes identifiants des artistes du crédit, dans l'ordre du crédit : le premier est l'artiste principal
     */
    public record Groupe(String mbid, String titre, String type, String date, List<String> artistes) {
    }

    /**
     * Édition d'un groupe de parutions : un pressage, un format, un pays.
     *
     * @param format  {@code VINYLE}, {@code CD}, {@code CASSETTE}, {@code NUMERIQUE} ou {@code AUTRE}
     * @param pays    code pays ISO 3166-1 alpha-2 ou code de zone de MusicBrainz ({@code XW} monde, {@code XE} Europe), vide
     *                s'il manque
     * @param labels  noms des labels de l'édition
     * @param labelsMbid identifiants des labels de l'édition
     */
    public record Edition(String mbid, String titre, String date, String pays, String format, List<String> labels,
            List<String> labelsMbid, Groupe groupe) {
    }

    /** Tranche d'un parcours paginé : éléments lus, position et nombre total annoncé par MusicBrainz. */
    public record Tranche<T>(List<T> elements, int decalage, int total) {
    }

    /**
     * Crédit d'un artiste sur une édition.
     *
     * @param role {@code PRODUCTION}, {@code COMPOSITION} ou {@code ARRANGEMENT}
     */
    public record Credit(String role, String edition) {
    }

    /**
     * Label rattaché à un label par une relation de propriété.
     *
     * @param debut début de la relation, jamais vide : une relation sans date de début n'est pas retenue
     * @param fin   fin de la relation, vide si elle court encore
     */
    public record SousLabel(String mbid, String nom, String debut, String fin) {
    }
}
