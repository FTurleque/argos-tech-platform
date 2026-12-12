package io.argos.emploi;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.SQLException;
import java.util.List;
import java.util.UUID;

import jakarta.inject.Inject;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.argos.testsupport.Api;
import io.argos.testsupport.TestDb;
import io.quarkus.test.junit.QuarkusTest;

/**
 * Tables et fonctions des baromètres (V51, INV-8, EMP-04, EMP-07) : unicité d'une publication par métier, territoire, indicateur
 * et période, contraintes de forme, droits de chaque rôle, couples à collecter et seuil de 5 appliqués en base.
 */
@QuarkusTest
class SchemaEmploiTest {

    private static final List<String> TABLES = List.of("rome_metier", "rome_appellation", "emploi_publication");
    private static final String ETAT_UNICITE = "23505";
    private static final String ETAT_VERIFICATION = "23514";
    private static final String PUBLICATION = """
            INSERT INTO emploi_publication (id, code_rome, territoire, indicateur, periode_debut, periode_fin, valeur_nombre,
                                            valeur_texte, unite, collecte_le)
            VALUES (?, ?, ?, ?, ?::date, ?::date, ?::numeric, ?, ?, now())
            """;
    private static final List<String> COMPTES = List.of("ines", "jules", "lina", "hugo", "karim", "oscar");

    @Inject
    TestDb baseDeTest;

    @BeforeEach
    void preparer() {
        baseDeTest.reset();
    }

    private static String etatSql(IllegalStateException erreur) {
        return erreur.getCause() instanceof SQLException cause ? cause.getSQLState() : "autre";
    }

    private void publication(String territoire, String indicateur, String debut, String fin, Object nombre, String texte,
            String unite) {
        baseDeTest.exec(PUBLICATION, UUID.randomUUID(), "M1805", territoire, indicateur, debut, fin, nombre, texte, unite);
    }

    @Test
    void lesTablesDesBarometresExistent() {
        assertEquals(TABLES, baseDeTest.tablesDuSchema().stream()
                .filter(table -> table.startsWith("rome_") || table.startsWith("emploi_"))
                .sorted(java.util.Comparator.comparingInt(TABLES::indexOf)).toList());
    }

    /** INV-8 : une publication est unique par métier, territoire, indicateur et période ; une autre période reste possible. */
    @Test
    void inv8UneNouvellePeriodeNEffacePasLesPrecedentes() {
        publication("DEP-69", "EMBAUCHES", "2026-04-01", "2026-06-30", 120, null, null);
        publication("DEP-69", "EMBAUCHES", "2026-07-01", "2026-09-30", 130, null, null);
        publication("REG-84", "EMBAUCHES", "2026-04-01", "2026-06-30", 900, null, null);

        IllegalStateException doublon = assertThrows(IllegalStateException.class,
                () -> publication("DEP-69", "EMBAUCHES", "2026-04-01", "2026-06-30", 121, null, null));

        assertEquals(ETAT_UNICITE, etatSql(doublon));
        assertEquals(3, baseDeTest.count("SELECT count(*) FROM emploi_publication"));
    }

    @Test
    void uneValeurEstUnNombreOuUnNiveauJamaisLesDeuxNiAucun() {
        publication("FR", "DIFFICULTES_RECRUTEMENT", "2026-07-01", "2026-09-30", null, "très fortes", null);

        assertEquals(ETAT_VERIFICATION, etatSql(assertThrows(IllegalStateException.class,
                () -> publication("FR", "EMBAUCHES", "2026-07-01", "2026-09-30", 1, "fortes", null))));
        assertEquals(ETAT_VERIFICATION, etatSql(assertThrows(IllegalStateException.class,
                () -> publication("FR", "EMBAUCHES", "2026-07-01", "2026-09-30", null, null, null))));
    }

    /** EMP-06 : seul un salaire porte une unité, parmi les trois que France Travail publie. */
    @Test
    void seulUnSalairePorteUneUniteConnue() {
        publication("FR", "SALAIRE_PROPOSE", "2026-07-01", "2026-09-30", 2900, null, "BRUT_MENSUEL");

        assertEquals(ETAT_VERIFICATION, etatSql(assertThrows(IllegalStateException.class,
                () -> publication("FR", "SALAIRE_PROPOSE", "2026-04-01", "2026-06-30", 2800, null, null))));
        assertEquals(ETAT_VERIFICATION, etatSql(assertThrows(IllegalStateException.class,
                () -> publication("FR", "SALAIRE_PROPOSE", "2026-01-01", "2026-03-31", 2800, null, "NET_MENSUEL"))));
        assertEquals(ETAT_VERIFICATION, etatSql(assertThrows(IllegalStateException.class,
                () -> publication("FR", "EMBAUCHES", "2026-04-01", "2026-06-30", 12, null, "BRUT_MENSUEL"))));
    }

    /** INV-10 : le territoire est FR, une région ou un département ; ABO-12-S4 refuse tout autre code. */
    @Test
    void unTerritoireHorsDeFranceOuMalFormeEstRefuse() {
        publication("DEP-2A", "EMBAUCHES", "2026-07-01", "2026-09-30", 5, null, null);
        publication("DEP-971", "EMBAUCHES", "2026-07-01", "2026-09-30", 5, null, null);
        for (String territoire : List.of("CH-VD", "dep-69", "DEP-6", "REG-123", "FRA", "")) {
            assertEquals(ETAT_VERIFICATION, etatSql(assertThrows(IllegalStateException.class,
                    () -> publication(territoire, "EMBAUCHES", "2026-07-01", "2026-09-30", 5, null, null))), territoire);
        }
    }

    @Test
    void unePeriodeALEnversEstRefusee() {
        assertEquals(ETAT_VERIFICATION, etatSql(assertThrows(IllegalStateException.class,
                () -> publication("FR", "EMBAUCHES", "2026-09-30", "2026-07-01", 1, null, null))));
    }

    @Test
    void unCodeRomeEtUnIndicateurInconnusSontRefuses() {
        assertEquals(ETAT_VERIFICATION, etatSql(assertThrows(IllegalStateException.class,
                () -> baseDeTest.exec(PUBLICATION, UUID.randomUUID(), "m1805", "FR", "EMBAUCHES", "2026-07-01",
                        "2026-09-30", 1, null, null))));
        assertEquals(ETAT_VERIFICATION, etatSql(assertThrows(IllegalStateException.class,
                () -> publication("FR", "CHIFFRE_INVENTE", "2026-07-01", "2026-09-30", 1, null, null))));
    }

    @Test
    void supprimerUnMetierSupprimeSesAppellations() {
        baseDeTest.exec("INSERT INTO rome_metier (code_rome, intitule, intitule_recherche, version)"
                + " VALUES ('M1805', 'Études et développement informatique', 'etudes et developpement informatique', 'v1')");
        baseDeTest.exec("INSERT INTO rome_appellation (code_rome, appellation, appellation_recherche, version)"
                + " VALUES ('M1805', 'Développeur Java', 'developpeur java', 'v1')");

        baseDeTest.exec("DELETE FROM rome_metier WHERE code_rome = 'M1805'");

        assertEquals(0, baseDeTest.count("SELECT count(*) FROM rome_appellation"));
    }

    /** Aucune table ne porte de donnée de compte : seul le rôle technique y a des droits. */
    @Test
    void seulLeRoleTechniqueALesDroits() {
        for (String table : TABLES) {
            assertFalse(droit("argos_app", table), table + " : droit de argos_app");
            assertTrue(droit("argos_technique", table), table + " : droit de argos_technique");
        }
    }

    private boolean droit(String role, String table) {
        return baseDeTest.count("""
                SELECT CASE WHEN has_any_column_privilege(?, ?::regclass, 'SELECT, INSERT, UPDATE')
                             OR has_table_privilege(?, ?::regclass, 'SELECT, INSERT, UPDATE, DELETE, TRUNCATE') THEN 1 ELSE 0 END
                """, role, table, role, table) == 1;
    }

    @Test
    void lesFonctionsPrivilegieesNeSontExecutablesQueParLeRoleTechnique() {
        for (String fonction : List.of("argos_barometres_a_collecter()", "argos_suiveurs_barometres(text[])")) {
            assertEquals(1, baseDeTest.count("SELECT CASE WHEN has_function_privilege('argos_technique', ?, 'EXECUTE')"
                    + " AND NOT has_function_privilege('argos_app', ?, 'EXECUTE') AND NOT has_function_privilege('public', ?,"
                    + " 'EXECUTE') THEN 1 ELSE 0 END", fonction, fonction, fonction), fonction);
        }
    }

    @Test
    void lesFonctionsPrivilegieesFigentLeCheminDeRecherche() {
        assertEquals(2, baseDeTest.count("SELECT count(*) FROM pg_proc WHERE proname IN ('argos_barometres_a_collecter',"
                + " 'argos_suiveurs_barometres') AND prosecdef AND proconfig = ARRAY['search_path=public, pg_temp']"));
    }

    private void suivre(String utilisateur, String valeur, String etat, String portee) {
        UUID compte = Api.compte(utilisateur);
        baseDeTest.exec("""
                INSERT INTO subscription (id, scope, owner_user_id, filters, channel, frequency, mandatory, state, created_at, profil)
                VALUES (?, ?, ?, ?::jsonb, 'IN_APP', 'DAILY', false, ?, now(), ?)
                """, UUID.randomUUID(), portee, compte, "[{\"type\":\"BAROMETRE\",\"value\":\"" + valeur + "\"}]", etat,
                "PERSONAL".equals(portee) ? "emploi" : null);
    }

    /** EMP-04-S1 : un couple suivi par plusieurs comptes est rendu une fois ; un abonnement suspendu n'en fait pas un couple. */
    @Test
    void lesCouplesACollecterSontDistinctsEtActifs() {
        suivre("ines", "M1805:DEP-69", "ACTIVE", "PERSONAL");
        suivre("jules", "M1805:DEP-69", "ACTIVE", "PERSONAL");
        suivre("ines", "M1805:FR", "ACTIVE", "PERSONAL");
        suivre("lina", "D1102:REG-84", "SUSPENDED", "PERSONAL");

        List<String> couples = baseDeTest.strings("SELECT code_rome || '|' || territoire FROM argos_barometres_a_collecter()");

        assertEquals(List.of("M1805|DEP-69", "M1805|FR"), couples);
    }

    /** EMP-07-S1 : le seuil de 5 est appliqué en base ; la fonction ne rend aucun compte. */
    @Test
    void leNombreDeComptesNEstRenduQuAPartirDeCinq() {
        for (String utilisateur : COMPTES.subList(0, 4)) {
            suivre(utilisateur, "M1805:DEP-69", "ACTIVE", "PERSONAL");
        }
        assertEquals(0, baseDeTest.count("SELECT count(*) FROM argos_suiveurs_barometres(ARRAY['M1805:DEP-69'])"));

        suivre(COMPTES.get(4), "M1805:DEP-69", "ACTIVE", "PERSONAL");
        suivre(COMPTES.get(4), "M1805:DEP-69", "ACTIVE", "PERSONAL");

        assertEquals(List.of("M1805:DEP-69|5"),
                baseDeTest.strings("SELECT barometre || '|' || comptes FROM argos_suiveurs_barometres(ARRAY['M1805:DEP-69'])"));
    }
}
