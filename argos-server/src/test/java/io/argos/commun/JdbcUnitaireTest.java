package io.argos.commun;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.sql.Array;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

import javax.sql.DataSource;

import org.junit.jupiter.api.Test;

import io.argos.testsupport.DataSourceEnPanne;

/** Utilitaire JDBC (ARCH-0053), sans base : traduction des erreurs SQL et libération des tableaux liés. */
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
    void unTableauLieEstLibere() throws SQLException {
        List<String> appels = new ArrayList<>();

        Jdbc.parametres(new Jdbc.Tableau("text", List.of("a"))).lier(requete(appels, null, null));

        assertEquals(List.of("createArrayOf", "setArray", "free"), appels);
    }

    @Test
    void lEchecDeLaLiaisonDUnTableauResteLaCauseQuandSaLiberationEchoueAussi() {
        List<String> appels = new ArrayList<>();
        SQLException liaison = new SQLException("liaison refusée");
        SQLException liberation = new SQLException("libération refusée");
        PreparedStatement requete = requete(appels, liaison, liberation);

        SQLException erreur = assertThrows(SQLException.class,
                () -> Jdbc.parametres(new Jdbc.Tableau("text", List.of("a"))).lier(requete));

        assertEquals(List.of("createArrayOf", "setArray", "free"), appels);
        assertSame(liaison, erreur);
        assertArrayEquals(new Throwable[] {liberation}, erreur.getSuppressed());
    }

    /**
     * Requête préparée simulée : note les appels qui concernent les tableaux SQL ; {@code setArray} et {@code free}
     * lèvent l'erreur donnée, {@code null} pour réussir.
     */
    private static PreparedStatement requete(List<String> appels, SQLException surLiaison, SQLException surLiberation) {
        Array tableauSql = simuler(Array.class, (proxy, methode, arguments) -> {
            appels.add(methode.getName());
            if (surLiberation != null) {
                throw surLiberation;
            }
            return null;
        });
        Connection connexion = simuler(Connection.class, (proxy, methode, arguments) -> {
            appels.add(methode.getName());
            return tableauSql;
        });
        return simuler(PreparedStatement.class, (proxy, methode, arguments) -> {
            if ("getConnection".equals(methode.getName())) {
                return connexion;
            }
            appels.add(methode.getName());
            if (surLiaison != null) {
                throw surLiaison;
            }
            return null;
        });
    }

    private static <T> T simuler(Class<T> type, InvocationHandler comportement) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] {type}, comportement));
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

