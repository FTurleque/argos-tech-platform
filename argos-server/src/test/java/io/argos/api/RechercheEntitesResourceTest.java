package io.argos.api;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasItems;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.containsString;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import jakarta.inject.Inject;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.argos.entites.RechercheExterneDeTest;
import io.argos.testsupport.Api;
import io.argos.testsupport.StubServer;
import io.argos.testsupport.StubServer.Stub;
import io.argos.testsupport.TestDb;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.RestAssured;
import io.restassured.response.ValidatableResponse;

/**
 * Bornes du texte cherché et filtre par type de {@code GET /api/v1/entites} (ENT-02-S4 à S6, ENT-23, ENT-24). Chaque refus
 * s'apparie à une recherche voisine acceptée, qui restitue l'entité que le refus tait.
 */
@QuarkusTest
@QuarkusTestResource(StubServer.class)
class RechercheEntitesResourceTest {

    private static final String ENTITES = "/api/v1/entites";
    private static final String FILM = "tmdb-film:348";
    private static final String UNIVERS = "univers:alien";
    private static final String FILM_AU_NOM_LONG = "tmdb-film:900001";
    private static final int TEXTE_MAX = 100;

    @Inject
    TestDb baseDeTest;

    @Inject
    RechercheExterneDeTest rechercheExterne;

    @BeforeEach
    void preparer() {
        baseDeTest.reset();
        StubServer.reset();
        rechercheExterne.remettreAZero();
        Api.assurerCompte("ines");
    }

    @AfterEach
    void rendre() {
        rechercheExterne.remettreAZero();
    }

    private void film(String identifiant, String nom) {
        baseDeTest.exec("""
                INSERT INTO entite (identifiant, source, type, nom, mis_a_jour_le)
                VALUES (?, 'tmdb-film', 'FILM', ?, now())
                """, identifiant, nom);
    }

    private static ValidatableResponse chercher(String texte) {
        return Api.enTantQue("ines").queryParam("q", texte).when().get(ENTITES).then();
    }

    private static ValidatableResponse chercher(String texte, String type) {
        return Api.enTantQue("ines").queryParam("q", texte).queryParam("type", type).when().get(ENTITES).then();
    }

    /** Refus 400 qui nomme le paramètre et ne porte aucune page de résultats. */
    private static void refusee(ValidatableResponse reponse, String parametre) {
        reponse.statusCode(400).body("code", equalTo("DONNEE_INVALIDE")).body("attribut", equalTo(parametre))
                .body("containsKey('items')", equalTo(false));
    }

    /** ENT-02-S4 : deux caractères suffisent ; sans correspondance, la page commune est vide. */
    @Test
    void ent02S4TexteDeDeuxCaracteresAccepte() {
        chercher("zz").statusCode(200).body("items", hasSize(0)).body("page", equalTo(0)).body("total", equalTo(0));
    }

    /** ENT-02-S5 : un seul caractère est refusé, espaces de bord non comptés ; « al » restitue le film que « a » tait. */
    @Test
    void ent02S5TexteDUnCaractereRefuse() {
        refusee(chercher("a"), "q");
        refusee(chercher(" a "), "q");

        chercher("al").statusCode(200).body("items.id", hasItems(FILM));
    }

    /** ENT-02-S6 : sans jeton, la recherche est refusée et ne restitue pas l'entité qu'un compte connecté reçoit. */
    @Test
    void ent02S6RechercheSansJetonRefusee() {
        RestAssured.given().queryParam("q", "alien").when().get(ENTITES).then().statusCode(401)
                .body(not(containsString(FILM)));

        chercher("alien").statusCode(200).body(containsString(FILM));
    }

    /** ENT-23-S1 : 100 lettres sont acceptées, au format paginé commun. */
    @Test
    void ent23S1TexteDeCentCaracteresAccepte() {
        film(FILM_AU_NOM_LONG, "x".repeat(TEXTE_MAX + 1));

        chercher("x".repeat(TEXTE_MAX)).statusCode(200).body("items.id", contains(FILM_AU_NOM_LONG))
                .body("page", equalTo(0)).body("containsKey('size')", equalTo(true)).body("total", equalTo(1));
    }

    /** ENT-23-S2 : 101 lettres sont refusées, même si une entité connue porte ce nom. */
    @Test
    void ent23S2TexteDeCentUnCaracteresRefuse() {
        film(FILM_AU_NOM_LONG, "x".repeat(TEXTE_MAX + 1));

        refusee(chercher("x".repeat(TEXTE_MAX + 1)), "q");
    }

    /** ENT-23-S3 : sans paramètre, la recherche est refusée. */
    @Test
    void ent23S3TexteAbsentRefuse() {
        refusee(Api.enTantQue("ines").when().get(ENTITES).then(), "q");
    }

    /** ENT-23-S4 : un caractère de contrôle est refusé avant la recherche en base, qui refuse le caractère nul. */
    @Test
    void ent23S4CaractereDeControleRefuse() {
        refusee(chercher("ab" + Character.toString(0) + "cd"), "q");
        refusee(chercher("ab\tcd"), "q");
    }

    /** ENT-23-S5 : les espaces de début et de fin ne comptent pas dans les 100 caractères. */
    @Test
    void ent23S5EspacesDeBordNonComptes() {
        film(FILM_AU_NOM_LONG, "x".repeat(TEXTE_MAX));

        chercher("  " + "x".repeat(TEXTE_MAX) + "  ").statusCode(200).body("items.id", contains(FILM_AU_NOM_LONG));
    }

    /**
     * ENT-24-S1 : sans type, le film et l'univers « Alien » du catalogue sont restitués ; avec le type FILM, le film seul. La
     * copie locale et le candidat externe du même identifiant ne font qu'un résultat, sans casse ni accent.
     */
    @Test
    void ent24S1RechercheRestreinteAuxFilms() {
        film(FILM, "Alien");

        chercher("ALIEN").statusCode(200).body("items.id", hasItems(FILM, UNIVERS));
        chercher("ALIEN", "FILM").statusCode(200).body("items.id", contains(FILM)).body("total", equalTo(1));
    }

    /** ENT-24-S2 : les trois artistes « Nirvana » sont restitués, sans le film du même nom que le type FILM restitue. */
    @Test
    void ent24S2RechercheRestreinteAuxArtistes() throws IOException {
        String filmNirvana = "tmdb-film:900002";
        film(filmNirvana, "Nirvana");
        StubServer.programmer("/musicbrainz/ws/2/artist", Stub.succes(Files.readString(
                Path.of("src/test/resources/fixtures/musicbrainz/recherche-artistes.json"), StandardCharsets.UTF_8)
                .replace("Nirvana Savoury", "Nirvana")));

        chercher("Nirvana", "ARTISTE").statusCode(200).body("items", hasSize(3)).body("total", equalTo(3))
                .body("items.nom", everyItem(equalTo("Nirvana"))).body("items.type", everyItem(equalTo("ARTISTE")));
        chercher("Nirvana", "FILM").statusCode(200).body("items.id", contains(filmNirvana));
    }

    /** ENT-24-S3 : le type se lit sans casse. */
    @Test
    void ent24S3TypeEnMinuscules() {
        chercher("alien", "film").statusCode(200).body("items.id", contains(FILM))
                .body("items.type", everyItem(equalTo("FILM")));
    }

    /** ENT-24-S4 : un type inconnu est refusé ; le même texte, avec un type connu, restitue le film. */
    @Test
    void ent24S4TypeInconnuRefuse() {
        refusee(chercher("alien", "TOURNEE"), "type");

        chercher("alien", "FILM").statusCode(200).body("items.id", contains(FILM));
    }
}
