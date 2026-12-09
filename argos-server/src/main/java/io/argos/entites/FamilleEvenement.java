package io.argos.entites;

/**
 * Type d'événement qu'un utilisateur coche en suivant une entité (ENT-03, ABO-11). Les événements datés du socle
 * ({@code entite_evenement}) relèvent de {@link #SORTIES} ; les articles rattachés, de {@link #ACTUALITES}.
 */
public enum FamilleEvenement {
    ACTUALITES, BANDES_ANNONCES, SORTIES
}
