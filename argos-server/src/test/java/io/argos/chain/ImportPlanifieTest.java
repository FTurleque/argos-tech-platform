package io.argos.chain;

import static io.restassured.RestAssured.given;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

import javax.sql.DataSource;

import jakarta.inject.Inject;

import org.awaitility.Awaitility;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import io.argos.inventory.ImportPlanifie;
import io.argos.inventory.InventoryService;
import io.argos.inventory.ProjectDirectory;
import io.argos.inventory.StatutImport;
import io.argos.scm.RepositoryRef;
import io.argos.testsupport.Api;
import io.argos.testsupport.EnParallele;
import io.argos.testsupport.Fixtures;
import io.argos.testsupport.HorlogeReglable;
import io.argos.testsupport.StubServer;
import io.argos.testsupport.StubServer.Stub;
import io.argos.testsupport.TestDb;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusMock;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.QuarkusTestProfile;
import io.quarkus.test.junit.TestProfile;
import io.restassured.path.json.JsonPath;

/**
 * Import planifié des inventaires (changement automatiser-chaine-veille, tâche 2.3 ; INV-07, INV-08 ; décision J3 du
 * porteur du projet, 2026-11-19). Les forges sont simulées par le serveur HTTP local avec les réponses enregistrées
 * de {@code fixtures/scm/enregistrees/} (SBOM GitHub du dépôt public CycloneDX/cyclonedx-node-npm) et l'artefact
 * GitLab composé de {@code fixtures/scm/gitlab/} (voir {@code fixtures/NOTICE}) ; l'erreur 503 est composée. Les
 * jetons des forges valent les valeurs fictives de la configuration de test, transmises aux forges simulées :
 * aucun accès à Internet. La tâche planifiée est appelée avec un instant donné (ARCH-0053).
 */
@QuarkusTest
@QuarkusTestResource(StubServer.class)
@TestProfile(ImportPlanifieTest.JetonsFictifs.class)
class ImportPlanifieTest {

    /** Imports manuels de l'inventaire (INV-13), seules opérations d'écriture sous /inventory. */
    private static final List<String> IMPORTS_MANUELS = List.of("/sbom", "/manifests", "/refresh");

    /** Jetons fictifs des forges, pour vérifier qu'ils n'apparaissent dans aucun motif d'échec, et propriétaires admis. */
    public static class JetonsFictifs implements QuarkusTestProfile {
        @Override
        public Map<String, String> getConfigOverrides() {
            return Map.of("argos.scm.gitlab.token", "jeton-fictif-gitlab-argos",
                    "argos.scm.github.token", "jeton-fictif-github-argos",
                    "argos.scm.gitlab.proprietaires-admis", "gitlab-org",
                    "argos.scm.github.proprietaires-admis", "CycloneDX");
        }
    }

    private static final RepositoryRef GITLAB = new RepositoryRef("GITLAB", "gitlab-org/security-products/tests/js-npm",
            "master", "gemnasium-dependency_scanning", "gl-sbom-npm-npm.cdx.json");
    private static final String GITLAB_SBOM = "/gitlab/api/v4/projects/gitlab-org%2Fsecurity-products%2Ftests%2Fjs-npm"
            + "/jobs/artifacts/master/raw/gl-sbom-npm-npm.cdx.json?job=gemnasium-dependency_scanning";
    private static final RepositoryRef GITHUB = new RepositoryRef("GITHUB", "CycloneDX/cyclonedx-node-npm", "main", null,
            "demo/dev-dependencies/example-results/flat/bom.1.6.json");
    private static final String GITHUB_SBOM = "/github/repos/CycloneDX/cyclonedx-node-npm"
            + "/contents/demo/dev-dependencies/example-results/flat/bom.1.6.json?ref=main";

    private static final String GITLAB_PAQUET = "/gitlab/api/v4/projects/gitlab-org%2Fsecurity-products%2Ftests%2Fjs-npm"
            + "/repository/files/package.json/raw?ref=master";
    private static final String PAQUET_JSON = "{\"dependencies\": {\"lodash\": \"4.17.21\"}}";

    @Inject
    TestDb baseDeTest;

    @Inject
    DataSource dataSource;

    @Inject
    ProjectDirectory projects;

    @Inject
    InventoryService inventories;

    @Inject
    ImportPlanifie importPlanifie;

    private UUID espace;

    @BeforeEach
    void reset() {
        baseDeTest.reset();
        espace = Api.nouvelEspace("alice", "Équipe A");
    }

    private static void servirForgesNominales() {
        StubServer.programmer(GITLAB_SBOM, new Stub(200, Fixtures.resource("scm/gitlab/gl-sbom-npm-npm.cdx.json"),
                Map.of("Content-Type", "application/json")));
        StubServer.programmer(GITHUB_SBOM, Fixtures.reponseEnregistree("scm/enregistrees/github/200-sbom-cyclonedx.http"));
    }

    private long composants(UUID projet) {
        return baseDeTest.count("SELECT count(*) FROM component WHERE project_id = ?", projet);
    }

    @Test
    void inv07S1PassageQuotidien() {
        UUID web = projects.create(espace, "web", GITLAB, List.of("package.json"));
        UUID outil = projects.create(espace, "outil", GITHUB, List.of("package.json"));
        servirForgesNominales();

        ImportPlanifie.Bilan bilan = importPlanifie.importer(Instant.parse("2026-11-20T02:00:00Z"));

        assertEquals(2, bilan.projets());
        assertEquals(2, bilan.importes());
        assertEquals(0, bilan.erreurs());
        JsonPath gitlab = Api.enTantQue("alice").when().get("/api/v1/projects/" + web + "/inventory/summary")
                .then().statusCode(200).extract().jsonPath();
        assertEquals("SBOM", gitlab.getString("summary.origin"));
        assertEquals("2026-11-15T06:12:44Z", gitlab.getString("summary.sourceDate"), "date de la source enregistrée");
        assertNotNull(gitlab.getString("summary.importedAt"), "date d'import enregistrée");
        assertEquals("GITLAB:gitlab-org/security-products/tests/js-npm@master",
                baseDeTest.string("SELECT source_ref FROM repository_inventory WHERE project_id = ?", web), "origine enregistrée");
        JsonPath github = Api.enTantQue("alice").when().get("/api/v1/projects/" + outil + "/inventory/summary")
                .then().statusCode(200).extract().jsonPath();
        assertEquals("SBOM", github.getString("summary.origin"));
        assertEquals(5, github.getInt("summary.componentCount"));
        assertNotNull(github.getString("summary.repositories[0].importedAt"));
        assertEquals("GITHUB:CycloneDX/cyclonedx-node-npm@main",
                baseDeTest.string("SELECT source_ref FROM repository_inventory WHERE project_id = ?", outil));
        List<StubServer.Received> requetes = new ArrayList<>(StubServer.received("/gitlab/"));
        requetes.addAll(StubServer.received("/github/"));
        assertTrue(requetes.stream().allMatch(requete -> "GET".equals(requete.method())), "forges interrogées en lecture seule");
    }

    @Test
    void inv07S2ForgeEnErreurPourUnDepot() {
        UUID web = projects.create(espace, "web", GITLAB, List.of("package.json"));
        UUID outil = projects.create(espace, "outil", GITHUB, List.of("package.json"));
        servirForgesNominales();
        importPlanifie.importer(Instant.parse("2026-11-20T02:00:00Z"));
        long avant = composants(web);
        String importAvant = baseDeTest.string("SELECT import_id::text FROM inventory WHERE project_id = ?", web);
        StubServer.programmer(GITLAB_SBOM, Stub.status(503));
        baseDeTest.exec("DELETE FROM component_occurrence WHERE project_id = ?", outil);
        baseDeTest.exec("DELETE FROM component WHERE project_id = ?", outil);
        // Sans empreinte, le passage suivant réécrit l'inventaire du second projet même si sa SBOM n'a pas changé (INV-14).
        baseDeTest.exec("UPDATE repository_inventory SET empreinte = NULL WHERE project_id = ?", outil);

        ImportPlanifie.Bilan bilan = importPlanifie.importer(Instant.parse("2026-11-21T02:00:00Z"));

        assertEquals(1, bilan.importes());
        assertEquals(1, bilan.erreurs());
        assertEquals(5, composants(outil), "le second projet est importé");
        assertEquals(avant, composants(web), "l'inventaire en place du premier projet est conservé");
        assertEquals(importAvant, baseDeTest.string("SELECT import_id::text FROM inventory WHERE project_id = ?", web));
        String motif = baseDeTest.string("SELECT reason FROM inventory_import_failure WHERE project_id = ?", web);
        assertTrue(motif.contains("503"), motif);
        assertFalse(motif.contains("jeton-fictif"), "aucun jeton dans le motif");
        assertEquals(baseDeTest.string("SELECT id::text FROM project_repository WHERE project_id = ?", web),
                baseDeTest.string("SELECT repository_id::text FROM inventory_import_failure WHERE project_id = ?", web));
        Api.enTantQue("alice").when().get("/api/v1/projects/" + web + "/inventory/summary")
                .then().statusCode(200)
                .body("summary.repositories[0].lastFailure.reason", org.hamcrest.Matchers.containsString("503"));
        StubServer.Received requete = StubServer.received(GITLAB_SBOM).get(0);
        assertTrue(requete.headers().entrySet().stream().anyMatch(entete -> entete.getKey().equalsIgnoreCase("PRIVATE-TOKEN")),
                "le jeton est transmis à la forge, jamais consigné");
    }

    /**
     * INV-07-S2 : l'échec qui suit un import reste visible quand l'horloge du serveur retarde sur celle de la base. Les
     * deux dates comparées par la synthèse viennent de la même horloge.
     */
    @Test
    void inv07S2EchecVisibleQuandLaBaseAvanceSurLeServeur() {
        HorlogeReglable horloge = new HorlogeReglable(Instant.parse("2026-11-20T02:00:00Z"), ZoneOffset.UTC);
        QuarkusMock.installMockForType(horloge, Clock.class);
        UUID web = projects.create(espace, "web", GITLAB, List.of("package.json"));
        servirForgesNominales();
        assertEquals(1, importPlanifie.importer(horloge.instant()).importes());
        horloge.avancer(Duration.ofSeconds(1));
        StubServer.programmer(GITLAB_SBOM, Stub.status(503));

        assertEquals(1, importPlanifie.importer(horloge.instant()).erreurs());

        Api.enTantQue("alice").when().get("/api/v1/projects/" + web + "/inventory/summary")
                .then().statusCode(200)
                .body("summary.repositories[0].lastFailure.reason", org.hamcrest.Matchers.containsString("503"));
    }

    /** Identifiant et version de ligne de chaque composant d'un projet : change si un composant est réécrit. */
    private static final String VERSIONS_DES_COMPOSANTS =
            "SELECT string_agg(id::text || xmin::text, ',' ORDER BY id) FROM component WHERE project_id = ?";

    private static final String LODASH = "SELECT id::text FROM component WHERE project_id = ? AND version = '4.17.21'";

    private String importDuProjet(UUID projet) {
        return baseDeTest.string("SELECT import_id::text || '|' || imported_at::text FROM inventory WHERE project_id = ?", projet);
    }

    /** INV-14-S1, INV-09-S3 : un passage qui relit une SBOM inchangée conserve l'inventaire sans l'écrire ni le recorréler. */
    @Test
    void inv14S1DocumentInchangeConserve() {
        UUID outil = projects.create(espace, "outil", GITHUB, List.of("package.json"));
        servirForgesNominales();
        importPlanifie.importer(Instant.parse("2026-11-20T02:00:00Z"));
        String avant = importDuProjet(outil);
        String composantsAvant = baseDeTest.string(VERSIONS_DES_COMPOSANTS, outil);
        assertNotNull(baseDeTest.string("SELECT empreinte FROM repository_inventory WHERE project_id = ?", outil));

        InventoryService.ImportProjet second = inventories.importerProjet(outil);

        InventoryService.ImportResult resultat = second.depots().get(0).result();
        assertEquals(StatutImport.KEPT, resultat.status());
        assertEquals("SBOM", resultat.origin());
        assertEquals(InventoryService.MOTIF_DOCUMENT_INCHANGE, resultat.reason());
        assertEquals(avant, importDuProjet(outil), "ni réécriture ni nouvel identifiant d'import, donc aucune recorrélation");
        assertEquals(composantsAvant, baseDeTest.string(VERSIONS_DES_COMPOSANTS, outil), "aucun composant réécrit");
    }

    /** INV-14-S2 : une SBOM modifiée est importée ; les composants déjà présents gardent leur identifiant. */
    @Test
    void inv14S2DocumentModifieImporte() {
        UUID web = projects.create(espace, "web", GITLAB, List.of("package.json"));
        StubServer.programmer(GITLAB_SBOM, new Stub(200, Fixtures.cyclonedx("1.6", "2026-11-15T06:12:44Z",
                List.<String[]>of(new String[] {"lodash", "pkg:npm/lodash@4.17.21"}), List.of("lodash")),
                Map.of("Content-Type", "application/json")));
        importPlanifie.importer(Instant.parse("2026-11-20T02:00:00Z"));
        String lodash = baseDeTest.string(LODASH, web);
        StubServer.programmer(GITLAB_SBOM, new Stub(200, Fixtures.cyclonedx("1.6", "2026-11-16T06:12:44Z",
                List.<String[]>of(new String[] {"lodash", "pkg:npm/lodash@4.17.21"}, new String[] {"chalk", "pkg:npm/chalk@5.3.0"}),
                List.of("lodash", "chalk")), Map.of("Content-Type", "application/json")));

        InventoryService.ImportProjet second = inventories.importerProjet(web);

        assertEquals(StatutImport.IMPORTED, second.depots().get(0).result().status());
        assertEquals(2, composants(web));
        assertEquals(lodash, baseDeTest.string(LODASH, web));
    }

    /** INV-14-S3 : un import manuel du même document est toujours appliqué. */
    @Test
    void inv14S3ImportManuelToujoursApplique() {
        UUID outil = projects.create(espace, "outil", GITHUB, List.of("package.json"));
        byte[] sbom = Fixtures.cyclonedx("1.6", "2026-11-15T06:12:44Z",
                List.<String[]>of(new String[] {"lodash", "pkg:npm/lodash@4.17.21"}), List.of("lodash")).getBytes(StandardCharsets.UTF_8);
        inventories.importSbom(outil, sbom, "import manuel");
        String avant = importDuProjet(outil);

        InventoryService.ImportResult second = inventories.importSbom(outil, sbom, "import manuel");

        assertEquals(StatutImport.IMPORTED, second.status());
        assertNotEquals(avant, importDuProjet(outil), "l'inventaire est réécrit");
    }

    /** INV-14-S4 : une grosse SBOM avec doublons donne un composant par paquet et version, direct s'il l'est une fois. */
    @Test
    void inv14S4GrosDocumentDedoublonne() {
        UUID web = projects.create(espace, "web", GITLAB, List.of("package.json"));
        List<String[]> composantsLus = new ArrayList<>();
        List<String> directs = new ArrayList<>();
        int nombre = 2000;
        for (int rang = 0; rang < nombre; rang++) {
            composantsLus.add(new String[] {"paquet-" + rang, "pkg:npm/paquet-" + rang + "@1.0." + rang});
            directs.add("paquet-" + rang);
        }
        composantsLus.add(new String[] {"paquet-0-bis", "pkg:npm/paquet-0@1.0.0"});
        StubServer.programmer(GITLAB_SBOM, new Stub(200, Fixtures.cyclonedx("1.6", "2026-11-15T06:12:44Z", composantsLus, directs),
                Map.of("Content-Type", "application/json")));

        InventoryService.ImportProjet bilan = inventories.importerProjet(web);

        assertEquals(StatutImport.IMPORTED, bilan.depots().get(0).result().status());
        assertEquals(nombre, composants(web), "le doublon de paquet et de version donne un seul composant");
        assertEquals(0, baseDeTest.count("SELECT count(*) FROM component WHERE project_id = ?"
                + " AND package_key = 'pkg:npm/paquet-0' AND transitive IS DISTINCT FROM false", web), "direct s'il l'est une fois");
        assertEquals(nombre, baseDeTest.count("SELECT count(*) FROM component_occurrence WHERE project_id = ?", web));
    }

    /** INV-07-S3 : aucune route n'accepte une notification de pipeline ou un webhook de forge. */
    @Test
    void inv07S3AucunPointDEntreeEntrant() {
        UUID projet = projects.create(espace, "web", GITLAB, List.of("package.json"));
        servirForgesNominales();
        String corps = "{\"object_kind\":\"pipeline\",\"project\":{\"path_with_namespace\":\"gitlab-org/security-products/tests/js-npm\"}}";
        List<String> chemins = List.of("/api/v1/projects/" + projet + "/inventory", "/api/v1/projects/" + projet + "/inventory/import",
                "/api/v1/webhooks/gitlab", "/api/v1/webhooks/github", "/api/v1/hooks", "/webhook", "/api/v1/inventory/import");
        for (String chemin : chemins) {
            int statut = given().contentType("application/json").header("X-Gitlab-Event", "Pipeline Hook").body(corps)
                    .when().post(chemin).then().extract().statusCode();
            assertEquals(401, statut, "client non authentifié refusé : " + chemin);
            int authentifie = Api.enTantQue("alice").contentType("application/json").body(corps).when().post(chemin)
                    .then().extract().statusCode();
            assertTrue(authentifie == 404 || authentifie == 405, "aucune route d'import : " + chemin + " → " + authentifie);
        }
        assertEquals(0, composants(projet), "aucun import déclenché");
        assertTrue(StubServer.received("/gitlab/").isEmpty(), "aucune forge interrogée");

        Map<String, Map<String, Object>> chemins2 = Api.enTantQue("alice").queryParam("format", "json").when().get("/q/openapi")
                .then().statusCode(200).extract().jsonPath().getMap("paths");
        chemins2.forEach((chemin, operations) -> {
            assertFalse(chemin.toLowerCase().matches(".*(hook|pipeline).*"), "route entrante inattendue : " + chemin);
            if (chemin.contains("/inventory")) {
                List<String> attendues = IMPORTS_MANUELS.stream().anyMatch(chemin::endsWith) ? List.of("post") : List.of("get");
                assertEquals(attendues, operations.keySet().stream().filter(cle -> !cle.equals("parameters")).toList(),
                        "l'inventaire n'est modifié que par les imports manuels authentifiés : " + chemin);
            }
        });
        for (String importManuel : IMPORTS_MANUELS) {
            assertEquals(401, given().contentType("application/json").body(corps)
                    .when().post("/api/v1/projects/" + projet + "/inventory" + importManuel).then().extract().statusCode(),
                    "import manuel refusé sans authentification : " + importManuel);
        }
        assertEquals(0, composants(projet), "aucun import déclenché");
    }

    @Test
    void inv08S1ImportManuelApresLePassageQuotidien() {
        UUID projet = projects.create(espace, "web", GITLAB, List.of("package.json"));
        servirForgesNominales();
        importPlanifie.importer(Instant.parse("2026-11-20T02:00:00Z"));
        assertTrue(composants(projet) > 1);

        InventoryService.ImportResult manuel = inventories.importSbom(projet, Fixtures.cyclonedx("1.6", "2026-11-19T10:00:00Z",
                java.util.Collections.singletonList(new String[] {"m", "pkg:npm/manuel@1.0.0"}), List.of("m"))
                .getBytes(StandardCharsets.UTF_8), "manuel");

        assertEquals(StatutImport.IMPORTED, manuel.status());
        assertEquals(1, composants(projet), "l'import manuel remplace l'inventaire de référence (INV-01)");
        assertEquals("pkg:npm/manuel@1.0.0", baseDeTest.string("SELECT purl FROM component WHERE project_id = ?", projet));
        assertEquals("manuel", baseDeTest.string("SELECT source_ref FROM repository_inventory WHERE project_id = ?", projet));
    }

    /** INV-08-S2 : le verrou du projet sérialise les imports ; un import attend que l'autre ait fini. */
    @Test
    void inv08S2ImportsSerialisesParLeVerrouDuProjet() throws Exception {
        UUID projet = projects.create(espace, "web", null, null);
        ExecutorService fil = Executors.newSingleThreadExecutor();
        try (Connection verrou = dataSource.getConnection()) {
            verrou.setAutoCommit(false);
            try (PreparedStatement verrouillage = verrou.prepareStatement("SELECT pg_advisory_xact_lock(hashtext(?))")) {
                verrouillage.setString(1, "inventory:" + projet);
                verrouillage.execute();
            }
            Future<InventoryService.ImportResult> manuel = fil.submit(() -> inventories.importSbom(projet,
                    Fixtures.cyclonedx("1.6", "2026-11-19T10:00:00Z", java.util.Collections.singletonList(
                            new String[] {"m", "pkg:npm/manuel@1.0.0"}), List.of("m")).getBytes(StandardCharsets.UTF_8), "manuel"));
            attendreImportsEnAttente(1);
            assertFalse(manuel.isDone(), "l'import attend le verrou du projet");
            assertEquals(0, composants(projet), "rien n'est écrit tant que le verrou est tenu");
            verrou.rollback();
            verrou.setAutoCommit(true);
            assertEquals(StatutImport.IMPORTED, manuel.get(20, TimeUnit.SECONDS).status());
        } finally {
            fil.shutdownNow();
        }
        assertEquals(1, composants(projet));
    }

    /**
     * INV-08-S2 : import manuel en cours (il attend le verrou du projet) quand le passage planifié atteint le même
     * projet ; les deux s'exécutent l'un après l'autre et l'inventaire final est celui de l'import terminé en dernier
     * (le passage planifié, arrivé second dans la file du verrou), sans mélange des composants.
     */
    @Test
    void inv08S2ImportManuelEtPassagePlanifieSimultanes() throws Exception {
        UUID projet = projects.create(espace, "outil", GITHUB, List.of("package.json"));
        servirForgesNominales();
        CompletableFuture<InventoryService.ImportResult> manuel;
        CompletableFuture<ImportPlanifie.Bilan> planifie;
        try (Connection verrou = dataSource.getConnection()) {
            verrou.setAutoCommit(false);
            try (PreparedStatement verrouillage = verrou.prepareStatement("SELECT pg_advisory_xact_lock(hashtext(?))")) {
                verrouillage.setString(1, "inventory:" + projet);
                verrouillage.execute();
            }
            manuel = EnParallele.lancer(() -> inventories.importSbom(projet, Fixtures.cyclonedx("1.6",
                    "2026-11-19T10:00:00Z", List.of(new String[] {"m", "pkg:npm/manuel@1.0.0"},
                            new String[] {"n", "pkg:npm/autre@2.0.0"}), List.of("m")).getBytes(StandardCharsets.UTF_8), "manuel"));
            attendreImportsEnAttente(1);
            planifie = EnParallele.lancer(() -> importPlanifie.importer(Instant.parse("2026-11-20T02:00:00Z")));
            attendreImportsEnAttente(2);
            verrou.rollback();
            verrou.setAutoCommit(true);
        }

        assertEquals(StatutImport.IMPORTED, manuel.get(30, TimeUnit.SECONDS).status());
        assertEquals(1, planifie.get(30, TimeUnit.SECONDS).importes());
        assertEquals(5, composants(projet), "inventaire de l'import terminé en dernier");
        assertEquals(0, baseDeTest.count("SELECT count(*) FROM component WHERE project_id = ?"
                + " AND purl IN ('pkg:npm/manuel@1.0.0', 'pkg:npm/autre@2.0.0')", projet), "aucun composant de l'autre import");
        assertEquals("GITHUB:CycloneDX/cyclonedx-node-npm@main",
                baseDeTest.string("SELECT source_ref FROM repository_inventory WHERE project_id = ?", projet));
    }

    /**
     * INV-04, INV-13-S11 : une SBOM importée après la lecture de l'origine et avant l'écriture des manifestes reste en
     * place ; les manifestes sont refusés sous le verrou du projet, l'échec est enregistré et rien n'est recorrélé.
     */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void inv13S11SbomImporteePendantLImportDeManifestes(boolean avecDepot) throws Exception {
        UUID projet = projects.create(espace, "web", avecDepot ? GITLAB : null, avecDepot ? List.of("package.json") : null);

        InventoryService.ImportResult manifestes = pendantUnImportDeSbom(projet,
                () -> inventories.importManifests(projet, Map.of("package.json", PAQUET_JSON.getBytes(StandardCharsets.UTF_8))));

        assertEquals(StatutImport.REJECTED, manifestes.status());
        assertEquals(InventoryService.MOTIF_SBOM_EN_PLACE, manifestes.reason());
        verifierSbomManuelleEnPlace(projet);
        assertEquals(InventoryService.MOTIF_SBOM_EN_PLACE,
                baseDeTest.string("SELECT reason FROM inventory_import_failure WHERE project_id = ?", projet));
    }

    /** INV-04 : même course pour le repli lu sur la forge ; la SBOM importée entre-temps est conservée, sans échec. */
    @Test
    void inv04SbomImporteePendantLeRepliDepuisLaForge() throws Exception {
        UUID projet = projects.create(espace, "web", GITLAB, List.of("package.json"));
        StubServer.programmer(GITLAB_SBOM, Fixtures.reponseEnregistree("scm/enregistrees/gitlab/404-artefact-absent.http"));
        StubServer.programmer(GITLAB_PAQUET, new Stub(200, PAQUET_JSON, Map.of("Content-Type", "application/json")));

        InventoryService.ImportProjet passage = pendantUnImportDeSbom(projet, () -> inventories.importerProjet(projet));

        InventoryService.ImportResult resultat = passage.depots().get(0).result();
        assertEquals(StatutImport.KEPT, resultat.status());
        assertEquals("SBOM", resultat.origin());
        verifierSbomManuelleEnPlace(projet);
        assertEquals(0, baseDeTest.count("SELECT count(*) FROM inventory_import_failure WHERE project_id = ?", projet));
    }

    private void verifierSbomManuelleEnPlace(UUID projet) {
        assertEquals("SBOM", baseDeTest.string("SELECT origin FROM inventory WHERE project_id = ?", projet));
        assertEquals(1, composants(projet), "seul le composant de la SBOM");
        assertEquals("pkg:npm/manuel@1.0.0", baseDeTest.string("SELECT purl FROM component WHERE project_id = ?", projet));
    }

    /**
     * Résultat d'un import qui a lu l'inventaire avant une SBOM et attend, derrière elle, le verrou du projet : les deux
     * transactions partent quand le verrou tenu par le test est rendu, dans leur ordre d'arrivée.
     */
    private <T> T pendantUnImportDeSbom(UUID projet, Supplier<T> autreImport) throws Exception {
        CompletableFuture<InventoryService.ImportResult> sbom;
        CompletableFuture<T> autre;
        try (Connection verrou = dataSource.getConnection()) {
            verrou.setAutoCommit(false);
            try (PreparedStatement verrouillage = verrou.prepareStatement("SELECT pg_advisory_xact_lock(hashtext(?))")) {
                verrouillage.setString(1, "inventory:" + projet);
                verrouillage.execute();
            }
            sbom = EnParallele.lancer(() -> inventories.importSbom(projet, Fixtures.cyclonedx("1.6", "2026-11-19T10:00:00Z",
                    List.<String[]>of(new String[] {"m", "pkg:npm/manuel@1.0.0"}), List.of("m"))
                    .getBytes(StandardCharsets.UTF_8), "manuel"));
            attendreImportsEnAttente(1);
            autre = EnParallele.lancer(autreImport);
            attendreImportsEnAttente(2);
            verrou.rollback();
            verrou.setAutoCommit(true);
        }
        assertEquals(StatutImport.IMPORTED, sbom.get(30, TimeUnit.SECONDS).status());
        return autre.get(30, TimeUnit.SECONDS);
    }

    /** Attend (10 s au plus, sans sommeil fixe) que {@code nombre} transactions attendent un verrou consultatif. */
    private void attendreImportsEnAttente(int nombre) {
        Awaitility.await(nombre + " import(s) en attente du verrou").atMost(Duration.ofSeconds(10))
                .until(() -> baseDeTest.count("SELECT count(*) FROM pg_locks WHERE locktype = 'advisory' AND NOT granted"),
                        enAttente -> enAttente >= nombre);
    }
}
