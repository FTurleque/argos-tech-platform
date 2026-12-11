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
 * Migration V56 (changement {@code proposer-un-theme-sombre}, AFF-12) appliquée à une base à V55 peuplée : une préférence
 * existante garde sa mise en page et son contenu et n'a pas de thème choisi ; la colonne n'accepte que {@code SYSTEME},
 * {@code CLAIR} et {@code SOMBRE}.
 */
@QuarkusTest
class MigrationV56Test {

    @Test
    void preferenceExistanteConserveeEtThemeBorne() throws SQLException {
        try (BaseJetable jetable = BaseJetable.creer("argos_migration_v56")) {
            jetable.migrer("55");
            UUID compte = UUID.randomUUID();
            try (Connection connexion = jetable.connecter()) {
                executer(connexion, "INSERT INTO compte(id, sujet_oidc, nom_affiche) VALUES (?, ?, ?)", compte,
                        "sub-v56", "Compte V56");
                executer(connexion, "INSERT INTO workspace_preference_utilisateur(compte_id, mise_en_page, contenu_veille)"
                        + " VALUES (?, 'gazette', 'FAITS_ET_RESUME')", compte);
                jetable.migrer("56");

                assertEquals("gazette", valeur(connexion,
                        "SELECT mise_en_page FROM workspace_preference_utilisateur WHERE compte_id = ?", compte));
                assertEquals("FAITS_ET_RESUME", valeur(connexion,
                        "SELECT contenu_veille FROM workspace_preference_utilisateur WHERE compte_id = ?", compte));
                assertNull(valeur(connexion,
                        "SELECT theme FROM workspace_preference_utilisateur WHERE compte_id = ?", compte));
                executer(connexion, "UPDATE workspace_preference_utilisateur SET theme = 'SOMBRE' WHERE compte_id = ?",
                        compte);
                assertThrows(SQLException.class, () -> executer(connexion,
                        "UPDATE workspace_preference_utilisateur SET theme = 'NOIR' WHERE compte_id = ?", compte));
            }
        }
    }
}
