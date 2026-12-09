package io.argos.api;

import static org.hamcrest.Matchers.equalTo;

import java.util.Map;

import jakarta.inject.Inject;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.argos.testsupport.Api;
import io.argos.testsupport.TestDb;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.QuarkusTestProfile;
import io.quarkus.test.junit.TestProfile;

/**
 * Limite de débit par compte de la recherche et du suivi des entités (ENT-02, ENT-03) : le limiteur compte une requête
 * avant la validation de ses paramètres, une requête invalide consomme donc la limite et ne contourne pas le 429.
 */
@QuarkusTest
@TestProfile(LimiteDebitEntitesTest.LimiteBasse.class)
class LimiteDebitEntitesTest {

    private static final int LIMITE = 3;

    /** Trois requêtes par minute (60 en exploitation). */
    public static class LimiteBasse implements QuarkusTestProfile {
        @Override
        public Map<String, String> getConfigOverrides() {
            return Map.of("argos.entites.debit.requetes-par-minute", String.valueOf(LIMITE));
        }
    }

    @Inject
    TestDb baseDeTest;

    @BeforeEach
    void preparer() {
        baseDeTest.reset();
        for (String utilisateur : new String[] {"jules", "ines", "alice"}) {
            Api.assurerCompte(utilisateur);
        }
    }

    /** Les requêtes invalides comptent dans la limite : la suivante est refusée par un 429 avec son délai. */
    @Test
    void uneRequeteInvalideConsommeLaLimite() {
        for (int appel = 0; appel < LIMITE; appel++) {
            Api.enTantQue("jules").when().get("/api/v1/entites?q=a").then().statusCode(400);
        }

        Api.enTantQue("jules").when().get("/api/v1/entites?q=alien").then().statusCode(429).header("Retry-After", "60")
                .body("code", equalTo("LIMITE_DEBIT"));
        Api.enTantQue("jules").contentType("application/json").when().post("/api/v1/entites/tmdb-film:348/suivi").then()
                .statusCode(429);
        Api.enTantQue("jules").when().delete("/api/v1/entites/tmdb-film:348/suivi").then().statusCode(429);
        Api.enTantQue("jules").when().get("/api/v1/entites/tmdb-film:348").then().statusCode(429);
    }

    /** La limite est celle du compte : un autre compte n'est pas affecté. */
    @Test
    void laLimiteEstCelleDuCompte() {
        for (int appel = 0; appel < LIMITE; appel++) {
            Api.enTantQue("ines").when().get("/api/v1/entites").then().statusCode(400);
        }
        Api.enTantQue("ines").when().get("/api/v1/entites?q=alien").then().statusCode(429);

        Api.enTantQue("alice").when().get("/api/v1/entites?q=alien").then().statusCode(200);
    }
}
