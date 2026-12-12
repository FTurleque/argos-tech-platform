package io.argos.api;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import io.argos.api.preference.ResolutionPreferences;
import io.argos.commun.securite.Caller;
import io.argos.workspace.preference.PreferencesService;
import io.argos.workspace.subscription.SubscriptionRequest;
import io.argos.workspace.subscription.SubscriptionService;

/**
 * Suivi personnel d'un objet (sujet, entité, baromètre) : un abonnement personnel dont l'objet est l'unique filtre. Suivre
 * crée cet abonnement, ou reprend celui qui existe en le réactivant s'il était suspendu, et active le profil auquel il
 * est rattaché ; ne plus suivre supprime ces abonnements sans toucher aux abonnements d'équipe ni au profil actif.
 */
@ApplicationScoped
class SuivisPersonnels {

    /** Portée d'un abonnement personnel. */
    static final String PORTEE_PERSONNELLE = "PERSONAL";

    /** Canal des suivis créés ; aucune source ne le fixe ([QUESTION] Q-8 de {@code suivre-des-sujets}). */
    static final String CANAL_PAR_DEFAUT = "in_app";

    /** Fréquence des suivis créés ; aucune source ne la fixe ([QUESTION] Q-8 de {@code suivre-des-sujets}). */
    static final String FREQUENCE_PAR_DEFAUT = "daily";

    /** Création, par le service des abonnements, du suivi d'un type d'objet. */
    @FunctionalInterface
    interface Souscription {

        SubscriptionService.Suivi souscrire(SubscriptionRequest demande, UUID compteId);
    }

    @Inject
    SubscriptionService subscriptions;

    @Inject
    PreferencesService preferences;

    @Inject
    ResolutionPreferences resolution;

    /**
     * Suit l'objet que désigne le filtre : crée l'abonnement personnel, ou renvoie celui qui existe, réactivé s'il était
     * suspendu ; rattache l'abonnement créé au profil de l'objet (ABO-14). Le profil de l'abonnement, qui a pu changer
     * depuis sa création, est activé s'il ne l'est pas : un suivi annoncé n'est jamais masqué. L'ajout du
     * profil est atomique : deux suivis simultanés d'objets de profils différents gardent chacun leur profil (PRF-01).
     */
    SubscriptionService.Suivi suivre(Caller caller, SubscriptionRequest.Filter filtre, Souscription souscription, String profil) {
        SubscriptionService.Suivi suivi = souscription.souscrire(new SubscriptionRequest(PORTEE_PERSONNELLE, null,
                caller.accountId(), List.of(filtre), CANAL_PAR_DEFAUT, FREQUENCE_PAR_DEFAUT, false, profil), caller.accountId());
        if (!suivi.cree() && !suivi.abonnement().actif()) {
            subscriptions.reactivate(suivi.abonnement().id(), caller.accountId());
        }
        preferences.activerProfil(caller.accountId(), suivi.abonnement().profil(),
                enregistrees -> resolution.resoudre(enregistrees).profilsActifs());
        return suivi;
    }

    /**
     * Supprime les abonnements personnels de l'appelant dont l'unique filtre est ce type et cette valeur.
     *
     * @return vrai si au moins un abonnement a été supprimé
     */
    boolean nePlusSuivre(Caller caller, String type, String valeur) {
        boolean supprime = false;
        for (SubscriptionService.Subscription abonnement : subscriptions.listFor(caller.accountId(), caller.espacesMembre())) {
            if (filtrePersonnel(abonnement, caller.accountId(), type).filter(filtre -> valeur.equals(filtre.value())).isPresent()) {
                subscriptions.delete(abonnement.id(), caller.accountId());
                supprime = true;
            }
        }
        return supprime;
    }

    /** Filtre d'un abonnement personnel de ce compte dont c'est l'unique filtre, s'il est du type donné ; vide sinon. */
    static Optional<SubscriptionRequest.Filter> filtrePersonnel(SubscriptionService.Subscription abonnement, UUID compteId,
            String type) {
        List<SubscriptionRequest.Filter> filtres = abonnement.filters();
        if (PORTEE_PERSONNELLE.equals(abonnement.scope()) && compteId.equals(abonnement.ownerUserId()) && filtres.size() == 1
                && type.equals(filtres.get(0).type())) {
            return Optional.of(filtres.get(0));
        }
        return Optional.empty();
    }
}
