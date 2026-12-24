package io.argos.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import jakarta.inject.Inject;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.argos.catalog.sujet.CataloguesDeTest;
import io.argos.catalog.sujet.StatistiquesSujets;
import io.argos.testsupport.Api;
import io.argos.testsupport.Substitution;
import io.argos.testsupport.TestDb;
import io.argos.workspace.preference.PreferencesService;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.RestAssured;
import io.restassured.http.ContentType;
import io.restassured.path.json.JsonPath;

/**
 * Catalogue des sujets et suivi d'un sujet ({@code /api/v1/sujets}, SUJ-02 à SUJ-06, SUJ-08) : jetons réels, lectures et
 * écritures sous la RLS du rôle {@code argos_app}. {@code jules} est lecteur de l'espace d'{@code ines}.
 */
@QuarkusTest
class SujetsResourceTest {

    private static final String PREFIXE_COMPTES = "sujets-api-";

    @Inject
    TestDb baseDeTest;

    @Inject
    PreferencesService preferences;

    @Inject
    StatistiquesSujets statistiques;

    @Inject
    SujetsConnusDuCatalogue sujetsConnus;

    @Inject
    SuiviDesSujets suiviDesSujets;

    private UUID espace;

    @BeforeEach
    void preparer() {
        baseDeTest.reset();
        for (String utilisateur : List.of("ines", "jules")) {
            baseDeTest.exec("DELETE FROM workspace_preference_utilisateur WHERE compte_id = '" + Api.compte(utilisateur) + "'");
        }
        espace = Api.nouvelEspace("ines", "Sujets de l'espace");
        Api.ajouterMembre("ines", espace.toString(), "jules", "LECTEUR");
    }

    @AfterEach
    void nettoyer() {
        baseDeTest.exec("DELETE FROM subscription");
        baseDeTest.exec("DELETE FROM compte WHERE sujet_oidc LIKE '" + PREFIXE_COMPTES + "%'");
    }

    private static JsonPath catalogue(String utilisateur, String requete) {
        return Api.enTantQue(utilisateur).when().get("/api/v1/sujets" + requete).then().statusCode(200).extract().jsonPath();
    }

    private static List<String> identifiants(JsonPath catalogue) {
        return catalogue.getList("items.id");
    }

    private static int suivre(String utilisateur, String sujet) {
        return Api.enTantQue(utilisateur).when().post("/api/v1/sujets/" + sujet + "/suivi").then().extract().statusCode();
    }

    private static List<Map<String, Object>> abonnements(String utilisateur) {
        return Api.enTantQue(utilisateur).when().get("/api/v1/subscriptions").then().statusCode(200).extract().jsonPath()
                .getList("$");
    }

    private String abonnementEquipe(String sujet, boolean obligatoire) {
        return Api.enTantQue("ines").contentType(ContentType.JSON).body(Map.of("scope", "TEAM", "teamWorkspaceId", espace,
                "filters", List.of(Map.of("type", "SUJET", "value", sujet)), "channel", "in_app", "frequency", "daily",
                "mandatory", obligatoire)).when().post("/api/v1/subscriptions").then().statusCode(201).extract().path("id");
    }

    /** SUJ-02-S1 : les dix sujets de départ, triés par libellé, avec leur fiche et l'état « non suivi ». */
    @Test
    void suj02S1OngletDeveloppement() {
        JsonPath liste = catalogue("jules", "?categorie=developpement");

        assertEquals(List.of("docker", "java", "kotlin", "node-js", "openjdk", "postgresql", "python", "quarkus",
                "spring-boot", "vue-js"), identifiants(liste));
        assertEquals(10, liste.getInt("total"));
        assertEquals(0, liste.getInt("page"));
        assertEquals(50, liste.getInt("size"));
        assertEquals(Set.of("NON_SUIVI"), Set.copyOf(liste.getList("items.etatSuivi")));
        assertEquals("Docker", liste.getString("items[0].libelle"));
        assertFalse(liste.getString("items[0].description").isBlank());
        assertEquals("developpement", liste.getString("items[0].categorie"));
        assertFalse(liste.getString("items[0].icone").isBlank());
        assertEquals(List.of(), catalogue("jules", "?categorie=culture").getList("items"));
    }

    /** SUJ-02-S2 : la recherche porte sur le libellé, la description et les mots-clés, sans casse ni accent. */
    @Test
    void suj02S2Recherche() {
        assertEquals(List.of("java", "kotlin", "openjdk", "quarkus", "spring-boot"), identifiants(catalogue("jules", "?q=JVM")));
        assertEquals(List.of("vue-js"), identifiants(catalogue("jules", "?q=reactivite")));
        assertEquals(List.of(), catalogue("jules", "?q=introuvable").getList("items"));
    }

    /** SUJ-14-S1 : un texte sans lettre ni chiffre une fois sans accents est refusé par un 400, paramètre `q` nommé. */
    @Test
    void suj14S1UnTexteVideUneFoisSansAccentsEstRefuse() {
        Api.enTantQue("jules").queryParam("q", "\u0301").when().get("/api/v1/sujets").then().statusCode(400)
                .body("code", org.hamcrest.Matchers.equalTo("DONNEE_INVALIDE"))
                .body("attribut", org.hamcrest.Matchers.equalTo("q"));
    }

    /** Pagination au format commun (ARCH-0059) : total de la liste filtrée, page demandée. */
    @Test
    void paginationAuFormatCommun() {
        JsonPath page = catalogue("jules", "?page=1&size=4");

        assertEquals(List.of("openjdk", "postgresql", "python", "quarkus"), identifiants(page));
        assertEquals(10, page.getInt("total"));
        assertEquals(1, page.getInt("page"));
        assertEquals(4, page.getInt("size"));
    }

    /** SUJ-02-S4 : « suivis » restitue le sujet suivi et le sujet inclus par l'équipe, pas les autres. */
    @Test
    void suj02S4SujetsSuivisSeulement() {
        assertEquals(201, suivre("jules", "python"));
        abonnementEquipe("docker", true);

        JsonPath suivis = catalogue("jules", "?suivis=true");

        assertEquals(List.of("docker", "python"), identifiants(suivis));
        assertEquals(List.of("INCLUS", "SUIVI"), suivis.getList("items.etatSuivi"));
        assertEquals(2, suivis.getInt("total"));
        assertEquals(10, catalogue("jules", "?suivis=false").getInt("total"));
    }

    /** SUJ-03-S1 : premier suivi, abonnement personnel actif au filtre SUJET, profil du sujet activé. */
    @Test
    void suj03S1PremierSuivi() {
        Api.enTantQue("jules").contentType(ContentType.JSON).body(Map.of("profilsActifs", List.of("expert-metier")))
                .when().put("/api/v1/preferences/profils").then().statusCode(200);

        JsonPath reponse = Api.enTantQue("jules").when().post("/api/v1/sujets/python/suivi").then().statusCode(201)
                .extract().jsonPath();

        assertEquals("python", reponse.getString("id"));
        assertEquals("SUIVI", reponse.getString("etatSuivi"));
        List<Map<String, Object>> abonnements = abonnements("jules");
        assertEquals(1, abonnements.size());
        assertEquals("PERSONAL", abonnements.get(0).get("scope"));
        assertEquals("ACTIVE", abonnements.get(0).get("state"));
        assertEquals(List.of(Map.of("type", "SUJET", "value", "python")), abonnements.get(0).get("filters"));
        assertEquals(Set.of("expert-metier", "developpeur"), Set.copyOf(preferences.lire(Api.compte("jules")).profilsActifs()));
        assertEquals("SUIVI", catalogue("jules", "?q=python").getString("items[0].etatSuivi"));
    }

    /** SUJ-03-S2 : un suivi répété répond 200 et ne crée pas de second abonnement. */
    @Test
    void suj03S2SuiviRepete() {
        assertEquals(201, suivre("jules", "python"));
        assertEquals(200, suivre("jules", "python"));

        assertEquals(1, abonnements("jules").size());
    }

    /** Un abonnement suspendu est repris par un nouveau suivi, sans second abonnement. */
    @Test
    void unSuiviSuspenduEstReactive() {
        suivre("jules", "python");
        String abonnement = (String) abonnements("jules").get(0).get("id");
        Api.enTantQue("jules").when().post("/api/v1/subscriptions/" + abonnement + "/suspension").then().statusCode(200);
        assertEquals("NON_SUIVI", catalogue("jules", "?q=python").getString("items[0].etatSuivi"));

        assertEquals(200, suivre("jules", "python"));

        assertEquals("ACTIVE", abonnements("jules").get(0).get("state"));
        assertEquals("SUIVI", catalogue("jules", "?q=python").getString("items[0].etatSuivi"));
    }

    /** SUJ-03-S3 : un sujet absent du catalogue est refusé par un 404 ; sans jeton, 401. */
    @Test
    void suj03S3SujetInconnuEtSansJeton() {
        assertEquals(404, suivre("jules", "inconnu"));
        assertEquals(0, abonnements("jules").size());
        RestAssured.given().when().post("/api/v1/sujets/python/suivi").then().statusCode(401);
        RestAssured.given().when().delete("/api/v1/sujets/python/suivi").then().statusCode(401);
        RestAssured.given().when().get("/api/v1/sujets").then().statusCode(401);
    }

    /** SUJ-04-S1 : fin du suivi, abonnement supprimé, profil conservé, abonnement d'équipe intact. */
    @Test
    void suj04S1FinDuSuivi() {
        Api.enTantQue("jules").contentType(ContentType.JSON).body(Map.of("profilsActifs", List.of("expert-metier")))
                .when().put("/api/v1/preferences/profils").then().statusCode(200);
        suivre("jules", "python");
        String equipe = abonnementEquipe("python", false);

        Api.enTantQue("jules").when().delete("/api/v1/sujets/python/suivi").then().statusCode(204);

        List<Map<String, Object>> restants = abonnements("jules");
        assertEquals(List.of(equipe), restants.stream().map(abonnement -> abonnement.get("id")).toList(),
                "seul l'abonnement d'équipe reste");
        assertTrue(preferences.lire(Api.compte("jules")).profilsActifs().contains("developpeur"), "profil toujours actif");
        assertEquals("INCLUS", catalogue("jules", "?q=python").getString("items[0].etatSuivi"));
    }

    /** SUJ-04-S2 : ne plus suivre un sujet non suivi est un succès sans effet ; un sujet inconnu est un 404. */
    @Test
    void suj04S2SujetNonSuivi() {
        Api.enTantQue("jules").when().delete("/api/v1/sujets/docker/suivi").then().statusCode(204);
        Api.enTantQue("jules").when().delete("/api/v1/sujets/inconnu/suivi").then().statusCode(404);
        assertEquals(0, abonnements("jules").size());
    }

    /**
     * SUJ-05-S1 : un abonnement d'équipe obligatoire rend le sujet « inclus » ; suivre est refusé par un 409 ; un
     * abonnement facultatif auquel l'appelant renonce ne l'inclut plus (ABO-06).
     */
    @Test
    void suj05S1SujetInclusParLEquipe() {
        abonnementEquipe("docker", true);
        String facultatif = abonnementEquipe("kotlin", false);

        assertEquals("INCLUS", catalogue("jules", "?q=docker").getString("items[0].etatSuivi"));
        Api.enTantQue("jules").when().post("/api/v1/sujets/docker/suivi").then().statusCode(409)
                .body("code", org.hamcrest.Matchers.equalTo("SUJET_INCLUS"));
        assertEquals(List.of(), abonnements("jules").stream().filter(abonnement -> "PERSONAL".equals(abonnement.get("scope"))).toList());

        assertEquals("INCLUS", catalogue("jules", "?q=kotlin").getString("items[0].etatSuivi"));
        Api.enTantQue("jules").when().post("/api/v1/subscriptions/" + facultatif + "/leave").then().statusCode(204);
        assertEquals("NON_SUIVI", catalogue("jules", "?q=kotlin").getString("items[0].etatSuivi"));
        assertEquals(201, suivre("jules", "kotlin"));
    }

    /** L'équipe n'est pas visible d'un compte qui n'est pas membre de l'espace : le sujet reste « non suivi ». */
    @Test
    void unAbonnementDEquipeNInclutPasLesNonMembres() {
        abonnementEquipe("docker", true);

        assertEquals("NON_SUIVI", catalogue("alice", "?q=docker").getString("items[0].etatSuivi"));
    }

    /** SUJ-06-S2 : sous le seuil, la réponse ne contient pas le nombre de comptes ; au seuil, elle le contient. */
    @Test
    void suj06LeNombreDeComptesNEstRestituQuAuSeuil() {
        baseDeTest.exec("INSERT INTO compte(id, sujet_oidc, nom_affiche) SELECT gen_random_uuid(), '" + PREFIXE_COMPTES
                + "' || n, 'Suiveur ' || n FROM generate_series(1, 5) AS n");
        baseDeTest.exec("INSERT INTO subscription(id, scope, owner_user_id, filters, channel, frequency, mandatory, state,"
                + " created_at, profil) SELECT gen_random_uuid(), 'PERSONAL', id, '[{\"type\":\"SUJET\",\"value\":\"python\"}]'::jsonb,"
                + " 'IN_APP', 'DAILY', false, 'ACTIVE', now(), 'developpeur' FROM compte WHERE sujet_oidc LIKE '" + PREFIXE_COMPTES + "%'");
        baseDeTest.exec("INSERT INTO subscription(id, scope, owner_user_id, filters, channel, frequency, mandatory, state,"
                + " created_at, profil) SELECT gen_random_uuid(), 'PERSONAL', id, '[{\"type\":\"SUJET\",\"value\":\"kotlin\"}]'::jsonb,"
                + " 'IN_APP', 'DAILY', false, 'ACTIVE', now(), 'developpeur' FROM compte WHERE sujet_oidc IN ('" + PREFIXE_COMPTES + "1', '"
                + PREFIXE_COMPTES + "2')");
        statistiques.recalculer(Map.of("python", 12, "kotlin", 3), Instant.parse("2026-12-08T05:30:00Z"));

        String liste = Api.enTantQue("jules").when().get("/api/v1/sujets").then().statusCode(200).extract().asString();
        JsonPath json = JsonPath.from(liste);

        assertEquals(5, json.getInt("items.find { it.id == 'python' }.comptes"));
        assertEquals(12, json.getInt("items.find { it.id == 'python' }.elements30j"));
        assertEquals(3, json.getInt("items.find { it.id == 'kotlin' }.elements30j"));
        assertFalse(((Map<?, ?>) json.getMap("items.find { it.id == 'kotlin' }")).containsKey("comptes"),
                "sous le seuil, la réponse ne contient pas le nombre : " + liste);
        assertFalse(((Map<?, ?>) json.getMap("items.find { it.id == 'docker' }")).containsKey("elements30j"),
                "sujet jamais recalculé : aucun indicateur");
    }

    /** SUJ-08-S1 : l'abonnement à un sujet retiré du catalogue est listé comme tel et ne retient rien. */
    @Test
    void suj08S1SujetRetire() {
        suivre("jules", "kotlin");
        assertEquals(List.of(), abonnements("jules").get(0).get("sujetsRetires"));

        try (Substitution retrait = Substitution.remplacer(sujetsConnus, "catalogue", CataloguesDeTest.avec(
                CataloguesDeTest.fiche("python", CataloguesDeTest.criteres(List.of("python"), null, null, null), null)))) {
            assertEquals(List.of("kotlin"), abonnements("jules").get(0).get("sujetsRetires"));
            assertEquals("kotlin", ((List<?>) abonnements("jules").get(0).get("sujetsRetires")).get(0));
        }
        assertEquals(List.of(), abonnements("jules").get(0).get("sujetsRetires"), "sujet de nouveau publié");
    }

    /**
     * SUJ-04-S5, SUJ-08 : ne plus suivre un sujet retiré du catalogue supprime l'abonnement personnel ; le même identifiant,
     * une fois l'abonnement supprimé, est inconnu.
     */
    @Test
    void suj04S5FinDuSuiviDUnSujetRetireDuCatalogue() {
        suivre("jules", "kotlin");
        String suivisDeKotlin = "SELECT count(*) FROM subscription WHERE filters::text LIKE '%kotlin%'";
        assertEquals(1, baseDeTest.count(suivisDeKotlin));

        try (Substitution retrait = Substitution.remplacer(suiviDesSujets, "catalogue", CataloguesDeTest.avec(
                CataloguesDeTest.fiche("python", CataloguesDeTest.criteres(List.of("python"), null, null, null), null)))) {
            Api.enTantQue("jules").when().delete("/api/v1/sujets/kotlin/suivi").then().statusCode(204);
            assertEquals(0, baseDeTest.count(suivisDeKotlin));

            Api.enTantQue("jules").when().delete("/api/v1/sujets/kotlin/suivi").then().statusCode(404);
        }
    }

    /** Le suivi d'un compte est le sien : ne plus suivre ne retire pas l'abonnement d'un autre compte (ABO-08). */
    @Test
    void neplusSuivreNAtteintQueLesAbonnementsDeLAppelant() {
        suivre("ines", "python");
        suivre("jules", "python");

        Api.enTantQue("jules").when().delete("/api/v1/sujets/python/suivi").then().statusCode(204);

        assertEquals(0, abonnements("jules").size());
        assertEquals(1, abonnements("ines").size());
        assertEquals("SUIVI", catalogue("ines", "?q=python").getString("items[0].etatSuivi"));
        assertEquals("NON_SUIVI", catalogue("jules", "?q=python").getString("items[0].etatSuivi"));
    }

    /** Un paramètre invalide est refusé par un 400. */
    @Test
    void parametresInvalides() {
        Api.enTantQue("jules").when().get("/api/v1/sujets?suivis=peut-etre").then().statusCode(400)
                .body("attribut", org.hamcrest.Matchers.equalTo("suivis"));
        Api.enTantQue("jules").when().get("/api/v1/sujets?size=abc").then().statusCode(400);
        Api.enTantQue("jules").when().get("/api/v1/sujets?q=" + "x".repeat(SujetsResource.RECHERCHE_MAX + 1)).then()
                .statusCode(400).body("attribut", org.hamcrest.Matchers.equalTo("q"));
    }
}
