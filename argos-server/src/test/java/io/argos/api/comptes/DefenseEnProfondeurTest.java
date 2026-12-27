package io.argos.api.comptes;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import javax.sql.DataSource;

import jakarta.inject.Inject;

import org.awaitility.Awaitility;
import org.junit.jupiter.api.Test;

import io.argos.testsupport.Api;
import io.argos.testsupport.TestDb;
import io.argos.workspace.Compte;
import io.argos.workspace.ComptesService;
import io.argos.commun.AccesRefuse;
import io.argos.commun.ContexteBase;
import io.argos.commun.ContexteBase.Contexte;
import io.argos.workspace.EspacesService;
import io.argos.commun.MotifRefus;
import io.argos.commun.RegleViolee;
import io.argos.workspace.Role;
import io.quarkus.test.junit.QuarkusTest;

/**
 * Défense en profondeur sous le rôle applicatif {@code argos_app}, non super-utilisateur (SEC-0055) :
 * invitations non réinscriptibles par leur destinataire, moindre privilège sur les comptes et le
 * journal des refus, invariant INV-1 sûr en concurrence.
 */
@QuarkusTest
class DefenseEnProfondeurTest {

    /** Contexte vide : aucun compte, sujet, courriel ni espace courant. */
    private static final Contexte SANS_CONTEXTE = new Contexte(null, null, null, null);

    /** Interrompt un traitement réussi pour annuler sa transaction. */
    private static final class Annulation extends RuntimeException {
    }

    @Inject
    ContexteBase base;

    @Inject
    DataSource dataSource;

    @Inject
    TestDb baseDeTest;

    @Inject
    ComptesService comptes;

    @Inject
    EspacesService espaces;

    private Compte compte(String utilisateur) {
        UUID id = Api.compte(utilisateur);
        return comptes.parSujet(baseDeTest.string("SELECT sujet_oidc FROM compte WHERE id = '" + id + "'")).orElseThrow();
    }

    private static String etatSql(RuntimeException erreur) {
        Throwable cause = erreur;
        while (cause != null && !(cause instanceof SQLException)) {
            cause = cause.getCause();
        }
        return cause == null ? null : ((SQLException) cause).getSQLState();
    }

    private void executerSql(Contexte contexte, String sql, Object... parametres) {
        base.executer(contexte, connexion -> {
            try (PreparedStatement requete = connexion.prepareStatement(sql)) {
                for (int indice = 0; indice < parametres.length; indice++) {
                    requete.setObject(indice + 1, parametres[indice]);
                }
                requete.executeUpdate();
            }
            throw new Annulation();
        });
    }

    /** Le destinataire d'une invitation ne peut modifier que son statut d'acceptation. */
    @Test
    void leDestinataireNeReecritNiLeRoleNiLEspaceDeSonInvitation() {
        String espace = Api.creerEspace("alice", "Espace protégé");
        String autre = Api.creerEspace("alice", "Autre espace");
        UUID invitation = UUID.fromString(Api.inviter("alice", espace, "erin@argos.test", "LECTEUR"));
        Compte erin = compte("erin");
        Contexte destinataire = new Contexte(erin.id(), null, "erin@argos.test", null);

        RuntimeException role = assertThrows(RuntimeException.class, () -> executerSql(destinataire,
                "UPDATE invitation SET role = 'ADMINISTRATEUR' WHERE id = ?", invitation));
        assertEquals("42501", etatSql(role), "colonne role non modifiable par argos_app");
        RuntimeException deplacement = assertThrows(RuntimeException.class, () -> executerSql(destinataire,
                "UPDATE invitation SET espace_id = ?::uuid WHERE id = ?", autre, invitation));
        assertEquals("42501", etatSql(deplacement), "colonne espace_id non modifiable par argos_app");
        RuntimeException revocation = assertThrows(RuntimeException.class, () -> executerSql(destinataire,
                "UPDATE invitation SET etat = 'REVOQUEE' WHERE id = ?", invitation));
        assertEquals("42501", etatSql(revocation), "le destinataire ne fait qu'accepter");
        RuntimeException administrateur = assertThrows(RuntimeException.class, () -> executerSql(destinataire,
                "INSERT INTO appartenance (espace_id, compte_id, role) VALUES (?::uuid, argos_compte_courant(), 'ADMINISTRATEUR')",
                espace));
        assertEquals("42501", etatSql(administrateur), "le rôle inséré doit être celui de l'invitation");

        // Le parcours prévu reste possible : entrer avec le rôle de l'invitation, puis l'accepter à son nom.
        assertThrows(Annulation.class, () -> executerSql(destinataire.dansEspace(UUID.fromString(espace)),
                "INSERT INTO appartenance (espace_id, compte_id, role) VALUES (?::uuid, argos_compte_courant(), 'LECTEUR')",
                espace));
        assertThrows(Annulation.class, () -> executerSql(destinataire,
                "UPDATE invitation SET etat = 'ACCEPTEE', destinataire_id = argos_compte_courant() WHERE id = ?", invitation));
        assertEquals("LECTEUR", baseDeTest.string("SELECT role FROM invitation WHERE id = '" + invitation + "'"));
        assertEquals("EN_ATTENTE", baseDeTest.string("SELECT etat FROM invitation WHERE id = '" + invitation + "'"));
    }

    /** ACC-20-S3 : en base, un contributeur supprime sa propre appartenance et jamais celle d'un autre membre. */
    @Test
    void acc20S3UnMembreNeRetireQueLuiMeme() {
        String espace = Api.creerEspace("alice", "Espace du départ");
        Api.ajouterMembre("alice", espace, "erin", "CONTRIBUTEUR");
        Api.ajouterMembre("alice", espace, "jules", "LECTEUR");
        Contexte erin = new Contexte(compte("erin").id(), null, UUID.fromString(espace));

        base.executer(erin, connexion -> {
            try (PreparedStatement retrait = connexion.prepareStatement(
                    "DELETE FROM appartenance WHERE espace_id = ?::uuid")) {
                retrait.setString(1, espace);
                assertEquals(1, retrait.executeUpdate(), "seule l'appartenance du compte courant est supprimable");
            }
            return null;
        });

        assertEquals(2L, baseDeTest.count("SELECT count(*) FROM appartenance WHERE espace_id = '" + espace + "'"));
        assertEquals(0L, baseDeTest.count("SELECT count(*) FROM appartenance WHERE espace_id = '" + espace
                + "' AND compte_id = '" + erin.compteId() + "'"));
    }

    /** ACC-22-S2 : le nom de l'espace n'est rendu au destinataire que tant que son invitation est en attente et valable. */
    @Test
    void acc22S2NomDeLEspaceReserveALInvitationEnAttente() {
        String espace = Api.creerEspace("alice", "Espace nommé");
        String invitation = Api.inviter("alice", espace, "erin@argos.test", "LECTEUR");
        Contexte destinataire = new Contexte(compte("erin").id(), null, "erin@argos.test", null);
        Contexte tiers = new Contexte(compte("jules").id(), null, "jules@argos.test", null);

        assertEquals("Espace nommé", nomPour(destinataire, espace));
        assertEquals(null, nomPour(tiers, espace), "un tiers ne lit pas le nom");

        baseDeTest.exec("UPDATE invitation SET expire_le = now() - interval '1 minute' WHERE id = ?", UUID.fromString(invitation));
        assertEquals(null, nomPour(destinataire, espace), "invitation expirée");

        baseDeTest.exec("UPDATE invitation SET expire_le = now() + interval '1 day', etat = 'REVOQUEE' WHERE id = ?",
                UUID.fromString(invitation));
        assertEquals(null, nomPour(destinataire, espace), "invitation révoquée");
    }

    private String nomPour(Contexte contexte, String espace) {
        return base.executer(contexte, connexion -> {
            try (PreparedStatement lecture = connexion.prepareStatement("SELECT argos_nom_espace_invite(?::uuid)")) {
                lecture.setString(1, espace);
                try (ResultSet resultat = lecture.executeQuery()) {
                    resultat.next();
                    return resultat.getString(1);
                }
            }
        });
    }

    /** argos_app ne lit ni le journal des refus ni les comptes sans lien avec le compte courant. */
    @Test
    void moindrePrivilegeSurLesComptesEtLeJournal() {
        Compte erin = compte("erin");
        UUID jules = Api.compte("jules");
        Contexte contexte = new Contexte(erin.id(), null, "erin@argos.test", null);

        RuntimeException journal = assertThrows(RuntimeException.class,
                () -> base.executer(contexte, connexion -> compter(connexion, "SELECT count(*) FROM refus_acces")));
        assertEquals("42501", etatSql(journal), "aucun droit d'argos_app sur le journal des refus");
        assertEquals(1L, (long) base.executer(contexte,
                connexion -> compter(connexion, "SELECT count(*) FROM compte WHERE id = '" + erin.id() + "'")));
        assertEquals(0L, (long) base.executer(contexte,
                connexion -> compter(connexion, "SELECT count(*) FROM compte WHERE id = '" + jules + "'")),
                "un compte sans espace commun ni invitation n'est pas lisible");
        assertEquals(0L, (long) base.executer(SANS_CONTEXTE, connexion -> compter(connexion, "SELECT count(*) FROM compte")),
                "sans contexte, aucun compte");
        assertEquals("f", baseDeTest.string("SELECT has_function_privilege('public', 'argos_est_membre(uuid)', 'EXECUTE')::text")
                .substring(0, 1));
    }

    /**
     * ACC-19-S1, S3, S4 : sous {@code argos_app}, seuls les administrateurs de l'espace courant lisent ses invitations ;
     * le destinataire lit la sienne ; un administrateur rétrogradé ne lit plus rien à la requête suivante. Un membre lit
     * toujours l'invitation qui lui est adressée (sa propre adresse).
     */
    @Test
    void lectureDesInvitationsReserveeAuxAdministrateursEtAuDestinataire() {
        UUID espace = UUID.fromString(Api.creerEspace("alice", "Atelier lecture des invitations"));
        Api.ajouterMembre("alice", espace.toString(), "carla", "CONTRIBUTEUR");
        Api.ajouterMembre("alice", espace.toString(), "gina", "ADMINISTRATEUR");
        Api.inviter("alice", espace.toString(), "invite-acc19-a@argos.test", "LECTEUR");
        Api.inviter("alice", espace.toString(), "invite-acc19-b@argos.test", "LECTEUR");
        Compte alice = compte("alice");
        UUID gina = Api.compte("gina");
        String invitations = "SELECT count(*) FROM invitation WHERE espace_id = ?";
        String pasLeSien = invitations + " AND lower(email) <> ?";

        Contexte contributeur = new Contexte(Api.compte("carla"), null, "carla@argos.test", espace);
        assertEquals(0L, lire(contributeur, pasLeSien, espace, "carla@argos.test"),
                "ACC-19-S1 : un contributeur ne lit pas les invitations des autres");
        assertEquals(4L, lire(new Contexte(alice.id(), null, "alice@argos.test", espace), invitations, espace),
                "ACC-19-S2 : l'administrateur lit toutes les invitations de l'espace");
        Contexte destinataire = new Contexte(null, null, "invite-acc19-a@argos.test", null);
        assertEquals(1L, lire(destinataire, invitations, espace),
                "ACC-19-S3 : le destinataire, non membre, lit la sienne seule");

        Contexte administrateur = new Contexte(gina, null, "gina@argos.test", espace);
        assertEquals(4L, lire(administrateur, invitations, espace));
        espaces.changerRole(alice, espace, gina, Role.LECTEUR);
        assertEquals(0L, lire(administrateur, pasLeSien, espace, "gina@argos.test"),
                "ACC-19-S4 : le rôle retiré s'applique à la requête suivante");
    }

    /** Les politiques techniques (V22) sont propres au rôle {@code argos_technique} : elles ne dépendent pas de la lecture applicative. */
    @Test
    void laLecturePourLesTraitementsTechniquesNEstPasCelleDeLApplication() {
        assertEquals(java.util.List.of("invitation_lecture:{argos_app}", "invitation_technique:{argos_technique}"),
                baseDeTest.strings("SELECT policyname || ':' || roles::text FROM pg_policies WHERE tablename = 'invitation'"
                        + " AND cmd IN ('SELECT', 'ALL') ORDER BY policyname"));
    }

    /**
     * La fonction de visibilité des comptes garde ses attributs et ses droits d'exécution après sa redéfinition :
     * définie par son propriétaire, chemin de recherche fixé, exécutable par {@code argos_app} et non par PUBLIC.
     */
    @Test
    void laFonctionDeVisibiliteDesComptesGardeSesDroitsEtSesAttributs() {
        assertEquals(java.util.List.of("true|true|true|false"), baseDeTest.strings(
                "SELECT has_function_privilege('argos_app', p.oid, 'EXECUTE')"
                        + " || '|' || p.prosecdef"
                        + " || '|' || ('search_path=public, pg_temp' = ANY (p.proconfig))"
                        + " || '|' || EXISTS (SELECT 1 FROM aclexplode(p.proacl) droit WHERE droit.grantee = 0)"
                        + " FROM pg_proc p WHERE p.proname = 'argos_compte_visible'"));
    }

    /**
     * ACC-19-S5 : l'auteur d'une invitation qui a quitté l'espace n'est visible que du destinataire et des administrateurs
     * de l'espace, non d'un membre non administrateur sans autre lien avec lui.
     */
    @Test
    void auteurDUneInvitationInvisibleDUnMembreNonAdministrateur() {
        UUID espace = UUID.fromString(Api.creerEspace("alice", "Atelier auteurs d'invitations"));
        Api.ajouterMembre("alice", espace.toString(), "paul", "ADMINISTRATEUR");
        Api.ajouterMembre("alice", espace.toString(), "nina", "CONTRIBUTEUR");
        Api.inviter("paul", espace.toString(), "invite-acc19-c@argos.test", "LECTEUR");
        UUID paul = Api.compte("paul");
        UUID nina = Api.compte("nina");
        baseDeTest.exec("DELETE FROM appartenance WHERE espace_id = ? AND compte_id = ?", espace, paul);
        assertEquals(0L, baseDeTest.count("SELECT count(*) FROM appartenance moi JOIN appartenance autre"
                + " ON autre.espace_id = moi.espace_id WHERE moi.compte_id = ? AND autre.compte_id = ?", nina, paul),
                "précondition : aucun espace commun entre le contributeur et l'auteur");
        String auteur = "SELECT count(*) FROM compte WHERE id = ?";

        assertEquals(0L, lire(new Contexte(nina, null, "nina@argos.test", espace), auteur, paul),
                "un contributeur ne voit pas l'auteur d'une invitation de l'espace");
        assertEquals(1L, lire(new Contexte(null, null, "invite-acc19-c@argos.test", null), auteur, paul),
                "le destinataire voit l'auteur de l'invitation");
        assertEquals(1L, lire(new Contexte(compte("alice").id(), null, "alice@argos.test", espace), auteur, paul),
                "un administrateur de l'espace voit l'auteur de l'invitation");
    }

    private long lire(Contexte contexte, String sql, Object... parametres) {
        return base.executer(contexte, connexion -> compter(connexion, sql, parametres));
    }

    /** INV-1 en concurrence : un retrait de rôle attend la fin d'un autre changement dans le même espace. */
    @Test
    void inv1SurEnConcurrence() throws Exception {
        Compte alice = compte("alice");
        Compte erin = compte("erin");
        UUID espace = UUID.fromString(Api.creerEspace("alice", "Deux administrateurs"));
        Api.ajouterMembre("alice", espace.toString(), "erin", "ADMINISTRATEUR");

        ExecutorService executeur = Executors.newSingleThreadExecutor();
        try (Connection autre = dataSource.getConnection(); Statement instruction = autre.createStatement()) {
            // Transaction concurrente : erin perd son rôle d'administratrice, sans être encore validée.
            autre.setAutoCommit(false);
            instruction.execute("SELECT 1 FROM espace WHERE id = '" + espace + "' FOR UPDATE");
            instruction.executeUpdate("UPDATE appartenance SET role = 'LECTEUR' WHERE espace_id = '" + espace
                    + "' AND compte_id = '" + erin.id() + "'");

            Future<?> retrait = executeur.submit(() -> espaces.changerRole(alice, espace, alice.id(), Role.LECTEUR));
            // Le second changement attend le verrou de l'espace : sa session est observée en attente d'un verrou.
            Awaitility.await("second changement en attente du verrou de l'espace").atMost(Duration.ofSeconds(10))
                    .until(() -> baseDeTest.count("SELECT count(*) FROM pg_locks WHERE NOT granted"), enAttente -> enAttente >= 1);
            assertFalse(retrait.isDone(), "le second changement attend le verrou de l'espace");
            autre.commit();
            autre.setAutoCommit(true);

            ExecutionException erreur = assertThrows(ExecutionException.class, () -> retrait.get(30, TimeUnit.SECONDS));
            RegleViolee regle = assertInstanceOf(RegleViolee.class, erreur.getCause());
            assertEquals("DERNIER_ADMINISTRATEUR", regle.code());
        } finally {
            executeur.shutdownNow();
        }
        assertEquals(1, baseDeTest.count("SELECT count(*) FROM appartenance WHERE espace_id = '" + espace
                + "' AND role = 'ADMINISTRATEUR'"));
    }

    /** ACC-20-S6 : une personne promue pendant son départ reste, l'espace garde son administratrice. */
    @Test
    void acc20S6DepartCroiseAvecUnePromotion() throws Exception {
        Compte erin = compte("erin");
        UUID espace = UUID.fromString(Api.creerEspace("alice", "Départ et promotion"));
        Api.ajouterMembre("alice", espace.toString(), "erin", "LECTEUR");
        String ligneErin = " WHERE espace_id = '" + espace + "' AND compte_id = '" + erin.id() + "'";

        // Transaction concurrente : erin devient la seule administratrice.
        String code = refusPendant(() -> espaces.quitter(erin, espace),
                "UPDATE appartenance SET role = 'ADMINISTRATEUR'" + ligneErin,
                "UPDATE appartenance SET role = 'LECTEUR' WHERE espace_id = '" + espace + "' AND compte_id <> '" + erin.id() + "'");

        assertEquals("DEPART_A_REFAIRE", code);
        assertEquals(1, baseDeTest.count("SELECT count(*) FROM appartenance" + ligneErin + " AND role = 'ADMINISTRATEUR'"));
    }

    /** ACC-20 : une administratrice rétrogradée pendant son départ apprend que son rôle a changé, pas qu'elle est la dernière. */
    @Test
    void acc20DepartCroiseAvecUneRetrogradation() throws Exception {
        Compte erin = compte("erin");
        UUID espace = UUID.fromString(Api.creerEspace("alice", "Départ et rétrogradation"));
        Api.ajouterMembre("alice", espace.toString(), "erin", "ADMINISTRATEUR");

        String code = refusPendant(() -> espaces.quitter(erin, espace),
                "SELECT 1 FROM espace WHERE id = '" + espace + "' FOR UPDATE",
                "UPDATE appartenance SET role = 'LECTEUR' WHERE espace_id = '" + espace + "' AND compte_id = '" + erin.id() + "'");

        assertEquals("DEPART_A_REFAIRE", code);
    }

    /** ACC-20-S7 : deux administratrices partent ensemble ; la seconde, qui attendait la première, reste (INV-1). */
    @Test
    void acc20S7DepartsSimultanesDesDeuxAdministratrices() throws Exception {
        Compte alice = compte("alice");
        Compte erin = compte("erin");
        UUID espace = UUID.fromString(Api.creerEspace("alice", "Départs simultanés"));
        Api.ajouterMembre("alice", espace.toString(), "erin", "ADMINISTRATEUR");

        String code = refusPendant(() -> espaces.quitter(erin, espace),
                "SELECT 1 FROM espace WHERE id = '" + espace + "' FOR UPDATE",
                "DELETE FROM appartenance WHERE espace_id = '" + espace + "' AND compte_id = '" + alice.id() + "'");

        assertEquals("DERNIER_ADMINISTRATEUR", code);
        assertEquals(java.util.List.of(erin.id() + ":ADMINISTRATEUR"), baseDeTest.strings(
                "SELECT compte_id || ':' || role FROM appartenance WHERE espace_id = '" + espace + "'"), "un seul départ est appliqué");
    }

    /** ACC-20 : le changement de rôle d'un membre qui vient de partir répond « membre inconnu », sans erreur imprévue. */
    @Test
    void acc20ChangementDeRoleCroiseAvecUnDepart() throws Exception {
        Compte alice = compte("alice");
        Compte erin = compte("erin");
        UUID espace = UUID.fromString(Api.creerEspace("alice", "Rôle et départ"));
        Api.ajouterMembre("alice", espace.toString(), "erin", "LECTEUR");

        String code = refusPendant(() -> espaces.changerRole(alice, espace, erin.id(), Role.CONTRIBUTEUR),
                "DELETE FROM appartenance WHERE espace_id = '" + espace + "' AND compte_id = '" + erin.id() + "'");

        assertEquals("MEMBRE_INCONNU", code);
    }

    /** ACC-24 : une administratrice rétrogradée pendant son invitation reçoit le refus de son nouveau rôle. */
    @Test
    void acc24InvitationCroiseeAvecUneRetrogradation() throws Exception {
        Compte erin = compte("erin");
        UUID espace = UUID.fromString(Api.creerEspace("alice", "Invitation et rétrogradation"));
        Api.ajouterMembre("alice", espace.toString(), "erin", "ADMINISTRATEUR");

        Throwable refus = echecPendant(() -> espaces.inviter(erin, espace, "croisee@argos.test", Role.LECTEUR),
                "SELECT 1 FROM espace WHERE id = '" + espace + "' FOR UPDATE",
                "UPDATE appartenance SET role = 'LECTEUR' WHERE espace_id = '" + espace + "' AND compte_id = '" + erin.id() + "'");

        assertEquals(MotifRefus.ROLE_INSUFFISANT, assertInstanceOf(AccesRefuse.class, refus).motif());
    }

    /** ACC-28-S7 : deux acceptations simultanées de la même invitation ; la seconde apprend qu'elle n'est plus en attente. */
    @Test
    void acc28S7AcceptationsSimultanees() throws Exception {
        Compte erin = compte("erin");
        UUID espace = UUID.fromString(Api.creerEspace("alice", "Acceptations simultanées"));
        UUID invitation = UUID.fromString(Api.inviter("alice", espace.toString(), "erin@argos.test", "LECTEUR"));

        String code = refusPendant(() -> espaces.accepter(erin, "erin@argos.test", invitation),
                "INSERT INTO appartenance (espace_id, compte_id, role) VALUES ('" + espace + "', '" + erin.id() + "', 'LECTEUR')",
                "UPDATE invitation SET etat = 'ACCEPTEE', destinataire_id = '" + erin.id() + "' WHERE id = '" + invitation + "'");

        assertEquals("INVITATION_INACTIVE", code);
        assertEquals(java.util.List.of(erin.id() + ":LECTEUR"), baseDeTest.strings("SELECT compte_id || ':' || role FROM appartenance"
                + " WHERE espace_id = '" + espace + "' AND compte_id = '" + erin.id() + "'"), "une seule appartenance est créée");
    }

    /** ACC-05 : deux invitations au même espace acceptées ensemble ; la seconde apprend que la personne est déjà membre. */
    @Test
    void acc05DeuxInvitationsAccepteesEnsemble() throws Exception {
        Compte erin = compte("erin");
        UUID espace = UUID.fromString(Api.creerEspace("alice", "Deux invitations"));
        UUID invitation = UUID.fromString(Api.inviter("alice", espace.toString(), "erin@argos.test", "LECTEUR"));

        String code = refusPendant(() -> espaces.accepter(erin, "erin@argos.test", invitation),
                "INSERT INTO appartenance (espace_id, compte_id, role) VALUES ('" + espace + "', '" + erin.id() + "', 'CONTRIBUTEUR')");

        assertEquals("DEJA_MEMBRE", code);
    }

    /** Code du refus de l'action, lancée pendant une transaction concurrente qu'elle attend, puis validée. */
    private String refusPendant(Runnable action, String... concurrentes) throws Exception {
        return assertInstanceOf(RegleViolee.class, echecPendant(action, concurrentes)).code();
    }

    private Throwable echecPendant(Runnable action, String... concurrentes) throws Exception {
        ExecutorService executeur = Executors.newSingleThreadExecutor();
        try (Connection autre = dataSource.getConnection(); Statement instruction = autre.createStatement()) {
            autre.setAutoCommit(false);
            for (String concurrente : concurrentes) {
                instruction.execute(concurrente);
            }
            Future<?> enCours = executeur.submit(action);
            Awaitility.await("action en attente de la transaction concurrente").atMost(Duration.ofSeconds(10))
                    .until(() -> baseDeTest.count("SELECT count(*) FROM pg_locks WHERE NOT granted"), enAttente -> enAttente >= 1);
            autre.commit();
            autre.setAutoCommit(true);

            return assertThrows(ExecutionException.class, () -> enCours.get(30, TimeUnit.SECONDS)).getCause();
        } finally {
            executeur.shutdownNow();
        }
    }

    private static long compter(Connection connexion, String sql, Object... parametres) throws SQLException {
        try (PreparedStatement requete = connexion.prepareStatement(sql)) {
            for (int rang = 0; rang < parametres.length; rang++) {
                requete.setObject(rang + 1, parametres[rang]);
            }
            try (ResultSet resultat = requete.executeQuery()) {
                resultat.next();
                return resultat.getLong(1);
            }
        }
    }
}
