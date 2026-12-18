package io.argos.workspace.subscription;

import static io.argos.workspace.subscription.ValeursAbonnement.ETAT_ACTIF;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonProperty;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

/**
 * Abonnements de veille {@code TEAM} et {@code PERSONAL} (ABO-01 à ABO-04, ABO-06) ; état actif ou
 * suspendu et suppression distincte (ABO-07, ABO-08, décision J7 du 2026-11-19).
 *
 * <p>Ce service ne lit ni n'écrit aucune donnée d'autorisation (INV-D7) : les espaces dont
 * l'utilisateur est membre lui sont fournis par l'appelant ({@code API & Security}), qui vérifie
 * aussi qu'un abonnement {@code TEAM} est créé par un administrateur de l'espace. Un abonnement
 * n'élargit jamais le périmètre autorisé (ABO-05).
 *
 * <p>Chaque transaction s'exécute sous le rôle {@code argos_app} avec le compte de l'appelant
 * (protocole de la migration V2) : la politique RLS de {@code subscription} sert de garde-fou.
 *
 * <p>Le service est le point d'entrée des autres modules : il porte les types, les constantes et les méthodes publiques,
 * dont chacune ouvre la transaction et délègue à la classe du paquet de sa responsabilité : {@link ValidationAbonnement},
 * {@link SuivisUniques}, {@link StockageAbonnements} et {@link EtatAbonnements}.
 */
@ApplicationScoped
public class SubscriptionService {

    /** Nombre maximal de baromètres suivis par un compte (EMP-03-S5, décision du porteur du projet, 2026-12-09). */
    public static final int BAROMETRES_PAR_COMPTE = 50;

    /** Valeurs acceptées pour un critère {@code SEVERITY}. */
    public static final Set<String> SEVERITIES = Set.of("LOW", "MODERATE", "MEDIUM", "HIGH", "CRITICAL");

    /**
     * Abonnement enregistré. {@code sujetsRetires} nomme les sujets de ses filtres {@code SUJET} que le catalogue ne
     * publie plus : l'abonnement porte alors sur un sujet retiré et ne retient aucun élément (SUJ-08) ; vide sinon.
     * {@code profil} est le profil de veille d'un abonnement {@code PERSONAL} ; nul pour un abonnement {@code TEAM}, qui
     * paraît avec chaque profil (ABO-14).
     */
    public record Subscription(UUID id, String scope, @JsonProperty("ownerWorkspaceId") UUID espaceProprietaireId,
            UUID ownerUserId,
            List<SubscriptionRequest.Filter> filters, String channel, String frequency, boolean mandatory, String state,
            Instant createdAt, String profil, List<String> sujetsRetires) {

        /** Vrai si l'abonnement est actif ; faux s'il est suspendu ({@code SUSPENDED}). */
        public boolean actif() {
            return ETAT_ACTIF.equals(state);
        }
    }

    /**
     * Résultat d'un suivi de sujet : l'abonnement personnel au sujet, et vrai s'il vient d'être créé, faux s'il existait
     * (SUJ-03-S2).
     */
    public record Suivi(Subscription abonnement, boolean cree) {
    }

    /** Issue d'une demande de retrait (ABO-06). */
    public enum LeaveOutcome { LEFT, MANDATORY, NOT_FOUND }

    @Inject
    SuivisUniques suivis;

    @Inject
    StockageAbonnements stockage;

    @Inject
    EtatAbonnements etat;

    /**
     * Valide puis enregistre la demande ; lève {@link SubscriptionRejectedException} si un attribut manque, si un
     * filtre {@code SUJET} désigne un sujet inconnu, si un filtre {@code ENTITE} est mal formé ou demandé par une
     * équipe, si un filtre {@code BAROMETRE} est refusé (ABO-12), ou si le compte suit déjà ce sujet ou ce baromètre par
     * un abonnement personnel (INV-2).
     */
    @Transactional
    public Subscription create(SubscriptionRequest request, UUID accountId) {
        return suivis.creer(request, accountId);
    }

    /**
     * Suit un sujet : crée l'abonnement personnel dont l'unique filtre est {@code SUJET}, ou renvoie celui qui existe
     * (SUJ-03-S2). Des suivis simultanés du même sujet par le même compte sont sérialisés par un verrou consultatif
     * de la transaction, posé avant la lecture de l'existant : un seul crée l'abonnement (INV-2).
     */
    @Transactional
    public Suivi suivreSujet(SubscriptionRequest request, UUID accountId) {
        return suivis.suivreSujet(request, accountId);
    }

    /**
     * Suit une entité : crée l'abonnement personnel dont l'unique filtre est {@code ENTITE}, ou renvoie celui qui existe
     * (ENT-03). Des suivis simultanés de la même entité par le même compte sont sérialisés par un verrou consultatif de la
     * transaction, posé avant la lecture de l'existant : un seul crée l'abonnement. Les options de l'abonnement existant ne
     * changent pas.
     */
    @Transactional
    public Suivi suivreEntite(SubscriptionRequest request, UUID accountId) {
        return suivis.suivreEntite(request, accountId);
    }

    /**
     * Suit un baromètre : crée l'abonnement personnel dont l'unique filtre est {@code BAROMETRE}, ou renvoie celui qui existe
     * (EMP-03). Des suivis simultanés du même baromètre par le même compte sont sérialisés par un verrou consultatif de la
     * transaction, posé avant la lecture de l'existant : un seul crée l'abonnement. Au-delà de
     * {@value #BAROMETRES_PAR_COMPTE} baromètres suivis par le propriétaire, la création est refusée (EMP-03-S5) ; un second
     * verrou, propre au propriétaire, sérialise ce décompte entre baromètres différents.
     */
    @Transactional
    public Suivi suivreBarometre(SubscriptionRequest request, UUID accountId) {
        return suivis.suivreBarometre(request, accountId);
    }

    @Transactional
    public Optional<Subscription> find(UUID id, UUID accountId) {
        return stockage.find(id, accountId);
    }

    /**
     * Abonnements actifs qui s'appliquent à l'utilisateur : socle {@code TEAM} des espaces dont il est
     * membre, hors abonnements facultatifs qu'il a quittés (ABO-03, ABO-06), et ses abonnements
     * {@code PERSONAL} (ABO-04).
     */
    @Transactional
    public List<Subscription> activeFor(UUID userId, Set<UUID> espacesMembre) {
        return stockage.activeFor(userId, espacesMembre);
    }

    /**
     * Abonnements actifs de plusieurs comptes en une requête (évaluation des alertes, ALR-10) : pour chaque compte, les
     * mêmes que {@link #activeFor} avec ses espaces donnés. Lecture technique, hors rôle applicatif : elle sert
     * seulement à savoir quelles règles appliquer ; les espaces de chaque compte viennent de ses appartenances, lues
     * par l'appelant dans la même évaluation.
     *
     * @param espacesParCompte espaces dont chaque compte est membre
     * @return abonnements actifs de chaque compte, dans l'ordre de création ; un compte sans abonnement est absent
     */
    @Transactional
    public Map<UUID, List<Subscription>> activesDesComptes(Map<UUID, Set<UUID>> espacesParCompte) {
        return stockage.activesDesComptes(espacesParCompte);
    }

    /**
     * Abonnements visibles de l'utilisateur, actifs ou suspendus (ABO-07-S4) : ses abonnements
     * {@code PERSONAL} et les abonnements {@code TEAM} des espaces dont il est membre, hors abonnements
     * facultatifs qu'il a quittés. Chacun porte son état ; seuls les actifs s'appliquent ({@link #activeFor}).
     */
    @Transactional
    public List<Subscription> listFor(UUID userId, Set<UUID> espacesMembre) {
        return stockage.listFor(userId, espacesMembre);
    }

    /**
     * Suspend un abonnement : critères, canal, fréquence et retraits conservés, plus aucune notification
     * (ABO-07, décision J7 du 2026-11-19). Idempotent. Vide si l'abonnement est inconnu, invisible ou si la
     * politique RLS refuse la modification (ni propriétaire du {@code PERSONAL}, ni administrateur de
     * l'espace du {@code TEAM}).
     */
    @Transactional
    public Optional<Subscription> suspend(UUID subscriptionId, UUID accountId) {
        return etat.suspend(subscriptionId, accountId);
    }

    /** Réactive un abonnement suspendu, sans rejouer la période de suspension (ABO-07-S2, P-4). Idempotent. */
    @Transactional
    public Optional<Subscription> reactivate(UUID subscriptionId, UUID accountId) {
        return etat.reactivate(subscriptionId, accountId);
    }

    /**
     * Supprime définitivement un abonnement, actif ou suspendu, avec ses critères et les retraits de ses
     * membres (ABO-08). Faux si l'abonnement est inconnu, invisible ou si la politique RLS refuse la suppression.
     */
    @Transactional
    public boolean delete(UUID subscriptionId, UUID accountId) {
        return etat.delete(subscriptionId, accountId);
    }

    /**
     * Rattache un abonnement {@code PERSONAL} à un autre profil (ABO-14-S2), que l'appelant a confronté au catalogue.
     * Idempotent. Vide si l'abonnement est inconnu, n'est pas personnel ou n'appartient pas au compte.
     */
    @Transactional
    public Optional<Subscription> changerProfil(UUID subscriptionId, UUID accountId, String profil) {
        return etat.changerProfil(subscriptionId, accountId, profil);
    }

    /**
     * Retrait de l'utilisateur d'un abonnement : refusé pour un {@code TEAM} obligatoire ; retrait
     * personnel pour un {@code TEAM} facultatif actif (décision du 2026-11-16, Q-5) ; suspension pour un
     * {@code PERSONAL} qu'il possède, actif ou déjà suspendu (proposition P-8 du changement
     * {@code automatiser-chaine-veille}).
     */
    @Transactional
    public LeaveOutcome leave(UUID subscriptionId, UUID userId, Set<UUID> espacesMembre) {
        return etat.leave(subscriptionId, userId, espacesMembre);
    }
}
