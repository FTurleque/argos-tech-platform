package io.argos.chain;

import static io.argos.testsupport.BaseJetable.executer;
import static io.argos.testsupport.BaseJetable.valeur;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import io.argos.testsupport.BaseJetable;
import io.quarkus.test.junit.QuarkusTest;

/**
 * Migration V57 (changement {@code afficher-un-profil-a-la-fois}, ABO-14, ARCH-0060) appliquée à une base peuplée : chaque
 * abonnement personnel, actif ou suspendu, reçoit le profil de l'objet suivi, sinon {@code developpeur} s'il est actif,
 * sinon le premier profil actif du catalogue ; un abonnement d'équipe n'en reçoit aucun.
 */
@QuarkusTest
class MigrationV57Test {

    private static final String PAQUET = "[{\"type\":\"PACKAGE\",\"value\":\"pkg:npm/left-pad\"}]";

    @Test
    void abo14S4RepriseDesAbonnementsExistants() throws SQLException {
        try (BaseJetable jetable = BaseJetable.creer("argos_migration_v57")) {
            jetable.migrer("56");
            try (Connection connexion = jetable.connecter()) {
                UUID bea = compte(connexion, "bea", "{culture,developpeur}");
                UUID sujet = personnel(connexion, bea, "[{\"type\":\"SUJET\",\"value\":\"docker\"}]", "ACTIVE");
                UUID paquet = personnel(connexion, bea, PAQUET, "SUSPENDED");
                UUID entite = personnel(connexion, bea, """
                        [{"type":"TECHNOLOGY","value":"java"},{"type":"ENTITE","value":"tmdb-film:348"},
                         {"type":"SUJET","value":"docker"}]""", "ACTIVE");
                UUID barometre = personnel(connexion, bea, "[{\"type\":\"BAROMETRE\",\"value\":\"M1805:FR\"}]", "ACTIVE");
                UUID sansDeveloppeur = personnel(connexion, compte(connexion, "ines", "{emploi,culture}"), PAQUET, "ACTIVE");
                UUID sansPreference = personnel(connexion, compte(connexion, "jules", null), PAQUET, "ACTIVE");
                UUID profilRetire = personnel(connexion, compte(connexion, "lina", "{astrologue}"), PAQUET, "ACTIVE");
                UUID equipe = equipe(connexion, bea);

                jetable.migrer("57");

                assertEquals("developpeur", profil(connexion, sujet), "profil du sujet");
                assertEquals("developpeur", profil(connexion, paquet), "developpeur est actif");
                assertEquals("culture", profil(connexion, entite), "premier filtre qui désigne un profil");
                assertEquals("emploi", profil(connexion, barometre));
                assertEquals("culture", profil(connexion, sansDeveloppeur), "premier profil actif dans l'ordre du catalogue");
                assertEquals("developpeur", profil(connexion, sansPreference), "profil par défaut de la plateforme");
                assertEquals("developpeur", profil(connexion, profilRetire), "aucun profil publié n'est enregistré");
                assertNull(profil(connexion, equipe), "un abonnement d'équipe est commun à tous les profils");
                refuserProfilsIncoherents(connexion, sujet, equipe);
                assertEquals("3", valeur(connexion,
                        "SELECT count(*) FROM workspace_preference_utilisateur WHERE profil_affiche IS NULL"));
            }
        }
    }

    /**
     * Remontée après un retour à la version précédente (en-tête de V57) : la contrainte retirée, cette version a créé un
     * abonnement personnel sans profil ; l'instruction de reprise le rattache, puis la contrainte se recrée.
     */
    @Test
    void remonteeApresUnRetourArriere() throws Exception {
        try (BaseJetable jetable = BaseJetable.creer("argos_migration_v57_remontee")) {
            jetable.migrer("57");
            try (Connection connexion = jetable.connecter()) {
                executer(connexion, "ALTER TABLE subscription DROP CONSTRAINT subscription_profil_ck");
                UUID bea = compte(connexion, "bea", "{emploi,culture}");
                UUID sansProfil = personnel(connexion, bea, PAQUET, "ACTIVE");
                UUID choisi = personnel(connexion, bea, PAQUET, "ACTIVE");
                executer(connexion, "UPDATE subscription SET profil = 'emploi' WHERE id = ?", choisi);

                executer(connexion, instruction("UPDATE subscription").replace("WHERE s.scope = 'PERSONAL'",
                        "WHERE s.scope = 'PERSONAL' AND s.profil IS NULL"));
                executer(connexion, instruction("ALTER TABLE subscription ADD CONSTRAINT"));

                assertEquals("culture", profil(connexion, sansProfil));
                assertEquals("emploi", profil(connexion, choisi), "un profil déjà choisi est gardé");
                refuserProfilsIncoherents(connexion, sansProfil, equipe(connexion, bea));
            }
        }
    }

    /** Instruction de V57 qui commence par ce texte, telle que l'exploitant la rejoue. */
    private static String instruction(String debut) throws IOException {
        try (InputStream migration = MigrationV57Test.class.getResourceAsStream(
                "/db/migration/V57__profil_des_abonnements_et_profil_affiche.sql")) {
            String script = new String(migration.readAllBytes(), StandardCharsets.UTF_8);
            int position = script.indexOf("\n" + debut) + 1;
            return script.substring(position, script.indexOf(';', position));
        }
    }

    /** INV-1 : un abonnement personnel a toujours un profil, un abonnement d'équipe jamais. */
    private static void refuserProfilsIncoherents(Connection connexion, UUID personnel, UUID equipe) {
        assertThrows(SQLException.class,
                () -> executer(connexion, "UPDATE subscription SET profil = NULL WHERE id = ?", personnel));
        assertThrows(SQLException.class,
                () -> executer(connexion, "UPDATE subscription SET profil = 'culture' WHERE id = ?", equipe));
    }

    private static String profil(Connection connexion, UUID abonnement) throws SQLException {
        return valeur(connexion, "SELECT profil FROM subscription WHERE id = ?", abonnement);
    }

    /** Compte et ses profils actifs enregistrés ; nul : aucune préférence. */
    private static UUID compte(Connection connexion, String nom, String profilsActifs) throws SQLException {
        UUID compte = UUID.randomUUID();
        executer(connexion, "INSERT INTO compte(id, sujet_oidc, nom_affiche, email) VALUES (?, ?, ?, ?)", compte, "sujet-" + nom,
                nom, nom + "@argos.test");
        if (profilsActifs != null) {
            executer(connexion, "INSERT INTO workspace_preference_utilisateur(compte_id, profils_actifs) VALUES (?, ?::text[])",
                    compte, profilsActifs);
        }
        return compte;
    }

    private static UUID personnel(Connection connexion, UUID compte, String filtres, String etat) throws SQLException {
        UUID abonnement = UUID.randomUUID();
        executer(connexion, """
                INSERT INTO subscription(id, scope, owner_user_id, filters, channel, frequency, mandatory, state, created_at)
                VALUES (?, 'PERSONAL', ?, ?::jsonb, 'IN_APP', 'DAILY', false, ?, now())
                """, abonnement, compte, filtres, etat);
        return abonnement;
    }

    private static UUID equipe(Connection connexion, UUID compte) throws SQLException {
        UUID espace = UUID.randomUUID();
        UUID abonnement = UUID.randomUUID();
        executer(connexion, "INSERT INTO espace(id, nom, cree_par) VALUES (?, 'Espace V57', ?)", espace, compte);
        executer(connexion, """
                INSERT INTO subscription(id, scope, owner_workspace_id, filters, channel, frequency, mandatory, state, created_at)
                VALUES (?, 'TEAM', ?, '[{"type":"SUJET","value":"docker"}]', 'IN_APP', 'DAILY', false, 'ACTIVE', now())
                """, abonnement, espace);
        return abonnement;
    }
}
