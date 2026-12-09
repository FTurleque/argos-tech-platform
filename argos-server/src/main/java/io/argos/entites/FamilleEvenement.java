package io.argos.entites;

import java.util.EnumSet;
import java.util.Set;

/**
 * Type d'événement qu'un utilisateur coche en suivant une entité (ENT-03, ABO-11). Les événements datés du cinéma
 * ({@code entite_evenement} de type {@code SORTIE}) relèvent de {@link #SORTIES} ; les articles rattachés, de
 * {@link #ACTUALITES}. Pour la musique : les nouveaux groupes de parutions ({@link #PARUTIONS}), les nouvelles éditions d'un
 * groupe connu ({@link #REEDITIONS}, ou un format choisi) et les participations et crédits ({@link #PARTICIPATIONS}).
 * Chaque type d'entité propose ses propres types d'événements.
 */
public enum FamilleEvenement {
    ACTUALITES, BANDES_ANNONCES, SORTIES, PARUTIONS, REEDITIONS, PARTICIPATIONS;

    private static final Set<FamilleEvenement> CINEMA = EnumSet.of(ACTUALITES, BANDES_ANNONCES, SORTIES);
    private static final Set<FamilleEvenement> ARTISTE = EnumSet.of(ACTUALITES, PARUTIONS, REEDITIONS, PARTICIPATIONS);
    private static final Set<FamilleEvenement> LABEL = EnumSet.of(ACTUALITES, PARUTIONS, REEDITIONS);
    private static final Set<FamilleEvenement> MUSIQUE_PAR_DEFAUT = EnumSet.of(ACTUALITES, PARUTIONS);

    /** Types d'événements proposés pour un type d'entité. */
    public static Set<FamilleEvenement> proposees(TypeEntite type) {
        return switch (type) {
            case ARTISTE -> EnumSet.copyOf(ARTISTE);
            case LABEL -> EnumSet.copyOf(LABEL);
            case PERSONNE, FILM, COLLECTION, SERIE, SOCIETE, PLATEFORME, UNIVERS, MEDIA -> EnumSet.copyOf(CINEMA);
        };
    }

    /**
     * Types d'événements cochés quand l'utilisateur n'en choisit pas : tous ceux du cinéma (ENT-03-S4) ; pour la musique,
     * les actualités et les parutions seulement, les rééditions, les formats et les participations étant décochés (ENT-14,
     * ENT-15).
     */
    public static Set<FamilleEvenement> parDefaut(TypeEntite type) {
        return type.musical() ? EnumSet.copyOf(MUSIQUE_PAR_DEFAUT) : proposees(type);
    }
}
