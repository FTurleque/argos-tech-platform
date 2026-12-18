package io.argos.workspace.subscription;

import static io.argos.workspace.subscription.ValeursAbonnement.ETAT_ACTIF;
import static io.argos.workspace.subscription.ValeursAbonnement.ETAT_SUSPENDU;
import static io.argos.workspace.subscription.ValeursAbonnement.PORTEE_PERSONNELLE;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;

import io.argos.commun.Jdbc;
import io.argos.workspace.subscription.SubscriptionService.LeaveOutcome;
import io.argos.workspace.subscription.SubscriptionService.Subscription;

/**
 * État et retrait d'un abonnement : suspension, réactivation, suppression, changement de profil et retrait d'un membre
 * (ABO-06 à ABO-08, ABO-14). Les méthodes s'exécutent dans la transaction de l'appelant, sous le compte donné ; la
 * politique RLS de {@code subscription} sert de garde-fou.
 */
@Singleton
class EtatAbonnements {

    @Inject
    StockageAbonnements stockage;

    /**
     * Suspend un abonnement : critères, canal, fréquence et retraits conservés, plus aucune notification
     * (ABO-07, décision J7 du 2026-11-19). Idempotent. Vide si l'abonnement est inconnu, invisible ou si la
     * politique RLS refuse la modification (ni propriétaire du {@code PERSONAL}, ni administrateur de
     * l'espace du {@code TEAM}).
     */
    Optional<Subscription> suspend(UUID subscriptionId, UUID accountId) {
        return changeState(subscriptionId, accountId, ETAT_SUSPENDU);
    }

    /** Réactive un abonnement suspendu, sans rejouer la période de suspension (ABO-07-S2, P-4). Idempotent. */
    Optional<Subscription> reactivate(UUID subscriptionId, UUID accountId) {
        return changeState(subscriptionId, accountId, ETAT_ACTIF);
    }

    /**
     * Supprime définitivement un abonnement, actif ou suspendu, avec ses critères et les retraits de ses
     * membres (ABO-08). Faux si l'abonnement est inconnu, invisible ou si la politique RLS refuse la suppression.
     */
    boolean delete(UUID subscriptionId, UUID accountId) {
        return stockage.sousLeCompte(accountId, "suppression de l'abonnement impossible", connexion -> Jdbc.modifier(connexion,
                "DELETE FROM subscription WHERE id = ?", Jdbc.parametres(subscriptionId)) == 1);
    }

    /**
     * Rattache un abonnement {@code PERSONAL} à un autre profil (ABO-14-S2), que l'appelant a confronté au catalogue.
     * Idempotent. Vide si l'abonnement est inconnu, n'est pas personnel ou n'appartient pas au compte.
     */
    Optional<Subscription> changerProfil(UUID subscriptionId, UUID accountId, String profil) {
        int modifies = stockage.sousLeCompte(accountId, "changement de profil de l'abonnement impossible",
                connexion -> Jdbc.modifier(connexion,
                        "UPDATE subscription SET profil = ? WHERE id = ? AND scope = 'PERSONAL' AND owner_user_id = ?",
                        Jdbc.parametres(profil, subscriptionId, accountId)));
        return modifies == 1 ? stockage.find(subscriptionId, accountId) : Optional.empty();
    }

    /**
     * Retrait de l'utilisateur d'un abonnement : refusé pour un {@code TEAM} obligatoire ; retrait
     * personnel pour un {@code TEAM} facultatif actif (décision du 2026-11-16, Q-5) ; suspension pour un
     * {@code PERSONAL} qu'il possède, actif ou déjà suspendu (proposition P-8 du changement
     * {@code automatiser-chaine-veille}).
     */
    LeaveOutcome leave(UUID subscriptionId, UUID userId, Set<UUID> espacesMembre) {
        Optional<Subscription> found = stockage.find(subscriptionId, userId)
                .filter(candidate -> PORTEE_PERSONNELLE.equals(candidate.scope()) || candidate.actif());
        if (found.isEmpty()) {
            return LeaveOutcome.NOT_FOUND;
        }
        Subscription subscription = found.get();
        if (PORTEE_PERSONNELLE.equals(subscription.scope())) {
            if (!subscription.ownerUserId().equals(userId)) {
                return LeaveOutcome.NOT_FOUND;
            }
            return suspend(subscriptionId, userId).isPresent() ? LeaveOutcome.LEFT : LeaveOutcome.NOT_FOUND;
        }
        return stockage.sousLeCompte(userId, "retrait de l'abonnement impossible", connexion -> {
            if (!espacesMembre.contains(subscription.espaceProprietaireId())) {
                return LeaveOutcome.NOT_FOUND;
            }
            if (subscription.mandatory()) {
                return LeaveOutcome.MANDATORY;
            }
            Jdbc.modifier(connexion, """
                    INSERT INTO subscription_opt_out(subscription_id, user_id, opted_out_at) VALUES (?, ?, now())
                    ON CONFLICT DO NOTHING
                    """, Jdbc.parametres(subscriptionId, userId));
            return LeaveOutcome.LEFT;
        });
    }

    private Optional<Subscription> changeState(UUID subscriptionId, UUID accountId, String state) {
        int updated = stockage.sousLeCompte(accountId, "changement d'état de l'abonnement impossible",
                connexion -> Jdbc.modifier(connexion, "UPDATE subscription SET state = ? WHERE id = ?",
                        Jdbc.parametres(state, subscriptionId)));
        return updated == 1 ? stockage.find(subscriptionId, accountId) : Optional.empty();
    }
}
