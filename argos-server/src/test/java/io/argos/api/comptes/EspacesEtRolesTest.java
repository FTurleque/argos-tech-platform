package io.argos.api.comptes;

import static io.argos.testsupport.Api.enTantQue;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import jakarta.inject.Inject;
import io.argos.testsupport.TestDb;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import org.junit.jupiter.api.Test;
import io.argos.testsupport.Api;

/** ACC-03, ACC-20, ACC-21 : espaces, rôles, départ et nom d'un espace. */
@QuarkusTest
class EspacesEtRolesTest {

    /** Longueur maximale du nom d'un espace (ACC-21). */
    private static final int NOM_MAX = 120;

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

    private static Response changerRole(String acteur, String espace, String cible, Map<String, String> demande) {
        return enTantQue(acteur).contentType(ContentType.JSON).body(demande)
                .when().put("/api/v1/espaces/" + espace + "/membres/" + cible + "/role");
    }

    private static Response renommer(String acteur, String espace, String nom) {
        return enTantQue(acteur).contentType(ContentType.JSON).body(Map.of("nom", nom))
                .when().put("/api/v1/espaces/" + espace + "/nom");
    }

    /** Un membre de l'espace y lit le rôle d'un compte. */
    private static void verifierRole(String lecteur, String espace, String compte, String role) {
        enTantQue(lecteur).when().get("/api/v1/espaces/" + espace + "/membres").then().statusCode(200)
                .body("find { it.compteId == '" + compte + "' }.role", equalTo(role));
    }

    private static void verifierNom(String lecteur, String espace, String nom) {
        enTantQue(lecteur).when().get("/api/v1/espaces/" + espace).then().statusCode(200).body("nom", equalTo(nom));
    }

    /** ACC-03-S3 : l'administrateur d'un autre espace reçoit 404, journalisé ; celui de l'espace réussit le même appel. */
    @Test
    void acc03S3GestionDesRolesParUnNonMembre() {
        String atelier = Api.creerEspace("alice", "Atelier des rôles gardés");
        Api.ajouterMembre("alice", atelier, "carla", "LECTEUR");
        Api.nouvelEspace("bob", "Espace de Bob, gestion des rôles");
        String carla = Api.idCompte("carla");
        String bob = Api.idCompte("bob");
        Map<String, String> demande = Map.of("role", "CONTRIBUTEUR");
        long refusAvant = RefusIntrouvable.journalises(baseDeTest, bob);

        Response refus = changerRole("bob", atelier, carla, demande);

        assertEquals(refusAvant + 1, RefusIntrouvable.journalises(baseDeTest, bob));
        RefusIntrouvable.verifierIdentique(changerRole("bob", UUID.randomUUID().toString(), carla, demande), refus);
        verifierRole("alice", atelier, carla, "LECTEUR");
        verifierRole("alice", atelier, Api.idCompte("alice"), "ADMINISTRATEUR");
        changerRole("alice", atelier, carla, demande).then().statusCode(200).body("role", equalTo("CONTRIBUTEUR"));
    }

    /** ACC-03-S4 : par son propre espace, un administrateur ne change pas le rôle du membre d'un autre espace. */
    @Test
    void acc03S4RoleDUnCompteNonMembre() {
        String atelier = Api.creerEspace("alice", "Atelier du membre visé");
        Api.ajouterMembre("alice", atelier, "carla", "LECTEUR");
        String espaceDeBob = Api.nouvelEspace("bob", "Espace de Bob, rôle d'un tiers").toString();
        String carla = Api.idCompte("carla");
        Map<String, String> demande = Map.of("role", "CONTRIBUTEUR");

        changerRole("bob", espaceDeBob, carla, demande).then().statusCode(409).body("code", equalTo("MEMBRE_INCONNU"));

        verifierRole("alice", atelier, carla, "LECTEUR");
        enTantQue("bob").when().get("/api/v1/espaces/" + espaceDeBob + "/membres").then().statusCode(200)
                .body("compteId", equalTo(List.of(Api.idCompte("bob"))));
        changerRole("alice", atelier, carla, demande).then().statusCode(200).body("role", equalTo("CONTRIBUTEUR"));
    }

    /** ACC-03-S5 : un non-membre reçoit 404 même quand sa saisie est invalide ; l'administrateur reçoit 400. */
    @Test
    void acc03S5SaisieInvalideDUnNonMembre() {
        String atelier = Api.creerEspace("alice", "Atelier des rôles absents");
        Api.assurerCompte("erin");
        String alice = Api.idCompte("alice");
        String erin = Api.idCompte("erin");
        long refusAvant = RefusIntrouvable.journalises(baseDeTest, erin);

        Response refus = changerRole("erin", atelier, alice, Map.of());

        assertEquals(refusAvant + 1, RefusIntrouvable.journalises(baseDeTest, erin),
                "la demande d'un non-membre est un refus journalisé");
        RefusIntrouvable.verifierIdentique(changerRole("erin", UUID.randomUUID().toString(), alice, Map.of()), refus);
        changerRole("alice", atelier, alice, Map.of()).then().statusCode(400).body("code", equalTo("DONNEE_INVALIDE"));
        verifierRole("alice", atelier, alice, "ADMINISTRATEUR");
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

    /** ACC-20-S5, INV-1 : le dernier administrateur ne peut pas perdre son rôle ni être retiré. */
    @Test
    void acc20S5DernierAdministrateurNiRetrogradeNiRetire() {
        String atelier = Api.creerEspace("alice", "Atelier solitaire");
        String alice = Api.idCompte("alice");

        changerRole("alice", atelier, alice, Map.of("role", "LECTEUR"))
                .then().statusCode(409).body("code", equalTo("DERNIER_ADMINISTRATEUR"));
        verifierRole("alice", atelier, alice, "ADMINISTRATEUR");
        enTantQue("alice").when().delete("/api/v1/espaces/" + atelier + "/membres/" + alice)
                .then().statusCode(409).body("code", equalTo("DERNIER_ADMINISTRATEUR"));
        verifierRole("alice", atelier, alice, "ADMINISTRATEUR");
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

    /** ACC-21-S2, S3 : un contributeur et un nom vide sont refusés, le nom reste ; nom trop long : ACC-21-S5. */
    @Test
    void acc21S2S3RenommageRefuse() {
        String atelier = Api.creerEspace("alice", "Atelier stable");
        Api.ajouterMembre("alice", atelier, "carla", "CONTRIBUTEUR");

        renommer("carla", atelier, "Autre").then().statusCode(403);
        verifierNom("alice", atelier, "Atelier stable");
        renommer("alice", atelier, "  ").then().statusCode(400).body("code", equalTo("DONNEE_INVALIDE"));
        verifierNom("alice", atelier, "Atelier stable");
    }

    /** ACC-21-S4 : les deux bornes du nom, 1 et 120 caractères, sont admises et lues par chaque membre. */
    @Test
    void acc21S4NomDUnCaractereEtDeCentVingt() {
        String atelier = Api.creerEspace("alice", "Atelier des bornes");
        Api.ajouterMembre("alice", atelier, "carla", "LECTEUR");

        for (String nom : List.of("A", "a".repeat(NOM_MAX))) {
            renommer("alice", atelier, nom).then().statusCode(200).body("nom", equalTo(nom));
            verifierNom("alice", atelier, nom);
            verifierNom("carla", atelier, nom);
        }
    }

    /** ACC-21-S3, S5 : un caractère de plus que la borne admise par ACC-21-S4 est refusé, le nom reste. */
    @Test
    void acc21S5NomDeCentVingtEtUnCaracteres() {
        String atelier = Api.creerEspace("alice", "Atelier");

        renommer("alice", atelier, "a".repeat(NOM_MAX + 1)).then().statusCode(400).body("code", equalTo("DONNEE_INVALIDE"));

        verifierNom("alice", atelier, "Atelier");
    }

    /** ACC-21-S6 : l'administrateur d'un autre espace reçoit 404, que le nom envoyé soit valide ou non. */
    @Test
    void acc21S6RenommageParUnNonMembre() {
        String atelier = Api.creerEspace("alice", "Atelier au nom gardé");
        Api.nouvelEspace("bob", "Espace de Bob, renommage");

        for (String nom : List.of("Nom pris par Bob", "a".repeat(NOM_MAX + 1))) {
            RefusIntrouvable.verifierIdentique(renommer("bob", UUID.randomUUID().toString(), nom), renommer("bob", atelier, nom));
            verifierNom("alice", atelier, "Atelier au nom gardé");
        }
        renommer("alice", atelier, "Nom pris par Alice").then().statusCode(200).body("nom", equalTo("Nom pris par Alice"));
    }

    @Test
    void nomDEspaceObligatoire() {
        enTantQue("alice").contentType(ContentType.JSON).body(Map.of("nom", "  "))
                .when().post("/api/v1/espaces")
                .then().statusCode(400).body("code", equalTo("DONNEE_INVALIDE"));
    }
}
