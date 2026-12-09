package io.argos.chain;

import static io.argos.testsupport.BaseJetable.executer;
import static io.argos.testsupport.BaseJetable.valeur;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import io.argos.testsupport.BaseJetable;
import io.quarkus.test.junit.QuarkusTest;

/**
 * Migration V49 (changement {@code enrichir-ma-veille}, IAG-06) appliquée à une base à V47 : la table des résumés IA est
 * créée vide, sa clé (nature, élément, version du prompt) n'admet qu'un résumé, la nature et la version sont bornées, et
 * un résumé vide ou démesuré est refusé.
 */
@QuarkusTest
class MigrationV49Test {

    private static final String INSERTION = "INSERT INTO ia_resume (nature, element_id, version_prompt, resume, modele, cree_le)"
            + " VALUES (?, ?, ?, ?, 'qwen2.5:1.5b', now())";

    @Test
    void tableDesResumesCreeeAvecSaCleEtSesBornes() throws SQLException {
        try (BaseJetable jetable = BaseJetable.creer("argos_migration_v49")) {
            jetable.migrer("47");
            try (Connection connexion = jetable.connecter()) {
                jetable.migrer("49");
                UUID element = UUID.randomUUID();

                assertEquals("0", String.valueOf(valeur(connexion, "SELECT count(*) FROM ia_resume")));
                executer(connexion, INSERTION, "ACTUALITE", element, 1, "Un résumé.");
                // Même élément, autre version du prompt : un second résumé ; même clé : refusée.
                executer(connexion, INSERTION, "ACTUALITE", element, 2, "Un résumé de la version 2.");
                assertThrows(SQLException.class, () -> executer(connexion, INSERTION, "ACTUALITE", element, 1, "Doublon."));
                assertThrows(SQLException.class, () -> executer(connexion, INSERTION, "FICHE", element, 1, "Nature inconnue."));
                assertThrows(SQLException.class, () -> executer(connexion, INSERTION, "AVIS_SECURITE", element, 0, "Version nulle."));
                assertThrows(SQLException.class, () -> executer(connexion, INSERTION, "AVIS_SECURITE", element, 1, ""));
                assertThrows(SQLException.class,
                        () -> executer(connexion, INSERTION, "AVIS_SECURITE", element, 1, "x".repeat(4001)));
            }
        }
    }
}
