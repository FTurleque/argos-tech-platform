package io.argos.api.comptes;

import static io.argos.testsupport.Api.enTantQue;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.stream.IntStream;

import jakarta.inject.Inject;

import io.argos.testsupport.TestDb;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import io.restassured.response.ValidatableResponse;
import org.junit.jupiter.api.Test;
import io.argos.testsupport.Api;
import io.argos.testsupport.EnParallele;

/** ACC-05, ACC-24, ACC-25 : émission des invitations, révocation d'un membre et lecture par pages. */
@QuarkusTest
class InvitationsTest {

    @Inject
    TestDb baseDeTest;

    /** ACC-05-S1 : invité comme lecteur, l'utilisateur accepte et voit l'espace en lecture seule. */
    @Test
    void invitationAccepteeDonneUnAccesEnLectureSeule() {
        // La liste des invitations reçues est paginée, les plus anciennes d'abord : celles des autres tests rempliraient la page.
        baseDeTest.reset();
        String atelier = Api.creerEspace("alice", "Atelier");
        String invitation = Api.inviter("alice", atelier, "Erin@Argos.test", "LECTEUR");

        enTantQue("alice").when().get("/api/v1/espaces/" + atelier + "/invitations").then().statusCode(200)
                .body("items.find { it.id == '" + invitation + "' }.etat", equalTo("EN_ATTENTE"))
                .body("items.find { it.id == '" + invitation + "' }.email", equalTo("erin@argos.test"));
        enTantQue("erin").when().get("/api/v1/invitations").then().statusCode(200).body("items.id", hasItem(invitation))
                // ACC-22-S1 : le destinataire lit le nom de l'espace avant de le rejoindre.
                .body("items.find { it.id == '" + invitation + "' }.espaceNom", equalTo("Atelier"));

        enTantQue("erin").when().post("/api/v1/invitations/" + invitation + "/acceptation")
                .then().statusCode(200)
                .body("id", equalTo(atelier))
                .body("role", equalTo("LECTEUR"));

        // Lecture autorisée.
        enTantQue("erin").when().get("/api/v1/espaces/" + atelier).then().statusCode(200).body("nom", equalTo("Atelier"));
        enTantQue("erin").when().get("/api/v1/espaces/" + atelier + "/membres").then().statusCode(200);
        // Écriture refusée : le lecteur n'invite pas et ne gère pas les rôles.
        enTantQue("erin").contentType(ContentType.JSON).body(Map.of("email", "x@argos.test", "role", "LECTEUR"))
                .when().post("/api/v1/espaces/" + atelier + "/invitations")
                .then().statusCode(403);
        enTantQue("erin").when().get("/api/v1/espaces/" + atelier + "/invitations").then().statusCode(403);
    }

    /** ACC-05-S2 : la révocation s'applique dès la requête suivante et retire le membre. */
    @Test
    void revocationImmediate() {
        String atelier = Api.creerEspace("alice", "Atelier révocable");
        Api.ajouterMembre("alice", atelier, "erin", "LECTEUR");
        String erin = Api.idCompte("erin");
        enTantQue("erin").when().get("/api/v1/espaces/" + atelier).then().statusCode(200);

        enTantQue("alice").when().delete("/api/v1/espaces/" + atelier + "/membres/" + erin).then().statusCode(204);

        enTantQue("erin").when().get("/api/v1/espaces/" + atelier).then().statusCode(404);
        enTantQue("erin").when().get("/api/v1/espaces").then().statusCode(200).body("id", not(hasItem(atelier)));
        enTantQue("alice").when().get("/api/v1/espaces/" + atelier + "/membres").then().statusCode(200)
                .body("compteId", not(hasItem(erin)));
    }

    private static Response demanderEnTantQue(String acteur, String espace, Map<String, String> demande) {
        return enTantQue(acteur).contentType(ContentType.JSON).body(demande).when().post("/api/v1/espaces/" + espace + "/invitations");
    }

    private static Map<String, String> pourLecteur(String email) {
        return Map.of("email", email, "role", "LECTEUR");
    }

    private static Response retirer(String acteur, String espace, String compte) {
        return enTantQue(acteur).when().delete("/api/v1/espaces/" + espace + "/membres/" + compte);
    }

    private static void verifierMembres(String espace, String... comptes) {
        enTantQue("alice").when().get("/api/v1/espaces/" + espace + "/membres").then().statusCode(200)
                .body("compteId", containsInAnyOrder(comptes));
    }

    /** ACC-05-S3 : un lecteur ni un contributeur n'invitent ni ne retirent un membre ; l'administrateur fait les deux. */
    @Test
    void acc05S3InvitationOuRevocationParUnMembreNonAdministrateur() {
        String atelier = Api.creerEspace("alice", "Atelier des rôles insuffisants");
        Api.ajouterMembre("alice", atelier, "carla", "LECTEUR");
        Api.ajouterMembre("alice", atelier, "bob", "CONTRIBUTEUR");
        String alice = Api.idCompte("alice");
        String carla = Api.idCompte("carla");
        String bob = Api.idCompte("bob");
        long invitationsAvant = invitationsDe(atelier);

        for (Map.Entry<String, String> tentative : Map.of("carla", bob, "bob", carla).entrySet()) {
            demanderEnTantQue(tentative.getKey(), atelier, pourLecteur("refusee@argos.test"))
                    .then().statusCode(403).body("code", equalTo("INTERDIT"));
            retirer(tentative.getKey(), atelier, tentative.getValue()).then().statusCode(403).body("code", equalTo("INTERDIT"));
        }

        assertEquals(invitationsAvant, invitationsDe(atelier), "aucune invitation créée");
        verifierMembres(atelier, alice, bob, carla);
        demander(atelier, "refusee@argos.test").statusCode(201);
        assertEquals(invitationsAvant + 1, invitationsDe(atelier));
        retirer("alice", atelier, carla).then().statusCode(204);
        verifierMembres(atelier, alice, bob);
    }

    /** ACC-05-S4 : l'administrateur d'un autre espace reçoit 404, journalisé, sans rien créer ni retirer. */
    @Test
    void acc05S4InvitationOuRevocationParUnNonMembre() {
        String atelier = Api.creerEspace("alice", "Atelier fermé aux autres");
        Api.ajouterMembre("alice", atelier, "carla", "LECTEUR");
        Api.nouvelEspace("bob", "Espace de Bob, invitation et retrait");
        String inexistant = UUID.randomUUID().toString();
        String alice = Api.idCompte("alice");
        String carla = Api.idCompte("carla");
        String bob = Api.idCompte("bob");
        long invitationsAvant = invitationsDe(atelier);
        long refusAvant = RefusIntrouvable.journalises(baseDeTest, bob);

        Response invitationRefusee = demanderEnTantQue("bob", atelier, pourLecteur("ailleurs@argos.test"));
        Response retraitRefuse = retirer("bob", atelier, carla);

        assertEquals(refusAvant + 2, RefusIntrouvable.journalises(baseDeTest, bob));
        RefusIntrouvable.verifierIdentique(demanderEnTantQue("bob", inexistant, pourLecteur("ailleurs@argos.test")), invitationRefusee);
        RefusIntrouvable.verifierIdentique(retirer("bob", inexistant, carla), retraitRefuse);
        assertEquals(invitationsAvant, invitationsDe(atelier), "aucune invitation créée");
        verifierMembres(atelier, alice, carla);
        demander(atelier, "ailleurs@argos.test").statusCode(201);
        retirer("alice", atelier, carla).then().statusCode(204);
        verifierMembres(atelier, alice);
    }

    /** ACC-05-S5 : par son propre espace, un administrateur ne retire pas le membre d'un autre espace. */
    @Test
    void acc05S5RevocationDUnCompteNonMembre() {
        String atelier = Api.creerEspace("alice", "Atelier du membre gardé");
        Api.ajouterMembre("alice", atelier, "carla", "LECTEUR");
        String espaceDeBob = Api.nouvelEspace("bob", "Espace de Bob, retrait d'un tiers").toString();
        String carla = Api.idCompte("carla");

        retirer("bob", espaceDeBob, carla).then().statusCode(409).body("code", equalTo("MEMBRE_INCONNU"));

        enTantQue("carla").when().get("/api/v1/espaces/" + atelier).then().statusCode(200).body("role", equalTo("LECTEUR"));
        retirer("alice", atelier, carla).then().statusCode(204);
        enTantQue("carla").when().get("/api/v1/espaces/" + atelier).then().statusCode(404);
    }

    /** ACC-05-S6 : un non-membre reçoit 404 même quand sa saisie est invalide ; l'administrateur reçoit 400. */
    @Test
    void acc05S6SaisieInvalideDUnNonMembre() {
        String atelier = Api.creerEspace("alice", "Atelier des saisies");
        Api.assurerCompte("erin");
        String erin = Api.idCompte("erin");
        List<Map<String, String>> saisies = List.of(pourLecteur("pas-une-adresse"), Map.of("email", "valide@argos.test"));

        for (Map<String, String> saisie : saisies) {
            long refusAvant = RefusIntrouvable.journalises(baseDeTest, erin);
            Response refus = demanderEnTantQue("erin", atelier, saisie);
            assertEquals(refusAvant + 1, RefusIntrouvable.journalises(baseDeTest, erin),
                    "chaque demande d'un non-membre est un refus journalisé");
            RefusIntrouvable.verifierIdentique(demanderEnTantQue("erin", UUID.randomUUID().toString(), saisie), refus);
            demanderEnTantQue("alice", atelier, saisie).then().statusCode(400).body("code", equalTo("DONNEE_INVALIDE"));
        }

        assertEquals(0, invitationsDe(atelier));
        demander(atelier, "valide@argos.test").statusCode(201);
        assertEquals(1, invitationsDe(atelier));
    }

    private static ValidatableResponse demander(String espace, String email) {
        return enTantQue("alice").contentType(ContentType.JSON).body(Map.of("email", email, "role", "LECTEUR"))
                .when().post("/api/v1/espaces/" + espace + "/invitations").then();
    }

    /** ACC-24-S1 : une seule invitation en attente par adresse et par espace ; la révoquer en permet une autre. */
    @Test
    void acc24S1UneSeuleInvitationEnAttenteParAdresse() {
        String atelier = Api.creerEspace("alice", "Atelier sans doublon");
        String premiere = Api.inviter("alice", atelier, "double@argos.test", "LECTEUR");

        demander(atelier, "Double@Argos.test").statusCode(409).body("code", equalTo("INVITATION_DEJA_EMISE"));
        assertEquals(1, invitationsDe(atelier));
        demander(Api.creerEspace("alice", "Autre atelier sans doublon"), "double@argos.test").statusCode(201);

        enTantQue("alice").when().delete("/api/v1/espaces/" + atelier + "/invitations/" + premiere).then().statusCode(204);
        demander(atelier, "double@argos.test").statusCode(201);
    }

    /** ACC-24-S2 : une invitation expirée n'empêche pas d'inviter de nouveau la même adresse. */
    @Test
    void acc24S2InvitationExpireeRemplacable() {
        String atelier = Api.creerEspace("alice", "Atelier expiré");
        String expiree = Api.inviter("alice", atelier, "tardive@argos.test", "LECTEUR");
        baseDeTest.exec("UPDATE invitation SET expire_le = now() - interval '1 minute' WHERE id = ?", UUID.fromString(expiree));

        demander(atelier, "tardive@argos.test").statusCode(201);
    }

    /** ACC-24-S3 : l'adresse d'un membre est refusée à l'émission, sans invitation créée. */
    @Test
    void acc24S3PersonneDejaMembre() {
        String atelier = Api.creerEspace("alice", "Atelier complet");
        Api.ajouterMembre("alice", atelier, "erin", "LECTEUR");

        demander(atelier, "Erin@argos.test").statusCode(409).body("code", equalTo("DEJA_MEMBRE"));
        assertEquals(1, invitationsDe(atelier), "seule l'invitation acceptée");
        // Dans un espace dont elle n'est pas membre, son compte ne se distingue pas d'une adresse inconnue.
        String ailleurs = Api.creerEspace("alice", "Atelier sans Erin");
        demander(ailleurs, "erin@argos.test").statusCode(201);
        demander(ailleurs, "inconnue@argos.test").statusCode(201);
    }

    /** Invitations en attente et non expirées de l'espace, en plus d'une invitation expirée et d'une invitation révoquée. */
    private void remplir(String espace, int enAttente) {
        baseDeTest.exec("""
                INSERT INTO invitation (id, espace_id, email, role, etat, invite_par, expire_le)
                SELECT gen_random_uuid(), ?, 'plein' || n || '@argos.test', 'LECTEUR',
                       CASE WHEN n = 2 THEN 'REVOQUEE' ELSE 'EN_ATTENTE' END, ?,
                       now() + CASE WHEN n = 1 THEN interval '-1 day' ELSE interval '1 day' END
                FROM generate_series(1, ? + 2) n
                """, UUID.fromString(espace), UUID.fromString(Api.idCompte("alice")), enAttente);
    }

    private long enAttenteNonExpirees(String espace) {
        return baseDeTest.count("SELECT count(*) FROM invitation WHERE espace_id = ? AND etat = 'EN_ATTENTE' AND expire_le > now()",
                UUID.fromString(espace));
    }

    /** ACC-24-S4 : cinquante invitations en attente au plus par espace ; la suivante est refusée. */
    @Test
    void acc24S4NombreMaximalDInvitationsEnAttente() {
        String atelier = Api.creerEspace("alice", "Atelier plein");
        remplir(atelier, 50);

        demander(atelier, "en-trop@argos.test").statusCode(409).body("code", equalTo("INVITATIONS_TROP_NOMBREUSES"));

        assertEquals(52, invitationsDe(atelier));
    }

    /** ACC-24-S6 : la cinquantième est admise ; l'invitation expirée et l'invitation révoquée ne comptent pas. */
    @Test
    void acc24S6CinquantiemeInvitationAdmise() {
        String atelier = Api.creerEspace("alice", "Atelier presque plein");
        remplir(atelier, 49);
        assertEquals(49, enAttenteNonExpirees(atelier));

        demander(atelier, "cinquantieme@argos.test").statusCode(201);

        assertEquals(50, enAttenteNonExpirees(atelier));
        assertEquals(52, invitationsDe(atelier));
    }

    /** ACC-24-S7 : un non-membre n'apprend ni qu'une adresse est celle d'un membre, ni qu'elle est déjà invitée. */
    @Test
    void acc24S7EmissionParUnNonMembre() {
        String atelier = Api.creerEspace("alice", "Atelier discret");
        Api.ajouterMembre("alice", atelier, "carla", "LECTEUR");
        Api.inviter("alice", atelier, "attendue@argos.test", "LECTEUR");
        Api.nouvelEspace("bob", "Espace de Bob, émission");
        long invitationsAvant = invitationsDe(atelier);

        for (Map.Entry<String, String> refus : Map.of("carla@argos.test", "DEJA_MEMBRE",
                "attendue@argos.test", "INVITATION_DEJA_EMISE").entrySet()) {
            Map<String, String> demande = pourLecteur(refus.getKey());
            RefusIntrouvable.verifierIdentique(demanderEnTantQue("bob", UUID.randomUUID().toString(), demande),
                    demanderEnTantQue("bob", atelier, demande));
            demander(atelier, refus.getKey()).statusCode(409).body("code", equalTo(refus.getValue()));
        }

        assertEquals(invitationsAvant, invitationsDe(atelier), "aucune invitation créée");
    }

    /** ACC-24-S5 : deux demandes simultanées pour la même adresse ne créent qu'une invitation. */
    @Test
    void acc24S5DemandesSimultanees() {
        String atelier = Api.creerEspace("alice", "Atelier simultané");
        Api.jeton("alice");

        List<Integer> codes = IntStream.range(0, 4)
                .mapToObj(rang -> EnParallele.lancer(
                        () -> demander(atelier, "simultanee@argos.test").extract().statusCode()))
                .toList().stream().map(CompletableFuture::join).sorted().toList();

        assertEquals(List.of(201, 409, 409, 409), codes);
        assertEquals(1, invitationsDe(atelier));
    }

    /** ACC-25-S1 : les invitations reçues se lisent par pages, avec leur nombre total. */
    @Test
    void acc25S1InvitationsRecuesParPages() {
        Api.assurerCompte("erin");
        int avant = enTantQue("erin").when().get("/api/v1/invitations").then().statusCode(200).extract().path("total");
        String premiere = Api.inviter("alice", Api.creerEspace("alice", "Atelier reçu un"), "erin@argos.test", "LECTEUR");
        String seconde = Api.inviter("alice", Api.creerEspace("alice", "Atelier reçu deux"), "erin@argos.test", "LECTEUR");

        enTantQue("erin").queryParam("size", 1).queryParam("page", avant).when().get("/api/v1/invitations").then().statusCode(200)
                .body("items", hasSize(1)).body("items[0].id", equalTo(premiere))
                .body("page", equalTo(avant)).body("size", equalTo(1)).body("total", equalTo(avant + 2));
        enTantQue("erin").queryParam("size", 1).queryParam("page", avant + 1).when().get("/api/v1/invitations").then()
                .statusCode(200).body("items", hasSize(1)).body("items[0].id", equalTo(seconde)).body("total", equalTo(avant + 2));
        enTantQue("erin").queryParam("size", "abc").when().get("/api/v1/invitations").then().statusCode(400)
                .body("attribut", equalTo("size"));
    }

    private long invitationsDe(String espace) {
        return baseDeTest.count("SELECT count(*) FROM invitation WHERE espace_id = ?", UUID.fromString(espace));
    }

    /** Soixante invitations de tous états, de la plus ancienne à la plus récente, sur l'espace donné. */
    private void soixanteInvitations(String espace, String administrateur) {
        baseDeTest.exec("""
                INSERT INTO invitation (id, espace_id, email, role, etat, invite_par, cree_le, expire_le)
                SELECT gen_random_uuid(), ?, 'historique' || n || '@argos.test', 'LECTEUR',
                       (ARRAY['EN_ATTENTE', 'ACCEPTEE', 'REVOQUEE'])[1 + n % 3], ?,
                       now() - (100 - n) * interval '1 minute', now() + interval '10 days'
                FROM generate_series(1, 60) n
                """, UUID.fromString(espace), UUID.fromString(Api.idCompte(administrateur)));
    }

    /** PERF-07-S1 : 60 invitations rendues par pages de 50 puis 10, sans invitation commune. */
    @Test
    void perf07S1InvitationsParPages() {
        String atelier = Api.creerEspace("alice", "Atelier historique");
        soixanteInvitations(atelier, "alice");

        List<String> premiere = enTantQue("alice").when().get("/api/v1/espaces/" + atelier + "/invitations").then().statusCode(200)
                .body("items", hasSize(50)).body("page", equalTo(0)).body("size", equalTo(50)).body("total", equalTo(60))
                .extract().path("items.id");
        List<String> seconde = enTantQue("alice").queryParam("page", 1).when().get("/api/v1/espaces/" + atelier + "/invitations")
                .then().statusCode(200).body("items", hasSize(10)).body("page", equalTo(1)).body("total", equalTo(60))
                .extract().path("items.id");

        Set<String> communes = new HashSet<>(premiere);
        communes.retainAll(seconde);
        assertTrue(communes.isEmpty(), "invitations communes aux deux pages : " + communes);
        assertEquals(60, new HashSet<>(premiere).size() + new HashSet<>(seconde).size());
    }

    /** PERF-07-S2 : une taille non entière est refusée avec le code DONNEE_INVALIDE et l'attribut size. */
    @Test
    void perf07S2ParametreNonEntierRefuse() {
        String atelier = Api.creerEspace("alice", "Atelier paramètres");

        enTantQue("alice").queryParam("size", "abc").when().get("/api/v1/espaces/" + atelier + "/invitations").then().statusCode(400)
                .body("code", equalTo("DONNEE_INVALIDE")).body("attribut", equalTo("size"));
    }

    /** PERF-07-S4 : la réponse est un objet {items, page, size, total} et non un tableau. */
    @Test
    void perf07S4ReponseAuFormatPage() {
        String atelier = Api.creerEspace("alice", "Atelier format");
        Api.inviter("alice", atelier, "format@argos.test", "LECTEUR");

        enTantQue("alice").when().get("/api/v1/espaces/" + atelier + "/invitations").then().statusCode(200)
                .body("items", hasSize(1)).body("total", equalTo(1)).body("size", equalTo(50));
    }

    /** PERF-07 : la lecture d'une page filtre sur espace_id par l'index invitation_espace_idx quand le planificateur le peut. */
    @Test
    void perf07PlanDeLaPageEmployantLIndexDeLEspace() throws SQLException {
        String atelier = Api.creerEspace("alice", "Atelier plan");
        soixanteInvitations(atelier, "alice");

        try (Connection connexion = baseDeTest.connexionProprietaire()) {
            try (Statement instruction = connexion.createStatement()) {
                instruction.execute("SET enable_seqscan = off");
            }
            StringBuilder plan = new StringBuilder();
            try (PreparedStatement requete = connexion.prepareStatement("EXPLAIN SELECT i.id FROM invitation i"
                    + " WHERE i.espace_id = ?::uuid ORDER BY i.cree_le, i.id LIMIT 50 OFFSET 0")) {
                requete.setString(1, atelier);
                try (ResultSet lignes = requete.executeQuery()) {
                    while (lignes.next()) {
                        plan.append(lignes.getString(1)).append(' ');
                    }
                }
            }
            assertTrue(plan.toString().contains("invitation_espace_idx"), plan.toString());
        }
    }
}
