package io.argos.ingestion.tmdb;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import org.eclipse.microprofile.health.HealthCheckResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.argos.testsupport.HorlogeReglable;
import io.argos.testsupport.ReglagesDeSources;

/**
 * Contrôle d'exploitation de la source TMDB : état de la clé et des derniers appels, sans jamais rendre la clé. Le contrôle
 * reste {@code UP} : une source de recherche et de collecte en panne ne rend pas Argos indisponible.
 */
class SanteTmdbTest {

    private static final Instant INSTANT = Instant.parse("2026-12-09T10:00:00Z");
    private static final String CLE = "cle-secrete-de-test-0123456789";

    private EtatTmdb etat;

    @BeforeEach
    void preparer() {
        etat = new EtatTmdb();
    }

    private SanteTmdb sante(Optional<String> cle) {
        SanteTmdb sante = new SanteTmdb();
        sante.etat = etat;
        sante.client = new ClientTmdb(ReglagesDeSources.tmdb("http://localhost:1/3", cle).configuration(),
                new HorlogeReglable(INSTANT, ZoneOffset.UTC), etat);
        return sante;
    }

    @Test
    void sansCleLaSourceEstNonConfiguree() {
        HealthCheckResponse reponse = sante(Optional.empty()).call();

        assertEquals(HealthCheckResponse.Status.UP, reponse.getStatus());
        assertEquals("non-configure", reponse.getData().orElseThrow().get("etat"));
    }

    @Test
    void uneSourceQuiRepondEstNominale() {
        etat.reussite(INSTANT);

        HealthCheckResponse reponse = sante(Optional.of(CLE)).call();

        assertEquals("nominal", reponse.getData().orElseThrow().get("etat"));
        assertEquals(INSTANT.toString(), reponse.getData().orElseThrow().get("derniere-reponse"));
        assertEquals(false, reponse.getData().orElseThrow().toString().contains(CLE));
    }

    @Test
    void troisEchecsConsecutifsDegradentLaSourceSansLaRendreIndisponible() {
        etat.reussite(INSTANT);
        etat.echec(ErreurTmdb.Motif.ERREUR_SERVEUR);
        etat.echec(ErreurTmdb.Motif.DELAI);
        assertEquals("nominal", sante(Optional.of(CLE)).call().getData().orElseThrow().get("etat"));
        etat.echec(ErreurTmdb.Motif.REFUSEE);

        HealthCheckResponse reponse = sante(Optional.of(CLE)).call();

        assertEquals(HealthCheckResponse.Status.UP, reponse.getStatus());
        assertEquals("degrade", reponse.getData().orElseThrow().get("etat"));
        assertEquals("REFUSEE", reponse.getData().orElseThrow().get("derniere-erreur"));
        assertEquals(3L, reponse.getData().orElseThrow().get("echecs-consecutifs"));
    }
}
