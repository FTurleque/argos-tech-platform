package io.argos.emploi;

import jakarta.enterprise.context.ApplicationScoped;

import io.argos.conservation.RegleParHorodatage;

/**
 * Règle de conservation des publications d'indicateurs du marché du travail ({@code argos.conservation.publications-emploi},
 * DATA-0056, EMP-07) : une publication dont la dernière lecture par la collecte précède la limite est supprimée, par lots.
 * La durée de 2 ans est une décision provisoire, en attente du porteur (question G-Q73).
 */
@ApplicationScoped
public class ConservationPublicationsEmploi extends RegleParHorodatage {

    public ConservationPublicationsEmploi() {
        super("publications-emploi", "emploi_publication", "collecte_le");
    }
}
