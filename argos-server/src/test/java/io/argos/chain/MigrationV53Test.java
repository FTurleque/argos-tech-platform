package io.argos.chain;

import static io.argos.testsupport.BaseJetable.executer;
import static io.argos.testsupport.BaseJetable.valeur;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.sql.Connection;
import java.sql.SQLException;

import org.junit.jupiter.api.Test;

import io.argos.testsupport.BaseJetable;
import io.quarkus.test.junit.QuarkusTest;

/**
 * Migration V53 (changement {@code enrichir-ma-veille}, IAG-06-S3) appliquée à une base à V50 peuplée : un appel déjà
 * journalisé est conservé, l'issue {@code DESACTIVEE} est admise et toute autre valeur reste refusée.
 */
@QuarkusTest
class MigrationV53Test {

    private static final String INSERTION = "INSERT INTO ia_appel(tache, version_prompt, fournisseur, modele, issue,"
            + " empreinte_entrees) VALUES ('resume-avis', 1, 'ollama', 'qwen2.5:1.5b', ?, repeat('b', 64))";

    @Test
    void issueDesactiveeAdmiseAutresIssuesBornees() throws SQLException {
        try (BaseJetable jetable = BaseJetable.creer("argos_migration_v53")) {
            jetable.migrer("50");
            try (Connection connexion = jetable.connecter()) {
                executer(connexion, INSERTION, "PRODUIT");
                assertThrows(SQLException.class, () -> executer(connexion, INSERTION, "DESACTIVEE"));
                jetable.migrer("53");

                executer(connexion, INSERTION, "DESACTIVEE");
                assertEquals("1", valeur(connexion, "SELECT count(*) FROM ia_appel WHERE issue = 'PRODUIT'"));
                assertEquals("1", valeur(connexion, "SELECT count(*) FROM ia_appel WHERE issue = 'DESACTIVEE'"));
                assertThrows(SQLException.class, () -> executer(connexion, INSERTION, "INCONNUE"));
            }
        }
    }
}
