package io.argos.workspace.subscription;

import java.util.List;
import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * Demande de création d'un abonnement de veille (ABO-01, ABO-02). Le propriétaire est un espace
 * d'équipe pour la portée {@code TEAM}, un utilisateur pour la portée {@code PERSONAL}.
 */
public record SubscriptionRequest(String scope, UUID espaceProprietaireId, UUID ownerUserId, List<Filter> filters,
        String channel, String frequency, Boolean mandatory) {

    /**
     * Critère de veille. Types : TECHNOLOGY, PACKAGE, VENDOR, THEME, DOMAIN, SOURCE, PROJECT, SEVERITY, SUJET, ENTITE, BAROMETRE.
     * Un critère désigne ce qui intéresse l'utilisateur, jamais ce qu'il a le droit de voir (ABO-05).
     *
     * @param options choix de suivi d'un filtre {@code ENTITE} (ABO-11) ; absent pour tout autre type
     */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Filter(String type, String value, Options options) {

        /** Type du critère d'un sujet suivi. */
        public static final String SUJET = "SUJET";

        /** Type du critère d'une entité suivie. */
        public static final String ENTITE = "ENTITE";

        /** Type du critère d'un baromètre suivi. */
        public static final String BAROMETRE = "BAROMETRE";

        /** Critère sans option. */
        public Filter(String type, String value) {
            this(type, value, null);
        }
    }

    /**
     * Options d'un suivi d'entité (ABO-11) ; une option absente prend sa valeur par défaut à la restitution.
     *
     * @param evenements types d'événements retenus
     * @param territoire code pays ISO 3166-1 alpha-2
     * @param fonctions  fonctions retenues d'une personne
     * @param formats    formats d'édition suivis d'un artiste ou d'un label ; absent pour les autres entités
     */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Options(List<String> evenements, String territoire, List<String> fonctions, List<String> formats) {
    }
}
