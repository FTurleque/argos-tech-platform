package io.argos.api;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import io.argos.catalog.sujet.CatalogueSujets;
import io.argos.workspace.subscription.SujetsConnus;

/**
 * Sujets connus des abonnements : ceux que publie le catalogue des sujets (ABO-10-S2). Le module {@code workspace} ne
 * dépend pas de {@code catalog} ; ce pont est porté par la couche {@code api}, qui dépend des deux.
 */
@ApplicationScoped
public class SujetsConnusDuCatalogue implements SujetsConnus {

    @Inject
    CatalogueSujets catalogue;

    @Override
    public boolean connu(String identifiant) {
        return catalogue.trouver(identifiant).isPresent();
    }
}
