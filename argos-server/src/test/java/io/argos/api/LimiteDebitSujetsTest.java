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
 * Limite de débit par compte du catalogue des sujets (SUJ-16) : le limiteur compte une requête avant la validation de ses
 * paramètres, une requête invalide consomme donc la limite et ne contourne pas le 429.
 */
@QuarkusTest
@TestProfile(LimiteDebitSujetsTest.LimiteBasse.class)
class LimiteDebitSujetsTest {

    private static final int LIMITE = 3;

    /** Trois requêtes par minute (60 en exploitation). */
    public static class LimiteBasse implements QuarkusTestProfile {
        @Override
        public Map<String, String> getConfigOverrides() {
            return Map.of("argos.sujets.debit.requetes-par-minute", String.valueOf(LIMITE));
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

    /** SUJ-16-S4 : les requêtes à paramètre invalide comptent : la suivante est refusée par un 429 avec son délai. */
    @Test
    void suj16S4RequeteInvalideComptee() {
        for (int appel = 0; appel < LIMITE; appel++) {
            Api.enTantQue("jules").when().get("/api/v1/sujets?suivis=x").then().statusCode(400);
        }

        Api.enTantQue("jules").when().get("/api/v1/sujets?suivis=x").then().statusCode(429).header("Retry-After", "60")
                .body("code", equalTo("LIMITE_DEBIT"));
        Api.enTantQue("jules").when().get("/api/v1/sujets").then().statusCode(429).body("code", equalTo("LIMITE_DEBIT"));
    }

    /** SUJ-16-S3 : la limite est celle du compte ; un autre compte est servi, le compte limité reste refusé. */
    @Test
    void suj16S3LimitePropreAuCompte() {
        for (int appel = 0; appel < LIMITE; appel++) {
            Api.enTantQue("ines").when().get("/api/v1/sujets?q=" + "x".repeat(SujetsResource.RECHERCHE_MAX + 1)).then()
                    .statusCode(400);
        }
        Api.enTantQue("ines").when().get("/api/v1/sujets").then().statusCode(429);

        Api.enTantQue("alice").when().get("/api/v1/sujets").then().statusCode(200);
        Api.enTantQue("ines").when().get("/api/v1/sujets").then().statusCode(429);
    }
}
