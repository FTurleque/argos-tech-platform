package io.argos.ingestion.musicbrainz;

import java.time.Instant;
import java.util.Optional;

import jakarta.enterprise.context.ApplicationScoped;

/**
 * État de la source MusicBrainz pour l'exploitation : dernière réponse obtenue, dernière erreur, échecs consécutifs et
 * nombre de réponses de limitation de débit. Une absence (404) est une réponse de la source ; un contact absent ou une file
 * pleine n'en disent rien.
 */
@ApplicationScoped
public class EtatMusicBrainz {

    private Instant derniereReussite;
    private ErreurMusicBrainz.Motif derniereErreur;
    private int echecsConsecutifs;
    private long reponses503;

    synchronized void reussite(Instant instant) {
        derniereReussite = instant;
        echecsConsecutifs = 0;
    }

    synchronized void echec(ErreurMusicBrainz.Motif motif) {
        derniereErreur = motif;
        echecsConsecutifs++;
    }

    synchronized void reponseLimitee() {
        reponses503++;
    }

    public synchronized Optional<Instant> derniereReussite() {
        return Optional.ofNullable(derniereReussite);
    }

    public synchronized Optional<ErreurMusicBrainz.Motif> derniereErreur() {
        return Optional.ofNullable(derniereErreur);
    }

    public synchronized int echecsConsecutifs() {
        return echecsConsecutifs;
    }

    /** Nombre de réponses 503 ou 429 reçues depuis le démarrage. */
    public synchronized long reponses503() {
        return reponses503;
    }
}
