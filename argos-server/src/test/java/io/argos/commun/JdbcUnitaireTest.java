package io.argos.commun;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.SQLException;

import javax.sql.DataSource;

import org.junit.jupiter.api.Test;

import io.argos.testsupport.DataSourceEnPanne;

/** Traduction unique des erreurs SQL de l'utilitaire JDBC (ADR-0037), sans base. */
class JdbcUnitaireTest {

    private static final int LONGUEUR_SQL = 200;
    private static final int LONGUEUR_MESSAGE_MAX = 130;

    @Test
    void laTraductionTronqueUnLongSql() {
        ErreurBase erreur = Jdbc.traduire("SELECT\n    " + "x".repeat(LONGUEUR_SQL), new SQLException("cause"));
        assertTrue(erreur.getMessage().length() < LONGUEUR_MESSAGE_MAX);
        assertNotNull(erreur.getCause());
    }

    @Test
    void uneSourceInjoignableEstTraduiteAvecLeNomDeLOperation() {
        DataSource injoignable = DataSourceEnPanne.creer();
        ErreurBase lecture = assertThrows(ErreurBase.class,
                () -> Jdbc.surConnexion(injoignable, "lecture d'essai impossible", connexion -> 0));
        ErreurBase ouverture = assertThrows(ErreurBase.class, () -> Jdbc.ouvrir(injoignable, "ouverture d'essai impossible"));
        assertEquals("lecture d'essai impossible", lecture.getMessage());
        assertEquals("ouverture d'essai impossible", ouverture.getMessage());
        assertInstanceOf(SQLException.class, lecture.getCause());
        assertFalse(lecture.violationUnicite());
    }

    @Test
    void uneErreurSansCauseSqlNEstAucunRefusDeLaBase() {
        ErreurBase erreur = new ErreurBase("essai", new IllegalArgumentException("cause"));
        assertFalse(erreur.violationUnicite());
        assertFalse(erreur.violationCleEtrangere());
        assertFalse(erreur.droitRefuse());
        assertTrue(Jdbc.traduire("SELECT 1", new SQLException("refus", "42501")).droitRefuse());
    }
}

