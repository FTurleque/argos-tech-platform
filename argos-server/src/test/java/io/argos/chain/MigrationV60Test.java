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
 * Migration V60 (changement {@code filtrer-recherche-entites-en-base}, tâche 2.1, ENT-21-S4) appliquée à une base remplie à
 * V59 : les copies existantes gardent leurs données, sans forme normalisée, jusqu'à la reprise par le serveur ; nom et alias
 * normalisés sont nuls ensemble et, posés, ont autant d'alias normalisés que d'alias (INV-2) ; l'index de l'ordre des noms
 * et l'index partiel des copies à reprendre existent.
 */
@QuarkusTest
class MigrationV60Test {

    private static final String NORMALISE = "SELECT coalesce(nom_normalise, 'NULL') || '|' || coalesce(alias_normalises::text, 'NULL')"
            + " FROM entite WHERE identifiant = ?";

    @Test
    void copiesExistantesAReprendreEtFormesNormaliseesCoherentes() throws SQLException {
        try (BaseJetable jetable = BaseJetable.creer("argos_migration_v60")) {
            jetable.migrer("59");
            try (Connection connexion = jetable.connecter()) {
                copie(connexion, "tmdb-personne:10205", "Sigourney Weaver", "{}");
                copie(connexion, "mb-artiste:5d0f4a1e-6b2c-4f3e-9a8b-1c2d3e4f5a6b", "Björk", "{\"Björk Guðmundsdóttir\"}");

                jetable.migrer("60");

                assertEquals("NULL|NULL", valeur(connexion, NORMALISE, "tmdb-personne:10205"));
                assertEquals("Björk", valeur(connexion,
                        "SELECT nom FROM entite WHERE identifiant = 'mb-artiste:5d0f4a1e-6b2c-4f3e-9a8b-1c2d3e4f5a6b'"));
                assertEquals("2", valeur(connexion, "SELECT count(*) FROM entite WHERE nom_normalise IS NULL"));
                // INV-2 : formes nulles ensemble.
                assertThrows(SQLException.class, () -> executer(connexion,
                        "UPDATE entite SET nom_normalise = 'sigourney weaver' WHERE identifiant = 'tmdb-personne:10205'"));
                executer(connexion, """
                        UPDATE entite SET nom_normalise = 'bjork', alias_normalises = '{"bjork gudmundsdottir"}'
                        WHERE identifiant = 'mb-artiste:5d0f4a1e-6b2c-4f3e-9a8b-1c2d3e4f5a6b'
                        """);
                assertEquals("1", valeur(connexion, "SELECT count(*) FROM entite WHERE nom_normalise IS NULL"));
                // Serveur antérieur gardé sur la base : sa collecte musicale écrit nom et alias seuls, acceptés.
                executer(connexion, """
                        UPDATE entite SET nom = 'Björk', alias = '{"Björk Guðmundsdóttir","Bjork"}', mis_a_jour_le = now()
                        WHERE identifiant = 'mb-artiste:5d0f4a1e-6b2c-4f3e-9a8b-1c2d3e4f5a6b'
                        """);
                // Copie écrite par un serveur qui ne connaît pas les colonnes : à reprendre.
                copie(connexion, "tmdb-film:348", "Alien", "{}");
                assertEquals("NULL|NULL", valeur(connexion, NORMALISE, "tmdb-film:348"));
                assertEquals("entite_nom_a_normaliser,entite_nom_normalise", valeur(connexion, """
                        SELECT string_agg(indexname, ',' ORDER BY indexname) FROM pg_indexes
                        WHERE tablename = 'entite' AND indexname IN ('entite_nom_normalise', 'entite_nom_a_normaliser')
                        """));
                assertEquals("t", valeur(connexion, """
                        SELECT indexdef LIKE '%(nom_normalise COLLATE "C", identifiant COLLATE "C")%' FROM pg_indexes
                        WHERE indexname = 'entite_nom_normalise'
                        """));
                assertEquals("t", valeur(connexion, """
                        SELECT indexdef LIKE '%WHERE (nom_normalise IS NULL)%' FROM pg_indexes
                        WHERE indexname = 'entite_nom_a_normaliser'
                        """));
            }
        }
    }

    private static void copie(Connection connexion, String identifiant, String nom, String alias) throws SQLException {
        executer(connexion, """
                INSERT INTO entite (identifiant, source, type, nom, alias, mis_a_jour_le)
                VALUES (?, split_part(?, ':', 1), 'PERSONNE', ?, ?::text[], now())
                """, identifiant, identifiant, nom, alias);
    }
}
