package io.argos.ingestion.musicbrainz;

import jakarta.enterprise.context.ApplicationScoped;

import io.argos.ingestion.EtatSource;

/**
 * État de la source MusicBrainz pour l'exploitation : dernière réponse obtenue, dernière erreur, échecs consécutifs et
 * nombre de réponses de limitation de débit. Une absence (404) est une réponse de la source ; un contact absent ou une file
 * pleine n'en disent rien.
 */
@ApplicationScoped
public class EtatMusicBrainz extends EtatSource<ErreurMusicBrainz.Motif> {

    private long reponses503;

    public EtatMusicBrainz() {
        super(ErreurMusicBrainz.Motif.class);
    }

    synchronized void reponseLimitee() {
        reponses503++;
    }

    /** Nombre de réponses 503 ou 429 reçues depuis le démarrage. */
    public synchronized long reponses503() {
        return reponses503;
    }
}
