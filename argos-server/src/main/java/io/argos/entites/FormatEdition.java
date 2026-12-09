package io.argos.entites;

/**
 * Format d'une édition qu'un utilisateur peut suivre en suivant un artiste ou un label (ENT-14) : une nouvelle édition d'un
 * groupe de parutions connu, dans l'un des formats choisis, lui est restituée. Les autres supports de MusicBrainz ne se
 * choisissent pas ; ils ne sont restitués qu'avec les rééditions.
 */
public enum FormatEdition {
    VINYLE, CD, CASSETTE, NUMERIQUE
}
