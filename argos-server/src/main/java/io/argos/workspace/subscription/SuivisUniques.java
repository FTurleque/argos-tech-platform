package io.argos.workspace.subscription;

import static io.argos.workspace.subscription.ValeursAbonnement.FILTRE_BAROMETRE;
import static io.argos.workspace.subscription.ValeursAbonnement.FILTRE_SUJET;
import static io.argos.workspace.subscription.ValidationAbonnement.filtreSeul;
import static io.argos.workspace.subscription.ValidationAbonnement.validate;
import static io.argos.workspace.subscription.ValidationAbonnement.verifierBarometres;
import static io.argos.workspace.subscription.ValidationAbonnement.verifierEntites;
import static io.argos.workspace.subscription.ValidationAbonnement.verifierSujets;

import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;

import io.argos.commun.Jdbc;
import io.argos.workspace.subscription.SubscriptionService.Subscription;
import io.argos.workspace.subscription.SubscriptionService.Suivi;
import io.argos.workspace.subscription.ValidationAbonnement.Validated;

/**
 * Suivis uniques d'un sujet, d'une entité ou d'un baromètre : abonnement personnel dont c'est l'unique filtre, créé une
 * seule fois par propriétaire et par valeur (INV-2). Les lectures de l'existant se font sous un verrou consultatif de la
 * transaction de l'appelant, tenu jusqu'à sa fin.
 */
@Singleton
class SuivisUniques {

    /** Suivi d'un sujet ou d'une entité : aucun plafond, la création suit la lecture de l'existant. */
    private static final Runnable SANS_CONTROLE_AVANT_CREATION = () -> {
        // Aucun contrôle : seul le suivi d'un baromètre a un plafond (EMP-03-S5).
    };

    /** Suivi d'une seule valeur par un abonnement personnel dont c'est l'unique filtre : type et nom du suivi. */
    private enum SuiviUnique {
        SUJET(TypeCritere.SUJET, "le suivi d'un sujet"),
        ENTITE(TypeCritere.ENTITE, "le suivi d'une entité"),
        BAROMETRE(TypeCritere.BAROMETRE, "le suivi d'un baromètre");

        private final String type;
        private final String nom;

        SuiviUnique(TypeCritere type, String nom) {
            this.type = type.name();
            this.nom = nom;
        }
    }

    @Inject
    StockageAbonnements stockage;

    @Inject
    SujetsConnus sujetsConnus;

    @Inject
    ControleEntites controleEntites;

    @Inject
    ControleBarometres controleBarometres;

    /**
     * Valide puis enregistre la demande ; un abonnement personnel dont l'unique filtre est un sujet ou un baromètre est
     * un suivi unique, refusé s'il existe déjà (INV-2).
     */
    Subscription creer(SubscriptionRequest request, UUID accountId) {
        Validated validated = validate(request);
        verifierSujets(validated.filters(), sujetsConnus);
        verifierEntites(validated.scope(), validated.filters(), controleEntites);
        verifierBarometres(validated.scope(), validated.filters(), controleBarometres);
        Optional<String> sujet = sujetSeul(validated);
        if (sujet.isPresent()) {
            Suivi suivi = suivreSujet(request, accountId);
            if (!suivi.cree()) {
                throw new SubscriptionRejectedException("filters", "sujet déjà suivi : " + sujet.get());
            }
            return suivi.abonnement();
        }
        if (filtreSeul(validated, FILTRE_BAROMETRE).isPresent()) {
            Suivi suivi = suivreBarometre(request, accountId);
            if (!suivi.cree()) {
                throw new SubscriptionRejectedException("filters", "baromètre déjà suivi");
            }
            return suivi.abonnement();
        }
        return stockage.enregistrer(request, validated, accountId);
    }

    /** Suit un sujet : crée l'abonnement personnel dont l'unique filtre est {@code SUJET}, ou renvoie celui qui existe. */
    Suivi suivreSujet(SubscriptionRequest request, UUID accountId) {
        return suivreSeul(request, accountId, SuiviUnique.SUJET,
                validated -> verifierSujets(validated.filters(), sujetsConnus), SANS_CONTROLE_AVANT_CREATION);
    }

    /** Suit une entité : crée l'abonnement personnel dont l'unique filtre est {@code ENTITE}, ou renvoie celui qui existe. */
    Suivi suivreEntite(SubscriptionRequest request, UUID accountId) {
        return suivreSeul(request, accountId, SuiviUnique.ENTITE,
                validated -> verifierEntites(validated.scope(), validated.filters(), controleEntites), SANS_CONTROLE_AVANT_CREATION);
    }

    /**
     * Suit un baromètre : crée l'abonnement personnel dont l'unique filtre est {@code BAROMETRE}, ou renvoie celui qui
     * existe. Au-delà de {@value SubscriptionService#BAROMETRES_PAR_COMPTE} baromètres suivis par le propriétaire, la
     * création est refusée (EMP-03-S5) ; un second verrou, propre au propriétaire, sérialise ce décompte entre baromètres
     * différents.
     */
    Suivi suivreBarometre(SubscriptionRequest request, UUID accountId) {
        return suivreSeul(request, accountId, SuiviUnique.BAROMETRE,
                validated -> verifierBarometres(validated.scope(), validated.filters(), controleBarometres), () -> {
                    if (barometresSuivisSousVerrou(request.ownerUserId(), accountId) >= SubscriptionService.BAROMETRES_PAR_COMPTE) {
                        throw new SubscriptionRejectedException("filters", "un compte suit au plus "
                                + SubscriptionService.BAROMETRES_PAR_COMPTE
                                + " baromètres : ne plus en suivre un avant d'en ajouter");
                    }
                });
    }

    /** Sujet visé par une demande personnelle dont l'unique filtre est {@code SUJET} ; vide pour toute autre demande. */
    private static Optional<String> sujetSeul(Validated validated) {
        return filtreSeul(validated, FILTRE_SUJET);
    }

    /**
     * Valide la demande, la contrôle par {@code verification}, puis renvoie l'abonnement personnel existant dont l'unique
     * filtre est cette valeur, ou crée l'abonnement après {@code avantCreation}, qui peut le refuser. L'existant est lu
     * sous le verrou consultatif du triplet propriétaire, type et valeur.
     */
    private Suivi suivreSeul(SubscriptionRequest request, UUID accountId, SuiviUnique suivi, Consumer<Validated> verification,
            Runnable avantCreation) {
        Validated validated = validate(request);
        verification.accept(validated);
        String valeur = filtreSeul(validated, suivi.type).orElseThrow(() -> new SubscriptionRejectedException("filters",
                suivi.nom + " est un abonnement PERSONAL dont l'unique filtre est " + suivi.type));
        Optional<Subscription> existant = abonnementUniqueSousVerrou(suivi.type, request.ownerUserId(), valeur, accountId);
        if (existant.isPresent()) {
            return new Suivi(existant.get(), false);
        }
        avantCreation.run();
        return new Suivi(stockage.enregistrer(request, validated, accountId), true);
    }

    /**
     * Nombre d'abonnements personnels du propriétaire dont l'unique filtre est {@code BAROMETRE}, actifs ou suspendus, lu
     * après avoir pris le verrou consultatif du plafond de ce propriétaire, tenu jusqu'à la fin de la transaction.
     */
    private long barometresSuivisSousVerrou(UUID proprietaire, UUID accountId) {
        return stockage.sousLeCompte(accountId, "lecture des baromètres suivis impossible", connexion -> {
            Jdbc.lister(connexion, "SELECT pg_advisory_xact_lock(hashtext(?::text))",
                    Jdbc.parametres("plafond_barometre:" + proprietaire), resultat -> 1);
            return Jdbc.unique(connexion, """
                    SELECT count(*) FROM subscription WHERE scope = 'PERSONAL' AND owner_user_id = ?
                      AND jsonb_array_length(filters) = 1 AND filters->0->>'type' = ?
                    """, Jdbc.parametres(proprietaire, FILTRE_BAROMETRE), resultat -> resultat.getLong(1)).orElse(0L);
        });
    }

    /**
     * Abonnement personnel existant du propriétaire dont l'unique filtre est de ce type et de cette valeur, lu après avoir
     * pris le verrou consultatif du triplet propriétaire, type et valeur, tenu jusqu'à la fin de la transaction.
     */
    private Optional<Subscription> abonnementUniqueSousVerrou(String type, UUID proprietaire, String valeur, UUID accountId) {
        Optional<UUID> existant = stockage.sousLeCompte(accountId, "lecture du suivi impossible", connexion -> {
            Jdbc.lister(connexion, "SELECT pg_advisory_xact_lock(hashtext(?::text))",
                    Jdbc.parametres(cleVerrouSuivi(type, proprietaire, valeur)), resultat -> 1);
            return Jdbc.unique(connexion, """
                    SELECT id FROM subscription WHERE scope = 'PERSONAL' AND owner_user_id = ?
                      AND jsonb_array_length(filters) = 1 AND filters->0->>'type' = ? AND filters->0->>'value' = ?
                    ORDER BY created_at, id LIMIT 1
                    """, Jdbc.parametres(proprietaire, type, valeur), resultat -> resultat.getObject(1, UUID.class));
        });
        return existant.flatMap(id -> stockage.find(id, accountId));
    }

    /** Clé du verrou consultatif du couple propriétaire et sujet, haché par {@code hashtext} côté base. */
    static String cleVerrouSuivi(UUID proprietaire, String sujet) {
        return cleVerrouSuivi(FILTRE_SUJET, proprietaire, sujet);
    }

    /** Clé du verrou consultatif du triplet propriétaire, type de filtre et valeur, haché par {@code hashtext} côté base. */
    static String cleVerrouSuivi(String type, UUID proprietaire, String valeur) {
        return "suivi_" + type.toLowerCase(Locale.ROOT) + ":" + proprietaire + ":" + valeur;
    }
}
