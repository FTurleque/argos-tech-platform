package io.argos.api.comptes;

import static io.argos.testsupport.Api.enTantQue;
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
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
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
import io.restassured.response.ValidatableResponse;
import org.junit.jupiter.api.Test;
import io.argos.testsupport.Api;
import io.argos.testsupport.EnParallele;
import io.argos.testsupport.HorlogeReglable;
import io.argos.testsupport.Substitution;
import io.argos.workspace.EspacesService;

/** ACC-05 : invitations et révocation. */
@QuarkusTest
class InvitationsTest {

    @Inject
    TestDb baseDeTest;

    @Inject
    EspacesService espaces;

    /** ACC-05-S1 : invité comme lecteur, l'utilisateur accepte et voit l'espace en lecture seule. */
    @Test
    void invitationAccepteeDonneUnAccesEnLectureSeule() {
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
        // Une invitation ne sert qu'une fois : 409, conformément au contrat OpenAPI.
        enTantQue("erin").when().post("/api/v1/invitations/" + invitation + "/acceptation").then().statusCode(409)
                .body("code", equalTo("INVITATION_INACTIVE"));
        enTantQue("alice").when().get("/api/v1/espaces/" + atelier + "/invitations").then().statusCode(200)
                .body("items.find { it.id == '" + invitation + "' }.etat", equalTo("ACCEPTEE"));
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

    /** Une invitation adressée à une autre personne ne peut pas être acceptée. */
    @Test
    void invitationDUnTiersIntrouvable() {
        String atelier = Api.creerEspace("alice", "Atelier réservé");
        Api.ajouterMembre("alice", atelier, "erin", "LECTEUR");
        String pourUnTiers = Api.inviter("alice", atelier, "personne-inconnue@argos.test", "ADMINISTRATEUR");

        String erin = Api.idCompte("erin");
        long refusAvant = refus(erin);
        enTantQue("erin").when().post("/api/v1/invitations/" + pourUnTiers + "/acceptation").then().statusCode(404);
        enTantQue("erin").when().post("/api/v1/invitations/" + UUID.randomUUID() + "/acceptation").then().statusCode(404);
        assertEquals(refusAvant, refus(erin), "une invitation introuvable n'est pas un refus d'accès à un espace");
    }

    /** ACC-05-S6 : un non-membre reçoit 404 même quand sa saisie est invalide ; l'administrateur reçoit 400. */
    @Test
    void acc05S6SaisieInvalideDUnNonMembre() {
        String atelier = Api.creerEspace("alice", "Atelier des saisies");
        Api.assurerCompte("erin");
        String erin = Api.idCompte("erin");
        long refusAvant = refus(erin);
        String invitations = "/api/v1/espaces/" + atelier + "/invitations";

        enTantQue("erin").contentType(ContentType.JSON).body(Map.of("email", "pas-une-adresse", "role", "LECTEUR"))
                .when().post(invitations).then().statusCode(404).body("code", equalTo("INTROUVABLE"));
        enTantQue("erin").contentType(ContentType.JSON).body(Map.of("email", "valide@argos.test"))
                .when().post(invitations).then().statusCode(404).body("code", equalTo("INTROUVABLE"));

        assertEquals(refusAvant + 2, refus(erin), "chaque demande d'un non-membre est un refus journalisé");
        assertEquals(0, baseDeTest.count("SELECT count(*) FROM invitation WHERE espace_id = ?", UUID.fromString(atelier)));
        enTantQue("alice").contentType(ContentType.JSON).body(Map.of("email", "pas-une-adresse", "role", "LECTEUR"))
                .when().post(invitations).then().statusCode(400).body("code", equalTo("DONNEE_INVALIDE"));
    }

    /** ACC-29 : l'échéance d'une invitation part de l'horloge du serveur, celle qui juge ensuite son expiration. */
    @Test
    void lEcheanceSuitLHorlogeInjectee() {
        Api.assurerCompte("erin");
        Instant depart = Instant.now().truncatedTo(ChronoUnit.SECONDS).plus(Duration.ofDays(400));
        HorlogeReglable horloge = new HorlogeReglable(depart, ZoneOffset.UTC);
        Instant echeance = depart.plus(Duration.ofDays(14));
        try (Substitution substitution = Substitution.remplacer(espaces, "horloge", horloge)) {
            String atelier = Api.creerEspace("alice", "Atelier de l'horloge");
            String invitation = Api.inviter("alice", atelier, "erin@argos.test", "LECTEUR");

            assertEquals(String.valueOf(echeance.getEpochSecond()), baseDeTest.string(
                    "SELECT extract(epoch FROM expire_le)::bigint::text FROM invitation WHERE id = ?", UUID.fromString(invitation)));
            horloge.regler(echeance);
            enTantQue("erin").when().post("/api/v1/invitations/" + invitation + "/acceptation")
                    .then().statusCode(409).body("code", equalTo("INVITATION_EXPIREE"));
            horloge.regler(echeance.minusSeconds(1));
            Api.accepter("erin", invitation);
        }
    }

    private long refus(String compte) {
        return baseDeTest.count("SELECT count(*) FROM refus_acces WHERE compte_id = ?", UUID.fromString(compte));
    }

    /** Une invitation révoquée ne peut plus être acceptée. */
    @Test
    void invitationRevoquee() {
        Api.assurerCompte("erin");
        String atelier = Api.creerEspace("alice", "Atelier fermé");
        String invitation = Api.inviter("alice", atelier, "erin@argos.test", "CONTRIBUTEUR");
        enTantQue("alice").when().delete("/api/v1/espaces/" + atelier + "/invitations/" + invitation).then().statusCode(204);

        enTantQue("erin").when().post("/api/v1/invitations/" + invitation + "/acceptation").then().statusCode(409)
                .body("code", equalTo("INVITATION_INACTIVE"));
        enTantQue("erin").when().get("/api/v1/espaces/" + atelier).then().statusCode(404);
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

    /** ACC-24-S4 : cinquante invitations en attente au plus par espace ; les expirées et les closes ne comptent pas. */
    @Test
    void acc24S4NombreMaximalDInvitationsEnAttente() {
        String atelier = Api.creerEspace("alice", "Atelier plein");
        baseDeTest.exec("""
                INSERT INTO invitation (id, espace_id, email, role, etat, invite_par, expire_le)
                SELECT gen_random_uuid(), ?, 'plein' || n || '@argos.test', 'LECTEUR',
                       CASE WHEN n = 51 THEN 'REVOQUEE' ELSE 'EN_ATTENTE' END, ?,
                       now() + CASE WHEN n = 50 THEN interval '-1 day' ELSE interval '1 day' END
                FROM generate_series(1, 51) n
                """, UUID.fromString(atelier), UUID.fromString(Api.idCompte("alice")));

        demander(atelier, "cinquantieme@argos.test").statusCode(201);
        demander(atelier, "en-trop@argos.test").statusCode(409).body("code", equalTo("INVITATIONS_TROP_NOMBREUSES"));
        assertEquals(52, invitationsDe(atelier));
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
                .statusCode(200).body("items[0].id", equalTo(seconde));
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
