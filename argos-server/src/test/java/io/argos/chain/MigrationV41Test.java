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
 * Migration V41 (changement {@code enrichir-ma-veille}, tâche 3.1, WEB-08) appliquée à une base à V37 peuplée : une source
 * web existante garde ses colonnes et n'a pas de thème ; la contrainte du thème refuse un nom vide, de plus de 40
 * caractères ou entouré de blancs.
 */
@QuarkusTest
class MigrationV41Test {

    private static final String SOURCE_CREEE = "INSERT INTO source_web(id, portee, proprietaire_id, type, adresse, libelle, cree_par)"
            + " VALUES (?::uuid, 'PERSONNELLE', ?::uuid, 'FLUX', ?, 'Flux', ?::uuid)";

    @Test
    void sourceExistanteSansThemeEtThemeBorne() throws SQLException {
        UUID compte = UUID.randomUUID();
        UUID source = UUID.randomUUID();
        try (BaseJetable jetable = BaseJetable.creer("argos_migration_v41")) {
            jetable.migrer("37");
            try (Connection connexion = jetable.connecter()) {
                executer(connexion, "INSERT INTO compte(id, sujet_oidc, nom_affiche)"
                        + " VALUES (?::uuid, 'sujet-v41', 'Lina')", compte.toString());
                executer(connexion, SOURCE_CREEE, source.toString(), compte.toString(), "https://flux.test/v41",
                        compte.toString());
            }

            jetable.migrer("41");

            try (Connection connexion = jetable.connecter()) {
                assertEquals("1", valeur(connexion, "SELECT count(*) FROM source_web WHERE theme IS NULL AND libelle = 'Flux'"));
                executer(connexion, "UPDATE source_web SET theme = ? WHERE id = ?::uuid", "x".repeat(40), source.toString());
                executer(connexion, "UPDATE source_web SET theme = NULL WHERE id = ?::uuid", source.toString());
                for (String refuse : new String[] {"", " IA", "IA ", "x".repeat(41)}) {
                    assertThrows(SQLException.class, () -> executer(connexion,
                            "UPDATE source_web SET theme = ? WHERE id = ?::uuid", refuse, source.toString()),
                            "thème refusé : « " + refuse + " »");
                }
            }
        }
    }
}
