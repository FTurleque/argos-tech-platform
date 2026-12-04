package io.argos.signal.web;

import static org.hamcrest.Matchers.equalTo;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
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
 * R-19 : une seule récupération et analyse de contenu web à la fois, et une source reportée avant d'être collectée,
 * pour qu'un contenu qui arrête le processus ne soit pas repris au redémarrage.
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

    /** Collecte à la demande de {@code id}, bloquée sur la réponse du serveur : elle tient la place d'analyse. */
    private CompletableFuture<CollecteWeb.Rapport> collecteBloquee(UUID id, String chemin) {
        retenirPage(chemin);
        int avant = requetes(chemin);
        CompletableFuture<CollecteWeb.Rapport> bloquee = CompletableFuture.supplyAsync(() -> collecte.collecter(id));
        Awaitility.await().atMost(ATTENTE_MAX).until(() -> requetes(chemin) > avant);
        return bloquee;
    }

    private static void aucuneNouvelleRequete(String chemin, int attendues) {
        Awaitility.await().during(OBSERVATION).atMost(ATTENTE_MAX).until(() -> requetes(chemin) == attendues);
    }

    @Test
    void collecteSuivanteNonCommenceeTantQueLaPremiereAnalyseNEstPasFinie() throws Exception {
        UUID premiere = sourceAjoutee("/premiere");
        UUID suivante = sourceAjoutee("/suivante");
        int avant = requetes("/suivante");
        CompletableFuture<CollecteWeb.Rapport> bloquee = collecteBloquee(premiere, "/premiere");

        CompletableFuture<CollecteWeb.Rapport> enAttente = CompletableFuture.supplyAsync(() -> collecte.collecter(suivante));

        aucuneNouvelleRequete("/suivante", avant);
        StubServer.liberer();
        assertEquals("ACTIVE", bloquee.get(SECONDES_DE_FIN, TimeUnit.SECONDS).etat());
        assertEquals("ACTIVE", enAttente.get(SECONDES_DE_FIN, TimeUnit.SECONDS).etat());
        assertEquals(avant + 1, requetes("/suivante"));
    }

    @Test
    void ajoutDeSourceNonCommenceTantQuUneAnalyseNEstPasFinie() throws Exception {
        UUID premiere = sourceAjoutee("/occupee");
        programmerPage("/nouvelle");
        int avant = requetes("/nouvelle");
        CompletableFuture<CollecteWeb.Rapport> bloquee = collecteBloquee(premiere, "/occupee");

        CompletableFuture<UUID> ajout = CompletableFuture.supplyAsync(() -> ajouterPage("/nouvelle"));

        aucuneNouvelleRequete("/nouvelle", avant);
        StubServer.liberer();
        bloquee.get(SECONDES_DE_FIN, TimeUnit.SECONDS);
        ajout.get(SECONDES_DE_FIN, TimeUnit.SECONDS);
        assertEquals(avant + 1, requetes("/nouvelle"));
    }

    /** La demande qui attend sa place n'est pas doublée : la suivante sur la même source est refusée aussitôt. */
    @Test
    void secondeDemandeDUneSourceEnAttenteDePlaceRefusee() throws Exception {
        UUID premiere = sourceAjoutee("/devant");
        UUID attendue = sourceAjoutee("/attendue");
        int avant = requetes("/attendue");
        CompletableFuture<CollecteWeb.Rapport> bloquee = collecteBloquee(premiere, "/devant");
        CompletableFuture<CollecteWeb.Rapport> enAttente = CompletableFuture.supplyAsync(() -> collecte.collecter(attendue));
        aucuneNouvelleRequete("/attendue", avant);

        RegleViolee refus = assertThrows(RegleViolee.class, () -> collecte.collecter(attendue));

        assertEquals("COLLECTE_EN_COURS", refus.code());
        StubServer.liberer();
        bloquee.get(SECONDES_DE_FIN, TimeUnit.SECONDS);
        assertEquals("ACTIVE", enAttente.get(SECONDES_DE_FIN, TimeUnit.SECONDS).etat());
        assertEquals(avant + 1, requetes("/attendue"));
        assertEquals("ACTIVE", collecte.collecter(attendue).etat(), "de nouveau collectable");
    }

    @Test
    void sourceSupprimeePendantLAttenteDePlaceIntrouvable() throws Exception {
        UUID premiere = sourceAjoutee("/en-tete");
        UUID supprimee = sourceAjoutee("/supprimee");
        int avant = requetes("/supprimee");
        CompletableFuture<CollecteWeb.Rapport> bloquee = collecteBloquee(premiere, "/en-tete");
        CompletableFuture<CollecteWeb.Rapport> enAttente = CompletableFuture.supplyAsync(() -> collecte.collecter(supprimee));
        aucuneNouvelleRequete("/supprimee", avant);

        Api.enTantQue("alice").when().delete("/api/v1/veille-web/sources/" + supprimee).then().statusCode(204);
        StubServer.liberer();
        bloquee.get(SECONDES_DE_FIN, TimeUnit.SECONDS);

        ExecutionException echec = assertThrows(ExecutionException.class, () -> enAttente.get(SECONDES_DE_FIN, TimeUnit.SECONDS));
        assertInstanceOf(Introuvable.class, echec.getCause());
        assertEquals(avant, requetes("/supprimee"));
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
                () -> collecte.collecterSourcesEchues().resultats().size());
        Awaitility.await().atMost(ATTENTE_MAX).until(() -> requetes("/reportee") > avant);

        assertEquals(1, sourcesReportees(id), "reportée dès avant la réponse du serveur");
        StubServer.liberer();
        assertEquals(1, passage.get(SECONDES_DE_FIN, TimeUnit.SECONDS));
    }

    /** Sans place dans le délai d'attente : 503 à la demande et à l'ajout, aucune requête émise. */
    @Test
    void demandeSansPlaceRefusee503SansRequete() throws Exception {
        UUID premiere = sourceAjoutee("/tenue");
        UUID autre = sourceAjoutee("/refusee");
        programmerPage("/jamais");
        int avant = requetes("/refusee");
        long refusAvant = baseDeTest.count("SELECT count(*) FROM refus_acces");
        CompletableFuture<CollecteWeb.Rapport> bloquee = collecteBloquee(premiere, "/tenue");

        try (Substitution attente = Substitution.remplacer(places, "attenteMax", Duration.ofMillis(100))) {
            Api.enTantQue("alice").when().post("/api/v1/veille-web/sources/" + autre + "/collectes").then()
                    .statusCode(503).header("Retry-After", "1").body("code", equalTo("ANALYSES_OCCUPEES"));
            Api.enTantQue("alice").contentType(ContentType.JSON)
                    .body(Map.of("portee", "PERSONNELLE", "type", "PAGE", "adresse", StubServer.base() + "/jamais"))
                    .when().post("/api/v1/veille-web/sources").then()
                    .statusCode(503).header("Retry-After", "1").body("code", equalTo("ANALYSES_OCCUPEES"));
        }

        assertEquals(avant, requetes("/refusee"));
        assertEquals(0, requetes("/jamais"));
        assertEquals(refusAvant, baseDeTest.count("SELECT count(*) FROM refus_acces"), "pas un refus d'accès");
        assertEquals(2, baseDeTest.count("SELECT count(*) FROM source_web"));
        StubServer.liberer();
        bloquee.get(SECONDES_DE_FIN, TimeUnit.SECONDS);
    }

    /** Collecte planifiée sans place : la source reste échue, son état inchangé, sans erreur retenue. */
    @Test
    void passageSansPlaceLaisseLaSourceEchueSansLaPasserEnErreur() throws Exception {
        UUID premiere = sourceAjoutee("/longue");
        UUID remise = sourceAjoutee("/remise");
        CompletableFuture<CollecteWeb.Rapport> bloquee = collecteBloquee(premiere, "/longue");
        EcheanceDesSources.rendreEchue(baseDeTest, remise);

        try (Substitution attente = Substitution.remplacer(places, "attenteMax", Duration.ofMillis(100))) {
            BilanPassage<CollecteWeb.Rapport> bilan = collecte.collecterSourcesEchues();

            assertEquals(List.of(), bilan.resultats());
            bilan.relancerErreurImprevue();
        }

        assertEquals(1, baseDeTest.count("SELECT count(*) FROM source_web WHERE id = ?"
                + " AND etat = 'ACTIVE' AND echecs_consecutifs = 0 AND prochaine_collecte_le <= now()", remise));
        StubServer.liberer();
        bloquee.get(SECONDES_DE_FIN, TimeUnit.SECONDS);
        assertEquals(List.of(remise), collecte.collecterSourcesEchues().resultats().stream()
                .map(CollecteWeb.Rapport::sourceId).toList(), "reprise au passage suivant");
    }

    @Test
    void sourceReporteeAvantLAnalyseDeSaPremiereCollecte() {
        programmerPage("/creee");
        AtomicInteger reporteesALAnalyse = new AtomicInteger(-1);
        LecteurPage reel = Substitution.reel(lecteurPage);
        LecteurPage doublure = new LecteurPage() {
            @Override
            public Instantane lire(byte[] contenu, String typeContenu, String adresse) {
                reporteesALAnalyse.set((int) baseDeTest.count(
                        "SELECT count(*) FROM source_web WHERE prochaine_collecte_le > now() + interval '50 minutes'"));
                return reel.lire(contenu, typeContenu, adresse);
            }
        };

        try (Substitution substitution = Substitution.remplacer(collecte, "lecteurPage", doublure)) {
            ajouterPage("/creee");
        }

        assertEquals(1, reporteesALAnalyse.get(), "reportée avant l'analyse de la première collecte");
        assertEquals(List.of(), collecte.collecterSourcesEchues().resultats());
    }
}
