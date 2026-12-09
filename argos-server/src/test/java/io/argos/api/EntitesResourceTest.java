package io.argos.api;

import static io.argos.testsupport.FluxMedias.IDENTIFIANT;
import static io.argos.testsupport.FluxMedias.NOM;
import static io.argos.testsupport.FluxMedias.flux;
import static io.argos.testsupport.FluxMedias.item;
import static io.argos.testsupport.FluxMedias.media;
import static io.argos.testsupport.FluxMedias.servir;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import jakarta.inject.Inject;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.argos.entites.CollecteEntites;
import io.argos.testsupport.FluxMedias;
import io.argos.testsupport.Api;
import io.argos.testsupport.StubServer;
import io.argos.testsupport.TestDb;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.RestAssured;
import io.restassured.http.ContentType;
import io.restassured.specification.RequestSpecification;

/**
 * Signalement « hors sujet » du rattachement d'un article à une entité ({@code POST /api/v1/entites/signalements},
 * ENT-09-S3, S4) : réservé à l'exploitant ; le titre signalé complète les exemples hors sujet de la règle du média.
 * {@code alice} est l'exploitante, {@code ines} une utilisatrice sans rôle d'exploitation.
 */
@QuarkusTest
@QuarkusTestResource(StubServer.class)
class EntitesResourceTest {

    private static final String CHEMIN = "/api/v1/entites/signalements";
    private static final String PERSONNE = "tmdb-personne:101";
    private static final String TITRE = "Entretien avec Sigourney Weaver sur Alien";

    @Inject
    TestDb baseDeTest;

    @Inject
    CollecteEntites collecte;

    private UUID article;

    @BeforeEach
    void preparer() {
        baseDeTest.reset();
        StubServer.reset();
        baseDeTest.exec("""
                INSERT INTO entite (identifiant, source, type, nom, alias, mis_a_jour_le)
                VALUES (?, 'tmdb-personne', 'PERSONNE', 'Sigourney Weaver', '{}', now())
                """, PERSONNE);
        servir(FluxMedias.CHEMIN, flux(item(TITRE, "entretien", "x")));
        collecte.collecterMedia(media());
        article = baseDeTest.uuid("SELECT id FROM media_article");
    }

    private static RequestSpecification enTantQue(String utilisateur) {
        return Api.enTantQue(utilisateur).contentType(ContentType.JSON);
    }

    private Map<String, Object> demande() {
        Map<String, Object> corps = new HashMap<>();
        corps.put("entite", PERSONNE);
        corps.put("element", article.toString());
        return corps;
    }

    /** ENT-09-S3 : un utilisateur sans rôle d'exploitation reçoit 403 et rien n'est écrit. */
    @Test
    void ent09S3LeSignalementEstReserveAExploitant() {
        enTantQue("ines").body(demande()).when().post(CHEMIN).then().statusCode(403);

        assertEquals(0, baseDeTest.count("SELECT count(*) FROM entite_signalement"));
    }

    @Test
    void sansJetonLaDemandeEstRefusee() {
        RestAssured.given().contentType(ContentType.JSON).body(demande()).when().post(CHEMIN).then().statusCode(401);
    }

    /** ENT-09-S4 : le signalement de l'exploitant est accepté et gardé avec la date de l'horloge du serveur. */
    @Test
    void ent09S4LeSignalementDeLExploitantEstAccepte() {
        String id = enTantQue("alice").body(demande()).when().post(CHEMIN).then().statusCode(201).extract().path("id");

        assertNotNull(UUID.fromString(id));
        assertEquals(1, baseDeTest.count("SELECT count(*) FROM entite_signalement WHERE id = ?::uuid AND entite = ?"
                + " AND element_id = ? AND motif = 'HORS_SUJET'", id, PERSONNE, article));
    }

    /** Un motif court peut accompagner le signalement. */
    @Test
    void unMotifPeutAccompagnerLeSignalement() {
        Map<String, Object> corps = demande();
        corps.put("motif", "Homonyme sans rapport");

        enTantQue("alice").body(corps).when().post(CHEMIN).then().statusCode(201);

        assertEquals("Homonyme sans rapport", baseDeTest.string("SELECT motif FROM entite_signalement"));
    }

    /** Signaler deux fois le même rattachement ne crée qu'un signalement, rendu les deux fois. */
    @Test
    void unSignalementRepeteNEstGardeQuUneFois() {
        String premier = enTantQue("alice").body(demande()).when().post(CHEMIN).then().statusCode(201).extract().path("id");
        String second = enTantQue("alice").body(demande()).when().post(CHEMIN).then().statusCode(201).extract().path("id");

        assertEquals(premier, second);
        assertEquals(1, baseDeTest.count("SELECT count(*) FROM entite_signalement"));
    }

    /** Deux signalements simultanés du même rattachement ne laissent qu'une ligne. */
    @Test
    void deuxSignalementsSimultanesNeLaissentQuUneLigne() throws Exception {
        CompletableFuture<String> premier = CompletableFuture.supplyAsync(
                () -> enTantQue("alice").body(demande()).when().post(CHEMIN).then().statusCode(201).extract().path("id"));
        CompletableFuture<String> second = CompletableFuture.supplyAsync(
                () -> enTantQue("alice").body(demande()).when().post(CHEMIN).then().statusCode(201).extract().path("id"));

        assertEquals(premier.get(), second.get());
        assertEquals(1, baseDeTest.count("SELECT count(*) FROM entite_signalement"));
    }

    /** ENT-09-S4 : le titre signalé complète les exemples hors sujet : un article de même titre n'est plus gardé. */
    @Test
    void ent09S4LeTitreSignaleCompleteLesExemplesHorsSujet() {
        enTantQue("alice").body(demande()).when().post(CHEMIN).then().statusCode(201);
        servir(FluxMedias.CHEMIN, flux(item("  ENTRETIEN avec Sigourney Weaver sur Alien ", "reprise", "x"),
                item("Un autre entretien", "autre", "x")));

        CollecteEntites.RapportMedia rapport = collecte.collecterMedia(media());

        assertEquals(1, rapport.nouveaux());
        assertEquals(List.of(TITRE, "Un autre entretien"),
                baseDeTest.strings("SELECT titre FROM media_article ORDER BY titre"));
        assertEquals(IDENTIFIANT, baseDeTest.string("SELECT DISTINCT media FROM media_article"));
        assertEquals(NOM, baseDeTest.string("SELECT DISTINCT rapporte_par FROM media_article"));
    }

    /** Un signalement ne vaut que pour le média de l'article signalé. */
    @Test
    void unSignalementNeVautQuePourLeMediaDeLArticle() {
        enTantQue("alice").body(demande()).when().post(CHEMIN).then().statusCode(201);
        servir("/flux/autre", flux(item(TITRE, "autre-media", "x")));

        CollecteEntites.RapportMedia rapport = collecte.collecterMedia(media("autre-media", "/flux/autre", null));

        assertEquals(1, rapport.nouveaux());
    }

    /** Un rattachement qui n'existe pas ne peut pas être signalé : 404, rien n'est écrit. */
    @Test
    void unRattachementInconnuEstIntrouvable() {
        Map<String, Object> corps = demande();
        corps.put("element", UUID.randomUUID().toString());

        enTantQue("alice").body(corps).when().post(CHEMIN).then().statusCode(404);

        assertEquals(0, baseDeTest.count("SELECT count(*) FROM entite_signalement"));
    }

    /** Une demande mal formée est refusée en 400 pour l'exploitant, sans rien écrire. */
    @Test
    void uneDemandeMalFormeeEstRefusee() {
        for (Map<String, Object> corps : List.of(
                Map.<String, Object>of("element", article.toString()),
                Map.<String, Object>of("entite", PERSONNE),
                Map.<String, Object>of("entite", "n'importe quoi", "element", article.toString()),
                Map.<String, Object>of("entite", PERSONNE, "element", "pas-un-uuid"),
                Map.<String, Object>of("entite", PERSONNE, "element", article.toString(), "motif", " "),
                Map.<String, Object>of("entite", PERSONNE, "element", article.toString(), "motif", "m".repeat(201)),
                Map.<String, Object>of("entite", PERSONNE, "element", article.toString(), "motif", "nul "))) {
            enTantQue("alice").body(corps).when().post(CHEMIN).then().statusCode(400);
        }
        enTantQue("alice").when().post(CHEMIN).then().statusCode(400);

        assertEquals(0, baseDeTest.count("SELECT count(*) FROM entite_signalement"));
    }
}
