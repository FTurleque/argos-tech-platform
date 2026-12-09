package io.argos.chain;

import static io.argos.testsupport.BaseJetable.executer;
import static io.argos.testsupport.BaseJetable.valeur;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import io.argos.testsupport.BaseJetable;
import io.quarkus.test.junit.QuarkusTest;

/**
 * Migration V47 (changement {@code enrichir-ma-veille}, PRF-14-S3) appliquée à une base à V46 peuplée : une préférence
 * existante garde sa mise en page et ses profils et n'a pas de présentation choisie ; la colonne n'accepte que
 * {@code DATE} et {@code PRIORITE}.
 */
@QuarkusTest
class MigrationV47Test {

    @Test
    void preferenceExistanteConserveeEtPresentationBornee() throws SQLException {
        try (BaseJetable jetable = BaseJetable.creer("argos_migration_v47")) {
            jetable.migrer("46");
            UUID compte = UUID.randomUUID();
            try (Connection connexion = jetable.connecter()) {
                executer(connexion, "INSERT INTO compte(id, sujet_oidc, nom_affiche) VALUES (?, ?, ?)", compte,
                        "sub-v47", "Compte V47");
                executer(connexion, "INSERT INTO workspace_preference_utilisateur(compte_id, mise_en_page) VALUES (?, 'compacte')",
                        compte);
                jetable.migrer("47");

                assertEquals("compacte", valeur(connexion,
                        "SELECT mise_en_page FROM workspace_preference_utilisateur WHERE compte_id = ?", compte));
                assertNull(valeur(connexion,
                        "SELECT presentation_veille FROM workspace_preference_utilisateur WHERE compte_id = ?", compte));
                executer(connexion, "UPDATE workspace_preference_utilisateur SET presentation_veille = 'PRIORITE'"
                        + " WHERE compte_id = ?", compte);
                assertThrows(SQLException.class, () -> executer(connexion,
                        "UPDATE workspace_preference_utilisateur SET presentation_veille = 'GRAVITE' WHERE compte_id = ?",
                        compte));
            }
        }
    }
}
