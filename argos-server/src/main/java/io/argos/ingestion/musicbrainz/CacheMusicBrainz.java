package io.argos.ingestion.musicbrainz;

import java.time.Instant;
import java.util.Optional;

/**
 * Cache des réponses de MusicBrainz par identifiant et par ressource (ENT-17, DATA-0056) : ce qui change rarement et se relit
 * souvent, l'identité d'un artiste ou d'un label et le groupe de parutions d'une édition. Une entrée plus ancienne que la
 * limite donnée n'est pas rendue.
 */
public interface CacheMusicBrainz {

    /** Réponse gardée pour cet identifiant et cette ressource, lue au plus tôt à la limite donnée. */
    Optional<String> lire(String mbid, String ressource, Instant limite);

    /** Garde la réponse, en remplaçant celle qui existe pour le même identifiant et la même ressource. */
    void ecrire(String mbid, String ressource, String reponse, Instant instant);
}
