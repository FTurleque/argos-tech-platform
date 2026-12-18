package io.argos.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.Map;

import jakarta.inject.Inject;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.argos.emploi.ReferentielMetiers;
import io.argos.testsupport.Api;
import io.argos.testsupport.TestDb;
import io.argos.workspace.preference.PreferencesService;
import io.argos.workspace.subscription.SubscriptionService;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.RestAssured;
import io.restassured.http.ContentType;
import io.restassured.path.json.JsonPath;

/**
 * Recherche d'un métier, territoires et suivi d'un baromètre ({@code /api/v1/emploi}, EMP-02, EMP-03, EMP-07) : jetons réels,
 * abonnements sous la RLS du rôle {@code argos_app}, nombre de personnes calculé en base avec son seuil de 5.
 */
@QuarkusTest
class BarometresResourceTest {

    private static final String PREFIXE_COMPTES = "barometres-api-";
    private static final String BAROMETRES = "/api/v1/emploi/barometres";
    private static final int PLAFOND_BAROMETRES = SubscriptionService.BAROMETRES_PAR_COMPTE;

    @Inject
    TestDb baseDeTest;

    @Inject
    ReferentielMetiers metiers;

    @Inject
    PreferencesService preferences;

    @BeforeEach
    void preparer() {
        baseDeTest.reset();
        for (String utilisateur : List.of("ines", "jules")) {
            baseDeTest.exec("DELETE FROM workspace_preference_utilisateur WHERE compte_id = ?", Api.compte(utilisateur));
        }
        try (InputStream csv = getClass().getClassLoader().getResourceAsStream("fixtures/emploi/rome-test.csv")) {
            metiers.importer(csv, "test-barometres");
        } catch (IOException illisible) {
            throw new UncheckedIOException(illisible);
        }
    }

    @AfterEach
    void nettoyer() {
        baseDeTest.exec("DELETE FROM subscription");
        baseDeTest.exec("DELETE FROM compte WHERE sujet_oidc LIKE ? || '%'", PREFIXE_COMPTES);
        for (String utilisateur : List.of("ines", "jules")) {
            baseDeTest.exec("DELETE FROM workspace_preference_utilisateur WHERE compte_id = ?", Api.compte(utilisateur));
        }
    }

    private static int suivre(String utilisateur, String codeRome, String territoire) {
        return Api.enTantQue(utilisateur).contentType(ContentType.JSON)
                .body(Map.of("codeRome", codeRome, "territoire", territoire)).when().post(BAROMETRES).then().extract()
                .statusCode();
    }

    private static JsonPath metiers(String utilisateur, String texte) {
        return Api.enTantQue(utilisateur).queryParam("q", texte).when().get("/api/v1/emploi/metiers").then().statusCode(200)
                .extract().jsonPath();
    }

    /** EMP-02-S1 : « développeur Java » restitue le métier M1805 avec son code, son intitulé et l'appellation trouvée. */
    @Test
    void emp02S1RechercheParAppellation() {
        JsonPath trouves = metiers("ines", "développeur java");

        assertEquals(List.of("M1805"), trouves.getList("items.codeRome"));
        assertEquals("Études et développement informatique", trouves.getString("items[0].intitule"));
        assertEquals("Développeur / Développeuse Java", trouves.getString("items[0].appellation"));
        assertEquals(1, trouves.getInt("total"));
        assertEquals(0, trouves.getInt("page"));
        assertEquals(50, trouves.getInt("size"));
    }

    /** Une recherche sans accent ni casse trouve le même métier ; un texte trop court est refusé par un 400. */
    @Test
    void rechercheSansAccentEtTexteTropCourt() {
        assertEquals(List.of("M1805"), metiers("ines", "ETUDES developpement").getList("items.codeRome"));
        assertEquals(List.of(), metiers("ines", "introuvable").getList("items"));

        Api.enTantQue("ines").queryParam("q", "a").when().get("/api/v1/emploi/metiers").then().statusCode(400)
                .body("code", org.hamcrest.Matchers.equalTo("DONNEE_INVALIDE"));
        Api.enTantQue("ines").when().get("/api/v1/emploi/metiers").then().statusCode(400);
        Api.enTantQue("ines").queryParam("q", "x".repeat(ReferentielMetiers.TEXTE_MAX + 1)).when()
                .get("/api/v1/emploi/metiers").then().statusCode(400);
        RestAssured.given().when().get("/api/v1/emploi/metiers?q=java").then().statusCode(401);
    }

    /** EMP-02-S2, EMP-03-S8 : un texte sans assez de caractères une fois sans accents est refusé par un 400, paramètre `q` nommé. */
    @Test
    void textesTropCourtsUneFoisSansAccentsRefuses() {
        Api.enTantQue("ines").queryParam("q", "e\u0301").when().get("/api/v1/emploi/metiers").then().statusCode(400)
                .body("code", org.hamcrest.Matchers.equalTo("DONNEE_INVALIDE"))
                .body("attribut", org.hamcrest.Matchers.equalTo("q"));
        Api.enTantQue("ines").queryParam("q", "\u0301").when().get("/api/v1/emploi/territoires").then().statusCode(400)
                .body("code", org.hamcrest.Matchers.equalTo("DONNEE_INVALIDE"))
                .body("attribut", org.hamcrest.Matchers.equalTo("q"));
    }

    /** Un caractère de contrôle dans le texte cherché est refusé par un 400, comme pour la recherche d'entités. */
    @Test
    void metiersUnCaractereDeControleEstRefuse() {
        Api.enTantQue("ines").queryParam("q", "\u0000\u0000").when().get("/api/v1/emploi/metiers").then().statusCode(400)
                .body("code", org.hamcrest.Matchers.equalTo("DONNEE_INVALIDE"))
                .body("attribut", org.hamcrest.Matchers.equalTo("q"));
    }

    /** EMP-03 : les territoires proposés sont ceux de France, la France entière d'abord ; un texte les filtre. */
    @Test
    void territoiresDeFranceSeulement() {
        JsonPath tous = Api.enTantQue("ines").when().get("/api/v1/emploi/territoires").then().statusCode(200).extract()
                .jsonPath();
        assertEquals("FR", tous.getString("[0].code"));
        assertEquals("France entière", tous.getString("[0].libelle"));
        assertTrue(tous.getList("code").contains("DEP-69"));
        assertTrue(tous.getList("code").contains("REG-84"));

        JsonPath rhone = Api.enTantQue("ines").queryParam("q", "rhone").when().get("/api/v1/emploi/territoires").then()
                .statusCode(200).extract().jsonPath();
        assertTrue(rhone.getList("code").contains("DEP-69"));
        assertEquals("Rhône", rhone.getString("find { it.code == 'DEP-69' }.libelle"));
        assertEquals("DEPARTEMENT", rhone.getString("find { it.code == 'DEP-69' }.type"));
        assertFalse(rhone.getList("code").contains("FR"));
        RestAssured.given().when().get("/api/v1/emploi/territoires").then().statusCode(401);
    }

    /** EMP-03-S1, EMP-01-S1 : suivre crée l'abonnement personnel et active le profil emploi. */
    @Test
    void emp03S1Suivi() {
        assertFalse(preferences.lire(Api.compte("ines")).profilsActifs().contains("emploi"));

        Api.enTantQue("ines").contentType(ContentType.JSON).body(Map.of("codeRome", "M1805", "territoire", "DEP-69")).when()
                .post(BAROMETRES).then().statusCode(201)
                .body("codeRome", org.hamcrest.Matchers.equalTo("M1805"))
                .body("intitule", org.hamcrest.Matchers.equalTo("Études et développement informatique"))
                .body("territoire", org.hamcrest.Matchers.equalTo("DEP-69"))
                .body("territoireLibelle", org.hamcrest.Matchers.equalTo("Rhône"))
                .body("$", org.hamcrest.Matchers.not(org.hamcrest.Matchers.hasKey("comptes")));

        assertEquals(1, baseDeTest.count("SELECT count(*) FROM subscription WHERE scope = 'PERSONAL' AND owner_user_id = ?"
                + " AND filters = '[{\"type\":\"BAROMETRE\",\"value\":\"M1805:DEP-69\"}]'::jsonb", Api.compte("ines")));
        assertTrue(preferences.lire(Api.compte("ines")).profilsActifs().contains("emploi"));
        assertEquals(200, suivre("ines", "M1805", "DEP-69"));
        assertEquals(1, baseDeTest.count("SELECT count(*) FROM subscription"));
    }

    /** EMP-03-S2 : un territoire étranger est refusé par un 400 qui dit que seuls ceux de France sont disponibles. */
    @Test
    void emp03S2TerritoireEtranger() {
        Api.enTantQue("ines").contentType(ContentType.JSON).body(Map.of("codeRome", "M1805", "territoire", "CH-VD")).when()
                .post(BAROMETRES).then().statusCode(400)
                .body("message", org.hamcrest.Matchers.containsString("territoires de France"));

        assertEquals(0, baseDeTest.count("SELECT count(*) FROM subscription"));
        assertFalse(preferences.lire(Api.compte("ines")).profilsActifs().contains("emploi"));
    }

    /** Un métier ou un territoire inconnu, ou une demande incomplète, est refusé par un 400 sans abonnement ni profil. */
    @Test
    void metierOuTerritoireInconnuEtDemandeIncomplete() {
        assertEquals(400, suivre("ines", "Z9999", "FR"));
        assertEquals(400, suivre("ines", "M1805", "DEP-999"));
        assertEquals(400, suivre("ines", "M1805:FR", "FR"));
        Api.enTantQue("ines").contentType(ContentType.JSON).body(Map.of("codeRome", "M1805")).when().post(BAROMETRES).then()
                .statusCode(400);
        Api.enTantQue("ines").contentType(ContentType.JSON).body("{}").when().post(BAROMETRES).then().statusCode(400);
        RestAssured.given().contentType(ContentType.JSON).body(Map.of("codeRome", "M1805", "territoire", "FR")).when()
                .post(BAROMETRES).then().statusCode(401);

        assertEquals(0, baseDeTest.count("SELECT count(*) FROM subscription"));
        assertFalse(preferences.lire(Api.compte("ines")).profilsActifs().contains("emploi"));
    }

    /** EMP-03-S3 : la France, une région et un département donnent trois abonnements, restitués par la liste. */
    @Test
    void emp03S3NiveauxDeTerritoire() {
        assertEquals(201, suivre("ines", "M1805", "FR"));
        assertEquals(201, suivre("ines", "M1805", "REG-84"));
        assertEquals(201, suivre("ines", "M1805", "DEP-69"));

        JsonPath abonnements = Api.enTantQue("ines").when().get(BAROMETRES).then().statusCode(200).extract().jsonPath();

        assertEquals(3, abonnements.getInt("total"));
        assertEquals(List.of("FR", "REG-84", "DEP-69"), abonnements.getList("items.territoire"));
        assertEquals("France entière", abonnements.getString("items[0].territoireLibelle"));
        assertEquals(List.of(), Api.enTantQue("jules").when().get(BAROMETRES).then().statusCode(200).extract().jsonPath()
                .getList("items"));
    }

    /**
     * EMP-03-S5 : au-delà de 50 baromètres suivis par un compte, la demande est refusée par un 400 sans abonnement ; un
     * baromètre déjà suivi reste accepté, et un autre compte n'est pas limité par le plafond du premier.
     */
    @Test
    void emp03S5PlafondDeCinquanteBarometres() {
        List<String> territoires = Api.enTantQue("ines").when().get("/api/v1/emploi/territoires").then().statusCode(200)
                .extract().jsonPath().getList("code");
        for (String territoire : territoires.subList(0, PLAFOND_BAROMETRES)) {
            assertEquals(201, suivre("ines", "M1805", territoire));
        }

        String suivant = territoires.get(PLAFOND_BAROMETRES);
        Api.enTantQue("ines").contentType(ContentType.JSON).body(Map.of("codeRome", "M1805", "territoire", suivant)).when()
                .post(BAROMETRES).then().statusCode(400)
                .body("message", org.hamcrest.Matchers.containsString("50 baromètres"));

        assertEquals(PLAFOND_BAROMETRES, baseDeTest.count("SELECT count(*) FROM subscription"));
        assertEquals(200, suivre("ines", "M1805", territoires.get(0)));
        assertEquals(201, suivre("jules", "M1805", suivant));
    }

    /**
     * EMP-03-S6 (G-Q82) : un suivi suspendu, qui compte dans le plafond, figure dans la liste avec son état ; il ne donne aucun
     * élément dans le thème « Emploi » ; le suivre de nouveau le réactive. Le suivi suspendu d'un autre compte n'y figure pas.
     */
    @Test
    void emp03S6SuiviSuspenduListeAvecSonEtat() {
        suivre("ines", "M1805", "FR");
        suivre("ines", "M1805", "DEP-69");
        suivre("jules", "M1805", "REG-84");
        baseDeTest.exec("UPDATE subscription SET state = 'SUSPENDED' WHERE owner_user_id = ? AND filters::text LIKE '%DEP-69%'",
                Api.compte("ines"));
        baseDeTest.exec("UPDATE subscription SET state = 'SUSPENDED' WHERE owner_user_id = ?", Api.compte("jules"));

        JsonPath suivis = Api.enTantQue("ines").when().get(BAROMETRES).then().statusCode(200).extract().jsonPath();
        assertEquals(2, suivis.getInt("total"));
        assertEquals(List.of("FR", "DEP-69"), suivis.getList("items.territoire"));
        assertEquals(List.of("ACTIF", "SUSPENDU"), suivis.getList("items.etat"));
        Api.enTantQue("ines").queryParam("theme", "Emploi").when().get("/api/v1/me/actualites").then().statusCode(200)
                .body("total", org.hamcrest.Matchers.equalTo(1));

        Api.enTantQue("ines").contentType(ContentType.JSON).body(Map.of("codeRome", "M1805", "territoire", "DEP-69")).when()
                .post(BAROMETRES).then().statusCode(200).body("etat", org.hamcrest.Matchers.equalTo("ACTIF"));
        assertEquals(List.of("ACTIF", "ACTIF"), Api.enTantQue("ines").when().get(BAROMETRES).then().statusCode(200).extract()
                .jsonPath().getList("items.etat"));
    }

    /**
     * EMP-03-S6 : deux abonnements au même baromètre, l'ancien suspendu et le récent actif, donnent un seul suivi, actif, qui
     * garde son élément dans le thème « Emploi ».
     */
    @Test
    void emp03S6SuiviEnDoubleRetientLActif() {
        suivre("ines", "M1805", "FR");
        baseDeTest.exec("INSERT INTO subscription SELECT (jsonb_populate_record(abonnement, jsonb_build_object('id',"
                + " gen_random_uuid(), 'state', 'SUSPENDED', 'created_at', abonnement.created_at - interval '1 day'))).*"
                + " FROM subscription abonnement WHERE owner_user_id = ?", Api.compte("ines"));
        assertEquals(2, baseDeTest.count("SELECT count(*) FROM subscription"));

        JsonPath suivis = Api.enTantQue("ines").when().get(BAROMETRES).then().statusCode(200).extract().jsonPath();
        assertEquals(1, suivis.getInt("total"));
        assertEquals(List.of("ACTIF"), suivis.getList("items.etat"));
        Api.enTantQue("ines").queryParam("theme", "Emploi").when().get("/api/v1/me/actualites").then().statusCode(200)
                .body("total", org.hamcrest.Matchers.equalTo(1));
    }

    /** EMP-03-S7 (G-Q83) : un code ROME ou un code de territoire en minuscules est refusé par un 400, sans conversion. */
    @Test
    void emp03S7CodesEnMinusculesRefuses() {
        assertEquals(400, suivre("ines", "m1805", "DEP-69"));
        assertEquals(400, suivre("ines", "M1805", "dep-69"));
        assertEquals(400, suivre("ines", "M1805", "fr"));

        assertEquals(0, baseDeTest.count("SELECT count(*) FROM subscription"));
        assertFalse(preferences.lire(Api.compte("ines")).profilsActifs().contains("emploi"));
    }

    /** EMP-03-S4 : ne plus suivre supprime l'abonnement ; sans suivi, la réponse est la même ; une forme illisible est refusée. */
    @Test
    void emp03S4FinDuSuivi() {
        suivre("ines", "M1805", "DEP-69");
        suivre("ines", "M1805", "FR");

        Api.enTantQue("ines").when().delete(BAROMETRES + "/M1805:DEP-69").then().statusCode(204);

        assertEquals(0, baseDeTest.count("SELECT count(*) FROM subscription WHERE filters::text LIKE '%DEP-69%'"));
        assertEquals(1, baseDeTest.count("SELECT count(*) FROM subscription"));
        Api.enTantQue("ines").when().delete(BAROMETRES + "/M1805:DEP-69").then().statusCode(204);
        Api.enTantQue("ines").when().delete(BAROMETRES + "/M1805").then().statusCode(400);
        Api.enTantQue("ines").when().delete(BAROMETRES + "/M1805:CH-VD").then().statusCode(400);
        RestAssured.given().when().delete(BAROMETRES + "/M1805:FR").then().statusCode(401);
        assertEquals(1, baseDeTest.count("SELECT count(*) FROM subscription"));
    }

    /** Ne plus suivre ne touche que l'abonnement de l'appelant : celui d'un autre compte au même baromètre reste. */
    @Test
    void laFinDuSuiviNeTouchePasLesAutresComptes() {
        suivre("ines", "M1805", "FR");
        suivre("jules", "M1805", "FR");

        Api.enTantQue("ines").when().delete(BAROMETRES + "/M1805:FR").then().statusCode(204);

        assertEquals(1, baseDeTest.count("SELECT count(*) FROM subscription WHERE owner_user_id = ?", Api.compte("jules")));
        assertEquals(0, baseDeTest.count("SELECT count(*) FROM subscription WHERE owner_user_id = ?", Api.compte("ines")));
    }

    private void autresSuiveurs(int nombre, String barometre) {
        baseDeTest.exec("INSERT INTO compte(id, sujet_oidc, nom_affiche) SELECT gen_random_uuid(), ?::text || n || '-' || ?::text,"
                + " 'Suiveur ' || n FROM generate_series(1, ?) AS n", PREFIXE_COMPTES, barometre, nombre);
        baseDeTest.exec("INSERT INTO subscription(id, scope, owner_user_id, filters, channel, frequency, mandatory, state,"
                + " created_at, profil) SELECT gen_random_uuid(), 'PERSONAL', id, jsonb_build_array(jsonb_build_object('type', 'BAROMETRE',"
                + " 'value', ?::text)), 'IN_APP', 'DAILY', false, 'ACTIVE', now(), 'emploi' FROM compte WHERE sujet_oidc LIKE ?::text || '%-'"
                + " || ?::text", barometre, PREFIXE_COMPTES, barometre);
    }

    /** EMP-07-S1 : sous 5 comptes la vignette n'a pas de nombre ; à 5, elle le porte, sans nommer aucun compte. */
    @Test
    void emp07LeNombreDePersonnesNEstRestituQuAuSeuil() {
        autresSuiveurs(2, "M1805:DEP-69");
        autresSuiveurs(4, "M1805:FR");

        String sousLeSeuil = Api.enTantQue("ines").contentType(ContentType.JSON)
                .body(Map.of("codeRome", "M1805", "territoire", "DEP-69")).when().post(BAROMETRES).then().statusCode(201)
                .extract().asString();
        String auSeuil = Api.enTantQue("ines").contentType(ContentType.JSON)
                .body(Map.of("codeRome", "M1805", "territoire", "FR")).when().post(BAROMETRES).then().statusCode(201).extract()
                .asString();

        assertFalse(JsonPath.from(sousLeSeuil).getMap("$").containsKey("comptes"), sousLeSeuil);
        assertEquals(5, JsonPath.from(auSeuil).getInt("comptes"));
        JsonPath abonnements = Api.enTantQue("ines").when().get(BAROMETRES).then().statusCode(200).extract().jsonPath();
        assertEquals(5, abonnements.getInt("items.find { it.territoire == 'FR' }.comptes"));
        assertFalse(((Map<?, ?>) abonnements.getMap("items.find { it.territoire == 'DEP-69' }")).containsKey("comptes"));
        assertFalse(auSeuil.contains(PREFIXE_COMPTES), "aucun compte n'est nommé : " + auSeuil);
    }
}
