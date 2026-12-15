package io.argos.ingestion;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import io.argos.ingestion.francetravail.ParametresMarcheTravail;
import io.argos.ingestion.musicbrainz.ParametresMusicBrainz;
import io.argos.ingestion.tmdb.ClientTmdb;
import io.quarkus.runtime.Startup;

/**
 * Démarrage refusé sur une adresse de source invalide (ENT-19, design.md D3 de {@code mutualiser-clients-sources-externes}) :
 * les beans qui contrôlent les adresses de TMDB, de MusicBrainz et de France Travail sont créés au démarrage, si bien que le
 * refus de leur constructeur ({@link AdresseSource}) arrête Quarkus au lieu d'attendre la première recherche ou collecte.
 * La suite Quarkus démarre, elle, avec les adresses {@code http://localhost} du serveur simulé.
 */
class AdressesControleesAuDemarrageTest {

    @Test
    void lesParametragesDesSourcesSontCreesAuDemarrage() {
        for (Class<?> parametrage : List.of(ClientTmdb.class, ParametresMusicBrainz.class, ParametresMarcheTravail.class)) {
            assertTrue(parametrage.isAnnotationPresent(Startup.class), parametrage.getSimpleName() + " sans @Startup");
        }
    }
}
