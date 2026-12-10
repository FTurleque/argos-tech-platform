package io.argos.api;

import jakarta.annotation.PostConstruct;
import jakarta.inject.Inject;

import io.argos.api.security.Access;
import io.argos.commun.securite.Caller;
import io.argos.commun.securite.LimiteurDebit;

/**
 * Ressource REST dont chaque appel authentifié compte pour la limite de débit du compte appelant. La requête est comptée
 * avant la validation de ses paramètres : une requête invalide consomme la limite. Le refus est journalisé et rendu en
 * 429 par la couche d'exposition.
 */
abstract class RessourceLimiteeParCompte {

    @Inject
    Access access;

    private LimiteurDebit limiteur;

    /** Requêtes admises par minute et par compte, lues de la configuration propre à la ressource. */
    abstract int debitParMinute();

    @PostConstruct
    void initialiserLimite() {
        limiteur = new LimiteurDebit(debitParMinute());
    }

    /** Appelant connecté, après avoir compté sa requête. */
    Caller appelant() {
        Caller caller = access.authenticated();
        limiteur.exiger(caller.accountId());
        return caller;
    }
}
