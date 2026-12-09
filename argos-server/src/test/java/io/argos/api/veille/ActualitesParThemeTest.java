package io.argos.api.veille;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import jakarta.inject.Inject;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.argos.testsupport.Api;
import io.argos.testsupport.JeuRecherche;
import io.argos.testsupport.TestDb;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;

/**
 * Page « Actualités » (PRF-20) et répartition avec « Ma veille » (PRF-21) : {@code GET /api/v1/me/actualites} et
 * {@code GET /api/v1/me/actualites/themes}, lus sous la RLS avec le compte de l'appelant, au format commun des listes
 * (ADR-0040). Une actualité relève du thème de la source qui l'a reçue la première (WEB-08, PRF-13) ; sans source
 * rangée dans un thème, tout est « sans thème », le sous-menu ne propose aucun thème et un thème demandé donne une page
 * vide.
 */
@QuarkusTest
class ActualitesParThemeTest {

    private static final String ACTUALITES = "/api/v1/me/actualites";
    private static final String THEMES = "/api/v1/me/actualites/themes";
    private static final String VEILLE = "/api/v1/me/veille";
    private static final String PAQUET = "pkg:maven/org.exemple/actualites";
    private static final String AVIS = "GHSA-ACTU-0001";
    private static final Instant JOUR = Instant.parse("2026-11-20T10:00:00Z");

    @Inject
    TestDb baseDeTest;

    @Inject
    JeuRecherche jeu;

    private UUID lina;
    private UUID source;

    @BeforeEach
    void preparer() {
        baseDeTest.reset();
        lina = Api.compte("lina");
        source = jeu.sourcePersonnelle(lina);
    }

    /** Trois articles datés de jours distincts : du plus récent au plus ancien, « Récent », « Milieu », « Ancien ». */
    private void troisArticles() {
        jeu.actualite(source, "Ancien", "texte", "https://exemple.test/ancien", JOUR.minusSeconds(2 * 86_400));
        jeu.actualite(source, "Récent", "texte", "https://exemple.test/recent", JOUR);
        jeu.actualite(source, "Milieu", "texte", "https://exemple.test/milieu", JOUR.minusSeconds(86_400));
    }

    private static List<String> titres(String chemin, Map<String, Object> parametres) {
        return Api.enTantQue("lina").queryParams(parametres).when().get(chemin).then().statusCode(200)
                .extract().jsonPath().getList("items.titre");
    }

    /** PRF-20-S2 : une page au format commun, du plus récent au plus ancien. */
    @Test
    void prf20S2PageAuFormatCommunParDateDecroissante() {
        troisArticles();
        Api.enTantQue("lina").when().get(ACTUALITES).then().statusCode(200)
                .body("items.titre", contains("Récent", "Milieu", "Ancien"))
                .body("page", equalTo(0)).body("size", equalTo(50)).body("total", equalTo(3))
                .body("items[0].lien", equalTo("https://exemple.test/recent"))
                .body("items[0].sources", hasSize(1)).body("items[0].sources[0].libelle", equalTo("Flux de test"))
                .body("items[0].contenu.fiable", equalTo(false));
    }

    /** PRF-20 : la pagination atteint chaque élément, sans doublon, avec le total exact. */
    @Test
    void prf20PagesDisjointesEtTotalExact() {
        troisArticles();
        assertEquals(List.of("Récent", "Milieu"), titres(ACTUALITES, Map.of("size", 2)));
        assertEquals(List.of("Ancien"), titres(ACTUALITES, Map.of("size", 2, "page", 1)));
        assertEquals(List.of(), titres(ACTUALITES, Map.of("size", 2, "page", 2)));
        Api.enTantQue("lina").queryParam("size", 2).queryParam("page", 2).when().get(ACTUALITES).then().statusCode(200)
                .body("total", equalTo(3));
    }

    /**
     * PRF-12-S2 : un article reçu par la source personnelle et par une source d'espace dont l'appelant est membre est
     * restitué une fois, avec ses deux sources, et compté une fois, sur chaque page.
     */
    @Test
    void prf12S2ArticleCiteParDeuxSourcesRestitueEtCompteUneSeuleFois() {
        UUID espace = Api.nouvelEspace("lina", "Espace des doublons");
        UUID sourceEspace = jeu.sourceEspace(espace, lina);
        jeu.actualiteDEmpreinte(source, "meme-article", "Article cité deux fois", "texte", null, JOUR);
        jeu.actualiteDEmpreinte(sourceEspace, "meme-article", "Article cité deux fois", "texte", null, JOUR);
        jeu.actualite(source, "Article ancien", "texte", null, JOUR.minusSeconds(86_400));

        Api.enTantQue("lina").when().get(ACTUALITES).then().statusCode(200)
                .body("total", equalTo(2)).body("items.titre", contains("Article cité deux fois", "Article ancien"))
                .body("items[0].sources", hasSize(2));
        assertEquals(List.of("Article cité deux fois"), titres(ACTUALITES, Map.of("size", 1)));
        assertEquals(List.of("Article ancien"), titres(ACTUALITES, Map.of("size", 1, "page", 1)));
        Api.enTantQue("lina").queryParam("size", 1).queryParam("page", 1).when().get(ACTUALITES).then().statusCode(200)
                .body("total", equalTo(2));
    }

    /** PRF-20 : une valeur de page non entière est refusée (ADR-0040). */
    @Test
    void prf20PageNonEntiereRefusee() {
        Api.enTantQue("lina").queryParam("page", "x").when().get(ACTUALITES).then().statusCode(400)
                .body("code", equalTo("DONNEE_INVALIDE"));
    }

    /** PRF-20-S3 : rien à lire, page vide et total nul. */
    @Test
    void prf20S3RienALire() {
        Api.assurerCompte("ines");
        Api.enTantQue("ines").when().get(ACTUALITES).then().statusCode(200)
                .body("items", empty()).body("total", equalTo(0));
        Api.enTantQue("ines").when().get(THEMES).then().statusCode(200).body("$", empty());
    }

    /** PRF-12-S2 : l'article de la source personnelle d'un autre compte n'est ni affiché ni compté. */
    @Test
    void prf12S2ArticleDUnAutreCompteNiAfficheNiCompte() {
        jeu.actualite(jeu.sourcePersonnelle(Api.compte("ines")), "Chez ines", "texte", null, JOUR);
        jeu.actualite(source, "Chez lina", "texte", null, JOUR);
        Api.enTantQue("lina").when().get(ACTUALITES).then().statusCode(200)
                .body("items.titre", contains("Chez lina")).body("total", equalTo(1));
    }

    /** PRF-20 : un article d'un espace dont l'appelant est membre paraît ; celui d'un autre espace non. */
    @Test
    void prf20ArticleDEspaceVisibleDesSeulsMembres() {
        UUID espace = Api.nouvelEspace("lina", "Espace des actualités");
        jeu.actualite(jeu.sourceEspace(espace, lina), "Article d'espace", "texte", null, JOUR);
        Api.assurerCompte("ines");
        Api.enTantQue("lina").when().get(ACTUALITES).then().statusCode(200).body("items.titre", contains("Article d'espace"));
        Api.enTantQue("ines").when().get(ACTUALITES).then().statusCode(200).body("total", equalTo(0));
    }

    /** PRF-20-S1 : aucune source n'est rangée dans un thème, le sous-menu ne propose donc aucun thème. */
    @Test
    void prf20S1AucunThemeTantQueLesSourcesNEnOntPas() {
        troisArticles();
        Api.enTantQue("lina").when().get(THEMES).then().statusCode(200).body("$", empty());
    }

    /** PRF-13-S2 : un thème demandé qui n'a aucun élément donne une page vide, pas une erreur. */
    @Test
    void prf13S2ThemeSansElementPageVide() {
        troisArticles();
        Api.enTantQue("lina").queryParam("theme", "Java").when().get(ACTUALITES).then().statusCode(200)
                .body("items", empty()).body("total", equalTo(0)).body("page", equalTo(0));
    }

    /** Un thème vide ou blanc ne filtre pas : c'est « Toutes les actualités ». */
    @Test
    void themeBlancNeFiltrePas() {
        troisArticles();
        Api.enTantQue("lina").queryParam("theme", " ").when().get(ACTUALITES).then().statusCode(200).body("total", equalTo(3));
    }

    /** Un nom de thème de plus de 40 caractères est refusé sans lecture en base. */
    @Test
    void themeTropLongRefuse() {
        Api.enTantQue("lina").queryParam("theme", "x".repeat(41)).when().get(ACTUALITES).then().statusCode(400)
                .body("code", equalTo("DONNEE_INVALIDE"));
    }

    /** La borne est de 40 caractères, comptés sans les espaces de bord. */
    @Test
    void themeDeQuaranteCaracteresAccepte() {
        troisArticles();
        Api.enTantQue("lina").queryParam("theme", "x".repeat(40)).when().get(ACTUALITES).then().statusCode(200)
                .body("total", equalTo(0));
        Api.enTantQue("lina").queryParam("theme", " " + "x".repeat(40) + " ").when().get(ACTUALITES).then().statusCode(200)
                .body("total", equalTo(0));
    }

    @Test
    void sansJetonRefuse() {
        io.restassured.RestAssured.given().when().get(ACTUALITES).then().statusCode(401);
        io.restassured.RestAssured.given().when().get(THEMES).then().statusCode(401);
    }

    /**
     * PRF-21-S2 : sur les mêmes données, l'avis de sécurité paraît dans « Ma veille » seulement et l'article dans
     * « Actualités » seulement.
     */
    @Test
    void prf21S2UnElementNeParaitPasDansLesDeuxPages() {
        UUID espace = Api.nouvelEspace("lina", "Espace répartition");
        UUID projet = jeu.projet(espace, "Portail");
        UUID signal = jeu.signal(AVIS, "Faille de la bibliothèque", "résumé", "HIGH", JOUR, PAQUET);
        jeu.impact(signal, projet);
        jeu.actualite(source, "Article sur la faille de la bibliothèque", "texte", "https://exemple.test/faille", JOUR);
        Api.enTantQue("lina").contentType(ContentType.JSON).body(Map.of("profilsActifs", List.of("developpeur")))
                .when().put("/api/v1/preferences/profils").then().statusCode(200);

        List<String> titresVeille = Api.enTantQue("lina").when().get(VEILLE).then().statusCode(200)
                .extract().jsonPath().getList("items.titre");
        List<String> titresActualites = titres(ACTUALITES, Map.of());

        assertTrue(titresVeille.contains("Faille de la bibliothèque"));
        assertFalse(titresVeille.contains("Article sur la faille de la bibliothèque"));
        assertEquals(List.of("Article sur la faille de la bibliothèque"), titresActualites);
        Api.enTantQue("lina").when().get(VEILLE).then().statusCode(200)
                .body("items.type", not(org.hamcrest.Matchers.hasItem("ARTICLE")));
    }
}
