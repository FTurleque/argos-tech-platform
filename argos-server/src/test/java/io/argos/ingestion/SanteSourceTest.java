package io.argos.ingestion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.time.Instant;
import java.util.Map;

import org.eclipse.microprofile.health.HealthCheckResponse;
import org.junit.jupiter.api.Test;

import io.argos.ingestion.SourceFactice.Motif;

/**
 * Réponse commune du contrôle d'exploitation d'une source (AUD-QUA-42) : {@code non-configure}, {@code nominal} ou
 * {@code degrade} à partir de trois échecs consécutifs, contrôle toujours {@code UP} ; les données propres à la source ne
 * s'ajoutent que pour une source configurée.
 */
class SanteSourceTest {

    private static final Instant INSTANT = Instant.parse("2026-12-15T10:00:00Z");

    private static Map<String, Object> donnees(HealthCheckResponse reponse) {
        return reponse.getData().orElseThrow();
    }

    @Test
    void uneSourceNonConfigureeNeDitQueSonEtat() {
        SourceFactice.Etat etat = new SourceFactice.Etat();
        etat.echec(Motif.DELAI);

        HealthCheckResponse reponse = SanteSource.reponse("source-factice", false, etat,
                complement -> complement.withData("propre", 1L));

        assertEquals("source-factice", reponse.getName());
        assertEquals(HealthCheckResponse.Status.UP, reponse.getStatus());
        assertEquals(Map.of("etat", "non-configure"), donnees(reponse));
    }

    @Test
    void uneSourceQuiRepondEstNominaleAvecSesDonneesPropres() {
        SourceFactice.Etat etat = new SourceFactice.Etat();
        etat.reussite(INSTANT);

        HealthCheckResponse reponse = SanteSource.reponse("source-factice", true, etat,
                complement -> complement.withData("propre", 7L));

        assertEquals(Map.of("etat", "nominal", "derniere-reponse", INSTANT.toString(), "echecs-consecutifs", 0L, "propre", 7L),
                donnees(reponse));
    }

    @Test
    void troisEchecsConsecutifsDegradentLaSourceSansLaRendreIndisponible() {
        SourceFactice.Etat etat = new SourceFactice.Etat();
        for (int numero = 1; numero < SanteSource.SEUIL_DEGRADE; numero++) {
            etat.echec(Motif.DELAI);
        }
        assertEquals("nominal", donnees(SanteSource.reponse("source-factice", true, etat)).get("etat"));
        etat.echec(Motif.INJOIGNABLE);

        HealthCheckResponse reponse = SanteSource.reponse("source-factice", true, etat);

        assertEquals(HealthCheckResponse.Status.UP, reponse.getStatus());
        assertEquals("degrade", donnees(reponse).get("etat"));
        assertEquals("INJOIGNABLE", donnees(reponse).get("derniere-erreur"));
        assertEquals((long) SanteSource.SEUIL_DEGRADE, donnees(reponse).get("echecs-consecutifs"));
        assertFalse(donnees(reponse).containsKey("derniere-reponse"));
    }
}
