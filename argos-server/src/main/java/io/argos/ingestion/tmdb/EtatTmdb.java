package io.argos.ingestion.tmdb;

import java.time.Instant;
import java.util.Optional;

import jakarta.enterprise.context.ApplicationScoped;

/**
 * État de la source TMDB pour l'exploitation : dernière réponse obtenue, dernière erreur et échecs consécutifs. Une
 * absence (404) est une réponse de la source ; une clé absente ou un débit local atteint n'en disent rien.
 */
@ApplicationScoped
public class EtatTmdb {

    private Instant derniereReussite;
    private ErreurTmdb.Motif derniereErreur;
    private int echecsConsecutifs;

    synchronized void reussite(Instant instant) {
        derniereReussite = instant;
        echecsConsecutifs = 0;
    }

    synchronized void echec(ErreurTmdb.Motif motif) {
        derniereErreur = motif;
        echecsConsecutifs++;
    }

    public synchronized Optional<Instant> derniereReussite() {
        return Optional.ofNullable(derniereReussite);
    }

    public synchronized Optional<ErreurTmdb.Motif> derniereErreur() {
        return Optional.ofNullable(derniereErreur);
    }

    public synchronized int echecsConsecutifs() {
        return echecsConsecutifs;
    }
}
