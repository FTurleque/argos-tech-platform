package io.argos.api;

import java.util.Optional;

import jakarta.enterprise.context.ApplicationScoped;

import io.argos.entites.IdentifiantEntite;
import io.argos.entites.OptionInvalideException;
import io.argos.entites.OptionsSuivi;
import io.argos.workspace.subscription.ControleEntites;
import io.argos.workspace.subscription.SubscriptionRequest;

/**
 * Contrôle des filtres {@code ENTITE} d'un abonnement (ABO-11) : le module {@code workspace} ne dépend pas de
 * {@code entites} ; ce pont est porté par la couche {@code api}, qui dépend des deux.
 */
@ApplicationScoped
public class ControleEntitesDuModule implements ControleEntites {

    @Override
    public Optional<String> refus(SubscriptionRequest.Filter filtre) {
        Optional<IdentifiantEntite> identifiant = IdentifiantEntite.analyser(filtre.value());
        if (identifiant.isEmpty()) {
            return Optional.of("identifiant mal formé : " + filtre.value());
        }
        SubscriptionRequest.Options options = filtre.options();
        if (options == null) {
            return Optional.empty();
        }
        try {
            OptionsSuivi.lire(identifiant.get().source().type(), options.evenements(), options.territoire(),
                    options.fonctions(), options.formats());
            return Optional.empty();
        } catch (OptionInvalideException refus) {
            return Optional.of("option " + refus.option() + " : " + refus.getMessage());
        }
    }
}
