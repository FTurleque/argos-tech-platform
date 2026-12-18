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
 * Limite de débit par compte des baromètres du marché du travail (EMP-02) : le limiteur compte une requête avant la
 * validation de ses paramètres, une requête invalide consomme donc la limite et ne contourne pas le 429.
 */
@QuarkusTest
@TestProfile(LimiteDebitBarometresTest.LimiteBasse.class)
class LimiteDebitBarometresTest {

    private static final int LIMITE = 3;

    private static final String METIERS = "/api/v1/emploi/metiers";

    /** Trois requêtes par minute (60 en exploitation). */
    public static class LimiteBasse implements QuarkusTestProfile {
        @Override
        public Map<String, String> getConfigOverrides() {
            return Map.of("argos.emploi.debit.requetes-par-minute", String.valueOf(LIMITE));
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

    /** Les requêtes sans texte cherché comptent dans la limite : la suivante est refusée par un 429 avec son délai. */
    @Test
    void uneRequeteInvalideConsommeLaLimite() {
        for (int appel = 0; appel < LIMITE; appel++) {
            Api.enTantQue("jules").when().get(METIERS).then().statusCode(400);
        }

        Api.enTantQue("jules").when().get(METIERS).then().statusCode(429).header("Retry-After", "60")
                .body("code", equalTo("LIMITE_DEBIT"));
    }

    /** La limite est celle du compte : un autre compte n'est pas affecté. */
    @Test
    void laLimiteEstCelleDuCompte() {
        for (int appel = 0; appel < LIMITE; appel++) {
            Api.enTantQue("ines").when().get(METIERS).then().statusCode(400);
        }
        Api.enTantQue("ines").when().get(METIERS).then().statusCode(429);

        Api.enTantQue("alice").when().get("/api/v1/emploi/territoires").then().statusCode(200);
    }
}
