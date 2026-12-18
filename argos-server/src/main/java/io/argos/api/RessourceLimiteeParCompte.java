package io.argos.api;

import jakarta.annotation.PostConstruct;
import jakarta.inject.Inject;

import org.eclipse.microprofile.config.Config;

import io.argos.api.security.Access;
import io.argos.commun.securite.Caller;
import io.argos.commun.securite.LimiteurDebit;

/**
 * Ressource REST dont chaque appel authentifié compte pour la limite de débit du compte appelant. La requête est comptée
 * avant la validation de ses paramètres : une requête invalide consomme la limite. Le refus est journalisé et rendu en
 * 429 par la couche d'exposition.
 *
 * <p>Chaque ressource nomme la clé de configuration de sa limite ({@code argos.<ressource>.debit.requetes-par-minute}) ;
 * la classe de base la lit, {@value #DEBIT_PAR_DEFAUT} requêtes par minute si elle est absente.
 */
abstract class RessourceLimiteeParCompte {

    /** Requêtes admises par minute et par compte quand la configuration ne dit rien. */
    static final int DEBIT_PAR_DEFAUT = 60;

    @Inject
    Access access;

    @Inject
    Config configuration;

    private final String cleDebit;

    private LimiteurDebit limiteur;

    /** @param cleDebit clé de configuration du nombre de requêtes admises par minute et par compte */
    RessourceLimiteeParCompte(String cleDebit) {
        this.cleDebit = cleDebit;
    }

    @PostConstruct
    void initialiserLimite() {
        limiteur = new LimiteurDebit(configuration.getOptionalValue(cleDebit, int.class).orElse(DEBIT_PAR_DEFAUT));
    }

    /** Appelant connecté, après avoir compté sa requête. */
    Caller appelant() {
        Caller caller = access.authenticated();
        limiteur.exiger(caller.accountId());
        return caller;
    }
}
