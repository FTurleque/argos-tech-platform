package io.argos.api.veille;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.equalTo;

import java.util.Map;
import java.util.UUID;

import jakarta.inject.Inject;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.argos.testsupport.Api;
import io.argos.testsupport.TestDb;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.QuarkusTestProfile;
import io.quarkus.test.junit.TestProfile;
import io.restassured.http.ContentType;

/**
 * Thème des articles d'un média suivi (décision du porteur F-Q60) : un média de la famille « musique » range ses articles
 * dans le thème « Musique » de la page « Actualités », un média de la famille « cinéma » dans « Cinéma et séries ». Les
 * fiches de test sont déclarées par le profil du test : l'artefact empaqueté, lancé sous le profil {@code test} sans les
 * ressources de test, ne les réclame pas.
 */
@QuarkusTest
@TestProfile(ActualitesMediasMusicauxTest.FichesFactices.class)
class ActualitesMediasMusicauxTest {

    /** Publie une fiche de média du cinéma et une fiche de média de la musique. */
    public static class FichesFactices implements QuarkusTestProfile {

        @Override
        public Map<String, String> getConfigOverrides() {
            return Map.of("argos.catalogue.medias.fiches", "media-factice-complet,media-factice-musique");
        }
    }

    private static final String ACTUALITES = "/api/v1/me/actualites";
    private static final String THEMES = "/api/v1/me/actualites/themes";
    private static final String THEME_CINEMA = "Cinéma et séries";
    private static final String THEME_MUSIQUE = "Musique";
    private static final String MEDIA_MUSIQUE = "media-factice-musique";
    private static final String MEDIA_CINEMA = "media-factice-complet";

    @Inject
    TestDb baseDeTest;

    @BeforeEach
    void preparer() {
        baseDeTest.reset();
        baseDeTest.exec("DELETE FROM workspace_preference_utilisateur");
        Api.compte("lina");
    }

    /** Les préférences sont conservées d'un test à l'autre : le profil culture de « lina » fausserait les classes suivantes. */
    @AfterEach
    void retirerLesPreferences() {
        baseDeTest.exec("DELETE FROM workspace_preference_utilisateur");
    }

    private static void suivreLeMedia(String media) {
        Api.enTantQue("lina").contentType(ContentType.JSON).when().post("/api/v1/entites/media:" + media + "/suivi").then()
                .statusCode(201);
    }

    private void article(String media, String titre) {
        baseDeTest.exec("""
                INSERT INTO media_article (id, media, cle, titre, extrait, lien, rapporte_par, collecte_le)
                VALUES (?, ?, ?, ?, 'Un extrait cité', 'https://exemple.test/article', 'Média factice', now())
                """, UUID.randomUUID(), media, "cle-" + media, titre);
    }

    /** F-Q60 : l'article d'un média musical suivi paraît dans « Musique », pas dans « Cinéma et séries ». */
    @Test
    void lArticleDUnMediaMusicalSuiviEstRangeSousMusique() {
        suivreLeMedia(MEDIA_MUSIQUE);
        article(MEDIA_MUSIQUE, "Nouvel album annoncé");

        Api.enTantQue("lina").queryParam("theme", THEME_MUSIQUE).when().get(ACTUALITES).then().statusCode(200)
                .body("total", equalTo(1)).body("items[0].titre", equalTo("Nouvel album annoncé"))
                .body("items[0].section", equalTo("ACTUALITES"));
        Api.enTantQue("lina").queryParam("theme", THEME_CINEMA).when().get(ACTUALITES).then().statusCode(200)
                .body("items", empty()).body("total", equalTo(0));
        Api.enTantQue("lina").when().get(THEMES).then().statusCode(200)
                .body("theme", contains(THEME_CINEMA, THEME_MUSIQUE)).body("total", contains(0, 1));
    }

    /** F-Q60 : suivre un média musical propose le thème « Musique » avant même son premier article. */
    @Test
    void suivreUnMediaMusicalProposeLeThemeMusique() {
        suivreLeMedia(MEDIA_MUSIQUE);

        Api.enTantQue("lina").when().get(THEMES).then().statusCode(200)
                .body("theme", contains(THEME_CINEMA, THEME_MUSIQUE)).body("total", contains(0, 0));
    }

    /** L'article d'un média du cinéma suivi reste dans « Cinéma et séries » ; aucun thème « Musique » n'est proposé. */
    @Test
    void lArticleDUnMediaDuCinemaResteSousCinema() {
        suivreLeMedia(MEDIA_CINEMA);
        article(MEDIA_CINEMA, "Sortie du film de la semaine");

        Api.enTantQue("lina").queryParam("theme", THEME_CINEMA).when().get(ACTUALITES).then().statusCode(200)
                .body("total", equalTo(1)).body("items[0].titre", equalTo("Sortie du film de la semaine"));
        Api.enTantQue("lina").when().get(THEMES).then().statusCode(200)
                .body("theme", contains(THEME_CINEMA)).body("total", contains(1));
    }
}
