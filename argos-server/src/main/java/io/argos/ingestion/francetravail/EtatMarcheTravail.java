package io.argos.ingestion.francetravail;

import java.time.Instant;
import java.util.Optional;

import jakarta.enterprise.context.ApplicationScoped;

/**
 * État de la source France Travail pour l'exploitation : dernière réponse exploitable, dernière erreur et échecs
 * consécutifs. Une absence de données (404) est une réponse de la source ; une configuration absente ou un débit local atteint
 * n'en disent rien. Aucun métier ni territoire n'est retenu.
 */
@ApplicationScoped
public class EtatMarcheTravail {

    private Instant derniereReussite;
    private ErreurMarcheTravail.Motif derniereErreur;
    private int echecsConsecutifs;

    synchronized void reussite(Instant instant) {
        derniereReussite = instant;
        echecsConsecutifs = 0;
    }

    synchronized void echec(ErreurMarcheTravail.Motif motif) {
        derniereErreur = motif;
        echecsConsecutifs++;
    }

    public synchronized Optional<Instant> derniereReussite() {
        return Optional.ofNullable(derniereReussite);
    }

    public synchronized Optional<ErreurMarcheTravail.Motif> derniereErreur() {
        return Optional.ofNullable(derniereErreur);
    }

    public synchronized int echecsConsecutifs() {
        return echecsConsecutifs;
    }
}
