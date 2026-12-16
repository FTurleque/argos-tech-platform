package io.argos.signal.web;

import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.startsWith;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import jakarta.inject.Inject;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.argos.ingestion.web.RecuperateurWeb;
import io.argos.observabilite.BilanPassage;
import io.argos.signal.analyse.PlacesAnalyse;
import io.argos.testsupport.Api;
import io.argos.testsupport.EnParallele;
import io.argos.testsupport.JournalCapture;
import io.argos.testsupport.StubServer;
import io.argos.testsupport.StubServer.Stub;
import io.argos.testsupport.Substitution;
import io.argos.testsupport.TestDb;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.response.ValidatableResponse;

/**
 * WEB-12 : au plus trois contenus web tenus en mémoire, tous comptes et passages confondus. Trois collectes à la demande
 * de sources lentes tiennent les trois contenus pendant la récupération ; une quatrième récupération n'est pas
 * commencée, sans requête vers l'adresse ni modification de la source. Le contenu est rendu quelle que soit l'issue de
 * sa collecte.
 */
@QuarkusTest
@QuarkusTestResource(StubServer.class)
class ContenusEnMemoireVeilleWebTest {

    private static final Duration ATTENTE_MAX = Duration.ofSeconds(5);
    private static final int SECONDES_DE_FIN = 15;
    /** Délai de récupération laissant une réponse retenue en attente pendant toute la durée d'un test. */
    private static final Duration DELAI_RECUPERATION = Duration.ofSeconds(30);
    private static final Duration ATTENTE_DE_PLACE = Duration.ofMillis(200);
    /** Taille maximale réduite le temps d'une collecte, pour qu'une page ordinaire soit trop volumineuse. */
    private static final long TAILLE_REDUITE = 16;
    private static final String HTML = "text/html; charset=utf-8";
    private static final List<String> COMPTES_LENTS = List.of("alice", "bob", "carla");
    private static final String ETAT_SOURCE = "SELECT etat || '|' || echecs_consecutifs || '|' || coalesce(derniere_erreur, '')"
            + " || '|' || prochaine_collecte_le || '|' || coalesce(derniere_collecte_le::text, '') FROM source_web WHERE id = ?";

    @Inject
    TestDb baseDeTest;

    @Inject
    CollecteWeb collecte;

    @Inject
    Clock horlogeDuServeur;

    @Inject
    PlacesAnalyse places;

    @Inject
    RecuperateurWeb recuperateur;

    private Substitution delaiAllonge;
    private final List<CompletableFuture<Integer>> collectesLentes = new ArrayList<>();

    @BeforeEach
    void preparer() {
        baseDeTest.reset();
        List.of("bob", "carla", "dave", "erin").forEach(Api::assurerCompte);
        delaiAllonge = Substitution.remplacer(recuperateur, "delai", DELAI_RECUPERATION);
    }

    @AfterEach
    void retablir() throws Exception {
        StubServer.liberer();
        try {
            for (CompletableFuture<Integer> lente : collectesLentes) {
                assertEquals(200, lente.get(SECONDES_DE_FIN, TimeUnit.SECONDS), "collecte lente terminée une fois libérée");
            }
        } finally {
            collectesLentes.clear();
            delaiAllonge.close();
        }
    }

    private BilanPassage<CollecteWeb.Rapport> collecterMaintenant() {
        return collecte.collecterSourcesEchues(horlogeDuServeur.instant());
    }

    private static String page(String texte) {
        return "<html><head><title>Notes</title></head><body><p>" + texte + "</p></body></html>";
    }

    private static void servir(String chemin) {
        StubServer.programmer(chemin, new Stub(200, page(chemin), Map.of("Content-Type", HTML)));
    }

    private static UUID ajouterPage(String utilisateur, String chemin) {
        return UUID.fromString(ajout(utilisateur, chemin).statusCode(201).extract().path("id"));
    }

    /** Ajout par {@code utilisateur} d'une page servie sans délai, dont la réponse est rendue sans contrôle. */
    private static ValidatableResponse ajout(String utilisateur, String chemin) {
        servir(chemin);
        return Api.enTantQue(utilisateur).contentType(ContentType.JSON)
                .body(Map.of("portee", "PERSONNELLE", "type", "PAGE", "adresse", StubServer.base() + chemin))
                .when().post("/api/v1/veille-web/sources").then();
    }

    private static int requetes(String chemin) {
        return StubServer.received(chemin).size();
    }

    private long sources() {
        return baseDeTest.count("SELECT count(*) FROM source_web");
    }

    private String etat(UUID source) {
        return baseDeTest.string(ETAT_SOURCE, source);
    }

    /**
     * Les {@code nombre} premiers comptes de {@link #COMPTES_LENTS} ajoutent chacun une source puis en demandent la
     * collecte, dont la réponse est retenue : chacune tient un contenu jusqu'à la libération du serveur simulé.
     */
    private void lancerCollectesLentes(int nombre) {
        List<UUID> lentes = new ArrayList<>();
        for (String compte : COMPTES_LENTS.subList(0, nombre)) {
            lentes.add(ajouterPage(compte, "/lente-" + compte));
        }
        for (int rang = 0; rang < nombre; rang++) {
            String compte = COMPTES_LENTS.get(rang);
            String chemin = "/lente-" + compte;
            StubServer.programmer(chemin, Stub.retenue(200, page(chemin), Map.of("Content-Type", HTML)));
            int avant = requetes(chemin);
            UUID source = lentes.get(rang);
            CompletableFuture<Integer> statut = EnParallele.lancer(() -> Api.enTantQue(compte).when()
                    .post("/api/v1/veille-web/sources/" + source + "/collectes").then().extract().statusCode());
            EnParallele.attendre(statut, ATTENTE_MAX, () -> requetes(chemin) > avant);
            collectesLentes.add(statut);
        }
    }

    /** WEB-12-S1 : un quatrième compte ajoute une source pendant trois récupérations lentes. */
    @Test
    void ajoutRefuseAuDelaDeTroisContenusSansRequeteNiSource() {
        servir("/jamais");
        lancerCollectesLentes(3);
        long sourcesAvant = sources();

        ajout("dave", "/jamais").statusCode(503).body("code", equalTo("ANALYSES_OCCUPEES"))
                .header("Retry-After", notNullValue());

        assertEquals(0, requetes("/jamais"), "aucune requête vers l'adresse");
        assertEquals(sourcesAvant, sources(), "aucune source créée");
    }

    /** WEB-12-S2 : la collecte à la demande d'un autre compte est refusée, sa source inchangée. */
    @Test
    void collecteALaDemandeRefuseeSansToucherLaSource() {
        UUID deDave = ajouterPage("dave", "/de-dave");
        int requetesAvant = requetes("/de-dave");
        String etatAvant = etat(deDave);
        lancerCollectesLentes(3);

        Api.enTantQue("dave").when().post("/api/v1/veille-web/sources/" + deDave + "/collectes").then()
                .statusCode(503).body("code", equalTo("ANALYSES_OCCUPEES")).header("Retry-After", notNullValue());

        assertEquals(requetesAvant, requetes("/de-dave"), "aucune requête vers l'adresse");
        assertEquals(etatAvant, etat(deDave), "état et prochaine collecte inchangés");
    }

    /**
     * WEB-12-S3 : le passage planifié ne récupère aucune source échue, les laisse échues sans échec, s'arrête au premier
     * refus, puis le passage suivant les collecte.
     */
    @Test
    void passagePlanifieLaisseLesSourcesEchuesPuisLesCollecteAuSuivant() throws Exception {
        UUID premiere = ajouterPage("erin", "/echue-1");
        UUID seconde = ajouterPage("erin", "/echue-2");
        EcheanceDesSources.rendreEchue(baseDeTest, premiere);
        EcheanceDesSources.rendreEchue(baseDeTest, seconde);
        String premiereAvant = etat(premiere);
        String secondeAvant = etat(seconde);
        int requetesAvant = requetes("/echue-");
        lancerCollectesLentes(3);

        try (JournalCapture journal = JournalCapture.demarrer()) {
            assertEquals(List.of(), collecterMaintenant().resultats());

            assertTrue(journal.contient("passage de collecte web arrêté faute de contenu web libre"), "passage arrêté");
        }
        assertEquals(requetesAvant, requetes("/echue-"), "aucune source récupérée");
        assertEquals(premiereAvant, etat(premiere), "source laissée échue, état inchangé");
        assertEquals(secondeAvant, etat(seconde), "source laissée échue, état inchangé");

        StubServer.liberer();
        for (CompletableFuture<Integer> lente : collectesLentes) {
            assertEquals(200, lente.get(SECONDES_DE_FIN, TimeUnit.SECONDS));
        }
        List<CollecteWeb.Rapport> rapports = collecterMaintenant().resultats();
        assertEquals(List.of("ACTIVE", "ACTIVE"), rapports.stream().map(CollecteWeb.Rapport::etat).toList());
    }

    /** WEB-12-S4 : un contenu lu avec succès est rendu. */
    @Test
    void contenuRenduApresUnSucces() {
        lancerCollectesLentes(2);
        UUID deDave = ajouterPage("dave", "/de-dave");

        Api.enTantQue("dave").when().post("/api/v1/veille-web/sources/" + deDave + "/collectes").then().statusCode(200)
                .body("etat", equalTo("ACTIVE"));

        ajout("erin", "/apres-succes").statusCode(201);
    }

    /** WEB-12-S4 : un contenu refusé comme trop volumineux est rendu. */
    @Test
    void contenuRenduApresUnRefusDeRecuperation() {
        lancerCollectesLentes(2);
        UUID deDave = ajouterPage("dave", "/de-dave");

        try (Substitution tailleReduite = Substitution.remplacer(recuperateur, "tailleMax", TAILLE_REDUITE)) {
            Api.enTantQue("dave").when().post("/api/v1/veille-web/sources/" + deDave + "/collectes").then().statusCode(200)
                    .body("etat", equalTo("EN_ERREUR")).body("erreur", startsWith("CONTENU_TROP_VOLUMINEUX"));
        }

        ajout("erin", "/apres-refus").statusCode(201);
    }

    /** WEB-12-S4 : un contenu sans place d'analyse dans le délai d'attente est rendu. */
    @Test
    void contenuRenduApresUneAttenteDePlaceDepassee() throws Exception {
        lancerCollectesLentes(2);
        UUID deDave = ajouterPage("dave", "/de-dave");
        CountDownLatch placePrise = new CountDownLatch(1);
        CountDownLatch rendrePlace = new CountDownLatch(1);
        CompletableFuture<Boolean> occupant = EnParallele.lancer(() -> places.occuper(() -> {
            placePrise.countDown();
            try {
                return rendrePlace.await(SECONDES_DE_FIN, TimeUnit.SECONDS);
            } catch (InterruptedException interruption) {
                Thread.currentThread().interrupt();
                return false;
            }
        }));
        try (Substitution attenteCourte = Substitution.remplacer(places, "attenteMax", ATTENTE_DE_PLACE)) {
            assertTrue(placePrise.await(SECONDES_DE_FIN, TimeUnit.SECONDS));

            Api.enTantQue("dave").when().post("/api/v1/veille-web/sources/" + deDave + "/collectes").then()
                    .statusCode(503).body("code", equalTo("ANALYSES_OCCUPEES"));
        } finally {
            rendrePlace.countDown();
        }
        assertTrue(occupant.get(SECONDES_DE_FIN, TimeUnit.SECONDS));

        ajout("erin", "/apres-attente").statusCode(201);
    }

    /** WEB-12-S6 : deux récupérations lentes n'empêchent pas un troisième compte d'ajouter une source. */
    @Test
    void deuxRecuperationsLentesNEmpechentPasUnTroisiemeAjout() {
        lancerCollectesLentes(2);

        UUID creee = UUID.fromString(ajout("dave", "/troisieme").statusCode(201).body("etat", equalTo("ACTIVE"))
                .extract().path("id"));

        assertEquals(1, baseDeTest.count("SELECT count(*) FROM source_web WHERE id = ?", creee));
        assertFalse(collectesLentes.stream().anyMatch(CompletableFuture::isDone), "récupérations lentes toujours en cours");
    }
}
