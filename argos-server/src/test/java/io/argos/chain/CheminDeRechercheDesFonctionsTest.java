package io.argos.chain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

import jakarta.inject.Inject;

import org.junit.jupiter.api.Test;

import io.argos.testsupport.BaseJetable;
import io.argos.testsupport.TestDb;
import io.quarkus.test.junit.QuarkusTest;

/**
 * Chemin de recherche des fonctions {@code SECURITY DEFINER} du schéma {@code public} (migration V54, changement
 * {@code enrichir-ma-veille}) : chacune fige {@code search_path = public, pg_temp}, le schéma temporaire en dernier,
 * pour qu'un objet temporaire créé par l'appelant ne masque jamais une table ou une fonction de {@code public}, et
 * aucune n'est exécutable par PUBLIC.
 */
@QuarkusTest
class CheminDeRechercheDesFonctionsTest {

    /** Nombre de fonctions privilégiées du schéma {@code public}. */
    private static final String NOMBRE_FONCTIONS_PRIVILEGIEES = """
            SELECT count(*) FROM pg_proc p WHERE p.prosecdef AND p.pronamespace = 'public'::regnamespace""";

    /** Fonctions privilégiées du schéma {@code public} dont les réglages ne sont pas exactement le chemin attendu. */
    private static final String FONCTIONS_SANS_CHEMIN_FIGE = """
            SELECT p.oid::regprocedure::text || ' : ' || coalesce(p.proconfig::text, 'aucun réglage')
            FROM pg_proc p
            WHERE p.prosecdef AND p.pronamespace = 'public'::regnamespace
              AND p.proconfig IS DISTINCT FROM ARRAY['search_path=public, pg_temp']
            ORDER BY 1""";

    /** Fonctions privilégiées du schéma {@code public} exécutables par PUBLIC (droits par défaut ou accordés). */
    private static final String FONCTIONS_EXECUTABLES_PAR_PUBLIC = """
            SELECT p.oid::regprocedure::text
            FROM pg_proc p
            WHERE p.prosecdef AND p.pronamespace = 'public'::regnamespace
              AND (p.proacl IS NULL OR EXISTS (SELECT 1 FROM aclexplode(p.proacl) droit WHERE droit.grantee = 0))
            ORDER BY 1""";

    /**
     * Routines du schéma {@code public} : signature, mode privilégié, propriétaire, empreinte du corps, droits
     * d'exécution et, pour une routine non privilégiée, ses réglages.
     */
    private static final String SIGNATURES_CORPS_ET_DROITS = """
            SELECT p.oid::regprocedure::text || '|' || p.prosecdef || '|' || pg_get_userbyid(p.proowner)
                   || '|' || md5(p.prosrc) || '|' || coalesce(p.proacl::text, '')
                   || '|' || CASE WHEN p.prosecdef THEN '' ELSE coalesce(p.proconfig::text, '') END
            FROM pg_proc p WHERE p.pronamespace = 'public'::regnamespace ORDER BY 1""";

    @Inject
    TestDb baseDeTest;

    @Test
    void chaqueFonctionPrivilegieeFigeLeCheminDeRechercheAvecLeSchemaTemporaireEnDernier() {
        assertTrue(baseDeTest.count(NOMBRE_FONCTIONS_PRIVILEGIEES) > 0, "le schéma public doit porter des fonctions SECURITY DEFINER");
        assertEquals(List.of(), baseDeTest.strings(FONCTIONS_SANS_CHEMIN_FIGE));
    }

    @Test
    void aucuneFonctionPrivilegieeNEstExecutableParPublic() {
        assertEquals(List.of(), baseDeTest.strings(FONCTIONS_EXECUTABLES_PAR_PUBLIC));
    }

    /**
     * La migration ne change que le chemin de recherche des routines privilégiées : corps, propriétaire et droits
     * d'exécution restent ceux d'avant, et les autres routines gardent leurs réglages.
     */
    @Test
    void laMigrationNeChangeQueLeCheminDeRechercheDesRoutinesPrivilegiees() throws SQLException {
        try (BaseJetable jetable = BaseJetable.creer("argos_migration_v54")) {
            jetable.migrer("50");
            List<String> avant;
            try (Connection connexion = jetable.connecter()) {
                avant = lignes(connexion, SIGNATURES_CORPS_ET_DROITS);
            }
            jetable.migrer("54");
            try (Connection connexion = jetable.connecter()) {
                assertFalse(avant.isEmpty());
                assertTrue(lignes(connexion, SIGNATURES_CORPS_ET_DROITS).containsAll(avant));
            }
        }
    }

    private static List<String> lignes(Connection connexion, String sql) throws SQLException {
        List<String> resultats = new ArrayList<>();
        try (PreparedStatement requete = connexion.prepareStatement(sql); ResultSet resultat = requete.executeQuery()) {
            while (resultat.next()) {
                resultats.add(resultat.getString(1));
            }
        }
        return resultats;
    }
}
