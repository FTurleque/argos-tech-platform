package io.argos.api.comptes;

import static io.argos.testsupport.Api.moi;
import static org.hamcrest.Matchers.equalTo;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.sql.SQLException;
import java.util.UUID;

import jakarta.inject.Inject;

import io.argos.testsupport.TestDb;
import io.quarkus.test.junit.QuarkusTest;
import org.junit.jupiter.api.Test;

/** ACC-27 : une personne n'a qu'un compte, retrouvé à chaque connexion (un compte par sujet OIDC). */
@QuarkusTest
class CompteUniqueParSujetTest {

    /** État SQL de PostgreSQL pour une violation de contrainte d'unicité. */
    private static final String ETAT_VIOLATION_UNICITE = "23505";

    @Inject
    TestDb baseDeTest;

    /** ACC-27-S1 : deux connexions successives d'une personne qui a un compte renvoient le même compte. */
    @Test
    void reconnexionRetrouveLeMemeCompte() {
        moi("alice").statusCode(200);
        String compte = baseDeTest.string("SELECT id::text FROM compte WHERE email = 'alice@argos.test'");

        moi("alice").statusCode(200).body("id", equalTo(compte));
        moi("alice").statusCode(200).body("id", equalTo(compte));

        assertEquals(1, baseDeTest.count("SELECT count(*) FROM compte WHERE email = 'alice@argos.test'"));
    }

    /** ACC-27-S2 : la base refuse un second compte pour le sujet d'un compte existant ; le compte existant reste. */
    @Test
    void secondCompteDuMemeSujetRefuse() {
        moi("alice").statusCode(200);
        String sujet = baseDeTest.string("SELECT sujet_oidc FROM compte WHERE email = 'alice@argos.test'");
        String compte = baseDeTest.string("SELECT id::text FROM compte WHERE sujet_oidc = ?", sujet);

        IllegalStateException refus = assertThrows(IllegalStateException.class, () -> baseDeTest.exec(
                "INSERT INTO compte (id, sujet_oidc, nom_affiche) VALUES (?, ?, 'Doublon')", UUID.randomUUID(), sujet));
        SQLException cause = assertInstanceOf(SQLException.class, refus.getCause());
        assertEquals(ETAT_VIOLATION_UNICITE, cause.getSQLState(), "refus par la contrainte d'unicité du sujet");

        assertEquals(1, baseDeTest.count("SELECT count(*) FROM compte WHERE sujet_oidc = ?", sujet));
        assertEquals(compte, baseDeTest.string("SELECT id::text FROM compte WHERE sujet_oidc = ?", sujet));
    }
}
