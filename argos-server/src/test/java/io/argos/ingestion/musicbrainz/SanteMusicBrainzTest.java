package io.argos.ingestion.musicbrainz;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

import org.eclipse.microprofile.health.HealthCheckResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Contrôle d'exploitation de la source MusicBrainz : état du contact et des derniers appels, sans jamais rendre le contact.
 * Le contrôle reste {@code UP} : une source de recherche et de collecte en panne ne rend pas Argos indisponible.
 */
class SanteMusicBrainzTest {

    private static final Instant INSTANT = Instant.parse("2026-12-09T10:00:00Z");
    private static final String CONTACT = "exploitation@exemple.test";

    private EtatMusicBrainz etat;

    @BeforeEach
    void preparer() {
        etat = new EtatMusicBrainz();
    }

    private SanteMusicBrainz sante(Optional<String> contact) {
        SanteMusicBrainz sante = new SanteMusicBrainz();
        sante.etat = etat;
        sante.parametres = new ParametresMusicBrainz("http://localhost:1/ws/2", contact, "1.0", Duration.ofSeconds(1), 1024,
                Duration.ofSeconds(1), Duration.ofSeconds(1), 3);
        return sante;
    }

    @Test
    void sansContactLaSourceEstNonConfiguree() {
        HealthCheckResponse reponse = sante(Optional.empty()).call();

        assertEquals(HealthCheckResponse.Status.UP, reponse.getStatus());
        assertEquals("non-configure", reponse.getData().orElseThrow().get("etat"));
    }

    @Test
    void uneSourceQuiRepondEstNominaleSansRendreLeContact() {
        etat.reussite(INSTANT);

        HealthCheckResponse reponse = sante(Optional.of(CONTACT)).call();

        assertEquals("nominal", reponse.getData().orElseThrow().get("etat"));
        assertEquals(INSTANT.toString(), reponse.getData().orElseThrow().get("derniere-reponse"));
        assertEquals(false, reponse.getData().orElseThrow().toString().contains(CONTACT));
    }

    @Test
    void troisEchecsConsecutifsDegradentLaSourceSansLaRendreIndisponible() {
        etat.reussite(INSTANT);
        etat.echec(ErreurMusicBrainz.Motif.ERREUR_SERVEUR);
        etat.echec(ErreurMusicBrainz.Motif.DELAI);
        assertEquals("nominal", sante(Optional.of(CONTACT)).call().getData().orElseThrow().get("etat"));
        etat.reponseLimitee();
        etat.echec(ErreurMusicBrainz.Motif.LIMITEE);

        HealthCheckResponse reponse = sante(Optional.of(CONTACT)).call();

        assertEquals(HealthCheckResponse.Status.UP, reponse.getStatus());
        assertEquals("degrade", reponse.getData().orElseThrow().get("etat"));
        assertEquals("LIMITEE", reponse.getData().orElseThrow().get("derniere-erreur"));
        assertEquals(3L, reponse.getData().orElseThrow().get("echecs-consecutifs"));
        assertEquals(1L, reponse.getData().orElseThrow().get("reponses-limitees"));
    }
}
