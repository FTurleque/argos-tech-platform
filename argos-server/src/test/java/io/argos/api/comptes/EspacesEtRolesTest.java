package io.argos.api.comptes;

import static io.argos.testsupport.Api.enTantQue;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Map;
import java.util.UUID;
import jakarta.inject.Inject;
import io.argos.testsupport.TestDb;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import org.junit.jupiter.api.Test;
import io.argos.testsupport.Api;

/** ACC-03 : espaces et rôles. */
@QuarkusTest
class EspacesEtRolesTest {
    @Inject
    TestDb baseDeTest;


    /** ACC-03-S1 : l'utilisateur crée « Atelier » et en devient administrateur. */
    @Test
    void creationDUnEspace() {
        String id = enTantQue("alice").contentType(ContentType.JSON).body(Map.of("nom", "Atelier"))
                .when().post("/api/v1/espaces")
                .then().statusCode(201)
                .header("Location", containsString("/api/v1/espaces/"))
                .body("nom", equalTo("Atelier"))
                .body("role", equalTo("ADMINISTRATEUR"))
                .extract().path("id");

        enTantQue("alice").when().get("/api/v1/espaces").then().statusCode(200).body("id", hasItem(id));
        enTantQue("alice").when().get("/api/v1/espaces/" + id + "/membres").then().statusCode(200)
                .body("$", hasSize(1))
                .body("[0].role", equalTo("ADMINISTRATEUR"));
    }

    /** ACC-03-S2 : un contributeur ne peut pas nommer un administrateur ; les rôles restent inchangés. */
    @Test
    void gestionDesRolesParUnContributeurInterdite() {
        String atelier = Api.creerEspace("alice", "Atelier des contributeurs");
        Api.ajouterMembre("alice", atelier, "carla", "CONTRIBUTEUR");
        String carla = Api.idCompte("carla");
        String alice = Api.idCompte("alice");

        enTantQue("carla").contentType(ContentType.JSON).body(Map.of("role", "ADMINISTRATEUR"))
                .when().put("/api/v1/espaces/" + atelier + "/membres/" + carla + "/role")
                .then().statusCode(403)
                .body("code", equalTo("INTERDIT"));
        enTantQue("carla").contentType(ContentType.JSON).body(Map.of("role", "LECTEUR"))
                .when().put("/api/v1/espaces/" + atelier + "/membres/" + alice + "/role")
                .then().statusCode(403);

        enTantQue("alice").when().get("/api/v1/espaces/" + atelier + "/membres").then().statusCode(200)
                .body("find { it.compteId == '" + carla + "' }.role", equalTo("CONTRIBUTEUR"))
                .body("find { it.compteId == '" + alice + "' }.role", equalTo("ADMINISTRATEUR"));
    }

    /** ACC-03-S5 : un non-membre reçoit 404 même quand sa saisie est invalide ; l'administrateur reçoit 400. */
    @Test
    void acc03S5SaisieInvalideDUnNonMembre() {
        String atelier = Api.creerEspace("alice", "Atelier des rôles absents");
        Api.assurerCompte("erin");
        String alice = Api.idCompte("alice");
        String erin = Api.idCompte("erin");
        String role = "/api/v1/espaces/" + atelier + "/membres/" + alice + "/role";
        long refusAvant = refusNonMembre(erin);

        enTantQue("erin").contentType(ContentType.JSON).body(Map.of())
                .when().put(role).then().statusCode(404).body("code", equalTo("INTROUVABLE"));

        assertEquals(refusAvant + 1, refusNonMembre(erin), "la demande d'un non-membre est un refus journalisé");
        enTantQue("alice").contentType(ContentType.JSON).body(Map.of())
                .when().put(role).then().statusCode(400).body("code", equalTo("DONNEE_INVALIDE"));
        enTantQue("alice").when().get("/api/v1/espaces/" + atelier + "/membres").then().statusCode(200)
                .body("find { it.compteId == '" + alice + "' }.role", equalTo("ADMINISTRATEUR"));
    }

    private long refusNonMembre(String compte) {
        return baseDeTest.count("SELECT count(*) FROM refus_acces WHERE motif = 'NON_MEMBRE' AND compte_id = ?",
                UUID.fromString(compte));
    }

    /** Un administrateur change le rôle d'un membre. */
    @Test
    void administrateurChangeUnRole() {
        String atelier = Api.creerEspace("alice", "Atelier des promotions");
        Api.ajouterMembre("alice", atelier, "carla", "LECTEUR");
        String carla = Api.idCompte("carla");

        enTantQue("alice").contentType(ContentType.JSON).body(Map.of("role", "CONTRIBUTEUR"))
                .when().put("/api/v1/espaces/" + atelier + "/membres/" + carla + "/role")
                .then().statusCode(200).body("role", equalTo("CONTRIBUTEUR"));
    }

    /** INV-1 : le dernier administrateur ne peut pas perdre son rôle ni être retiré. */
    @Test
    void dernierAdministrateurConserve() {
        String atelier = Api.creerEspace("alice", "Atelier solitaire");
        String alice = Api.idCompte("alice");

        enTantQue("alice").contentType(ContentType.JSON).body(Map.of("role", "LECTEUR"))
                .when().put("/api/v1/espaces/" + atelier + "/membres/" + alice + "/role")
                .then().statusCode(409).body("code", equalTo("DERNIER_ADMINISTRATEUR"));
        enTantQue("alice").when().delete("/api/v1/espaces/" + atelier + "/membres/" + alice)
                .then().statusCode(409);
    }

    /** ACC-20-S1 : un lecteur quitte l'espace, sans administrateur, et n'y accède plus. */
    @Test
    void acc20S1DepartDUnLecteur() {
        String atelier = Api.creerEspace("alice", "Atelier quitté");
        Api.ajouterMembre("alice", atelier, "carla", "LECTEUR");

        enTantQue("carla").when().post("/api/v1/espaces/" + atelier + "/depart").then().statusCode(204);

        enTantQue("carla").when().get("/api/v1/espaces/" + atelier).then().statusCode(404);
        enTantQue("alice").when().get("/api/v1/espaces/" + atelier + "/membres").then().statusCode(200)
                .body("$", hasSize(1));
    }

    /** ACC-20-S2 : le seul administrateur reste ; il part quand un autre administrateur est nommé. */
    @Test
    void acc20S2DernierAdministrateurRetenu() {
        String atelier = Api.creerEspace("alice", "Atelier gardé");
        Api.ajouterMembre("alice", atelier, "carla", "CONTRIBUTEUR");

        enTantQue("alice").when().post("/api/v1/espaces/" + atelier + "/depart")
                .then().statusCode(409).body("code", equalTo("DERNIER_ADMINISTRATEUR"));
        enTantQue("alice").when().get("/api/v1/espaces/" + atelier).then().statusCode(200)
                .body("role", equalTo("ADMINISTRATEUR"));

        enTantQue("alice").contentType(ContentType.JSON).body(Map.of("role", "ADMINISTRATEUR"))
                .when().put("/api/v1/espaces/" + atelier + "/membres/" + Api.idCompte("carla") + "/role")
                .then().statusCode(200);
        enTantQue("alice").when().post("/api/v1/espaces/" + atelier + "/depart").then().statusCode(204);
        enTantQue("alice").when().get("/api/v1/espaces/" + atelier).then().statusCode(404);
    }

    /** ACC-20-S4 : un non-membre ne quitte pas un espace, et n'apprend pas son existence. */
    @Test
    void acc20S4DepartDUnNonMembre() {
        String atelier = Api.creerEspace("alice", "Atelier étranger");
        Api.assurerCompte("jules");
        enTantQue("jules").when().post("/api/v1/espaces/" + atelier + "/depart").then().statusCode(404);
    }

    /** ACC-21-S1 : le nouveau nom est lu par chaque membre. */
    @Test
    void acc21S1Renommage() {
        String atelier = Api.creerEspace("alice", "Atelier");
        Api.ajouterMembre("alice", atelier, "carla", "LECTEUR");

        enTantQue("alice").contentType(ContentType.JSON).body(Map.of("nom", "  Atelier Java "))
                .when().put("/api/v1/espaces/" + atelier + "/nom")
                .then().statusCode(200).body("nom", equalTo("Atelier Java"));

        enTantQue("carla").when().get("/api/v1/espaces/" + atelier).then().statusCode(200).body("nom", equalTo("Atelier Java"));
    }

    /** ACC-21-S2, S3 : un contributeur et un nom invalide sont refusés, le nom reste. */
    @Test
    void acc21S2S3RenommageRefuse() {
        String atelier = Api.creerEspace("alice", "Atelier stable");
        Api.ajouterMembre("alice", atelier, "carla", "CONTRIBUTEUR");

        enTantQue("carla").contentType(ContentType.JSON).body(Map.of("nom", "Autre"))
                .when().put("/api/v1/espaces/" + atelier + "/nom").then().statusCode(403);
        for (String nom : new String[] {"  ", "a".repeat(121)}) {
            enTantQue("alice").contentType(ContentType.JSON).body(Map.of("nom", nom))
                    .when().put("/api/v1/espaces/" + atelier + "/nom")
                    .then().statusCode(400).body("code", equalTo("DONNEE_INVALIDE"));
        }

        enTantQue("alice").when().get("/api/v1/espaces/" + atelier).then().statusCode(200).body("nom", equalTo("Atelier stable"));
    }

    @Test
    void nomDEspaceObligatoire() {
        enTantQue("alice").contentType(ContentType.JSON).body(Map.of("nom", "  "))
                .when().post("/api/v1/espaces")
                .then().statusCode(400).body("code", equalTo("DONNEE_INVALIDE"));
    }
}
