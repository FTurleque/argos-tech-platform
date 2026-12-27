package io.argos.api.comptes;

import static io.argos.testsupport.Api.enTantQue;
import static org.hamcrest.Matchers.equalTo;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import jakarta.inject.Inject;

import org.junit.jupiter.api.Test;

import io.argos.testsupport.Api;
import io.argos.testsupport.HorlogeReglable;
import io.argos.testsupport.Substitution;
import io.argos.testsupport.TestDb;
import io.argos.workspace.EspacesService;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.response.Response;

/**
 * ACC-28, ACC-29, ACC-30 : acceptation d'une invitation, durée de validité et révocation. Un compte réutilisé d'un test
 * à l'autre garde ses invitations reçues : elles se lisent par la plus grande page admise.
 */
@QuarkusTest
class AcceptationEtRevocationDesInvitationsTest {

    private static final int TAILLE_MAX_DE_PAGE = 200;

    /** Avance de l'horloge fixée sur l'heure de la base, à laquelle les politiques RLS comparent l'échéance. */
    private static final Duration AVANCE = Duration.ofDays(400);

    @Inject
    TestDb baseDeTest;

    @Inject
    EspacesService espaces;

    private static Response accepter(String utilisateur, String invitation) {
        return enTantQue(utilisateur).when().post("/api/v1/invitations/" + invitation + "/acceptation");
    }

    private static Response revoquer(String acteur, String espace, String invitation) {
        return enTantQue(acteur).when().delete("/api/v1/espaces/" + espace + "/invitations/" + invitation);
    }

    private static List<String> recues(String utilisateur) {
        return enTantQue(utilisateur).queryParam("size", TAILLE_MAX_DE_PAGE).when().get("/api/v1/invitations")
                .then().statusCode(200).extract().path("items.id");
    }

    /** État de l'invitation dans la liste de l'espace, lue par son administratrice. */
    private static void verifierEtat(String espace, String invitation, String etat) {
        enTantQue("alice").when().get("/api/v1/espaces/" + espace + "/invitations").then().statusCode(200)
                .body("items.find { it.id == '" + invitation + "' }.etat", equalTo(etat));
    }

    private static void verifierRole(String utilisateur, String espace, String role) {
        enTantQue(utilisateur).when().get("/api/v1/espaces/" + espace).then().statusCode(200).body("role", equalTo(role));
    }

    private static void verifierNonMembre(String utilisateur, String espace) {
        enTantQue(utilisateur).when().get("/api/v1/espaces/" + espace).then().statusCode(404);
    }

    private long refus(String compte) {
        return baseDeTest.count("SELECT count(*) FROM refus_acces WHERE compte_id = ?", UUID.fromString(compte));
    }

    private void poserEcheance(String invitation, Instant echeance) {
        baseDeTest.exec("UPDATE invitation SET expire_le = ? WHERE id = ?", OffsetDateTime.ofInstant(echeance, ZoneOffset.UTC),
                UUID.fromString(invitation));
    }

    private static HorlogeReglable horlogeEnAvance() {
        return new HorlogeReglable(Instant.now().truncatedTo(ChronoUnit.SECONDS).plus(AVANCE), ZoneOffset.UTC);
    }

    // ------------------------------------------------------------------ acceptation (ACC-28)

    /** ACC-28-S1 : une invitation révoquée ne peut plus être acceptée. */
    @Test
    void acc28S1InvitationRevoquee() {
        Api.assurerCompte("gina");
        String atelier = Api.creerEspace("alice", "Atelier fermé");
        String invitation = Api.inviter("alice", atelier, "gina@argos.test", "CONTRIBUTEUR");
        revoquer("alice", atelier, invitation).then().statusCode(204);

        accepter("gina", invitation).then().statusCode(409).body("code", equalTo("INVITATION_INACTIVE"));

        verifierNonMembre("gina", atelier);
    }

    /** ACC-28-S2 : une invitation ne sert qu'une fois ; la seconde acceptation ne change ni le rôle ni l'état. */
    @Test
    void acc28S2InvitationDejaAcceptee() {
        String atelier = Api.creerEspace("alice", "Atelier rejoint");
        String invitation = Api.inviter("alice", atelier, "gina@argos.test", "LECTEUR");
        accepter("gina", invitation).then().statusCode(200).body("role", equalTo("LECTEUR"));

        accepter("gina", invitation).then().statusCode(409).body("code", equalTo("INVITATION_INACTIVE"));

        verifierRole("gina", atelier, "LECTEUR");
        verifierEtat(atelier, invitation, "ACCEPTEE");
    }

    /** ACC-28-S3 : l'invitation adressée à une autre personne est introuvable, comme un identifiant inconnu. */
    @Test
    void acc28S3InvitationAdresseeAUneAutrePersonne() {
        String atelier = Api.creerEspace("alice", "Atelier réservé");
        Api.ajouterMembre("alice", atelier, "gina", "LECTEUR");
        String pourUnTiers = Api.inviter("alice", atelier, "personne-inconnue@argos.test", "ADMINISTRATEUR");
        String gina = Api.idCompte("gina");
        long refusAvant = refus(gina);

        RefusIntrouvable.verifierIdentique(accepter("gina", UUID.randomUUID().toString()), accepter("gina", pourUnTiers));

        assertEquals(refusAvant, refus(gina), "une invitation introuvable n'est pas un refus d'accès à un espace");
        verifierRole("gina", atelier, "LECTEUR");
        verifierEtat(atelier, pourUnTiers, "EN_ATTENTE");
    }

    /** ACC-28-S4 : l'administrateur d'un autre espace n'accepte pas l'invitation ; son destinataire l'accepte ensuite. */
    @Test
    void acc28S4AcceptationParLAdministrateurDUnAutreEspace() {
        String atelier = Api.creerEspace("alice", "Atelier d'un autre");
        String invitation = Api.inviter("alice", atelier, "gina@argos.test", "LECTEUR");
        Api.nouvelEspace("bob", "Espace de Bob, acceptation");

        RefusIntrouvable.verifierIdentique(accepter("bob", UUID.randomUUID().toString()), accepter("bob", invitation));

        verifierNonMembre("bob", atelier);
        verifierEtat(atelier, invitation, "EN_ATTENTE");
        accepter("gina", invitation).then().statusCode(200).body("role", equalTo("LECTEUR"));
    }

    // ------------------------------------------------------------------ durée de validité (ACC-29)

    /**
     * ACC-29-S1 : l'invitation rendue expire 14 jours après sa création, à la minute près : l'échéance vient de l'horloge
     * du serveur, la date de création de celle de la base.
     */
    @Test
    void acc29S1EcheanceAQuatorzeJours() {
        String atelier = Api.creerEspace("alice", "Atelier des échéances");

        Response rendue = enTantQue("alice").contentType(ContentType.JSON)
                .body(Map.of("email", "echeance@argos.test", "role", "LECTEUR"))
                .when().post("/api/v1/espaces/" + atelier + "/invitations");

        rendue.then().statusCode(201);
        EcheanceInvitation.verifier(rendue, Duration.ofDays(14));
    }

    /** ACC-29-S2 : à l'instant exact de l'échéance, l'invitation reçue une seconde plus tôt ne vaut plus rien. */
    @Test
    void acc29S2AcceptationALInstantDeLExpiration() {
        Api.assurerCompte("gina");
        String atelier = Api.creerEspace("alice", "Atelier de l'instant exact");
        String invitation = Api.inviter("alice", atelier, "gina@argos.test", "LECTEUR");
        HorlogeReglable horloge = horlogeEnAvance();
        Instant echeance = horloge.instant();
        poserEcheance(invitation, echeance);

        try (Substitution substitution = Substitution.remplacer(espaces, "horloge", horloge)) {
            horloge.regler(echeance.minusSeconds(1));
            assertTrue(recues("gina").contains(invitation), "reçue tant que l'échéance n'est pas atteinte");
            horloge.regler(echeance);

            assertFalse(recues("gina").contains(invitation), "absente des invitations reçues à l'échéance");
            accepter("gina", invitation).then().statusCode(409).body("code", equalTo("INVITATION_EXPIREE"));
        }

        verifierNonMembre("gina", atelier);
    }

    /** ACC-29-S3 : une seconde avant l'échéance refusée par ACC-29-S2, l'acceptation aboutit. */
    @Test
    void acc29S3AcceptationUneSecondeAvantLExpiration() {
        Api.assurerCompte("gina");
        String atelier = Api.creerEspace("alice", "Atelier de la dernière seconde");
        String invitation = Api.inviter("alice", atelier, "gina@argos.test", "LECTEUR");
        HorlogeReglable horloge = horlogeEnAvance();
        poserEcheance(invitation, horloge.instant().plusSeconds(1));

        try (Substitution substitution = Substitution.remplacer(espaces, "horloge", horloge)) {
            accepter("gina", invitation).then().statusCode(200).body("role", equalTo("LECTEUR"));
        }

        verifierRole("gina", atelier, "LECTEUR");
    }

    /** ACC-29 : l'échéance d'une invitation part de l'horloge du serveur, celle qui juge ensuite son expiration. */
    @Test
    void lEcheanceSuitLHorlogeInjectee() {
        Api.assurerCompte("gina");
        HorlogeReglable horloge = horlogeEnAvance();
        Instant echeance = horloge.instant().plus(Duration.ofDays(14));
        try (Substitution substitution = Substitution.remplacer(espaces, "horloge", horloge)) {
            String atelier = Api.creerEspace("alice", "Atelier de l'horloge");
            String invitation = Api.inviter("alice", atelier, "gina@argos.test", "LECTEUR");

            assertEquals(String.valueOf(echeance.getEpochSecond()), baseDeTest.string(
                    "SELECT extract(epoch FROM expire_le)::bigint::text FROM invitation WHERE id = ?", UUID.fromString(invitation)));
            horloge.regler(echeance);
            accepter("gina", invitation).then().statusCode(409).body("code", equalTo("INVITATION_EXPIREE"));
            horloge.regler(echeance.minusSeconds(1));
            Api.accepter("gina", invitation);
        }
    }

    // ------------------------------------------------------------------ révocation (ACC-30)

    /** ACC-30-S1 : l'invitation révoquée le reste dans la liste de l'espace et quitte celles de son destinataire. */
    @Test
    void acc30S1InvitationEnAttenteRevoquee() {
        Api.assurerCompte("gina");
        String atelier = Api.creerEspace("alice", "Atelier de la révocation");
        String invitation = Api.inviter("alice", atelier, "gina@argos.test", "LECTEUR");
        verifierEtat(atelier, invitation, "EN_ATTENTE");
        assertTrue(recues("gina").contains(invitation), "reçue avant la révocation");

        revoquer("alice", atelier, invitation).then().statusCode(204);

        verifierEtat(atelier, invitation, "REVOQUEE");
        assertFalse(recues("gina").contains(invitation), "absente après la révocation");
    }

    /** ACC-30-S2 : une invitation en attente dont l'échéance est passée se révoque aussi. */
    @Test
    void acc30S2InvitationExpireeRevoquee() {
        String atelier = Api.creerEspace("alice", "Atelier de l'expirée");
        String invitation = Api.inviter("alice", atelier, "tardive@argos.test", "LECTEUR");
        baseDeTest.exec("UPDATE invitation SET expire_le = now() - interval '1 minute' WHERE id = ?", UUID.fromString(invitation));

        revoquer("alice", atelier, invitation).then().statusCode(204);

        verifierEtat(atelier, invitation, "REVOQUEE");
    }

    /** ACC-30-S3 : une invitation acceptée ou déjà révoquée ne se révoque pas ; le membre entré par elle reste membre. */
    @Test
    void acc30S3InvitationDejaClose() {
        String atelier = Api.creerEspace("alice", "Atelier des closes");
        String acceptee = Api.inviter("alice", atelier, "gina@argos.test", "LECTEUR");
        Api.accepter("gina", acceptee);
        String revoquee = Api.inviter("alice", atelier, "close@argos.test", "LECTEUR");
        revoquer("alice", atelier, revoquee).then().statusCode(204);

        for (String close : List.of(acceptee, revoquee)) {
            revoquer("alice", atelier, close).then().statusCode(409).body("code", equalTo("INVITATION_INACTIVE"));
        }

        verifierEtat(atelier, acceptee, "ACCEPTEE");
        verifierEtat(atelier, revoquee, "REVOQUEE");
        verifierRole("gina", atelier, "LECTEUR");
    }

    /** ACC-30-S4 : ni un contributeur ni un lecteur ne révoquent une invitation ; l'administratrice la révoque ensuite. */
    @Test
    void acc30S4RevocationParUnContributeur() {
        String atelier = Api.creerEspace("alice", "Atelier des rôles sans révocation");
        Api.ajouterMembre("alice", atelier, "carla", "CONTRIBUTEUR");
        Api.ajouterMembre("alice", atelier, "gina", "LECTEUR");
        String invitation = Api.inviter("alice", atelier, "visee@argos.test", "LECTEUR");

        for (String membre : List.of("carla", "gina")) {
            revoquer(membre, atelier, invitation).then().statusCode(403).body("code", equalTo("INTERDIT"));
            verifierEtat(atelier, invitation, "EN_ATTENTE");
        }

        revoquer("alice", atelier, invitation).then().statusCode(204);
    }

    /** ACC-30-S5 : un non-membre reçoit la réponse d'un espace inexistant ; l'administratrice révoque ensuite. */
    @Test
    void acc30S5RevocationParUnNonMembre() {
        String atelier = Api.creerEspace("alice", "Atelier sans Bob");
        Api.assurerCompte("bob");
        String invitation = Api.inviter("alice", atelier, "visee@argos.test", "LECTEUR");

        RefusIntrouvable.verifierIdentique(revoquer("bob", UUID.randomUUID().toString(), invitation),
                revoquer("bob", atelier, invitation));

        verifierEtat(atelier, invitation, "EN_ATTENTE");
        revoquer("alice", atelier, invitation).then().statusCode(204);
    }

    /** ACC-30-S6 : par son propre espace, un administrateur ne révoque pas l'invitation d'un autre espace. */
    @Test
    void acc30S6InvitationDUnAutreEspace() {
        String atelier = Api.creerEspace("alice", "Atelier de l'invitation gardée");
        String espaceDeBob = Api.nouvelEspace("bob", "Espace de Bob, révocation").toString();
        String invitation = Api.inviter("alice", atelier, "visee@argos.test", "LECTEUR");

        revoquer("bob", espaceDeBob, invitation).then().statusCode(409).body("code", equalTo("INVITATION_INACTIVE"));

        verifierEtat(atelier, invitation, "EN_ATTENTE");
        revoquer("alice", atelier, invitation).then().statusCode(204);
    }
}
