package io.argos.scm;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.net.URI;
import java.time.Clock;
import java.time.Duration;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import io.argos.commun.http.LectureTropLongue;
import io.argos.testsupport.ServeurHttpSimule;
import io.argos.testsupport.ServeurHttpSimule.Rythme;
import io.argos.testsupport.ServeurHttpSimule.Stub;

/** Lecture HTTP d'une forge face à un serveur simulé qui se tait après ses en-têtes (EXP-30). */
class ForgeHttpTest {

    private static final long TAILLE_MAX = 4_096;

    /** EXP-30-S1 : une forge muette échoue comme un délai dépassé, sans jeton ni adresse complète dans le message. */
    @Test
    @Timeout(20)
    void exp30S1UneForgeMuetteEstUnDelaiDepasse() {
        try (ServeurHttpSimule serveur = ServeurHttpSimule.demarrer()) {
            serveur.programmer("/projets/1", Stub.muet("{"));
            ForgeHttp forge = new ForgeHttp(Duration.ofMillis(400), Clock.systemUTC());
            URI uri = URI.create(serveur.base() + "/projets/1");
            Optional<String> jeton = Optional.of("jeton-factice");

            ScmException echec = assertThrows(ScmException.class, () -> forge.get(uri, jeton, false, null, TAILLE_MAX));

            assertEquals("délai dépassé pour localhost", echec.getMessage());
            assertInstanceOf(LectureTropLongue.class, echec.getCause(), "arrêt pendant la lecture du corps");
        }
    }

    /** Un quota épuisé annoncé par les en-têtes met la forge en pause, même si le corps de la réponse ne vient pas. */
    @Test
    @Timeout(20)
    void unQuotaEpuiseDontLeCorpsResteMuetEstReconnu() {
        try (ServeurHttpSimule serveur = ServeurHttpSimule.demarrer()) {
            serveur.programmer("/projets/1", new Stub(429, "{", Map.of("Retry-After", "60"), false, null, Rythme.MUET));
            ForgeHttp forge = new ForgeHttp(Duration.ofMillis(400), Clock.systemUTC());
            URI uri = URI.create(serveur.base() + "/projets/1");
            Optional<String> sansJeton = Optional.empty();

            assertThrows(QuotaEpuise.class, () -> forge.get(uri, sansJeton, true, null, TAILLE_MAX));
        }
    }
}
