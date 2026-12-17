package io.argos.api;

import static io.restassured.RestAssured.given;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import io.restassured.response.Response;

import io.quarkus.test.common.http.TestHTTPResource;
import io.quarkus.test.junit.QuarkusTest;

/**
 * ACC-26 : cache des fichiers de l'IHM servie. La page et les fichiers sans empreinte sont revalidés à chaque ouverture ;
 * les fichiers de build, dont le nom porte l'empreinte de leur contenu, se gardent un an. Une page gardée après une mise à
 * jour du serveur demanderait des fichiers qui n'existent plus.
 */
@QuarkusTest
class EnTetesCacheTest {

    private static final String CACHE_CONTROL = "Cache-Control";
    private static final String REVALIDATION = "no-cache";
    private static final String UN_AN_SANS_REVALIDATION = "public, max-age=31536000, immutable";
    private static final String FICHIER_DE_BUILD = "/assets/test.js";
    private static final int STATUT_OK = 200;
    private static final int STATUT_PARTIEL = 206;
    private static final int STATUT_NON_MODIFIE = 304;
    private static final int STATUT_NON_AUTHENTIFIE = 401;
    private static final int STATUT_INTROUVABLE = 404;

    @TestHTTPResource("/")
    URI racine;

    private static Response demander(String chemin) {
        return given().when().get(chemin);
    }

    /** Toutes les valeurs de l'en-tête : un second {@code Cache-Control} contradictoire ferait échouer l'égalité. */
    private static List<String> cache(Response reponse) {
        return reponse.headers().getValues(CACHE_CONTROL);
    }

    private static void assertNonGarde(List<String> valeurs) {
        assertFalse(valeurs.stream().anyMatch(valeur -> valeur.contains("immutable")), () -> String.valueOf(valeurs));
    }

    @ParameterizedTest
    @ValueSource(strings = {"/", "/index.html", "/index.html?version=1", "/theme-initial.js", "/licences-polices.txt"})
    void fichierSansEmpreinteRevalideAChaqueOuverture(String chemin) {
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

    @Test
    void enTetesSeulsSuiventLaMemePolitique() {
        Response reponse = given().when().head(FICHIER_DE_BUILD);

        assertEquals(STATUT_OK, reponse.statusCode());
        assertEquals(List.of(UN_AN_SANS_REVALIDATION), cache(reponse));
    }

    @Test
    void extraitDUnFichierDeBuildGardeUnAn() {
        Response reponse = given().header("Range", "bytes=0-3").when().get(FICHIER_DE_BUILD);

        assertEquals(STATUT_PARTIEL, reponse.statusCode());
        assertEquals(List.of(UN_AN_SANS_REVALIDATION), cache(reponse));
    }

    /** Un fichier remplacé par une mise à jour : son absence ne se garde pas, un retour arrière le rétablit. */
    @Test
    void fichierDeBuildAbsentNonGarde() {
        Response reponse = demander("/assets/absent-0a1b2c3d.js");

        assertEquals(STATUT_INTROUVABLE, reponse.statusCode());
        assertNonGarde(cache(reponse));
    }

    @Test
    void refusDAuthentificationNonGarde() {
        Response reponse = given().header("Authorization", "Bearer jeton-invalide").when().get(FICHIER_DE_BUILD);

        assertEquals(STATUT_NON_AUTHENTIFIE, reponse.statusCode());
        assertNonGarde(cache(reponse));
    }

    /** Un chemin qui sort de {@code /assets/} : la politique suit le chemin normalisé, pas celui qui est écrit. */
    @ParameterizedTest
    @ValueSource(strings = {"assets/../api/v1/system/info", "assets/%2e%2e/api/v1/system/info"})
    void cheminSortantDuDossierNonGarde(String chemin) throws IOException, InterruptedException {
        // Client du JDK : il envoie le chemin tel qu'il est écrit.
        HttpRequest demande = HttpRequest.newBuilder(URI.create(racine + chemin)).build();

        HttpResponse<Void> reponse = HttpClient.newHttpClient().send(demande, HttpResponse.BodyHandlers.discarding());

        assertEquals(STATUT_OK, reponse.statusCode());
        assertNonGarde(reponse.headers().allValues(CACHE_CONTROL));
    }
}
