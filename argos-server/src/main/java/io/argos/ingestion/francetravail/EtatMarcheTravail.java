package io.argos.ingestion.francetravail;

import jakarta.enterprise.context.ApplicationScoped;

import io.argos.ingestion.EtatSource;

/**
 * État de la source France Travail pour l'exploitation : dernière réponse exploitable, dernière erreur et échecs
 * consécutifs. Une absence de données (404) est une réponse de la source ; une configuration absente ou un débit local atteint
 * n'en disent rien. Aucun métier ni territoire n'est retenu.
 */
@ApplicationScoped
public class EtatMarcheTravail extends EtatSource<ErreurMarcheTravail.Motif> {

    public EtatMarcheTravail() {
        super(ErreurMarcheTravail.Motif.class);
    }
}
