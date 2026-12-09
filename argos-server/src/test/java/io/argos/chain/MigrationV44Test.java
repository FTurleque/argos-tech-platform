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
 * Migration V44 (changement {@code suivre-des-entites-musique}, ENT-12 à ENT-18) appliquée à une base à V43 peuplée : les
 * sorties du cinéma existantes deviennent des événements de type {@code SORTIE} restitués, à la précision du jour, et
 * gardent leur unicité par entité, pays et type ; une parution de la musique s'ajoute à côté, et la collecte des parutions
 * d'une entité existante n'est pas encore faite.
 */
@QuarkusTest
class MigrationV44Test {

    private static final String ENTITE = "tmdb-film:603";
    private static final String MBID = "5b11f4ce-a62d-471e-81fc-a69a8278c7da";
    private static final String SORTIE = "INSERT INTO entite_evenement(id, entite, pays, type_sortie, date_sortie, statut, observe_le)"
            + " VALUES (?::uuid, ?, ?, ?, DATE '2026-06-01', 'ANNONCE', now())";

    @Test
    void sortiesExistantesRestituesEtUniciteConservee() throws SQLException {
        try (BaseJetable jetable = BaseJetable.creer("argos_migration_v44")) {
            jetable.migrer("43");
            try (Connection connexion = jetable.connecter()) {
                executer(connexion, "INSERT INTO entite(identifiant, source, type, nom, mis_a_jour_le)"
                        + " VALUES (?, 'tmdb-film', 'FILM', 'Film', now())", ENTITE);
                executer(connexion, SORTIE, UUID.randomUUID().toString(), ENTITE, "FR", "SALLE");
                executer(connexion, SORTIE, UUID.randomUUID().toString(), ENTITE, "US", "SALLE");
                executer(connexion, SORTIE, UUID.randomUUID().toString(), ENTITE, "FR", "TELEVISION");
            }

            jetable.migrer("44");

            try (Connection connexion = jetable.connecter()) {
                assertEquals("3", valeur(connexion, "SELECT count(*) FROM entite_evenement WHERE type_evenement = 'SORTIE'"
                        + " AND reference = '' AND role = '' AND precision_date = 'JOUR' AND restitue"));
                assertEquals("1", valeur(connexion, "SELECT count(*) FROM entite WHERE parutions_collectees_le IS NULL"));
                assertThrows(SQLException.class, () -> executer(connexion, SORTIE, UUID.randomUUID().toString(), ENTITE,
                        "FR", "SALLE"), "la sortie d'un même pays et d'un même type reste unique");
                executer(connexion, "INSERT INTO entite_evenement(id, entite, pays, type_sortie, date_sortie, statut,"
                        + " observe_le, type_evenement, reference, titre, precision_date, restitue)"
                        + " VALUES (?::uuid, ?, 'XW', 'ALBUM', DATE '2026-04-17', 'PASSE', now(), 'PARUTION', ?, 'Album',"
                        + " 'JOUR', false)", UUID.randomUUID().toString(), ENTITE, MBID);
                assertThrows(SQLException.class, () -> executer(connexion, "INSERT INTO entite_evenement(id, entite, pays,"
                        + " type_sortie, date_sortie, statut, observe_le, type_evenement, reference)"
                        + " VALUES (?::uuid, ?, 'XW', 'ALBUM', DATE '2026-04-17', 'PASSE', now(), 'PARUTION', '')",
                        UUID.randomUUID().toString(), ENTITE), "une parution sans référence est refusée");
            }
        }
    }
}
