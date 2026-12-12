package io.argos.signal.web;

import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

import javax.sql.DataSource;

import jakarta.inject.Inject;

import org.awaitility.Awaitility;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import io.argos.commun.ErreurBase;
import io.argos.testsupport.Api;
import io.argos.testsupport.JeuRecherche;
import io.argos.testsupport.JournalCapture;
import io.argos.testsupport.StubServer;
import io.argos.testsupport.StubServer.Stub;
import io.argos.testsupport.TestDb;
import io.quarkus.narayana.jta.QuarkusTransactionException;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.response.ValidatableResponse;

/**
 * Thème attribué automatiquement à une source (WEB-11) : à l'ajout, à la reprise des sources existantes, au démarrage puis à
 * la collecte, et sans jamais remplacer un thème choisi ou retiré à la main.
 */
@QuarkusTest
@QuarkusTestResource(StubServer.class)
class RangementAutomatiqueTest {

    private static final String SOURCES = "/api/v1/veille-web/sources";
    /** Source éditoriale du sujet « Quarkus » au catalogue livré. */
    private static final String ADRESSE_QUARKUS = "https://quarkus.io/feed.xml";

    @Inject
    TestDb baseDeTest;

    @Inject
    JeuRecherche jeu;

    @Inject
    RangementAutomatique rangement;

    @Inject
    RepriseDesThemes reprise;

    @Inject
    SourcesDuCatalogue sourcesDuCatalogue;

    @Inject
    CollecteWeb collecte;

    @Inject
    Clock horloge;

    @Inject
    DataSource dataSource;

    private UUID lina;

    @BeforeEach
    void preparer() {
        baseDeTest.reset();
        StubServer.reset();
        rangement.journaliserLesCollectes();
        lina = Api.compte("lina");
    }

    private static void publier(String chemin, String categorie) {
        StubServer.programmer(chemin, new Stub(200, "<rss version=\"2.0\"><channel><title>Carnet</title>" + categorie
                + "<item><title>Article</title><guid>" + chemin + "</guid></item></channel></rss>",
                Map.of("Content-Type", "application/rss+xml")));
    }

    private static ValidatableResponse ajouter(String chemin, String type) {
        return Api.enTantQue("lina").contentType(ContentType.JSON)
                .body(Map.of("portee", "PERSONNELLE", "type", type, "adresse", StubServer.base() + chemin))
                .when().post(SOURCES).then().statusCode(201);
    }

    private static ValidatableResponse ranger(UUID source, String theme) {
        Map<String, Object> corps = new HashMap<>();
        corps.put("theme", theme);
        return Api.enTantQue("lina").contentType(ContentType.JSON).body(corps).when().patch(SOURCES + "/" + source).then()
                .statusCode(200);
    }

    /** Source existante de l'adresse donnée, à ranger. */
    private UUID existante(String adresse) {
        UUID source = jeu.sourcePersonnelle(lina);
        baseDeTest.exec("UPDATE source_web SET adresse = ? WHERE id = ?", adresse, source);
        return source;
    }

    private String rangementDe(UUID source) {
        return baseDeTest.string("SELECT theme_provenance || ' ' || coalesce(theme, '-') FROM source_web WHERE id = ?", source);
    }

    /** Passage de collecte des seules sources du serveur simulé : aucune requête vers un site réel. */
    private void collecterLesSourcesSimulees() {
        baseDeTest.exec("UPDATE source_web SET prochaine_collecte_le = CASE WHEN starts_with(adresse, ?)"
                + " THEN now() - interval '1 minute' ELSE now() + interval '1 day' END", StubServer.base());
        collecte.collecterSourcesEchues(horloge.instant());
    }

    /** WEB-11-S2 : la catégorie du flux ajouté devient son thème, signalé comme automatique. */
    @Test
    void web11S2CategorieDuFluxAjoute() {
        publier("/ia", "<category> Intelligence\n artificielle </category>");

        ajouter("/ia", "FLUX").body("theme", equalTo("Intelligence artificielle")).body("themeAutomatique", equalTo(true));

        Api.enTantQue("lina").when().get(SOURCES).then().statusCode(200).body("[0].themeAutomatique", equalTo(true));
    }

    /** WEB-11-S3 : une catégorie vide, trop longue ou réservée laisse la source sans thème ; l'ajout réussit. */
    @Test
    void web11S3CategorieRefuseeAjoutReussi() {
        for (String categorie : List.of("", "x".repeat(NomsDeTheme.LONGUEUR_MAX + 1), "Emploi", "Sans thème")) {
            String chemin = "/refusee-" + categorie.length();
            publier(chemin, "<category>" + categorie + "</category>");
            ajouter(chemin, "FLUX").body("theme", nullValue()).body("themeAutomatique", equalTo(false))
                    .body("etat", equalTo("ACTIVE"));
        }
        assertEquals(4, baseDeTest.count("SELECT count(*) FROM source_web WHERE theme_provenance = 'AUTOMATIQUE'"));
    }

    /** Une page surveillée n'a pas de catégorie : elle est ajoutée sans thème et n'est plus à ranger. */
    @Test
    void pageAjouteeSansTheme() {
        StubServer.programmer("/page", new Stub(200, "<html><head><title>Notes</title></head><body><p>v1</p></body></html>",
                Map.of("Content-Type", "text/html; charset=utf-8")));
        UUID source = UUID.fromString(ajouter("/page", "PAGE").body("theme", nullValue()).extract().path("id"));
        assertEquals("AUTOMATIQUE -", rangementDe(source));
    }

    /** WEB-11 : la règle ne s'applique qu'une fois ; une catégorie changée ensuite par le flux ne change pas le thème. */
    @Test
    void categorieChangeeParLeFluxSansEffetApresLAjout() {
        publier("/change", "<category>IA</category>");
        UUID source = UUID.fromString(ajouter("/change", "FLUX").extract().path("id"));
        publier("/change", "<category>Cloud</category>");

        collecterLesSourcesSimulees();

        assertEquals("AUTOMATIQUE IA", rangementDe(source));
    }

    /** WEB-11-S1 : la reprise range la source d'un sujet sous son libellé, signalé comme automatique, sans requête. */
    @Test
    void web11S1RepriseDUneSourceDeSujet() {
        UUID source = existante(ADRESSE_QUARKUS);
        UUID autre = existante("https://flux.test/autre");
        UUID page = existante("https://flux.test/page");
        baseDeTest.exec("UPDATE source_web SET type = 'PAGE' WHERE id = ?", page);

        assertEquals(new RangementAutomatique.Bilan(1, 1, 1), rangement.reprendre());

        assertEquals("AUTOMATIQUE Quarkus", rangementDe(source));
        assertEquals("AUTOMATIQUE -", rangementDe(page));
        assertEquals("A_RANGER -", rangementDe(autre), "sa catégorie sera lue à sa collecte suivante");
        assertEquals(new RangementAutomatique.Bilan(0, 0, 1), rangement.reprendre(), "reprise rejouée sans effet");
        Api.enTantQue("lina").when().get(SOURCES).then().statusCode(200)
                .body("find { it.id == '" + source + "' }.themeAutomatique", equalTo(true));
    }

    /** WEB-11-S2, WEB-11-S3 : une source existante reçoit la catégorie de son flux à sa collecte suivante, ou aucun thème. */
    @Test
    void sourceExistanteRangeeASaCollecteSuivante() {
        publier("/existante", "<category>IA</category>");
        publier("/sans", "");
        UUID rangee = existante(StubServer.base() + "/existante");
        UUID sansCategorie = existante(StubServer.base() + "/sans");
        try (JournalCapture journal = JournalCapture.demarrer()) {
            collecterLesSourcesSimulees();

            assertTrue(journal.contient("rangement automatique à la collecte : 1 source(s) rangée(s), 1 laissée(s) sans thème"),
                    journal.texte());
        }
        assertEquals("AUTOMATIQUE IA", rangementDe(rangee));
        assertEquals("AUTOMATIQUE -", rangementDe(sansCategorie));
    }

    /** Une collecte en échec laisse la source à ranger : la règle s'applique à la première collecte réussie. */
    @Test
    void collecteEnEchecLaisseLaSourceARanger() {
        StubServer.programmer("/panne", Stub.status(500));
        UUID source = existante(StubServer.base() + "/panne");
        collecterLesSourcesSimulees();
        assertEquals("A_RANGER -", rangementDe(source));

        publier("/panne", "<category>IA</category>");
        collecterLesSourcesSimulees();
        assertEquals("AUTOMATIQUE IA", rangementDe(source));
    }

    /** WEB-11-S4 : un thème retiré ou choisi à la main n'est remplacé ni par la reprise rejouée, ni par une collecte. */
    @Test
    void web11S4ChoixManuelConserve() {
        UUID editoriale = existante(ADRESSE_QUARKUS);
        publier("/retiree", "<category>IA</category>");
        publier("/choisie", "<category>IA</category>");
        UUID retiree = existante(StubServer.base() + "/retiree");
        UUID choisie = existante(StubServer.base() + "/choisie");
        ranger(editoriale, null);
        ranger(retiree, null).body("theme", nullValue()).body("themeAutomatique", equalTo(false));
        ranger(choisie, "Cloud").body("themeAutomatique", equalTo(false));

        assertEquals(new RangementAutomatique.Bilan(0, 0, 0), rangement.reprendre());
        collecterLesSourcesSimulees();

        assertEquals("CHOISI -", rangementDe(editoriale));
        assertEquals("CHOISI -", rangementDe(retiree));
        assertEquals("CHOISI Cloud", rangementDe(choisie));
        assertEquals(2, baseDeTest.count("SELECT count(*) FROM source_web WHERE dernier_succes_le IS NOT NULL"),
                "les deux sources simulées ont été collectées");
    }

    /** WEB-11-S4 : un retrait manuel en cours de validation l'emporte sur la règle, qui attend le verrou de la source. */
    @Test
    void retraitManuelConcurrentConserve() throws Exception {
        UUID source = existante(ADRESSE_QUARKUS);
        ExecutorService executeur = Executors.newSingleThreadExecutor();
        try (Connection manuelle = dataSource.getConnection();
                PreparedStatement retrait = manuelle.prepareStatement(
                        "UPDATE source_web SET theme = NULL, theme_provenance = 'CHOISI' WHERE id = ?")) {
            manuelle.setAutoCommit(false);
            retrait.setObject(1, source);
            retrait.executeUpdate();

            Future<RangementAutomatique.Bilan> bilan = executeur.submit(() -> rangement.reprendre());
            Awaitility.await("reprise en attente du verrou de la source").atMost(Duration.ofSeconds(10))
                    .until(() -> baseDeTest.count("SELECT count(*) FROM pg_locks WHERE NOT granted"), enAttente -> enAttente >= 1);
            manuelle.commit();

            assertEquals(new RangementAutomatique.Bilan(0, 0, 0), bilan.get(10, TimeUnit.SECONDS));
        } finally {
            executeur.shutdownNow();
        }
        assertEquals("CHOISI -", rangementDe(source));
    }

    /** Un thème écrit sans provenance (version antérieure du serveur) est tenu pour choisi. */
    @Test
    void themeSansProvenanceConserve() {
        UUID source = existante(ADRESSE_QUARKUS);
        baseDeTest.exec("UPDATE source_web SET theme = 'JVM' WHERE id = ?", source);

        rangement.reprendre();

        assertEquals("JVM", baseDeTest.string("SELECT theme FROM source_web WHERE id = ?", source));
        Api.enTantQue("lina").when().get(SOURCES).then().statusCode(200).body("[0].themeAutomatique", equalTo(false));
    }

    /** WEB-11-S5 : une source rangée automatiquement et corrigée par son propriétaire relève du thème choisi. */
    @Test
    void web11S5Correction() {
        UUID source = existante(ADRESSE_QUARKUS);
        rangement.reprendre();

        ranger(source, "JVM").body("theme", equalTo("JVM")).body("themeAutomatique", equalTo(false));

        assertEquals("CHOISI JVM", rangementDe(source));
    }

    /** WEB-11-S1, SUJ-12 : une source éditoriale du catalogue prend le libellé de son premier sujet et suit ses sujets. */
    @Test
    void sourceDuCatalogueRangeeSousSonSujet() {
        synchroniser(List.of("python", "kotlin"));
        assertEquals("AUTOMATIQUE Kotlin", themeDuCatalogue());

        synchroniser(List.of("python"));
        assertEquals("AUTOMATIQUE Python", themeDuCatalogue());
    }

    private void synchroniser(List<String> sujets) {
        sourcesDuCatalogue.synchroniser(List.of(new SourcesDuCatalogue.Declaration("flux-du-sujet", "Éditeur, CC BY 4.0",
                "https://flux.test/sujet.xml", sujets)));
    }

    private String themeDuCatalogue() {
        return rangementDe(baseDeTest.uuid("SELECT id FROM source_web WHERE cle_catalogue = 'flux-du-sujet'"));
    }

    /** Le journal de la reprise ne porte que des nombres : ni libellé, ni adresse d'une source personnelle. */
    @Test
    void journalDeLaRepriseSansNomDeSource() {
        UUID source = existante(ADRESSE_QUARKUS);
        baseDeTest.exec("UPDATE source_web SET libelle = 'Carnet intime de Lina' WHERE id = ?", source);
        try (JournalCapture journal = JournalCapture.demarrer()) {
            reprise.auDemarrage(null);

            assertTrue(journal.contient("rangement automatique des sources : 1 rangée(s) par sujet, 0 page(s) sans thème,"
                    + " 0 flux en attente"), journal.texte());
            assertFalse(journal.contient("Lina"), journal.texte());
            assertFalse(journal.contient(ADRESSE_QUARKUS), journal.texte());
            assertFalse(journal.contient(source.toString()), journal.texte());
        }
    }

    /** Une base indisponible, pendant la reprise ou à sa validation, ne bloque pas le démarrage. */
    @ParameterizedTest
    @MethodSource("pannesDeLaBase")
    void baseIndisponibleNeBloquePasLeDemarrage(RuntimeException panne) {
        RepriseDesThemes enPanne = new RepriseDesThemes();
        enPanne.rangement = new RangementAutomatique() {
            @Override
            Bilan reprendre() {
                throw panne;
            }
        };
        assertDoesNotThrow(() -> enPanne.auDemarrage(null));
    }

    static Stream<RuntimeException> pannesDeLaBase() {
        SQLException cause = new SQLException("connexion refusée");
        return Stream.of(new ErreurBase("Accès à la base impossible", cause), new QuarkusTransactionException(cause));
    }
}
