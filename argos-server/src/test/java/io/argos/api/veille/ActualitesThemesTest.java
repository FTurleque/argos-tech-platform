package io.argos.api.veille;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;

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
 * Thèmes de la page « Actualités » (PRF-13, WEB-08) : une actualité relève du thème de la source qui l'a reçue la
 * première ; {@code GET /api/v1/me/actualites/themes} compte les actualités visibles de chaque thème non vide et
 * {@code GET /api/v1/me/actualites?theme=} les pagine, sous la RLS avec le compte de l'appelant.
 */
@QuarkusTest
class ActualitesThemesTest {

    private static final String ACTUALITES = "/api/v1/me/actualites";
    private static final String THEMES = "/api/v1/me/actualites/themes";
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

    private void troisArticles() {
        jeu.actualite(source, "Ancien", "texte", null, JOUR.minusSeconds(2 * 86_400));
        jeu.actualite(source, "Récent", "texte", null, JOUR);
        jeu.actualite(source, "Milieu", "texte", null, JOUR.minusSeconds(86_400));
    }

    private static List<String> titres(String chemin, Map<String, Object> parametres) {
        return Api.enTantQue("lina").queryParams(parametres).when().get(chemin).then().statusCode(200)
                .extract().jsonPath().getList("items.titre");
    }

    private static void ranger(String utilisateur, UUID sourceARanger, String theme) {
        Api.enTantQue(utilisateur).contentType(ContentType.JSON).body(Map.of("theme", theme)).when()
                .patch("/api/v1/veille-web/sources/" + sourceARanger).then().statusCode(200);
    }

    private static List<Map<String, Object>> menu(String utilisateur) {
        return Api.enTantQue(utilisateur).when().get(THEMES).then().statusCode(200).extract().jsonPath().getList("$");
    }

    /**
     * PRF-13-S1 : des actualités de sources rangées dans « IA » et « Java » : le sous-menu propose les deux avec leurs
     * totaux, choisir « IA » n'affiche que ses actualités, du plus récent au plus ancien, avec le total exact.
     */
    @Test
    void prf13S1MenuDesThemesEtFiltre() {
        UUID sourceJava = jeu.sourcePersonnelle(lina);
        // Une seule source personnelle par adresse : les deux flux de test ont des adresses distinctes.
        ranger("lina", source, "IA");
        ranger("lina", sourceJava, "Java");
        jeu.actualite(source, "IA ancienne", "texte", null, JOUR.minusSeconds(86_400));
        jeu.actualite(source, "IA récente", "texte", null, JOUR);
        jeu.actualite(sourceJava, "Java seule", "texte", null, JOUR);

        assertEquals(List.of(Map.of("theme", "IA", "total", 2), Map.of("theme", "Java", "total", 1)), menu("lina"));
        Api.enTantQue("lina").queryParam("theme", "IA").when().get(ACTUALITES).then().statusCode(200)
                .body("items.titre", contains("IA récente", "IA ancienne")).body("total", equalTo(2));
        Api.enTantQue("lina").when().get(ACTUALITES).then().statusCode(200).body("total", equalTo(3));
    }

    /** WEB-08-S1 : les actualités déjà reçues suivent le thème donné ensuite à leur source, puis son retrait. */
    @Test
    void web08S1ActualitesAnciennesEtNouvellesSuiventLeTheme() {
        jeu.actualite(source, "Ancienne", "texte", null, JOUR.minusSeconds(86_400));
        assertEquals(List.of(), menu("lina"));
        ranger("lina", source, "IA");
        jeu.actualite(source, "Nouvelle", "texte", null, JOUR);
        assertEquals(List.of("Nouvelle", "Ancienne"), titres(ACTUALITES, Map.of("theme", "IA")));
        Api.enTantQue("lina").contentType(ContentType.JSON).body("{\"theme\":null}").when()
                .patch("/api/v1/veille-web/sources/" + source).then().statusCode(200);
        assertEquals(List.of(), menu("lina"));
        assertEquals(List.of(), titres(ACTUALITES, Map.of("theme", "IA")));
        assertEquals(2, titres(ACTUALITES, Map.of()).size());
    }

    /**
     * PRF-13-S3 : un article reçu par deux sources de thèmes différents paraît dans le seul thème de la source qui l'a
     * reçu la première, et n'est compté que là.
     */
    @Test
    void prf13S3ArticleRecuParDeuxThemesDansLePremier() {
        UUID espace = Api.nouvelEspace("lina", "Espace des thèmes");
        UUID sourceEspace = jeu.sourceEspace(espace, lina);
        ranger("lina", source, "IA");
        ranger("lina", sourceEspace, "Java");
        jeu.actualiteDEmpreinte(source, "double", "Reçu en premier", "texte", null, JOUR);
        jeu.actualiteDEmpreinte(sourceEspace, "double", "Reçu en premier", "texte", null, JOUR);

        assertEquals(List.of(Map.of("theme", "IA", "total", 1)), menu("lina"));
        assertEquals(List.of("Reçu en premier"), titres(ACTUALITES, Map.of("theme", "IA")));
        assertEquals(List.of(), titres(ACTUALITES, Map.of("theme", "Java")));
        Api.enTantQue("lina").when().get(ACTUALITES).then().statusCode(200).body("total", equalTo(1));
    }

    /** PRF-13 : deux écritures d'un même thème qui ne diffèrent que par la casse sont un seul thème du menu. */
    @Test
    void prf13ThemesDeCasseDifferenteRegroupes() {
        UUID autreSource = jeu.sourcePersonnelle(lina);
        ranger("lina", source, "IA");
        ranger("lina", autreSource, "ia");
        jeu.actualite(source, "Un", "texte", null, JOUR);
        jeu.actualite(autreSource, "Deux", "texte", null, JOUR.minusSeconds(1));

        List<Map<String, Object>> themes = menu("lina");
        assertEquals(1, themes.size());
        assertEquals("IA", themes.get(0).get("theme"));
        assertEquals(2, themes.get(0).get("total"));
        assertEquals(List.of("Un", "Deux"), titres(ACTUALITES, Map.of("theme", "ia")));
        assertEquals(List.of("Un", "Deux"), titres(ACTUALITES, Map.of("theme", "IA")));
    }

    /** PRF-13 : le regroupement sans égard à la casse vaut aussi pour les accents ; le menu garde l'écriture aux codes les plus bas. */
    @Test
    void prf13ThemesAccentuesRegroupes() {
        UUID autreSource = jeu.sourcePersonnelle(lina);
        ranger("lina", source, "énergie");
        ranger("lina", autreSource, "Énergie");
        jeu.actualite(source, "Un", "texte", null, JOUR);
        jeu.actualite(autreSource, "Deux", "texte", null, JOUR.minusSeconds(1));

        assertEquals(List.of(Map.of("theme", "Énergie", "total", 2)), menu("lina"));
        assertEquals(List.of("Un", "Deux"), titres(ACTUALITES, Map.of("theme", "ÉNERGIE")));
    }

    /** WEB-08-S4 : un thème de 40 caractères de deux unités UTF-16 se range puis se filtre, comme le menu le propose. */
    @Test
    void themeDeQuaranteCaracteresHorsPlanDeBaseFiltrable() {
        String quarante = "\uD83C\uDFAC".repeat(40);
        ranger("lina", source, quarante);
        jeu.actualite(source, "Clap", "texte", null, JOUR);

        assertEquals(List.of(Map.of("theme", quarante, "total", 1)), menu("lina"));
        assertEquals(List.of("Clap"), titres(ACTUALITES, Map.of("theme", quarante)));
    }

    /** WEB-08 : le thème demandé est normalisé comme à l'écriture (espaces insécables, largeur nulle) et retrouve le thème rangé. */
    @Test
    void themeDemandeAvecBlancsInvisiblesDeBordRetrouveLeThemeRange() {
        UUID sourceSansTheme = jeu.sourcePersonnelle(lina);
        ranger("lina", source, "Java");
        jeu.actualite(source, "Clap", "texte", null, JOUR);
        jeu.actualite(sourceSansTheme, "Sans thème", "texte", null, JOUR.minusSeconds(1));

        assertEquals(List.of("Clap"), titres(ACTUALITES, Map.of("theme", "\u00A0Java\u200B")));
        assertEquals(List.of("Clap", "Sans thème"), titres(ACTUALITES, Map.of("theme", "\u200B\u00A0\u200B")));
    }

    /** INV-2 : le total d'un thème est le nombre d'éléments atteignables par ses pages. */
    @Test
    void inv2TotalDUnThemeEgalAuxElementsDeSesPages() {
        ranger("lina", source, "IA");
        troisArticles();
        Api.enTantQue("lina").queryParam("theme", "IA").queryParam("size", 2).when().get(ACTUALITES).then().statusCode(200)
                .body("total", equalTo(3)).body("items.titre", contains("Récent", "Milieu"));
        Api.enTantQue("lina").queryParam("theme", "IA").queryParam("size", 2).queryParam("page", 1).when().get(ACTUALITES)
                .then().statusCode(200).body("total", equalTo(3)).body("items.titre", contains("Ancien"));
        assertEquals(List.of(Map.of("theme", "IA", "total", 3)), menu("lina"));
    }

    /** PRF-12-S2 : le thème que donne un autre compte à sa source n'apparaît ni dans le menu ni dans les pages. */
    @Test
    void prf12S2ThemeDUnAutreCompteInvisible() {
        UUID sourceInes = jeu.sourcePersonnelle(Api.compte("ines"));
        ranger("ines", sourceInes, "Secret");
        jeu.actualite(sourceInes, "Chez ines", "texte", null, JOUR);
        jeu.actualite(source, "Chez lina", "texte", null, JOUR);
        assertEquals(List.of(), menu("lina"));
        assertEquals(List.of(), titres(ACTUALITES, Map.of("theme", "Secret")));
        assertEquals(List.of(Map.of("theme", "Secret", "total", 1)), menu("ines"));
    }

    /**
     * PRF-13-S5 : à côté d'un thème nommé, le menu propose « Sans thème » en dernier, avec le total des actualités
     * visibles des sources sans thème ; ce filtre, sans égard à la casse, n'affiche qu'elles, et « toutes » les garde.
     * Les actualités sans thème d'un autre compte ne comptent pas (RLS).
     */
    @Test
    void prf13S5SansThemeDansLeMenuEtFiltre() {
        UUID sourceThemee = jeu.sourcePersonnelle(lina);
        ranger("lina", sourceThemee, "IA");
        jeu.actualite(source, "Sans thème récente", "texte", null, JOUR);
        jeu.actualite(source, "Sans thème ancienne", "texte", null, JOUR.minusSeconds(86_400));
        jeu.actualite(sourceThemee, "Avec thème", "texte", null, JOUR.minusSeconds(1));
        jeu.actualite(jeu.sourcePersonnelle(Api.compte("ines")), "Chez ines", "texte", null, JOUR);

        assertEquals(List.of(Map.of("theme", "IA", "total", 1), Map.of("theme", "Sans thème", "total", 2)), menu("lina"));
        Api.enTantQue("lina").queryParam("theme", "Sans thème").when().get(ACTUALITES).then().statusCode(200)
                .body("items.titre", contains("Sans thème récente", "Sans thème ancienne")).body("total", equalTo(2));
        assertEquals(List.of("Sans thème récente", "Sans thème ancienne"),
                titres(ACTUALITES, Map.of("theme", " SANS THÈME ")));
        assertEquals(List.of("Sans thème récente", "Avec thème", "Sans thème ancienne"), titres(ACTUALITES, Map.of()));
    }

    /**
     * PRF-13-S5 : sans aucun thème nommé, « Sans thème » vaudrait « Toutes les actualités » : le menu ne le propose
     * pas ; le demander donne tout de même les actualités des sources sans thème.
     */
    @Test
    void prf13S5SansThemeAbsentDuMenuSansThemeNomme() {
        jeu.actualite(source, "Seule", "texte", null, JOUR);
        assertEquals(List.of(), menu("lina"));
        assertEquals(List.of("Seule"), titres(ACTUALITES, Map.of("theme", "Sans thème")));
    }

    /** INV-2 : le total de « Sans thème » est le nombre d'éléments atteignables par ses pages. */
    @Test
    void inv2TotalDeSansThemeEgalAuxElementsDeSesPages() {
        UUID sourceThemee = jeu.sourcePersonnelle(lina);
        ranger("lina", sourceThemee, "IA");
        jeu.actualite(sourceThemee, "Rangée", "texte", null, JOUR);
        troisArticles();
        Api.enTantQue("lina").queryParam("theme", "Sans thème").queryParam("size", 2).when().get(ACTUALITES).then()
                .statusCode(200).body("total", equalTo(3)).body("items.titre", contains("Récent", "Milieu"));
        Api.enTantQue("lina").queryParam("theme", "Sans thème").queryParam("size", 2).queryParam("page", 1).when()
                .get(ACTUALITES).then().statusCode(200).body("total", equalTo(3)).body("items.titre", contains("Ancien"));
    }

    /** PRF-13-S2 : « Sans thème » vide n'est pas au menu ; le demander donne une page vide, sans erreur. */
    @Test
    void prf13S2SansThemeVide() {
        ranger("lina", source, "IA");
        jeu.actualite(source, "Rangée", "texte", null, JOUR);
        assertEquals(List.of(Map.of("theme", "IA", "total", 1)), menu("lina"));
        Api.enTantQue("lina").queryParam("theme", "Sans thème").when().get(ACTUALITES).then().statusCode(200)
                .body("items", hasSize(0)).body("total", equalTo(0));
    }

    /**
     * PRF-13-S5 : un thème « Sans thème » présent en base, que l'API refuse, vaut l'absence de thème : il n'est pas un
     * thème nommé du menu et ses actualités relèvent de « Sans thème ».
     */
    @Test
    void prf13S5ThemeRangeSousLeNomReserveValantSansTheme() {
        UUID sourceRangee = jeu.sourcePersonnelle(lina);
        UUID sourceThemee = jeu.sourcePersonnelle(lina);
        ranger("lina", sourceThemee, "IA");
        baseDeTest.exec("UPDATE source_web SET theme = 'SANS THÈME' WHERE id = ?", sourceRangee);
        jeu.actualite(sourceRangee, "Rangée sous le nom réservé", "texte", null, JOUR);
        jeu.actualite(source, "Sans thème", "texte", null, JOUR.minusSeconds(1));
        jeu.actualite(sourceThemee, "Avec thème", "texte", null, JOUR.minusSeconds(2));

        assertEquals(List.of(Map.of("theme", "IA", "total", 1), Map.of("theme", "Sans thème", "total", 2)), menu("lina"));
        assertEquals(List.of("Rangée sous le nom réservé", "Sans thème"), titres(ACTUALITES, Map.of("theme", "Sans thème")));
    }

    /**
     * PRF-13-S5 : un thème qui se confond à l'œil avec le nom réservé, rangé en base avant la réservation (deux espaces),
     * vaut l'absence de thème, comme à l'écriture où il est refusé : il n'est pas un thème nommé du menu, et le filtre
     * « Sans thème », sous chacune des formes qui se confondent avec lui, donne ses actualités avec celles des sources sans
     * thème.
     */
    @Test
    void prf13S5ThemeConfonduAvecLeNomReserveValantSansTheme() {
        UUID sourceConfondue = jeu.sourcePersonnelle(lina);
        UUID sourceThemee = jeu.sourcePersonnelle(lina);
        ranger("lina", sourceThemee, "IA");
        baseDeTest.exec("UPDATE source_web SET theme = 'Sans  thème' WHERE id = ?", sourceConfondue);
        jeu.actualite(sourceConfondue, "Rangée sous un nom confondu", "texte", null, JOUR);
        jeu.actualite(source, "Sans thème", "texte", null, JOUR.minusSeconds(1));
        jeu.actualite(sourceThemee, "Avec thème", "texte", null, JOUR.minusSeconds(2));

        assertEquals(List.of(Map.of("theme", "IA", "total", 1), Map.of("theme", "Sans thème", "total", 2)), menu("lina"));
        for (String forme : List.of("Sans thème", "Sans  thème", "Sans the\u0300me", "Sans\u00a0thème", "Sans\u200b thème")) {
            assertEquals(List.of("Rangée sous un nom confondu", "Sans thème"), titres(ACTUALITES, Map.of("theme", forme)), forme);
        }
    }
}
