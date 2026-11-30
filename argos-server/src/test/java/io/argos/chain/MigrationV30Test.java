package io.argos.chain;

import static io.argos.testsupport.BaseJetable.executer;
import static io.argos.testsupport.BaseJetable.valeur;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;

import org.junit.jupiter.api.Test;

import io.argos.testsupport.BaseJetable;
import io.quarkus.test.junit.QuarkusTest;

/**
 * Migration V30 (changement {@code debloquer-file-enrichissement}, tâche 2.1) appliquée à une base à V28 peuplée : le
 * signal en file d'enrichissement garde sa ligne, non abandonnée, et la file de corrélation est créée vide, sa ligne
 * disparaissant avec son signal.
 */
@QuarkusTest
class MigrationV30Test {

    private static final String SIGNAL = "00000000-0000-0000-0000-0000000000a3";

    @Test
    void fileExistanteConserveeEtFileDeCorrelationCreee() throws SQLException {
        try (BaseJetable jetable = BaseJetable.creer("argos_migration_v30")) {
            jetable.migrer("28");
            try (Connection connexion = jetable.connecter(); Statement requete = connexion.createStatement()) {
                requete.execute("""
                        BEGIN;
                        INSERT INTO signal(id, source, external_id, modified_at, collected_at, updated_at, content_hash,
                                           affected, current_version_id)
                        VALUES ('00000000-0000-0000-0000-0000000000a3', 'OSV', 'GHSA-V30', now(), now(), now(),
                                repeat('a', 64), '[]', '00000000-0000-0000-0000-0000000000b3');
                        INSERT INTO signal_version(id, signal_id, version_no, content_hash, source_modified_at,
                                                   collected_at, raw_content)
                        VALUES ('00000000-0000-0000-0000-0000000000b3', '00000000-0000-0000-0000-0000000000a3', 1,
                                repeat('a', 64), now(), now(), '{}');
                        INSERT INTO enrichissement_attente(signal_id, demande_le, tentatives, prochain_essai_le)
                        VALUES ('00000000-0000-0000-0000-0000000000a3', now(), 2, now());
                        COMMIT;
                        """);
            }

            jetable.migrer("30");

            try (Connection connexion = jetable.connecter()) {
                assertEquals("1", valeur(connexion,
                        "SELECT count(*) FROM enrichissement_attente WHERE tentatives = 2 AND abandonne_le IS NULL"));
                assertEquals("0", valeur(connexion, "SELECT count(*) FROM correlation_attente"));
                executer(connexion, "INSERT INTO correlation_attente(signal_id, demande_le, prochain_essai_le)"
                        + " VALUES (?::uuid, now(), now())", SIGNAL);
                // Le signal et sa version courante se référencent : ils sont supprimés dans la même transaction.
                connexion.setAutoCommit(false);
                executer(connexion, "DELETE FROM signal_version WHERE signal_id = ?::uuid", SIGNAL);
                executer(connexion, "DELETE FROM signal WHERE id = ?::uuid", SIGNAL);
                connexion.commit();
                assertEquals("0", valeur(connexion, "SELECT count(*) FROM correlation_attente"));
            }
        }
    }
}
