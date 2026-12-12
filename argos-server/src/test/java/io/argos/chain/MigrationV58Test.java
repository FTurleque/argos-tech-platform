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
 * Migration V58 (changement {@code ranger-les-sources-automatiquement}, tâche 1.3, WEB-11) appliquée à une base remplie à
 * V57 : une source déjà rangée est tenue pour choisie, une source sans thème est à ranger ; seuls trois états sont admis et
 * {@code argos_app} modifie la provenance avec le thème.
 */
@QuarkusTest
class MigrationV58Test {

    private static final String PROVENANCE = "SELECT theme_provenance FROM source_web WHERE adresse = ?";

    @Test
    void sourcesRangeesTenuesPourChoisiesEtLesAutresARanger() throws SQLException {
        UUID compte = UUID.randomUUID();
        try (BaseJetable jetable = BaseJetable.creer("argos_migration_v58")) {
            jetable.migrer("57");
            try (Connection connexion = jetable.connecter()) {
                executer(connexion, "INSERT INTO compte(id, sujet_oidc, nom_affiche) VALUES (?, 'sujet-v58', 'Lina')", compte);
                source(connexion, compte, "https://flux.test/rangee", "IA");
                source(connexion, compte, "https://flux.test/sans", null);
                executer(connexion, """
                        INSERT INTO source_web (id, portee, type, adresse, libelle, cle_catalogue, sujets)
                        VALUES (gen_random_uuid(), 'CATALOGUE', 'FLUX', 'https://flux.test/catalogue', 'Flux', 'flux', '{java}')
                        """);

                jetable.migrer("58");

                assertEquals("CHOISI", valeur(connexion, PROVENANCE, "https://flux.test/rangee"));
                assertEquals("IA", valeur(connexion, "SELECT theme FROM source_web WHERE adresse = 'https://flux.test/rangee'"));
                assertEquals("A_RANGER", valeur(connexion, PROVENANCE, "https://flux.test/sans"));
                assertEquals("A_RANGER", valeur(connexion, PROVENANCE, "https://flux.test/catalogue"));
                // Ajout par un serveur qui ne connaît pas la colonne.
                source(connexion, compte, "https://flux.test/serveur-anterieur", null);
                assertEquals("A_RANGER", valeur(connexion, PROVENANCE, "https://flux.test/serveur-anterieur"));
                assertThrows(SQLException.class, () -> executer(connexion, "UPDATE source_web SET theme_provenance = 'AUTRE'"));
                assertEquals("t", valeur(connexion,
                        "SELECT has_column_privilege('argos_app', 'source_web', 'theme_provenance', 'UPDATE')"));
                assertEquals("f", valeur(connexion, "SELECT has_column_privilege('argos_app', 'source_web', 'adresse', 'UPDATE')"));
            }
        }
    }

    private static void source(Connection connexion, UUID compte, String adresse, String theme) throws SQLException {
        executer(connexion, """
                INSERT INTO source_web (id, portee, proprietaire_id, type, adresse, libelle, cree_par, theme)
                VALUES (gen_random_uuid(), 'PERSONNELLE', ?, 'FLUX', ?, 'Flux', ?, ?)
                """, compte, adresse, compte, theme);
    }
}
