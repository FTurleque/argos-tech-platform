package io.argos.api;

import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasKey;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Properties;
import java.util.UUID;

import jakarta.inject.Inject;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.argos.testsupport.Api;
import io.argos.testsupport.TestDb;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.QuarkusTestProfile;
import io.quarkus.test.junit.TestProfile;
import io.restassured.RestAssured;
import io.restassured.response.ValidatableResponse;

/**
 * Limite de débit du catalogue et du suivi des sujets à sa valeur d'exploitation, 60 requêtes par minute et par compte
 * (SUJ-16). Chaque test emploie son propre compte : les compteurs vivent aussi longtemps que l'application de test.
 */
@QuarkusTest
@TestProfile(LimiteDebitSujetsValeurTest.LimiteDExploitation.class)
class LimiteDebitSujetsValeurTest {

    private static final String CLE = "argos.sujets.debit.requetes-par-minute";
    private static final String CATALOGUE = "/api/v1/sujets";
    private static final String SUIVI = "/api/v1/sujets/python/suivi";

    /** Limite publiée par {@code application.properties}, que le profil de test relève ailleurs. */
    public static class LimiteDExploitation implements QuarkusTestProfile {
        @Override
        public Map<String, String> getConfigOverrides() {
            try (InputStream fichier = Files.newInputStream(Path.of("src", "main", "resources", "application.properties"))) {
                Properties proprietes = new Properties();
                proprietes.load(fichier);
                return Map.of(CLE, proprietes.getProperty(CLE));
            } catch (IOException illisible) {
                throw new UncheckedIOException(illisible);
            }
        }
    }

    @Inject
    TestDb baseDeTest;

    @BeforeEach
    void preparer() {
        baseDeTest.reset();
    }

    /** Fait le nombre de requêtes donné au catalogue, toutes admises, avec un seul jeton. */
    private static void consommer(String jeton, int nombre) {
        for (int appel = 0; appel < nombre; appel++) {
            catalogue(jeton).statusCode(200);
        }
    }

    private static ValidatableResponse catalogue(String jeton) {
        return RestAssured.given().auth().oauth2(jeton).when().get(CATALOGUE).then();
    }

    private static ValidatableResponse suivre(String jeton) {
        return RestAssured.given().auth().oauth2(jeton).when().post(SUIVI).then();
    }

    private static void refusLimite(ValidatableResponse reponse) {
        reponse.statusCode(429).header("Retry-After", "60").body("code", equalTo("LIMITE_DEBIT"))
                .body("$", not(hasKey("items")));
    }

    private long refus(UUID compte, String ressource) {
        return baseDeTest.count("SELECT count(*) FROM refus_acces WHERE compte_id = ?"
                + " AND motif = 'LIMITE_DEBIT' AND ressource = ?", compte, ressource);
    }

    private long abonnements(UUID compte) {
        return baseDeTest.count("SELECT count(*) FROM subscription WHERE owner_user_id = ?", compte);
    }

    /** SUJ-16-S1 : après 59 requêtes dans la minute, la soixantième est admise et rend une page du catalogue. */
    @Test
    void suj16S1SoixantiemeRequeteDuCompteAdmise() {
        Api.assurerCompte("jules");
        String jeton = Api.jeton("jules");
        consommer(jeton, 59);

        catalogue(jeton).statusCode(200).body("total", equalTo(10)).body("items.size()", equalTo(10));
    }

    /**
     * SUJ-16-S2 : après 60 requêtes dans la minute, le catalogue puis le suivi sont refusés par un 429 ; aucun sujet n'est
     * restitué, aucun abonnement créé, chaque refus est journalisé. Un autre compte suit le même sujet.
     */
    @Test
    void suj16S2SoixanteEtUniemeRequeteDuCompteRefusee() {
        UUID ines = Api.compte("ines");
        String jeton = Api.jeton("ines");
        consommer(jeton, 60);

        refusLimite(catalogue(jeton));
        refusLimite(suivre(jeton));

        assertEquals(0, abonnements(ines));
        assertEquals(1, refus(ines, "GET " + CATALOGUE));
        assertEquals(1, refus(ines, "POST " + SUIVI));

        UUID alice = Api.compte("alice");
        suivre(Api.jeton("alice")).statusCode(201);
        assertEquals(1, abonnements(alice), "la même demande d'un compte sous la limite crée l'abonnement");
    }
}
