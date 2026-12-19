package io.argos.ingestion.musicbrainz;

import jakarta.enterprise.context.ApplicationScoped;

import io.argos.conservation.RegleParHorodatage;

/**
 * Règle de conservation du cache de MusicBrainz ({@code argos.conservation.cache-musicbrainz}, DATA-0056, ENT-17) : une
 * réponse lue avant la limite est supprimée ; la lecture suivante la demande de nouveau à la source. La durée de 30 jours est
 * une décision provisoire, en attente du porteur (question Q-5 de la tranche C).
 */
@ApplicationScoped
public class ConservationCacheMusicBrainz extends RegleParHorodatage {

    public ConservationCacheMusicBrainz() {
        super("cache-musicbrainz", "cache_musicbrainz", "lu_le");
    }
}
