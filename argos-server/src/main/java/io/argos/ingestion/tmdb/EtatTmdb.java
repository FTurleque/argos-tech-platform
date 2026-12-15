package io.argos.ingestion.tmdb;

import jakarta.enterprise.context.ApplicationScoped;

import io.argos.ingestion.EtatSource;

/**
 * État de la source TMDB pour l'exploitation : dernière réponse obtenue, dernière erreur et échecs consécutifs. Une
 * absence (404) est une réponse de la source ; une clé absente ou un débit local atteint n'en disent rien.
 */
@ApplicationScoped
public class EtatTmdb extends EtatSource<ErreurTmdb.Motif> {

    public EtatTmdb() {
        super(ErreurTmdb.Motif.class);
    }
}
