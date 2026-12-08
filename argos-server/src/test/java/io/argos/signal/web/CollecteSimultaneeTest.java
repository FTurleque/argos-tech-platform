package io.argos.signal.web;

import static org.hamcrest.Matchers.equalTo;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import jakarta.inject.Inject;

import org.awaitility.Awaitility;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.argos.commun.Introuvable;
import io.argos.commun.RegleViolee;
import io.argos.ingestion.web.LecteurPage;
import io.argos.ingestion.web.RecuperateurWeb;
import io.argos.observabilite.BilanPassage;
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
 * R-19 : une seule analyse de contenu web à la fois ; la récupération se fait hors place (WEB-09), et une source est
 * reportée avant d'être collectée, pour qu'un contenu qui arrête le processus ne soit pas repris au redémarrage.
 */
@QuarkusTest
@QuarkusTestResource(StubServer.class)
class CollecteSimultaneeTest {

    private static final Duration ATTENTE_MAX = Duration.ofSeconds(5);
    /** Durée pendant laquelle la requête suivante ne doit pas partir. */
    private static final Duration OBSERVATION = Duration.ofMillis(500);
    private static final int SECONDES_DE_FIN = 15;
    /** Délai de récupération laissant une réponse retenue en attente pendant toute la durée d'un test. */
    private static final Duration DELAI_RECUPERATION = Duration.ofSeconds(30);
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
    LecteurPage lecteurPage;

    @Inject
    PlacesAnalyse places;

    @Inject
    RecuperateurWeb recuperateur;

    private Substitution delaiAllonge;

    @BeforeEach
    void reset() {
        baseDeTest.reset();
        delaiAllonge = Substitution.remplacer(recuperateur, "delai", DELAI_RECUPERATION);
    }

    @AfterEach
    void retablirLeDelai() {
        delaiAllonge.close();
    }

    private static String page(String texte) {
        return "<html><head><title>Notes</title></head><body><p>" + texte + "</p></body></html>";
    }

    private static void programmerPage(String chemin) {
        StubServer.programmer(chemin, new Stub(200, page(chemin), Map.of("Content-Type", HTML)));
    }

    private static void retenirPage(String chemin) {
        StubServer.programmer(chemin, Stub.retenue(200, page(chemin), Map.of("Content-Type", HTML)));
    }

    private static UUID ajouterPage(String chemin) {
        return UUID.fromString(Api.enTantQue("alice").contentType(ContentType.JSON)
                .body(Map.of("portee", "PERSONNELLE", "type", "PAGE", "adresse", StubServer.base() + chemin))
                .when().post("/api/v1/veille-web/sources").then().statusCode(201).extract().path("id"));
    }

    private UUID sourceAjoutee(String chemin) {
        programmerPage(chemin);
        return ajouterPage(chemin);
    }

    private static int requetes(String chemin) {
        return StubServer.received(chemin).size();
    }

    /** Place d'analyse tenue par un autre travail, rendue par {@link #liberer()}. */
    private final class PlaceTenue {
        private final CountDownLatch liberation = new CountDownLatch(1);
        private final CompletableFuture<Boolean> travail;

        PlaceTenue() throws InterruptedException {
            CountDownLatch occupee = new CountDownLatch(1);
            travail = CompletableFuture.supplyAsync(() -> places.occuper(() -> {
                occupee.countDown();
                try {
                    return liberation.await(SECONDES_DE_FIN, TimeUnit.SECONDS);
                } catch (InterruptedException interruption) {
                    Thread.currentThread().interrupt();
                    return false;
                }
            }));
            assertTrue(occupee.await(ATTENTE_MAX.toSeconds(), TimeUnit.SECONDS), "la place d'analyse est tenue");
        }

        void liberer() throws Exception {
            liberation.countDown();
            assertTrue(travail.get(SECONDES_DE_FIN, TimeUnit.SECONDS));
        }
    }

    /** La demande n'avance pas pendant {@link #OBSERVATION} : elle attend la place d'analyse tenue. */
    private static void enAttenteDePlace(CompletableFuture<?> demande, String chemin, int requetesAttendues) {
        Awaitility.await().atMost(ATTENTE_MAX).until(() -> requetes(chemin) == requetesAttendues);
        Awaitility.await().during(OBSERVATION).atMost(ATTENTE_MAX).until(() -> !demande.isDone());
    }

    /** WEB-09 : la récupération de la collecte suivante n'attend pas la place, son analyse l'attend. */
    @Test
    void collecteSuivanteRecupereSansPlaceEtNAnalysePasTantQueLaPlaceEstTenue() throws Exception {
        UUID suivante = sourceAjoutee("/suivante");
        int avant = requetes("/suivante");
        PlaceTenue placeTenue = new PlaceTenue();

        CompletableFuture<CollecteWeb.Rapport> enAttente = CompletableFuture.supplyAsync(() -> collecte.collecter(suivante));

        enAttenteDePlace(enAttente, "/suivante", avant + 1);
        placeTenue.liberer();
        assertEquals("ACTIVE", enAttente.get(SECONDES_DE_FIN, TimeUnit.SECONDS).etat());
        assertEquals(avant + 1, requetes("/suivante"));
    }

    @Test
    void ajoutDeSourceNAnalysePasTantQueLaPlaceEstTenue() throws Exception {
        programmerPage("/nouvelle");
        int avant = requetes("/nouvelle");
        PlaceTenue placeTenue = new PlaceTenue();

        CompletableFuture<UUID> ajout = CompletableFuture.supplyAsync(() -> ajouterPage("/nouvelle"));

        enAttenteDePlace(ajout, "/nouvelle", avant + 1);
        assertEquals(0, baseDeTest.count("SELECT count(*) FROM source_web"), "aucune source avant l'analyse du contenu");
        placeTenue.liberer();
        ajout.get(SECONDES_DE_FIN, TimeUnit.SECONDS);
        assertEquals(avant + 1, requetes("/nouvelle"));
    }

    /** La demande qui attend sa place n'est pas doublée : la suivante sur la même source est refusée aussitôt. */
    @Test
    void secondeDemandeDUneSourceEnAttenteDePlaceRefusee() throws Exception {
        UUID attendue = sourceAjoutee("/attendue");
        int avant = requetes("/attendue");
        PlaceTenue placeTenue = new PlaceTenue();
        CompletableFuture<CollecteWeb.Rapport> enAttente = CompletableFuture.supplyAsync(() -> collecte.collecter(attendue));
        enAttenteDePlace(enAttente, "/attendue", avant + 1);

        RegleViolee refus = assertThrows(RegleViolee.class, () -> collecte.collecter(attendue));

        assertEquals("COLLECTE_EN_COURS", refus.code());
        placeTenue.liberer();
        assertEquals("ACTIVE", enAttente.get(SECONDES_DE_FIN, TimeUnit.SECONDS).etat());
        assertEquals(avant + 1, requetes("/attendue"));
        assertEquals("ACTIVE", collecte.collecter(attendue).etat(), "de nouveau collectable");
    }

    @Test
    void sourceSupprimeePendantLAttenteDePlaceIntrouvable() throws Exception {
        UUID supprimee = sourceAjoutee("/supprimee");
        int avant = requetes("/supprimee");
        PlaceTenue placeTenue = new PlaceTenue();
        CompletableFuture<CollecteWeb.Rapport> enAttente = CompletableFuture.supplyAsync(() -> collecte.collecter(supprimee));
        enAttenteDePlace(enAttente, "/supprimee", avant + 1);

        Api.enTantQue("alice").when().delete("/api/v1/veille-web/sources/" + supprimee).then().statusCode(204);
        placeTenue.liberer();

        ExecutionException echec = assertThrows(ExecutionException.class, () -> enAttente.get(SECONDES_DE_FIN, TimeUnit.SECONDS));
        assertInstanceOf(Introuvable.class, echec.getCause());
    }

    private long sourcesReportees(UUID id) {
        return baseDeTest.count(
                "SELECT count(*) FROM source_web WHERE id = ? AND prochaine_collecte_le > now() + interval '50 minutes'", id);
    }

    @Test
    void sourceReporteeAvantDEtreRecuperee() throws Exception {
        UUID id = sourceAjoutee("/reportee");
        EcheanceDesSources.rendreEchue(baseDeTest, id);
        retenirPage("/reportee");
        int avant = requetes("/reportee");

        CompletableFuture<Integer> passage = CompletableFuture.supplyAsync(
                () -> collecterMaintenant().resultats().size());
        Awaitility.await().atMost(ATTENTE_MAX).until(() -> requetes("/reportee") > avant);

        assertEquals(1, sourcesReportees(id), "reportée dès avant la réponse du serveur");
        StubServer.liberer();
        assertEquals(1, passage.get(SECONDES_DE_FIN, TimeUnit.SECONDS));
    }

    /** Sans place dans le délai d'attente après la récupération : 503 à la demande et à l'ajout, rien d'enregistré. */
    @Test
    void demandeSansPlaceRefusee503SansEcriture() throws Exception {
        UUID autre = sourceAjoutee("/refusee");
        EcheanceDesSources.rendreEchue(baseDeTest, autre);
        programmerPage("/jamais");
        long refusAvant = baseDeTest.count("SELECT count(*) FROM refus_acces");
        PlaceTenue placeTenue = new PlaceTenue();

        try (Substitution attente = Substitution.remplacer(places, "attenteMax", Duration.ofMillis(100))) {
            Api.enTantQue("alice").when().post("/api/v1/veille-web/sources/" + autre + "/collectes").then()
                    .statusCode(503).header("Retry-After", "1").body("code", equalTo("ANALYSES_OCCUPEES"));
            Api.enTantQue("alice").contentType(ContentType.JSON)
                    .body(Map.of("portee", "PERSONNELLE", "type", "PAGE", "adresse", StubServer.base() + "/jamais"))
                    .when().post("/api/v1/veille-web/sources").then()
                    .statusCode(503).header("Retry-After", "1").body("code", equalTo("ANALYSES_OCCUPEES"));
        }

        assertEquals(refusAvant, baseDeTest.count("SELECT count(*) FROM refus_acces"), "pas un refus d'accès");
        assertEquals(1, baseDeTest.count("SELECT count(*) FROM source_web"), "aucune source créée par l'ajout refusé");
        assertEquals(0, baseDeTest.count("SELECT count(*) FROM actualite WHERE type = 'CHANGEMENT_PAGE'"));
        assertEquals(1, baseDeTest.count("SELECT count(*) FROM source_web WHERE id = ? AND etat = 'ACTIVE'"
                + " AND prochaine_collecte_le <= now()", autre), "la source refusée garde son échéance");
        placeTenue.liberer();
        assertEquals("ACTIVE", Api.enTantQue("alice").when().post("/api/v1/veille-web/sources/" + autre + "/collectes")
                .then().statusCode(200).extract().path("etat"), "de nouveau collectable");
    }

    /** Collecte planifiée sans place : la source reste échue, son état inchangé, sans erreur retenue. */
    @Test
    void passageSansPlaceLaisseLaSourceEchueSansLaPasserEnErreur() throws Exception {
        UUID remise = sourceAjoutee("/remise");
        EcheanceDesSources.rendreEchue(baseDeTest, remise);
        PlaceTenue placeTenue = new PlaceTenue();

        try (Substitution attente = Substitution.remplacer(places, "attenteMax", Duration.ofMillis(100))) {
            BilanPassage<CollecteWeb.Rapport> bilan = collecterMaintenant();

            assertEquals(List.of(), bilan.resultats());
            bilan.relancerErreurImprevue();
        }

        assertEquals(1, baseDeTest.count("SELECT count(*) FROM source_web WHERE id = ?"
                + " AND etat = 'ACTIVE' AND echecs_consecutifs = 0 AND prochaine_collecte_le <= now()", remise));
        placeTenue.liberer();
        assertEquals(List.of(remise), collecterMaintenant().resultats().stream()
                .map(CollecteWeb.Rapport::sourceId).toList(), "reprise au passage suivant");
    }

    /**
     * Le contenu d'un ajout est lu une seule fois, avant l'insertion de la source : si sa lecture arrêtait le processus,
     * aucune source n'existerait à reprendre au redémarrage. La source créée est reportée d'une fréquence.
     */
    @Test
    void contenuDUnAjoutLuUneSeuleFoisAvantLInsertionDeLaSource() {
        programmerPage("/creee");
        AtomicInteger lectures = new AtomicInteger();
        AtomicInteger sourcesALAnalyse = new AtomicInteger(-1);
        LecteurPage reel = Substitution.reel(lecteurPage);
        LecteurPage doublure = new LecteurPage() {
            @Override
            public Instantane lire(byte[] contenu, String typeContenu, String adresse) {
                lectures.incrementAndGet();
                sourcesALAnalyse.set((int) baseDeTest.count("SELECT count(*) FROM source_web"));
                return reel.lire(contenu, typeContenu, adresse);
            }
        };

        try (Substitution substitution = Substitution.remplacer(collecte, "lecteurPage", doublure)) {
            ajouterPage("/creee");
        }

        assertEquals(1, lectures.get(), "un seul passage de lecture");
        assertEquals(0, sourcesALAnalyse.get(), "aucune source insérée pendant la lecture");
        assertEquals(1, sourcesReportees(baseDeTest.uuid("SELECT id FROM source_web")), "créée reportée d'une fréquence");
        assertEquals(List.of(), collecterMaintenant().resultats());
    }
}
