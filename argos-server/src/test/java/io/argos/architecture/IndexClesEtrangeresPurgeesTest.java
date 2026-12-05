package io.argos.architecture;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.sql.Array;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import jakarta.inject.Inject;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.junit.jupiter.api.Test;

import io.argos.testsupport.TestDb;
import io.quarkus.test.junit.QuarkusTest;

/**
 * Index des clés étrangères des tables purgées (EXP-17-S8, AUD-PER-39) : PostgreSQL vérifie une clé étrangère à la
 * suppression de chaque ligne référencée en cherchant dans la table qui la porte. Toute clé étrangère qui référence une
 * table de journal, d'échec ou d'historique ({@link ConservationCompleteTest#JOURNAUX_ET_HISTORIQUES}, supprimée par une
 * règle de conservation, par une tâche dédiée ou avec son entité) a donc un index B-tree valide, sans expression, dont
 * les premières colonnes clés sont, dans l'ordre, celles de la clé étrangère. L'index est complet, ou partiel de seul
 * prédicat « colonne de la clé {@code IS NOT NULL} » : la recherche par égalité de la vérification implique ce prédicat.
 * Une clé ajoutée sans index fait échouer le test. La règle est volontairement plus stricte que le planificateur : un
 * index mené par une partie de la clé, ou lu par saut, n'est pas retenu.
 */
@QuarkusTest
class IndexClesEtrangeresPurgeesTest {

    private static final String TABLE_EXEMPLE = "exemple_cle_sans_index";
    private static final String CLE_EXEMPLE = TABLE_EXEMPLE + "." + TABLE_EXEMPLE + "_evenement_fkey";
    private static final Set<String> TABLE_REFERENCEE = Set.of("ops_event");
    private static final ObjectMapper JSON = new ObjectMapper();

    /**
     * Clés étrangères du schéma {@code public} vers les tables données, sans index B-tree valide mené par leurs colonnes.
     * Les colonnes incluses ({@code INCLUDE}) ne comptent pas. La comparaison passe par le texte des listes de colonnes,
     * insensible à la borne inférieure des tableaux.
     */
    private static final String CLES_SANS_INDEX = """
            SELECT cle.conrelid::regclass::text || '.' || cle.conname
            FROM pg_constraint cle
            WHERE cle.contype = 'f'
              AND cle.connamespace = 'public'::regnamespace
              AND cle.confrelid::regclass::text = ANY (?)
              AND NOT EXISTS (
                  SELECT 1 FROM pg_index idx
                  JOIN pg_class index_lu ON index_lu.oid = idx.indexrelid
                  JOIN pg_am methode ON methode.oid = index_lu.relam
                  WHERE idx.indrelid = cle.conrelid
                    AND idx.indisvalid
                    AND methode.amname = 'btree'
                    AND cardinality(cle.conkey) <= idx.indnkeyatts
                    AND idx.indexprs IS NULL
                    AND (idx.indpred IS NULL OR pg_get_expr(idx.indpred, idx.indrelid) IN (
                        SELECT '(' || quote_ident(colonne.attname) || ' IS NOT NULL)'
                        FROM pg_attribute colonne
                        WHERE colonne.attrelid = cle.conrelid AND colonne.attnum = ANY (cle.conkey)))
                    AND array_to_string((string_to_array(idx.indkey::text, ' '))[1:cardinality(cle.conkey)], ' ')
                        = array_to_string(cle.conkey, ' '))
            ORDER BY 1
            """;

    @Inject
    TestDb baseDeTest;

    @Test
    void chaqueCleEtrangereVersUneTablePurgeeEstIndexee() throws SQLException {
        assertEquals(Set.of(), clesSansIndex(ConservationCompleteTest.JOURNAUX_ET_HISTORIQUES.keySet()),
                "clé étrangère vers une table purgée sans index mené par ses colonnes : à indexer par une migration");
    }

    /** Preuve du contrôle : une clé sans index est signalée ; les index qui ne la servent pas ne la couvrent pas. */
    @Test
    void uneCleSansIndexEstSignalee() throws SQLException {
        try {
            creerTableExemple();
            assertEquals(Set.of(CLE_EXEMPLE), clesSansIndex(TABLE_REFERENCEE));

            creerIndex("_nature", "(evenement) WHERE nature IS NOT NULL");
            creerIndex("_seconde", "(nature, evenement)");
            creerIndex("_inclus", "(nature) INCLUDE (evenement)");
            baseDeTest.exec("CREATE INDEX " + TABLE_EXEMPLE + "_bloc ON " + TABLE_EXEMPLE + " USING brin (evenement)");
            assertEquals(Set.of(CLE_EXEMPLE), clesSansIndex(TABLE_REFERENCEE),
                    "index partiel sur une autre colonne, clé hors de tête, colonne incluse ou BRIN : non retenus");
        } finally {
            baseDeTest.exec("DROP TABLE IF EXISTS " + TABLE_EXEMPLE);
        }
    }

    /** Preuve du contrôle : un index partiel « IS NOT NULL » mené par la clé la couvre et sert sa vérification. */
    @Test
    void unIndexPartielNonNulMeneParLaCleLaCouvre() throws SQLException {
        try {
            creerTableExemple();
            creerIndex("_evenement", "(evenement, nature) WHERE evenement IS NOT NULL");
            assertEquals(Set.of(), clesSansIndex(TABLE_REFERENCEE), "un index mené par la colonne de la clé, non nulle, suffit");
            assertEquals(TABLE_EXEMPLE + "_evenement", indexDeLaVerification(),
                    "la recherche par égalité de la vérification emploie l'index partiel « IS NOT NULL »");
        } finally {
            baseDeTest.exec("DROP TABLE IF EXISTS " + TABLE_EXEMPLE);
        }
    }

    private void creerTableExemple() {
        baseDeTest.exec("CREATE TABLE " + TABLE_EXEMPLE
                + " (id uuid PRIMARY KEY, nature text, evenement uuid REFERENCES ops_event (id))");
    }

    private void creerIndex(String suffixe, String definition) {
        baseDeTest.exec("CREATE INDEX " + TABLE_EXEMPLE + suffixe + " ON " + TABLE_EXEMPLE + " " + definition);
    }

    /**
     * Index lu par la recherche de la vérification de la clé de l'exemple ({@code WHERE evenement = $1}, plan générique),
     * parcours séquentiel désactivé pour une table vide.
     */
    private String indexDeLaVerification() throws SQLException {
        try (Connection connexion = baseDeTest.connexionProprietaire(); Statement instruction = connexion.createStatement()) {
            instruction.execute("SET plan_cache_mode = force_generic_plan");
            instruction.execute("SET enable_seqscan = off");
            instruction.execute("PREPARE verification (uuid) AS SELECT 1 FROM " + TABLE_EXEMPLE + " WHERE evenement = $1");
            try (ResultSet plan = instruction.executeQuery("EXPLAIN (FORMAT JSON) EXECUTE verification (NULL)")) {
                plan.next();
                return JSON.readTree(plan.getString(1)).findValuesAsText("Index Name").stream().findFirst().orElse("");
            } catch (JsonProcessingException illisible) {
                throw new SQLException("plan illisible", illisible);
            }
        }
    }

    private Set<String> clesSansIndex(Set<String> tablesPurgees) throws SQLException {
        Set<String> cles = new TreeSet<>();
        try (Connection connexion = baseDeTest.connexionProprietaire();
                PreparedStatement requete = connexion.prepareStatement(CLES_SANS_INDEX)) {
            Array tables = connexion.createArrayOf("text", List.copyOf(tablesPurgees).toArray());
            requete.setArray(1, tables);
            try (ResultSet lignes = requete.executeQuery()) {
                while (lignes.next()) {
                    cles.add(lignes.getString(1));
                }
            }
        }
        return cles;
    }
}
