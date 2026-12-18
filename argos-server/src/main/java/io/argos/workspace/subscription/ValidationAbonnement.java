package io.argos.workspace.subscription;

import static io.argos.workspace.subscription.ValeursAbonnement.FILTRE_BAROMETRE;
import static io.argos.workspace.subscription.ValeursAbonnement.FILTRE_ENTITE;
import static io.argos.workspace.subscription.ValeursAbonnement.FILTRE_GRAVITE;
import static io.argos.workspace.subscription.ValeursAbonnement.FILTRE_SUJET;
import static io.argos.workspace.subscription.ValeursAbonnement.PORTEE_EQUIPE;
import static io.argos.workspace.subscription.ValeursAbonnement.PORTEE_PERSONNELLE;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Validation des demandes d'abonnement et contrôle de leurs filtres (ABO-02, ABO-10 à ABO-12), sans état : chaque méthode
 * lit la demande et les ports de contrôle qu'on lui donne, et refuse par {@link SubscriptionRejectedException}.
 */
final class ValidationAbonnement {

    private static final String ATTRIBUT_PROFIL = "profil";

    /** Demande validée et normalisée : portée, filtres, canal et fréquence en majuscules. */
    record Validated(String scope, List<SubscriptionRequest.Filter> filters, String channel, String frequency) {
    }

    private ValidationAbonnement() {
    }

    /** Contrôle des attributs obligatoires, dans l'ordre de la spec (ABO-02). */
    static Validated validate(SubscriptionRequest request) {
        String scope = portee(request);
        validerProprietaire(scope, request);
        List<SubscriptionRequest.Filter> filters = filtres(request.filters());
        if (blank(request.channel())) {
            throw new SubscriptionRejectedException("channel", "attribut manquant : canal");
        }
        if (blank(request.frequency())) {
            throw new SubscriptionRejectedException("frequency", "attribut manquant : fréquence");
        }
        if (request.mandatory() == null) {
            throw new SubscriptionRejectedException("mandatory", "attribut manquant : caractère obligatoire ou facultatif");
        }
        validerProfil(scope, request.profil());
        return new Validated(scope, filters, request.channel().strip().toUpperCase(Locale.ROOT),
                request.frequency().strip().toUpperCase(Locale.ROOT));
    }

    /** Valeur du filtre d'une demande personnelle dont l'unique filtre est de ce type ; vide pour toute autre demande. */
    static Optional<String> filtreSeul(Validated validated, String type) {
        if (!PORTEE_PERSONNELLE.equals(validated.scope()) || validated.filters().size() != 1
                || !type.equals(validated.filters().get(0).type())) {
            return Optional.empty();
        }
        return Optional.of(validated.filters().get(0).value());
    }

    /** Refuse un filtre {@code SUJET} dont le sujet n'est pas publié au catalogue (ABO-10-S2). */
    static void verifierSujets(List<SubscriptionRequest.Filter> filtres, SujetsConnus catalogue) {
        for (SubscriptionRequest.Filter filtre : filtres) {
            if (FILTRE_SUJET.equals(filtre.type()) && !catalogue.connu(filtre.value())) {
                throw new SubscriptionRejectedException("filters", "sujet inconnu : " + filtre.value());
            }
        }
    }

    /**
     * Refuse un filtre {@code ENTITE} dans un abonnement d'équipe (ABO-11-S2), puis tout filtre {@code ENTITE} que le
     * contrôle des entités juge mal formé ou aux options inacceptables (ABO-11-S3).
     */
    static void verifierEntites(String scope, List<SubscriptionRequest.Filter> filtres, ControleEntites controle) {
        for (SubscriptionRequest.Filter filtre : filtresPersonnels(scope, filtres, FILTRE_ENTITE)) {
            controle.refus(filtre).ifPresent(refus -> {
                throw new SubscriptionRejectedException("filters", "filtre ENTITE : " + refus);
            });
        }
    }

    /**
     * Refuse un filtre {@code BAROMETRE} dans un abonnement d'équipe (ABO-12-S2) ou combiné à un autre filtre, puis tout
     * filtre que le contrôle des baromètres juge mal formé, de métier ou de territoire inconnu (ABO-12-S1, S4, EMP-03-S2).
     */
    static void verifierBarometres(String scope, List<SubscriptionRequest.Filter> filtres, ControleBarometres controle) {
        for (SubscriptionRequest.Filter filtre : filtresPersonnels(scope, filtres, FILTRE_BAROMETRE)) {
            if (filtres.size() != 1) {
                throw new SubscriptionRejectedException("filters", "le filtre BAROMETRE est l'unique filtre de l'abonnement");
            }
            controle.refus(filtre).ifPresent(refus -> {
                throw new SubscriptionRejectedException("filters", "filtre BAROMETRE : " + refus);
            });
        }
    }

    /** Filtres du type donné ; refusés dans un abonnement d'équipe, ce type étant réservé aux abonnements personnels. */
    private static List<SubscriptionRequest.Filter> filtresPersonnels(String scope, List<SubscriptionRequest.Filter> filtres,
            String type) {
        List<SubscriptionRequest.Filter> retenus = filtres.stream().filter(filtre -> type.equals(filtre.type())).toList();
        if (!retenus.isEmpty() && PORTEE_EQUIPE.equals(scope)) {
            throw new SubscriptionRejectedException("filters", "le filtre " + type + " est réservé aux abonnements personnels");
        }
        return retenus;
    }

    /** Portée normalisée de la demande : {@code TEAM} ou {@code PERSONAL}. */
    private static String portee(SubscriptionRequest request) {
        if (request == null) {
            throw new SubscriptionRejectedException("scope", "demande vide : portée manquante");
        }
        if (blank(request.scope())) {
            throw new SubscriptionRejectedException("scope", "attribut manquant : portée (scope)");
        }
        String scope = request.scope().strip().toUpperCase(Locale.ROOT);
        if (!scope.equals(PORTEE_EQUIPE) && !scope.equals(PORTEE_PERSONNELLE)) {
            throw new SubscriptionRejectedException("scope", "portée invalide : TEAM ou PERSONAL attendu");
        }
        return scope;
    }

    /** Un abonnement d'équipe a une équipe et aucun utilisateur propriétaires ; un abonnement personnel, l'inverse. */
    private static void validerProprietaire(String scope, SubscriptionRequest request) {
        boolean equipe = scope.equals(PORTEE_EQUIPE);
        if (equipe && request.espaceProprietaireId() == null) {
            throw new SubscriptionRejectedException("ownerWorkspaceId", "attribut manquant : équipe propriétaire");
        }
        if (equipe && request.ownerUserId() != null) {
            throw new SubscriptionRejectedException("ownerUserId", "un abonnement TEAM n'a pas d'utilisateur propriétaire");
        }
        if (!equipe && request.ownerUserId() == null) {
            throw new SubscriptionRejectedException("ownerUserId", "attribut manquant : utilisateur propriétaire");
        }
        if (!equipe && request.espaceProprietaireId() != null) {
            throw new SubscriptionRejectedException("ownerWorkspaceId", "un abonnement PERSONAL n'a pas d'équipe propriétaire");
        }
    }

    /** Un abonnement personnel est rattaché à un profil, un abonnement d'équipe à aucun (ABO-14). */
    private static void validerProfil(String scope, String profil) {
        if (scope.equals(PORTEE_PERSONNELLE) && blank(profil)) {
            throw new SubscriptionRejectedException(ATTRIBUT_PROFIL, "attribut manquant : profil de veille");
        }
        if (scope.equals(PORTEE_EQUIPE) && profil != null) {
            throw new SubscriptionRejectedException(ATTRIBUT_PROFIL, "un abonnement TEAM n'est rattaché à aucun profil");
        }
    }

    /** Filtres validés et normalisés ; au moins un filtre est exigé. */
    private static List<SubscriptionRequest.Filter> filtres(List<SubscriptionRequest.Filter> recus) {
        if (recus == null || recus.isEmpty()) {
            throw new SubscriptionRejectedException("filters", "attribut manquant : filtres");
        }
        return recus.stream().map(ValidationAbonnement::filtre).toList();
    }

    /** Filtre complet, de type connu, gravité reconnue pour un filtre {@code SEVERITY}. */
    private static SubscriptionRequest.Filter filtre(SubscriptionRequest.Filter filter) {
        if (filter == null || blank(filter.type()) || blank(filter.value())) {
            throw new SubscriptionRejectedException("filters", "filtre incomplet : type et valeur attendus");
        }
        String type = filter.type().strip().toUpperCase(Locale.ROOT);
        if (TypeCritere.lire(type).isEmpty()) {
            throw new SubscriptionRejectedException("filters", "type de filtre inconnu : " + filter.type());
        }
        String value = filter.value().strip();
        if (type.equals(FILTRE_GRAVITE)) {
            value = value.toUpperCase(Locale.ROOT);
            if (!SubscriptionService.SEVERITIES.contains(value)) {
                throw new SubscriptionRejectedException("filters", "gravité inconnue : " + filter.value());
            }
        }
        if (filter.options() != null && !type.equals(FILTRE_ENTITE)) {
            throw new SubscriptionRejectedException("filters", "options réservées au filtre ENTITE : " + type);
        }
        return new SubscriptionRequest.Filter(type, value, filter.options());
    }

    private static boolean blank(String value) {
        return value == null || value.isBlank();
    }
}
