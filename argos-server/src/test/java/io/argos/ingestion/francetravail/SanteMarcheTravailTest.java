package io.argos.ingestion.francetravail;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import org.eclipse.microprofile.health.HealthCheckResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.argos.testsupport.HorlogeReglable;

/**
 * Contrôle d'exploitation de la source France Travail : état de la configuration et des derniers appels, sans jamais rendre
 * l'identifiant ni le secret. Le contrôle reste {@code UP} : une collecte de baromètres en panne ne rend pas Argos indisponible.
 */
class SanteMarcheTravailTest {

    private static final Instant INSTANT = Instant.parse("2026-12-09T10:00:00Z");
    private static final String SECRET = "secret-de-test-0123456789";

    private EtatMarcheTravail etat;

    @BeforeEach
    void preparer() {
        etat = new EtatMarcheTravail();
    }

    private SanteMarcheTravail sante(Optional<String> secret) {
        SanteMarcheTravail sante = new SanteMarcheTravail();
        sante.etat = etat;
        sante.client = new ClientMarcheTravail(new ParametresMarcheTravail(Optional.of("http://localhost:1/jeton"),
                Optional.of("http://localhost:1/api"), Optional.empty(), Optional.of("identifiant"), secret, Optional.empty(),
                Duration.ofSeconds(1), 1024, 10), new HorlogeReglable(INSTANT, ZoneOffset.UTC), etat);
        return sante;
    }

    @Test
    void sansSecretLaSourceEstNonConfiguree() {
        HealthCheckResponse reponse = sante(Optional.empty()).call();

        assertEquals(HealthCheckResponse.Status.UP, reponse.getStatus());
        assertEquals("non-configure", reponse.getData().orElseThrow().get("etat"));
    }

    @Test
    void uneSourceQuiRepondEstNominale() {
        etat.reussite(INSTANT);

        HealthCheckResponse reponse = sante(Optional.of(SECRET)).call();

        assertEquals("nominal", reponse.getData().orElseThrow().get("etat"));
        assertEquals(INSTANT.toString(), reponse.getData().orElseThrow().get("derniere-reponse"));
        assertFalse(reponse.getData().orElseThrow().toString().contains(SECRET));
    }

    @Test
    void troisEchecsConsecutifsDegradentLaSourceSansLaRendreIndisponible() {
        etat.reussite(INSTANT);
        etat.echec(ErreurMarcheTravail.Motif.ERREUR_SERVEUR);
        etat.echec(ErreurMarcheTravail.Motif.DELAI);
        assertEquals("nominal", sante(Optional.of(SECRET)).call().getData().orElseThrow().get("etat"));
        etat.echec(ErreurMarcheTravail.Motif.JETON_REFUSE);

        HealthCheckResponse reponse = sante(Optional.of(SECRET)).call();

        assertEquals(HealthCheckResponse.Status.UP, reponse.getStatus());
        assertEquals("degrade", reponse.getData().orElseThrow().get("etat"));
        assertEquals("JETON_REFUSE", reponse.getData().orElseThrow().get("derniere-erreur"));
        assertEquals(3L, reponse.getData().orElseThrow().get("echecs-consecutifs"));
    }
}
