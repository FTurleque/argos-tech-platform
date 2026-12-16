package io.argos.api;

import static io.restassured.RestAssured.given;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import io.restassured.response.Response;

import io.quarkus.test.junit.QuarkusTest;

/**
 * ACC-26 : cache des fichiers de l'IHM servie. La page est revalidée à chaque ouverture ; les fichiers de build, dont
 * le nom porte l'empreinte de leur contenu, se gardent un an. Une page gardée après une mise à jour du serveur
 * demanderait des fichiers qui n'existent plus.
 */
@QuarkusTest
class EnTetesCacheTest {

    private static final String CACHE_CONTROL = "Cache-Control";
    private static final String REVALIDATION = "no-cache";
    private static final String UN_AN_SANS_REVALIDATION = "public, max-age=31536000, immutable";
    private static final String FICHIER_DE_BUILD = "/assets/test.js";
    private static final int STATUT_OK = 200;
    private static final int STATUT_NON_MODIFIE = 304;
    private static final int STATUT_INTROUVABLE = 404;

    private static Response demander(String chemin) {
        return given().when().get(chemin);
    }

    /** Toutes les valeurs de l'en-tête : un second {@code Cache-Control} contradictoire ferait échouer l'égalité. */
    private static List<String> cache(Response reponse) {
        return reponse.headers().getValues(CACHE_CONTROL);
    }

    @ParameterizedTest
    @ValueSource(strings = {"/", "/index.html", "/index.html?version=1"})
    void pageRevalideeAChaqueOuverture(String chemin) {
        Response reponse = demander(chemin);

        assertEquals(STATUT_OK, reponse.statusCode());
        assertEquals(List.of(REVALIDATION), cache(reponse));
    }

    @ParameterizedTest
    @ValueSource(strings = {"/", "/index.html"})
    void pageInchangeeResteARevalider(String chemin) {
        String modification = demander(chemin).header("Last-Modified");

        Response reponse = given().header("If-Modified-Since", modification).when().get(chemin);

        assertEquals(STATUT_NON_MODIFIE, reponse.statusCode());
        assertEquals(List.of(REVALIDATION), cache(reponse));
    }

    @Test
    void fichierDeBuildGardeUnAn() {
        Response reponse = demander(FICHIER_DE_BUILD);

        assertEquals(STATUT_OK, reponse.statusCode());
        assertEquals(List.of(UN_AN_SANS_REVALIDATION), cache(reponse));
    }

    /** Un fichier remplacé par une mise à jour : son absence ne se garde pas, un retour arrière le rétablit. */
    @Test
    void fichierDeBuildAbsentNonGarde() {
        Response reponse = demander("/assets/absent-0a1b2c3d.js");

        assertEquals(STATUT_INTROUVABLE, reponse.statusCode());
        assertFalse(cache(reponse).stream().anyMatch(valeur -> valeur.contains("immutable")), () -> String.valueOf(cache(reponse)));
    }
}
