package io.argos.chain;

import static io.argos.testsupport.BaseJetable.executer;
import static io.argos.testsupport.BaseJetable.valeur;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import io.argos.testsupport.BaseJetable;
import io.quarkus.test.junit.QuarkusTest;

/**
 * Migration V52 (changement {@code enrichir-ma-veille}, IAG-06) appliquée à une base à V50 peuplée : un résumé conservé
 * garde son texte et reçoit l'empreinte vide, qu'aucun contenu ne produit ; sa clé est inchangée.
 */
@QuarkusTest
class MigrationV52Test {

    @Test
    void resumeExistantConserveAvecEmpreinteVide() throws SQLException {
        try (BaseJetable jetable = BaseJetable.creer("argos_migration_v52")) {
            jetable.migrer("50");
            UUID element = UUID.randomUUID();
            try (Connection connexion = jetable.connecter()) {
                executer(connexion, "INSERT INTO ia_resume(nature, element_id, version_prompt, resume, modele, cree_le)"
                        + " VALUES ('AVIS_SECURITE', ?, 1, 'Une faille de lecture.', 'qwen2.5:1.5b', now())", element);
                jetable.migrer("52");

                assertEquals("Une faille de lecture.", valeur(connexion,
                        "SELECT resume FROM ia_resume WHERE element_id = ?", element));
                assertEquals("", valeur(connexion, "SELECT empreinte FROM ia_resume WHERE element_id = ?", element));
                executer(connexion, "UPDATE ia_resume SET empreinte = repeat('a', 64) WHERE element_id = ?", element);
                assertEquals("a".repeat(64), valeur(connexion, "SELECT empreinte FROM ia_resume WHERE element_id = ?",
                        element));
            }
        }
    }
}
