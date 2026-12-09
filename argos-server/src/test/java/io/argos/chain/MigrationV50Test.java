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
 * Migration V50 (changement {@code enrichir-ma-veille}, IAG-06-S4) appliquée à une base à V49 peuplée : une préférence
 * existante garde sa mise en page et ses profils et n'a pas de contenu choisi ; la colonne n'accepte que {@code FAITS}
 * et {@code FAITS_ET_RESUME}.
 */
@QuarkusTest
class MigrationV50Test {

    @Test
    void preferenceExistanteConserveeEtContenuBorne() throws SQLException {
        try (BaseJetable jetable = BaseJetable.creer("argos_migration_v50")) {
            jetable.migrer("49");
            UUID compte = UUID.randomUUID();
            try (Connection connexion = jetable.connecter()) {
                executer(connexion, "INSERT INTO compte(id, sujet_oidc, nom_affiche) VALUES (?, ?, ?)", compte,
                        "sub-v50", "Compte V50");
                executer(connexion, "INSERT INTO workspace_preference_utilisateur(compte_id, mise_en_page) VALUES (?, 'compacte')",
                        compte);
                jetable.migrer("50");

                assertEquals("compacte", valeur(connexion,
                        "SELECT mise_en_page FROM workspace_preference_utilisateur WHERE compte_id = ?", compte));
                assertNull(valeur(connexion,
                        "SELECT contenu_veille FROM workspace_preference_utilisateur WHERE compte_id = ?", compte));
                executer(connexion, "UPDATE workspace_preference_utilisateur SET contenu_veille = 'FAITS_ET_RESUME'"
                        + " WHERE compte_id = ?", compte);
                assertThrows(SQLException.class, () -> executer(connexion,
                        "UPDATE workspace_preference_utilisateur SET contenu_veille = 'RESUME' WHERE compte_id = ?",
                        compte));
            }
        }
    }
}
