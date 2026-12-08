package io.argos.signal.web;

import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import jakarta.inject.Inject;

import org.awaitility.Awaitility;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.argos.observabilite.BilanPassage;
import io.argos.ingestion.web.RecuperateurWeb;
import io.argos.signal.analyse.PlacesAnalyse;
import io.argos.testsupport.Api;
import io.argos.testsupport.StubServer;
import io.argos.testsupport.StubServer.Stub;
import io.argos.testsupport.Substitution;
import io.argos.testsupport.TestDb;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;

/**
 * WEB-09, AUD-SEC-41 : un compte ne peut pas occuper seul la capacité d'analyse de la veille web. Un serveur lent
 * garde la récupération de son compte, pas la place d'analyse ; une seconde demande du même compte est refusée
 * aussitôt, sans requête émise.
 */
@QuarkusTest
@QuarkusTestResource(StubServer.class)
class CapaciteAnalyseParCompteTest {

    private static final Duration ATTENTE_MAX = Duration.ofSeconds(5);
    private static final int SECONDES_DE_FIN = 15;
    /** Délai de récupération laissant une réponse retenue en attente pendant toute la durée d'un test. */
    private static final Duration DELAI_RECUPERATION = Duration.ofSeconds(30);
    /** Attente de place assez courte pour qu'une place tenue pendant la récupération se voie par un refus 503. */
    private static final Duration ATTENTE_DE_PLACE = Duration.ofMillis(200);
    private static final String HTML = "text/html; charset=utf-8";

    @Inject
    TestDb baseDeTest;

    @Inject
    CollecteWeb collecte;

    @Inject
    Clock horlogeDuServeur;

    private BilanPassage<CollecteWeb.Rapport> collecterMaintenant() {
        return collecte.collecterSourcesEchues(horlogeDuServeur.instant());
    }

    @Inject
    PlacesAnalyse places;

    @Inject
    RecuperateurWeb recuperateur;

    private Substitution delaiAllonge;
    private Substitution attenteCourte;

    @BeforeEach
    void preparer() {
        baseDeTest.reset();
        Api.assurerCompte("bob");
        delaiAllonge = Substitution.remplacer(recuperateur, "delai", DELAI_RECUPERATION);
        attenteCourte = Substitution.remplacer(places, "attenteMax", ATTENTE_DE_PLACE);
    }

    @AfterEach
    void retablir() {
        StubServer.liberer();
        attenteCourte.close();
        delaiAllonge.close();
    }

    private static String page(String texte) {
        return "<html><head><title>Notes</title></head><body><p>" + texte + "</p></body></html>";
    }

    private static void servir(String chemin) {
        StubServer.programmer(chemin, new Stub(200, page(chemin), Map.of("Content-Type", HTML)));
    }

    private static UUID ajouterPage(String utilisateur, String chemin) {
        servir(chemin);
        return UUID.fromString(Api.enTantQue(utilisateur).contentType(ContentType.JSON)
                .body(Map.of("portee", "PERSONNELLE", "type", "PAGE", "adresse", StubServer.base() + chemin))
                .when().post("/api/v1/veille-web/sources").then().statusCode(201).extract().path("id"));
    }

    private static int requetes(String chemin) {
        return StubServer.received(chemin).size();
    }

    /** Collecte à la demande d'une source de {@code utilisateur} dont le serveur ne répond pas : elle reste en cours. */
    private static CompletableFuture<Integer> collecteLente(String utilisateur, UUID id, String chemin) {
        StubServer.programmer(chemin, Stub.retenue(200, page(chemin), Map.of("Content-Type", HTML)));
        int avant = requetes(chemin);
        CompletableFuture<Integer> statut = CompletableFuture.supplyAsync(() -> Api.enTantQue(utilisateur).when()
                .post("/api/v1/veille-web/sources/" + id + "/collectes").then().extract().statusCode());
        Awaitility.await().atMost(ATTENTE_MAX).until(() -> requetes(chemin) > avant);
        return statut;
    }

    /** WEB-09-S1 : un autre compte ajoute et collecte ses sources pendant la récupération lente du premier. */
    @Test
    void unCompteAuxSourcesLentesNePriveJamaisUnAutreCompteDeLaCapaciteDAnalyse() throws Exception {
        UUID lente = ajouterPage("alice", "/lente");
        CompletableFuture<Integer> collecteDeAlice = collecteLente("alice", lente, "/lente");

        UUID deBob = ajouterPage("bob", "/de-bob");
        Api.enTantQue("bob").when().post("/api/v1/veille-web/sources/" + deBob + "/collectes").then().statusCode(200)
                .body("etat", equalTo("ACTIVE"));

        assertFalse(collecteDeAlice.isDone(), "la collecte lente d'alice est toujours en cours");
        StubServer.liberer();
        assertEquals(200, collecteDeAlice.get(SECONDES_DE_FIN, TimeUnit.SECONDS));
    }

    /** WEB-09-S4 : un passage planifié collecte ses sources pendant la récupération lente d'un compte. */
    @Test
    void unPassagePlanifieNEstPasPriveDeLaCapaciteParUneRecuperationLente() throws Exception {
        UUID lente = ajouterPage("alice", "/lente-planifiee");
        UUID echue = ajouterPage("bob", "/echue");
        CompletableFuture<Integer> collecteDeAlice = collecteLente("alice", lente, "/lente-planifiee");
        EcheanceDesSources.rendreEchue(baseDeTest, echue);

        List<CollecteWeb.Rapport> rapports = collecterMaintenant().resultats();

        assertEquals(List.of(echue), rapports.stream().map(CollecteWeb.Rapport::sourceId).toList());
        assertEquals("ACTIVE", rapports.get(0).etat());
        StubServer.liberer();
        assertEquals(200, collecteDeAlice.get(SECONDES_DE_FIN, TimeUnit.SECONDS));
    }

    /** WEB-09-S2 : une seconde demande du même compte est refusée aussitôt, sans requête, sans écriture, sans attente. */
    @Test
    void secondeDemandeDuMemeCompteRefusee409SansRequeteNiEcriture() throws Exception {
        UUID lente = ajouterPage("alice", "/en-cours");
        UUID autre = ajouterPage("alice", "/autre");
        servir("/jamais");
        int requetesAvant = requetes("/autre");
        long refusAvant = baseDeTest.count("SELECT count(*) FROM refus_acces");
        long sourcesAvant = baseDeTest.count("SELECT count(*) FROM source_web");
        CompletableFuture<Integer> collecteDeAlice = collecteLente("alice", lente, "/en-cours");

        Api.enTantQue("alice").when().post("/api/v1/veille-web/sources/" + autre + "/collectes").then()
                .statusCode(409).body("code", equalTo("ANALYSE_EN_COURS")).header("Retry-After", nullValue());
        Api.enTantQue("alice").contentType(ContentType.JSON)
                .body(Map.of("portee", "PERSONNELLE", "type", "PAGE", "adresse", StubServer.base() + "/jamais"))
                .when().post("/api/v1/veille-web/sources").then()
                .statusCode(409).body("code", equalTo("ANALYSE_EN_COURS")).header("Retry-After", nullValue());

        assertEquals(requetesAvant, requetes("/autre"), "aucune requête vers la source refusée");
        assertEquals(0, requetes("/jamais"), "aucune requête vers l'adresse refusée");
        assertEquals(sourcesAvant, baseDeTest.count("SELECT count(*) FROM source_web"), "aucune source écrite");
        assertEquals(refusAvant, baseDeTest.count("SELECT count(*) FROM refus_acces"), "pas un refus d'accès");
        StubServer.liberer();
        assertEquals(200, collecteDeAlice.get(SECONDES_DE_FIN, TimeUnit.SECONDS));
    }

    /** WEB-09-S3 : la demande suivante du compte est admise une fois la précédente terminée. */
    @Test
    void demandeAdmiseUneFoisLaPrecedenteTerminee() throws Exception {
        UUID lente = ajouterPage("alice", "/premiere");
        UUID suivante = ajouterPage("alice", "/suivante");
        CompletableFuture<Integer> collecteDeAlice = collecteLente("alice", lente, "/premiere");
        StubServer.liberer();
        assertEquals(200, collecteDeAlice.get(SECONDES_DE_FIN, TimeUnit.SECONDS));

        Api.enTantQue("alice").when().post("/api/v1/veille-web/sources/" + suivante + "/collectes").then().statusCode(200)
                .body("etat", equalTo("ACTIVE"));
        ajouterPage("alice", "/nouvelle");
    }
}
