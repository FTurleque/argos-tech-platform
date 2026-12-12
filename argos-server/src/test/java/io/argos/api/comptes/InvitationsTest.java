package io.argos.api.comptes;

import static io.argos.testsupport.Api.enTantQue;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import jakarta.inject.Inject;

import io.argos.testsupport.TestDb;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import org.junit.jupiter.api.Test;
import io.argos.testsupport.Api;

/** ACC-05 : invitations et révocation. */
@QuarkusTest
class InvitationsTest {

    @Inject
    TestDb baseDeTest;

    /** ACC-05-S1 : invité comme lecteur, l'utilisateur accepte et voit l'espace en lecture seule. */
    @Test
    void invitationAccepteeDonneUnAccesEnLectureSeule() {
        String atelier = Api.creerEspace("alice", "Atelier");
        String invitation = Api.inviter("alice", atelier, "Erin@Argos.test", "LECTEUR");

        enTantQue("alice").when().get("/api/v1/espaces/" + atelier + "/invitations").then().statusCode(200)
                .body("items.find { it.id == '" + invitation + "' }.etat", equalTo("EN_ATTENTE"))
                .body("items.find { it.id == '" + invitation + "' }.email", equalTo("erin@argos.test"));
        enTantQue("erin").when().get("/api/v1/invitations").then().statusCode(200).body("id", hasItem(invitation))
                // ACC-22-S1 : le destinataire lit le nom de l'espace avant de le rejoindre.
                .body("find { it.id == '" + invitation + "' }.espaceNom", equalTo("Atelier"));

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
        enTantQue("erin").when().post("/api/v1/invitations/" + java.util.UUID.randomUUID() + "/acceptation").then().statusCode(404);
        assertEquals(refusAvant, refus(erin), "une invitation introuvable n'est pas un refus d'accès à un espace");
    }

    private long refus(String compte) {
        return baseDeTest.count("SELECT count(*) FROM refus_acces WHERE compte_id = '" + compte + "'");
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
    void perf07PlanDeLaPageEmployantLIndexDeLEspace() throws java.sql.SQLException {
        String atelier = Api.creerEspace("alice", "Atelier plan");
        soixanteInvitations(atelier, "alice");

        try (java.sql.Connection connexion = baseDeTest.connexionProprietaire()) {
            try (java.sql.Statement instruction = connexion.createStatement()) {
                instruction.execute("SET enable_seqscan = off");
            }
            StringBuilder plan = new StringBuilder();
            try (java.sql.PreparedStatement requete = connexion.prepareStatement("EXPLAIN SELECT i.id FROM invitation i"
                    + " WHERE i.espace_id = ?::uuid ORDER BY i.cree_le, i.id LIMIT 50 OFFSET 0")) {
                requete.setString(1, atelier);
                try (java.sql.ResultSet lignes = requete.executeQuery()) {
                    while (lignes.next()) {
                        plan.append(lignes.getString(1)).append(' ');
                    }
                }
            }
            assertTrue(plan.toString().contains("invitation_espace_idx"), plan.toString());
        }
    }
}
