package io.argos.api.comptes;

import static io.argos.testsupport.Api.enTantQue;
import static io.argos.testsupport.Api.moi;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.equalTo;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.Map;

import javax.sql.DataSource;

import jakarta.inject.Inject;

import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.QuarkusTestProfile;
import io.quarkus.test.junit.TestProfile;
import org.junit.jupiter.api.Test;

/**
 * ACC-02-S5 : avec le mode d'inscription {@code ouverte}, une personne authentifiée sans invitation et qui n'est pas
 * l'administrateur plateforme initial obtient un compte, sans administration de la plateforme et sans espace.
 *
 * <p>{@code quentin} n'apparaît dans aucun autre test : son compte n'existe pas avant ce test, les comptes étant
 * conservés d'un test à l'autre.
 */
@QuarkusTest
@TestProfile(InscriptionOuverteTest.ModeOuverte.class)
class InscriptionOuverteTest {

    /** Règle le mode d'inscription sur {@code ouverte}. */
    public static class ModeOuverte implements QuarkusTestProfile {

        @Override
        public Map<String, String> getConfigOverrides() {
            return Map.of("argos.comptes.inscription", "ouverte");
        }
    }

    @Inject
    DataSource dataSource;

    /** ACC-02-S5 : compte créé sans invitation, sans administration de la plateforme, sans espace. */
    @Test
    void inscriptionOuverteCreeLeCompteSansInvitationNiEspace() throws Exception {
        assertEquals(0, compter("SELECT count(*) FROM compte WHERE email = 'quentin@argos.test'"));
        assertEquals(0, compter("SELECT count(*) FROM invitation WHERE lower(email) = 'quentin@argos.test'"));

        moi("quentin").statusCode(200)
                .body("email", equalTo("quentin@argos.test"))
                .body("adminPlateforme", equalTo(false));

        assertEquals(1, compter("SELECT count(*) FROM compte WHERE email = 'quentin@argos.test'"));
        assertEquals(0, compter("SELECT count(*) FROM appartenance a JOIN compte c ON c.id = a.compte_id"
                + " WHERE c.email = 'quentin@argos.test'"));
        enTantQue("quentin").when().get("/api/v1/espaces").then().statusCode(200).body("$", empty());
    }

    private long compter(String sql) throws Exception {
        try (Connection connexion = dataSource.getConnection();
                PreparedStatement requete = connexion.prepareStatement(sql);
                ResultSet resultat = requete.executeQuery()) {
            resultat.next();
            return resultat.getLong(1);
        }
    }
}
