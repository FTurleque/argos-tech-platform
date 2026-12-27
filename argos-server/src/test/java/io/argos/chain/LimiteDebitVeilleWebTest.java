package io.argos.chain;

import static org.hamcrest.Matchers.equalTo;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import jakarta.inject.Inject;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.argos.testsupport.Api;
import io.argos.testsupport.StubServer;
import io.argos.testsupport.TestDb;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.QuarkusTestProfile;
import io.quarkus.test.junit.TestProfile;
import io.restassured.http.ContentType;
import io.restassured.response.ValidatableResponse;

/**
 * Limite de débit des requêtes de veille web qui déclenchent une récupération externe, avec une
 * limite basse de test : ajout d'une source, réussi ou refusé, collecte à la demande et résumé IA partagent
 * la limite du compte ; au-delà, 429 au format {@code Erreur}, refus journalisé.
 */
@QuarkusTest
@QuarkusTestResource(StubServer.class)
@TestProfile(LimiteDebitVeilleWebTest.LimiteBasse.class)
class LimiteDebitVeilleWebTest {

    /** 3 requêtes par minute (10 en exploitation). */
    public static class LimiteBasse implements QuarkusTestProfile {
        @Override
        public Map<String, String> getConfigOverrides() {
            return Map.of("argos.veille-web.debit.requetes-par-minute", "3");
        }
    }

    @Inject
    TestDb baseDeTest;

    @BeforeEach
    void preparer() {
        baseDeTest.reset();
    }

    private static ValidatableResponse ajouter(String user, String adresse) {
        return Api.enTantQue(user).contentType(ContentType.JSON)
                .body(Map.of("portee", "PERSONNELLE", "type", "FLUX", "adresse", adresse))
                .when().post("/api/v1/veille-web/sources").then();
    }

    /**
     * WEB-16-S2, S3, S5, S6 : la limite atteinte, l'ajout d'un flux valide est refusé sans requête ni source ; un autre
     * compte ajoute ce même flux, et les lectures restent servies.
     */
    @Test
    void web16S2S3S5S6LimiteParCompteEtLecturesLibres() {
        for (String chemin : List.of("/limite.xml", "/au-dela.xml")) {
            StubServer.programmer(chemin, VeilleWebTest.contenu(VeilleWebTest.ATOM, VeilleWebTest.atom("L")));
        }
        UUID nina = Api.compte("nina");

        // Un ajout refusé compte comme un ajout réussi.
        ajouter("nina", "http://192.168.1.1/flux").statusCode(400);
        String id = ajouter("nina", StubServer.base() + "/limite.xml").statusCode(201).extract().path("id");
        Api.enTantQue("nina").when().post("/api/v1/veille-web/sources/" + id + "/collectes").then().statusCode(200);

        ajouter("nina", StubServer.base() + "/au-dela.xml").statusCode(429)
                .header("Retry-After", "60")
                .body("code", equalTo("LIMITE_DEBIT"))
                .body("message", equalTo("Nombre maximal de requêtes par minute atteint, réessayez plus tard."));
        Api.enTantQue("nina").when().post("/api/v1/veille-web/sources/" + id + "/collectes").then().statusCode(429)
                .body("code", equalTo("LIMITE_DEBIT"));

        assertEquals(1, baseDeTest.count("SELECT count(*) FROM refus_acces WHERE compte_id = '" + nina
                + "' AND motif = 'LIMITE_DEBIT' AND ressource = 'POST /api/v1/veille-web/sources'"));
        assertEquals(1, baseDeTest.count("SELECT count(*) FROM refus_acces WHERE compte_id = '" + nina
                + "' AND motif = 'LIMITE_DEBIT' AND ressource = 'POST /api/v1/veille-web/sources/" + id + "/collectes'"));
        assertEquals(1, baseDeTest.count("SELECT count(*) FROM source_web"), "aucune source créée au-delà de la limite");
        assertEquals(0, StubServer.received("/au-dela.xml").size(), "aucune requête vers l'adresse refusée");

        // La limite est propre à chaque compte ; les lectures ne sont pas limitées.
        Api.assurerCompte("oscar");
        ajouter("oscar", "http://192.168.1.3/flux").statusCode(400);
        ajouter("oscar", StubServer.base() + "/au-dela.xml").statusCode(201);
        assertEquals(1, StubServer.received("/au-dela.xml").size());
        Api.enTantQue("nina").when().get("/api/v1/veille-web/sources").then().statusCode(200);
        Api.enTantQue("nina").when().get("/api/v1/veille-web/actualites").then().statusCode(200);
    }

    /**
     * WEB-16-S4 : le résumé IA partage le compteur de l'ajout et de la collecte. Sous la limite, la demande de paul appelle
     * le modèle ; celle de sophie, dont l'ajout et deux collectes ont atteint la limite, est refusée sans appel.
     */
    @Test
    void web16S4ResumeIaCompteAvecLesAutresDemandes() {
        StubServer.programmer(ParcoursIaTest.CHAT, ParcoursIaTest.ollama("{\"resume\": \"Résumé simulé.\"}"));
        Api.assurerCompte("paul");
        Api.assurerCompte("sophie");

        ajouterUnArticle("paul");
        demanderResume("paul").statusCode(200).body("etat", equalTo("DISPONIBLE"));
        assertEquals(1, StubServer.received(ParcoursIaTest.CHAT).size());

        String source = ajouterUnArticle("sophie");
        for (int collecte = 0; collecte < 2; collecte++) {
            Api.enTantQue("sophie").when().post("/api/v1/veille-web/sources/" + source + "/collectes").then().statusCode(200);
        }
        demanderResume("sophie").statusCode(429).header("Retry-After", "60").body("code", equalTo("LIMITE_DEBIT"));
        assertEquals(1, StubServer.received(ParcoursIaTest.CHAT).size(), "aucun appel au modèle pour la demande refusée");
    }

    /** Ajout, par {@code user}, d'un flux d'un seul article qui lui est propre ; identifiant de la source. */
    private static String ajouterUnArticle(String user) {
        String chemin = "/resume-" + user + ".xml";
        StubServer.programmer(chemin, VeilleWebTest.contenu(VeilleWebTest.ATOM, VeilleWebTest.atom("Flux de " + user,
                VeilleWebTest.entree("Article de " + user, "https://blog.exemple.test/" + user, "Texte pour " + user + "."))));
        return ajouter(user, StubServer.base() + chemin).statusCode(201).extract().path("id");
    }

    private static ValidatableResponse demanderResume(String user) {
        String actualite = VeilleWebTest.actualites(user).extract().path("[0].id");
        return Api.enTantQue(user).when().post("/api/v1/veille-web/actualites/" + actualite + "/resume-ia").then();
    }
}
