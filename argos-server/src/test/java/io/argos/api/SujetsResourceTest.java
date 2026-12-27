package io.argos.api;

import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasKey;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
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
 * Catalogue des sujets et suivi d'un sujet ({@code /api/v1/sujets}, SUJ-02 à SUJ-06, SUJ-08, SUJ-14, SUJ-15) : jetons réels,
 * lectures et écritures sous la RLS du rôle {@code argos_app}. {@code jules} est lecteur de l'espace d'{@code ines}.
 */
@QuarkusTest
class SujetsResourceTest {

    private static final String PREFIXE_COMPTES = "sujets-api-";

    private static final Instant PREMIER_RECALCUL = Instant.parse("2026-12-08T05:30:00Z");

    /** Filtres d'un abonnement personnel à {@code python}. */
    private static final List<Map<String, String>> FILTRE_PYTHON = List.of(Map.of("type", "SUJET", "value", "python"));

    /** Sujets de départ, dans l'ordre de leur libellé. */
    private static final List<String> DIX_SUJETS = List.of("docker", "java", "kotlin", "node-js", "openjdk", "postgresql",
            "python", "quarkus", "spring-boot", "vue-js");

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
        JsonPath sujets = catalogue("jules", "?categorie=developpement");

        assertEquals(DIX_SUJETS, identifiants(sujets));
        assertEquals(10, sujets.getInt("total"));
        assertEquals(0, sujets.getInt("page"));
        assertEquals(50, sujets.getInt("size"));
        assertEquals(Set.of("NON_SUIVI"), Set.copyOf(sujets.getList("items.etatSuivi")));
        assertEquals("Docker", sujets.getString("items[0].libelle"));
        assertFalse(sujets.getString("items[0].description").isBlank());
        assertEquals("developpement", sujets.getString("items[0].categorie"));
        assertFalse(sujets.getString("items[0].icone").isBlank());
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
                .body("code", equalTo("DONNEE_INVALIDE"))
                .body("attribut", equalTo("q"));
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
        assertEquals(FILTRE_PYTHON, abonnements.get(0).get("filters"));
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

    /** SUJ-03-S4 : un abonnement suspendu est repris par un nouveau suivi, sans second abonnement. */
    @Test
    void suj03S4SuiviSuspenduReactive() {
        suivre("jules", "python");
        String abonnement = (String) abonnements("jules").get(0).get("id");
        Api.enTantQue("jules").when().post("/api/v1/subscriptions/" + abonnement + "/suspension").then().statusCode(200);
        assertEquals("NON_SUIVI", catalogue("jules", "?q=python").getString("items[0].etatSuivi"));

        assertEquals(200, suivre("jules", "python"));

        List<Map<String, Object>> apres = abonnements("jules");
        assertEquals(List.of(abonnement), apres.stream().map(suivi -> suivi.get("id")).toList(), "aucun second abonnement");
        assertEquals("ACTIVE", apres.get(0).get("state"));
        assertEquals("SUIVI", catalogue("jules", "?q=python").getString("items[0].etatSuivi"));
    }

    /** SUJ-03-S3 : un sujet absent du catalogue est refusé par un 404 ; sans jeton, 401. */
    @Test
    void suj03S3SujetInconnuEtSansJeton() {
        assertEquals(404, suivre("jules", "inconnu"));
        assertEquals(0, abonnements("jules").size());
        RestAssured.given().when().post("/api/v1/sujets/python/suivi").then().statusCode(401);
        RestAssured.given().when().delete("/api/v1/sujets/python/suivi").then().statusCode(401);
    }

    /** SUJ-02-S6 : sans jeton, le catalogue est refusé par un 401 sans aucun sujet ; avec un jeton, il est restitué. */
    @Test
    void suj02S6AppelantNonAuthentifie() {
        String refus = RestAssured.given().when().get("/api/v1/sujets").then().statusCode(401).extract().asString();

        assertFalse(refus.contains("python"), refus);
        assertTrue(identifiants(catalogue("jules", "")).contains("python"));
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

    /** SUJ-04-S2 : ne plus suivre un sujet non suivi est un succès sans effet. */
    @Test
    void suj04S2SujetNonSuivi() {
        Api.enTantQue("jules").when().delete("/api/v1/sujets/docker/suivi").then().statusCode(204);
        assertEquals(0, abonnements("jules").size());
    }

    /** SUJ-04-S3 : ne plus suivre un sujet inconnu et non suivi est refusé par un 404 ; les suivis de l'appelant restent. */
    @Test
    void suj04S3SujetInconnu() {
        suivre("jules", "python");

        Api.enTantQue("jules").when().delete("/api/v1/sujets/inconnu/suivi").then().statusCode(404);

        assertEquals(List.of(FILTRE_PYTHON), abonnements("jules").stream().map(abonnement -> abonnement.get("filters")).toList());
    }

    private static List<String> porteesDesAbonnements(String utilisateur) {
        return abonnements(utilisateur).stream().map(abonnement -> (String) abonnement.get("scope")).toList();
    }

    /** SUJ-05-S1 : un abonnement d'équipe obligatoire rend le sujet « inclus » pour un membre. */
    @Test
    void suj05S1SujetInclusParLEquipe() {
        abonnementEquipe("docker", true);

        assertEquals("INCLUS", catalogue("jules", "?q=docker").getString("items[0].etatSuivi"));
    }

    /** SUJ-05-S2 : suivre un sujet inclus est refusé par un 409, sans abonnement personnel créé. */
    @Test
    void suj05S2SuiviDUnSujetInclusRefuse() {
        abonnementEquipe("docker", true);

        Api.enTantQue("jules").when().post("/api/v1/sujets/docker/suivi").then().statusCode(409)
                .body("code", equalTo("SUJET_INCLUS"));

        assertEquals(List.of("TEAM"), porteesDesAbonnements("jules"), "seul l'abonnement d'équipe existe");
    }

    /** SUJ-05-S3 : un abonnement facultatif auquel l'appelant renonce n'inclut plus le sujet (ABO-06), qui se suit alors. */
    @Test
    void suj05S3RenoncementAUnAbonnementFacultatif() {
        String facultatif = abonnementEquipe("kotlin", false);
        assertEquals("INCLUS", catalogue("jules", "?q=kotlin").getString("items[0].etatSuivi"));

        Api.enTantQue("jules").when().post("/api/v1/subscriptions/" + facultatif + "/leave").then().statusCode(204);

        assertEquals("NON_SUIVI", catalogue("jules", "?q=kotlin").getString("items[0].etatSuivi"));
        assertEquals(201, suivre("jules", "kotlin"));
        assertEquals("SUIVI", catalogue("jules", "?q=kotlin").getString("items[0].etatSuivi"));
        assertTrue(porteesDesAbonnements("jules").contains("PERSONAL"), "abonnement personnel créé");
    }

    /** SUJ-05-S4 : l'abonnement d'équipe inclut le sujet pour un membre de l'espace, pas pour un compte d'un autre espace. */
    @Test
    void suj05S4AppelantDUnAutreEspace() {
        abonnementEquipe("docker", true);

        assertEquals("INCLUS", catalogue("jules", "?q=docker").getString("items[0].etatSuivi"));
        assertEquals("NON_SUIVI", catalogue("alice", "?q=docker").getString("items[0].etatSuivi"));
    }

    /** Crée cinq comptes et fait suivre le sujet par les premiers d'entre eux, sans passer par l'API. */
    private void suivreParDesComptes(String sujet, int nombre) {
        baseDeTest.exec("INSERT INTO compte(id, sujet_oidc, nom_affiche) SELECT gen_random_uuid(), ? || n, 'Suiveur ' || n"
                + " FROM generate_series(1, 5) AS n ON CONFLICT DO NOTHING", PREFIXE_COMPTES);
        baseDeTest.exec("INSERT INTO subscription(id, scope, owner_user_id, filters, channel, frequency, mandatory, state,"
                + " created_at, profil) SELECT gen_random_uuid(), 'PERSONAL', id,"
                + " jsonb_build_array(jsonb_build_object('type', 'SUJET', 'value', ?::text)),"
                + " 'IN_APP', 'DAILY', false, 'ACTIVE', now(), 'developpeur' FROM compte WHERE sujet_oidc LIKE ?"
                + " ORDER BY sujet_oidc LIMIT ?", sujet, PREFIXE_COMPTES + "%", nombre);
    }

    /** Sujet du catalogue vu de {@code jules}, avec les seuls champs que contient la réponse. */
    private static Map<String, Object> sujetRestitue(String sujet) {
        return catalogue("jules", "").getMap("items.find { it.id == '" + sujet + "' }");
    }

    /** SUJ-06-S2 : avec 4 comptes, la réponse porte les éléments du sujet mais pas le nombre de comptes. */
    @Test
    void suj06S2SeuilNonAtteint() {
        suivreParDesComptes("kotlin", 4);
        statistiques.recalculer(Map.of("kotlin", 3), PREMIER_RECALCUL);

        Map<String, Object> kotlin = sujetRestitue("kotlin");

        assertEquals(3, kotlin.get("elements30j"));
        assertFalse(kotlin.containsKey("comptes"), "sous le seuil, la réponse ne contient pas le nombre : " + kotlin);
    }

    /** SUJ-06-S3 : avec exactement 5 comptes, la réponse donne leur nombre. */
    @Test
    void suj06S3SeuilExact() {
        suivreParDesComptes("python", 5);
        statistiques.recalculer(Map.of("python", 12), PREMIER_RECALCUL);

        Map<String, Object> python = sujetRestitue("python");

        assertEquals(5, python.get("comptes"));
        assertEquals(12, python.get("elements30j"));
    }

    /** SUJ-06-S4 : un sixième suivi ne change le nombre restitué qu'au recalcul suivant. */
    @Test
    void suj06S4EntreDeuxRecalculs() {
        suivreParDesComptes("python", 5);
        statistiques.recalculer(Map.of("python", 12), PREMIER_RECALCUL);

        assertEquals(201, suivre("jules", "python"));
        assertEquals(5, sujetRestitue("python").get("comptes"), "avant le recalcul suivant");

        statistiques.recalculer(Map.of("python", 12), PREMIER_RECALCUL.plus(Duration.ofDays(1)));
        assertEquals(6, sujetRestitue("python").get("comptes"), "après le recalcul suivant");
    }

    /** SUJ-06-S5 : un sujet jamais recalculé n'a aucun indicateur, même suivi par 5 comptes. */
    @Test
    void suj06S5SujetJamaisRecalcule() {
        suivreParDesComptes("python", 5);
        suivreParDesComptes("docker", 5);
        statistiques.recalculer(Map.of("python", 12), PREMIER_RECALCUL);

        assertTrue(sujetRestitue("python").keySet().containsAll(Set.of("elements30j", "comptes")), "sujet recalculé");
        Map<String, Object> docker = sujetRestitue("docker");
        assertEquals("Docker", docker.get("libelle"));
        assertFalse(docker.containsKey("elements30j"), "sujet jamais recalculé : " + docker);
        assertFalse(docker.containsKey("comptes"), "sujet jamais recalculé : " + docker);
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
     * SUJ-04-S5, SUJ-08 : ne plus suivre un sujet retiré du catalogue supprime l'abonnement personnel de l'appelant, et lui
     * seul ; le même identifiant, une fois l'abonnement supprimé, est refusé comme un identifiant jamais publié, sans révéler
     * qu'un autre compte le suit encore.
     */
    @Test
    void suj04S5SujetRetireDuCatalogue() {
        suivre("ines", "kotlin");
        suivre("jules", "kotlin");
        String suivisDeKotlin = "SELECT count(*) FROM subscription WHERE filters::text LIKE '%kotlin%' AND owner_user_id = ?";
        assertEquals(1, baseDeTest.count(suivisDeKotlin, Api.compte("jules")));

        try (Substitution retrait = Substitution.remplacer(suiviDesSujets, "catalogue", CataloguesDeTest.avec(
                CataloguesDeTest.fiche("python", CataloguesDeTest.criteres(List.of("python"), null, null, null), null)))) {
            Api.enTantQue("jules").when().delete("/api/v1/sujets/kotlin/suivi").then().statusCode(204);
            assertEquals(0, baseDeTest.count(suivisDeKotlin, Api.compte("jules")));
            assertEquals(1, baseDeTest.count(suivisDeKotlin, Api.compte("ines")), "le suivi de l'autre compte subsiste");

            assertEquals(corpsDuRefus("inconnu"), corpsDuRefus("kotlin"));
        }
    }

    /** Corps du 404 opposé à {@code jules} quand il demande à ne plus suivre ce sujet. */
    private static String corpsDuRefus(String sujet) {
        return Api.enTantQue("jules").when().delete("/api/v1/sujets/" + sujet + "/suivi").then().statusCode(404)
                .extract().asString();
    }

    /** SUJ-04-S4 : ne plus suivre ne retire pas l'abonnement d'un autre compte (ABO-08). */
    @Test
    void suj04S4SuiviDUnAutreCompte() {
        suivre("ines", "python");
        suivre("jules", "python");

        Api.enTantQue("jules").when().delete("/api/v1/sujets/python/suivi").then().statusCode(204);

        assertEquals(0, abonnements("jules").size());
        assertEquals(1, abonnements("ines").size());
        assertEquals("SUIVI", catalogue("ines", "?q=python").getString("items[0].etatSuivi"));
        assertEquals("NON_SUIVI", catalogue("jules", "?q=python").getString("items[0].etatSuivi"));
    }

    /** Une taille de page illisible est refusée par un 400. */
    @Test
    void parametresInvalides() {
        Api.enTantQue("jules").when().get("/api/v1/sujets?size=abc").then().statusCode(400);
    }

    /** SUJ-14-S2 : un texte d'un caractère est admis et ne restitue que les sujets qui le contiennent. */
    @Test
    void suj14S2TexteDUnCaractere() {
        JsonPath sujets = catalogue("jules", "?q=k");

        assertEquals(List.of("docker", "java", "kotlin", "openjdk", "quarkus", "vue-js"), identifiants(sujets));
        assertEquals(6, sujets.getInt("total"));
    }

    /** SUJ-14-S3 : un texte fait seulement d'espaces ne restreint pas le catalogue. */
    @Test
    void suj14S3TexteBlanc() {
        JsonPath sujets = Api.enTantQue("jules").queryParam("q", "   ").when().get("/api/v1/sujets").then().statusCode(200)
                .extract().jsonPath();

        assertEquals(DIX_SUJETS, identifiants(sujets));
        assertEquals(10, sujets.getInt("total"));
    }

    /** SUJ-15-S1 : un texte de 100 caractères est admis, espaces de début et de fin non comptés. */
    @Test
    void suj15S1TexteDe100Caracteres() {
        for (String texte : List.of("x".repeat(100), "  " + "x".repeat(100) + "  ")) {
            JsonPath page = Api.enTantQue("jules").queryParam("q", texte).when().get("/api/v1/sujets").then().statusCode(200)
                    .extract().jsonPath();

            assertEquals(List.of(), page.getList("items"));
            assertEquals(0, page.getInt("total"));
            assertEquals(0, page.getInt("page"));
            assertEquals(50, page.getInt("size"));
        }
    }

    /** SUJ-15-S2 : un texte de 101 caractères est refusé par un 400, paramètre `q` nommé, sans aucun sujet. */
    @Test
    void suj15S2TexteDe101Caracteres() {
        refusDuParametre("q", "x".repeat(101));
    }

    /** SUJ-15-S3 : une valeur de `suivis` autre que true ou false est refusée par un 400, paramètre nommé, sans aucun sujet. */
    @Test
    void suj15S3ValeurDeSuivisInconnue() {
        refusDuParametre("suivis", "peut-etre");
    }

    private static void refusDuParametre(String parametre, String valeur) {
        Api.enTantQue("jules").queryParam(parametre, valeur).when().get("/api/v1/sujets").then().statusCode(400)
                .body("code", equalTo("DONNEE_INVALIDE"))
                .body("attribut", equalTo(parametre))
                .body("$", not(hasKey("items")));
    }

    /** SUJ-15-S4 : `suivis` vide vaut false, le sujet suivi et le sujet non suivi sont restitués. */
    @Test
    void suj15S4SuivisVide() {
        suivre("jules", "python");

        JsonPath sujets = catalogue("jules", "?suivis=");

        assertEquals("SUIVI", sujets.getString("items.find { it.id == 'python' }.etatSuivi"));
        assertEquals("NON_SUIVI", sujets.getString("items.find { it.id == 'kotlin' }.etatSuivi"));
        assertEquals(10, sujets.getInt("total"));
    }
}
