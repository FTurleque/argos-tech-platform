package io.argos.chain;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.IntStream;

import jakarta.inject.Inject;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.argos.inventory.ImportPlanifie;
import io.argos.inventory.ProjectDirectory;
import io.argos.scm.RepositoryRef;
import io.argos.testsupport.Api;
import io.argos.testsupport.Fixtures;
import io.argos.testsupport.StubServer;
import io.argos.testsupport.StubServer.Stub;
import io.argos.testsupport.TestDb;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.QuarkusTestProfile;
import io.quarkus.test.junit.TestProfile;
import io.restassured.http.ContentType;
import io.restassured.response.ValidatableResponse;

/**
 * Débit et volume des imports d'inventaire (INV-16, INV-17), sous des valeurs réduites par le profil de test : deux
 * opérations par minute et par compte, imports manuels et relances confondus ; trois composants et huit niveaux
 * d'imbrication au plus. Chaque test du débit emploie ses propres comptes, le limiteur étant propre à chaque compte.
 */
@QuarkusTest
@QuarkusTestResource(StubServer.class)
@TestProfile(BornesImportsTest.BornesReduites.class)
class BornesImportsTest {

    private static final int DEBIT = 2;
    private static final int COMPOSANTS_MAX = 3;

    /** Débit et plafonds réduits pour être atteints par quelques requêtes et de petits documents. */
    public static class BornesReduites implements QuarkusTestProfile {
        @Override
        public Map<String, String> getConfigOverrides() {
            return Map.of("argos.forges.debit.requetes-par-minute", String.valueOf(DEBIT),
                    "argos.inventory.composants-max", String.valueOf(COMPOSANTS_MAX),
                    "argos.inventory.profondeur-max", "8");
        }
    }

    @Inject
    TestDb baseDeTest;

    @Inject
    ProjectDirectory projets;

    @Inject
    ImportPlanifie importPlanifie;

    private UUID espace;
    private UUID projet;

    @BeforeEach
    void preparer() {
        baseDeTest.reset();
        StubServer.reset();
        espace = Api.nouvelEspace("alice", "Équipe A");
        projet = projets.create(espace, "app", null, null);
    }

    private void contributeur(String utilisateur) {
        Api.ajouterMembre("alice", espace.toString(), utilisateur, "CONTRIBUTEUR");
    }

    private static String sbom(int composants) {
        List<String[]> composantsSbom = IntStream.rangeClosed(1, composants)
                .mapToObj(rang -> new String[] {"paquet-" + rang, "pkg:npm/paquet-" + rang + "@1.0.0"}).toList();
        return Fixtures.cyclonedx("1.6", "2026-11-28T00:00:00Z", composantsSbom, List.of("paquet-1"));
    }

    private ValidatableResponse importerSbom(String utilisateur, String document) {
        return Api.enTantQue(utilisateur).contentType(ContentType.JSON).body(document)
                .when().post("/api/v1/projects/" + projet + "/inventory/sbom").then();
    }

    private ValidatableResponse importerManifestes(String utilisateur, String contenuPackageJson) {
        return Api.enTantQue(utilisateur).contentType(ContentType.JSON)
                .body(Map.of("manifestes", List.of(Map.of("chemin", "package.json", "contenu", contenuPackageJson))))
                .when().post("/api/v1/projects/" + projet + "/inventory/manifests").then();
    }

    private long composants() {
        return baseDeTest.count("SELECT count(*) FROM component WHERE project_id = ?", projet);
    }

    private long echecs() {
        return baseDeTest.count("SELECT count(*) FROM inventory_import_failure WHERE project_id = ?", projet);
    }

    /** INV-16-S1 : au-delà du débit, 429 LIMITE_DEBIT avec Retry-After, inventaire inchangé, aucun échec écrit. */
    @Test
    void inv16S1DebitDepasse() {
        contributeur("hugo");
        for (int rang = 0; rang < DEBIT; rang++) {
            importerSbom("hugo", sbom(2)).statusCode(200).body("status", equalTo("IMPORTED"));
        }
        long avant = composants();

        importerSbom("hugo", sbom(1)).statusCode(429).header("Retry-After", "60").body("code", equalTo("LIMITE_DEBIT"));
        importerManifestes("hugo", "{\"dependencies\": {\"left-pad\": \"1.3.0\"}}").statusCode(429);

        assertEquals(avant, composants(), "inventaire inchangé");
        assertEquals(0, echecs(), "aucune ligne d'échec d'import pour un refus de débit");
    }

    /** INV-16-S2 : le débit est propre à chaque compte. */
    @Test
    void inv16S2DebitParCompte() {
        contributeur("ines");
        contributeur("jules");
        for (int rang = 0; rang < DEBIT; rang++) {
            importerSbom("ines", sbom(1)).statusCode(200);
        }
        importerSbom("ines", sbom(1)).statusCode(429);

        importerSbom("jules", sbom(2)).statusCode(200).body("status", equalTo("IMPORTED"));
    }

    /** INV-16-S4 : imports manuels et relances partagent le même compteur. */
    @Test
    void inv16S4CompteurPartageAvecLaRelance() {
        contributeur("lina");
        importerSbom("lina", sbom(1)).statusCode(200);
        // Projet sans dépôt : la relance est refusée (409) après avoir été comptée dans le débit.
        Api.enTantQue("lina").when().post("/api/v1/projects/" + projet + "/inventory/refresh").then().statusCode(409);

        importerSbom("lina", sbom(2)).statusCode(429).body("code", equalTo("LIMITE_DEBIT"));
        assertEquals(1, composants(), "rien n'est importé au-delà du débit");
    }

    /** INV-3 de la conception : un lecteur refusé ne consomme pas le débit. */
    @Test
    void lecteurRefuseSansConsommerLeDebit() {
        Api.ajouterMembre("alice", espace.toString(), "marc", "LECTEUR");
        for (int rang = 0; rang <= DEBIT; rang++) {
            importerSbom("marc", sbom(1)).statusCode(403);
        }
    }

    /** INV-17-S1 : SBOM au-delà du plafond, REJECTED avec un motif qui cite le plafond, inventaire conservé. */
    @Test
    void inv17S1SbomAuDelaDuPlafondDeComposants() {
        contributeur("nina");
        importerSbom("nina", sbom(2)).statusCode(200);

        importerSbom("nina", sbom(COMPOSANTS_MAX + 1)).statusCode(200).body("status", equalTo("REJECTED"))
                .body("reason", containsString("plafond argos.inventory.composants-max"));

        assertEquals(2, composants(), "inventaire en place conservé");
    }

    /** INV-17-S2 : projet sans SBOM, manifestes au-delà du plafond, REJECTED, inventaire de repli en place conservé. */
    @Test
    void inv17S2ManifestesAuDelaDuPlafond() {
        contributeur("oscar");
        importerManifestes("oscar", "{\"dependencies\": {\"paquet-en-place\": \"1.0.0\"}}").statusCode(200)
                .body("status", equalTo("IMPORTED"));
        String dependances = String.join(",", IntStream.rangeClosed(1, COMPOSANTS_MAX + 1)
                .mapToObj(rang -> "\"paquet-" + rang + "\": \"1.0.0\"").toList());

        importerManifestes("oscar", "{\"dependencies\": {" + dependances + "}}").statusCode(200)
                .body("status", equalTo("REJECTED")).body("reason", containsString("plafond"));

        assertEquals(1, composants(), "inventaire en place conservé");
    }

    /** INV-18-S5 : un document exactement au plafond est importé, avec tous ses composants. */
    @Test
    void inv18S5DocumentAuPlafond() {
        contributeur("paul");
        importerSbom("paul", sbom(COMPOSANTS_MAX)).statusCode(200).body("status", equalTo("IMPORTED"))
                .body("components", equalTo(COMPOSANTS_MAX));
    }

    /** INV-17-S4 : un dépôt au-delà du plafond est refusé au passage planifié, l'autre dépôt du projet est importé. */
    @Test
    void inv17S4ImportPlanifieDUnDepotAuDelaDuPlafond() {
        StubServer.programmer("/github/repos/org/gros/contents/bom.json?ref=main", Stub.succes(sbom(COMPOSANTS_MAX + 1)));
        StubServer.programmer("/github/repos/org/petit/contents/bom.json?ref=main", Stub.succes(sbom(2)));
        UUID multi = projets.create(espace, "multi", new RepositoryRef("GITHUB", "org/gros", "main", null, "bom.json"), List.of());
        projets.ajouterDepot(multi, new RepositoryRef("GITHUB", "org/petit", "main", null, "bom.json"), List.of());

        ImportPlanifie.Bilan bilan = importPlanifie.importer(Instant.parse("2026-11-29T02:00:00Z"));

        assertEquals(1, bilan.refuses());
        assertEquals(1, bilan.importes());
        assertEquals(2, baseDeTest.count("SELECT count(*) FROM component WHERE project_id = ?", multi), "l'autre dépôt est importé");
        String motif = baseDeTest.string("SELECT reason FROM inventory_import_failure f JOIN project_repository r"
                + " ON r.id = f.repository_id WHERE r.repository = 'org/gros'");
        assertEquals("plus de 3 composants (plafond argos.inventory.composants-max)", motif);
    }

    /**
     * INV-18-S4 : une SBOM trop riche publiée par une forge est refusée par la pré-lecture, avec le motif du plafond. La
     * fin du document n'est pas du JSON : la construction de l'arbre complet l'aurait déclarée illisible.
     */
    @Test
    void inv18S4SbomTropRicheDUnDepotRefuseeAvantLaFinDuDocument() {
        String tronquee = sbom(COMPOSANTS_MAX + 1);
        String illisible = tronquee.substring(0, tronquee.lastIndexOf(']')) + ", @@@ fin illisible";
        StubServer.programmer("/github/repos/org/gros/contents/bom.json?ref=main", Stub.succes(illisible));
        projets.create(espace, "gros", new RepositoryRef("GITHUB", "org/gros", "main", null, "bom.json"), List.of());

        ImportPlanifie.Bilan bilan = importPlanifie.importer(Instant.parse("2026-11-29T02:00:00Z"));

        assertEquals(1, bilan.refuses());
        assertEquals("plus de 3 composants (plafond argos.inventory.composants-max)",
                baseDeTest.string("SELECT reason FROM inventory_import_failure"));
    }
}
