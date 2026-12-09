package io.argos.entites;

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

import io.argos.testsupport.TestDb;
import io.quarkus.test.junit.QuarkusTest;

/**
 * Tables des entités (ENT-01, INV-1, INV-2) : unicité d'un événement par entité, pays et type de sortie, rattachement
 * d'un article par deux indices au moins, suppression en cascade avec l'entité, droits de chaque rôle.
 */
@QuarkusTest
class SchemaEntitesTest {

    private static final List<String> TABLES = List.of("entite", "entite_evenement", "entite_evenement_historique",
            "entite_article", "entite_signalement");
    private static final String ETAT_UNICITE = "23505";
    private static final String ETAT_VERIFICATION = "23514";

    @Inject
    TestDb baseDeTest;

    @BeforeEach
    void preparer() {
        baseDeTest.reset();
        baseDeTest.exec("""
                INSERT INTO entite (identifiant, source, type, nom, mis_a_jour_le)
                VALUES ('tmdb-film:348', 'tmdb-film', 'FILM', 'Alien', now())
                """);
    }

    private static String etatSql(IllegalStateException erreur) {
        return erreur.getCause() instanceof SQLException cause ? cause.getSQLState() : "autre";
    }

    private void evenement(UUID id, String pays, String type, String date) {
        baseDeTest.exec("""
                INSERT INTO entite_evenement (id, entite, pays, type_sortie, date_sortie, statut, observe_le)
                VALUES (?, 'tmdb-film:348', ?, ?, ?::date, 'ANNONCE', now())
                """, id, pays, type, date);
    }

    @Test
    void lesCinqTablesExistent() {
        assertEquals(TABLES, baseDeTest.tablesDuSchema().stream().filter(table -> table.startsWith("entite")).sorted(
                java.util.Comparator.comparingInt(TABLES::indexOf)).toList());
    }

    /** INV-2 : un événement est unique par entité, pays et type de sortie ; un autre pays ou type reste possible. */
    @Test
    void inv2UnEvenementEstUniqueParEntitePaysEtType() {
        evenement(UUID.randomUUID(), "FR", "SALLE", "2026-03-12");
        evenement(UUID.randomUUID(), "US", "SALLE", "2026-03-12");
        evenement(UUID.randomUUID(), "FR", "NUMERIQUE", "2026-06-01");

        IllegalStateException refus = assertThrows(IllegalStateException.class,
                () -> evenement(UUID.randomUUID(), "FR", "SALLE", "2026-04-16"));

        assertEquals(ETAT_UNICITE, etatSql(refus));
        assertEquals(3, baseDeTest.count("SELECT count(*) FROM entite_evenement"));
    }

    @Test
    void unPaysSeLitEnDeuxLettresMajuscules() {
        IllegalStateException refus = assertThrows(IllegalStateException.class,
                () -> evenement(UUID.randomUUID(), "fr", "SALLE", "2026-03-12"));

        assertEquals(ETAT_VERIFICATION, etatSql(refus));
    }

    /** ENT-09 : un article n'est rattaché qu'avec deux indices au moins ; un couple article et entité est unique. */
    @Test
    void ent09UnArticleSeRattacheParDeuxIndicesAuMoins() {
        UUID article = UUID.randomUUID();
        String sql = "INSERT INTO entite_article (element_id, entite, indices, rattache_le)"
                + " VALUES (?, 'tmdb-film:348', ?::text[], now())";

        IllegalStateException unSeul = assertThrows(IllegalStateException.class,
                () -> baseDeTest.exec(sql, article, "{Alien}"));
        assertEquals(ETAT_VERIFICATION, etatSql(unSeul));

        baseDeTest.exec(sql, article, "{Alien,Weaver}");
        IllegalStateException doublon = assertThrows(IllegalStateException.class,
                () -> baseDeTest.exec(sql, article, "{Alien,Ripley}"));
        assertEquals(ETAT_UNICITE, etatSql(doublon));
    }

    /** Un indice ou un alias vide ou absent est refusé par la base : il ferait échouer la lecture de toute l'entité. */
    @Test
    void unIndiceOuUnAliasVideOuAbsentEstRefuse() {
        String article = "INSERT INTO entite_article (element_id, entite, indices, rattache_le)"
                + " VALUES (?, 'tmdb-film:348', ?::text[], now())";
        for (String indices : List.of("{Alien,NULL}", "{Alien,\"\"}")) {
            IllegalStateException refus = assertThrows(IllegalStateException.class,
                    () -> baseDeTest.exec(article, UUID.randomUUID(), indices));
            assertEquals(ETAT_VERIFICATION, etatSql(refus), indices);
        }
        for (String alias : List.of("{NULL}", "{\"\"}")) {
            IllegalStateException refus = assertThrows(IllegalStateException.class,
                    () -> baseDeTest.exec("UPDATE entite SET alias = ?::text[]", alias));
            assertEquals(ETAT_VERIFICATION, etatSql(refus), alias);
        }
    }

    /** L'identifiant commence par la source suivie de deux-points, sans que « _ » ou « % » de la source soient des jokers. */
    @Test
    void unIdentifiantCommenceParSaSourceExactement() {
        String sql = "INSERT INTO entite (identifiant, source, type, nom, mis_a_jour_le) VALUES (?, ?, 'FILM', 'X', now())";

        IllegalStateException autreSource = assertThrows(IllegalStateException.class,
                () -> baseDeTest.exec(sql, "tmdbXfilm:1", "tmdb_film"));
        assertEquals(ETAT_VERIFICATION, etatSql(autreSource));
        IllegalStateException sansValeur = assertThrows(IllegalStateException.class,
                () -> baseDeTest.exec(sql, "tmdb-film:", "tmdb-film"));
        assertEquals(ETAT_VERIFICATION, etatSql(sansValeur));

        baseDeTest.exec(sql, "tmdb_film:1", "tmdb_film");
    }

    /** Supprimer une entité supprime ses événements, leur historique, ses articles et ses signalements. */
    @Test
    void supprimerUneEntiteSupprimeCeQuiEnDepend() {
        UUID evenement = UUID.randomUUID();
        evenement(evenement, "FR", "SALLE", "2026-03-12");
        baseDeTest.exec("""
                INSERT INTO entite_evenement_historique (id, evenement_id, date_avant, date_apres, observe_le)
                VALUES (?, ?, '2026-03-12', '2026-04-16', now())
                """, UUID.randomUUID(), evenement);
        baseDeTest.exec("""
                INSERT INTO entite_article (element_id, entite, indices, rattache_le)
                VALUES (?, 'tmdb-film:348', '{Alien,Weaver}', now())
                """, UUID.randomUUID());
        baseDeTest.exec("""
                INSERT INTO entite_signalement (id, element_id, entite, motif, signale_le)
                VALUES (?, ?, 'tmdb-film:348', 'hors sujet', now())
                """, UUID.randomUUID(), UUID.randomUUID());

        baseDeTest.exec("DELETE FROM entite WHERE identifiant = 'tmdb-film:348'");

        for (String table : TABLES) {
            assertEquals(0, baseDeTest.count("SELECT count(*) FROM " + table), table);
        }
    }

    /**
     * Aucune table d'entité ne porte de donnée de compte : seul le rôle technique, qui collecte et lit, y a des droits ;
     * le rôle applicatif n'en a aucun.
     */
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
}
