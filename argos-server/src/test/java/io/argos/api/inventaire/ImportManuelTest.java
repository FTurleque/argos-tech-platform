package io.argos.api.inventaire;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.emptyString;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import jakarta.inject.Inject;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.response.ValidatableResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.argos.inventory.ProjectDirectory;
import io.argos.scm.RepositoryRef;
import io.argos.testsupport.Api;
import io.argos.testsupport.Fixtures;
import io.argos.testsupport.StubServer;
import io.argos.testsupport.StubServer.Stub;
import io.argos.testsupport.TestDb;

/**
 * Import manuel par l'API (INV-13 ; décision du porteur du projet, 2026-11-26) : SBOM, manifestes et relance depuis
 * les dépôts, réservés aux contributeurs et administrateurs de l'espace du projet.
 */
@QuarkusTest
class ImportManuelTest {

    private static final String GITHUB_SBOM = "/github/repos/org/app/contents/sbom/bom.json?ref=main";

    /** Taille maximale par défaut d'un document importé (argos.inventory.max-document-bytes), 20 Mio. */
    private static final long TAILLE_MAX = 20_971_520;

    @Inject
    TestDb baseDeTest;

    @Inject
    ProjectDirectory projets;

    private UUID espace;
    private UUID projet;

    @BeforeEach
    void preparer() {
        baseDeTest.reset();
        espace = Api.nouvelEspace("alice", "Équipe A");
        Api.assurerCompte("jules");
        Api.ajouterMembre("alice", espace.toString(), "hugo", "CONTRIBUTEUR");
        Api.ajouterMembre("alice", espace.toString(), "ines", "LECTEUR");
        projet = projets.create(espace, "app", null, null);
    }

    private static String sbom(String... noms) {
        List<String[]> composants = java.util.Arrays.stream(noms)
                .map(nom -> new String[] {nom, "pkg:npm/" + nom + "@1.0.0"}).toList();
        return Fixtures.cyclonedx("1.6", "2026-11-25T00:00:00Z", composants, List.of(noms[0]));
    }

    private String chemin(String suite) {
        return "/api/v1/projects/" + projet + "/inventory" + suite;
    }

    @Test
    void inv13S1ImportDUneSbomConforme() {
        Api.enTantQue("hugo").contentType(ContentType.JSON).body(sbom("alpha", "beta", "gamma"))
                .when().post(chemin("/sbom"))
                .then().statusCode(200).body("status", equalTo("IMPORTED")).body("origin", equalTo("SBOM"))
                .body("components", equalTo(3));
        Api.enTantQue("ines").when().get(chemin("/components")).then().statusCode(200).body("total", equalTo(3));
    }

    @Test
    void inv13S2SbomNonConforme() {
        Api.enTantQue("alice").contentType(ContentType.JSON).body(sbom("alpha")).when().post(chemin("/sbom"))
                .then().statusCode(200).body("status", equalTo("IMPORTED"));

        Api.enTantQue("hugo").contentType(ContentType.JSON).body("{\"bomFormat\":\"SPDX\"}").when().post(chemin("/sbom"))
                .then().statusCode(200).body("status", equalTo("REJECTED")).body("reason", not(emptyString()));

        Api.enTantQue("hugo").when().get(chemin("/components")).then().statusCode(200).body("total", equalTo(1));
        Api.enTantQue("hugo").when().get(chemin("/failures")).then().statusCode(200).body("items", hasSize(1));
    }

    @Test
    void inv13S3DocumentTropVolumineux() {
        String volumineux = "{\"bomFormat\":\"CycloneDX\",\"specVersion\":\"1.6\",\"bourrage\":\"" + "x".repeat(21_000_000) + "\"}";
        Api.enTantQue("hugo").contentType(ContentType.JSON).body(volumineux).when().post(chemin("/sbom"))
                .then().statusCode(200).body("status", equalTo("REJECTED"));
        assertEquals(0, baseDeTest.count("SELECT count(*) FROM inventory WHERE project_id = ?", projet));
    }

    @Test
    void inv13S4ImportDeManifestes() {
        String paquet = "{\"dependencies\":{\"express\":\"4.18.2\"}}";
        Api.enTantQue("hugo").contentType(ContentType.JSON)
                .body(Map.of("manifestes", List.of(Map.of("chemin", "package.json", "contenu", paquet))))
                .when().post(chemin("/manifests"))
                .then().statusCode(200).body("status", equalTo("IMPORTED")).body("origin", equalTo("MANIFEST"));

        Api.enTantQue("hugo").contentType(ContentType.JSON).body(Map.of("manifestes", List.of()))
                .when().post(chemin("/manifests"))
                .then().statusCode(400).body("code", equalTo("DONNEE_INVALIDE")).body("attribut", equalTo("manifestes"));
        for (String chemin : List.of("a,b.json", "x".repeat(201), " ")) {
            Api.enTantQue("hugo").contentType(ContentType.JSON)
                    .body(Map.of("manifestes", List.of(Map.of("chemin", chemin, "contenu", paquet))))
                    .when().post(chemin("/manifests"))
                    .then().statusCode(400).body("attribut", equalTo("chemin"));
        }
    }

    /**
     * INV-13-S11, INV-04 : l'import de manifestes est un repli ; sur un inventaire issu d'une SBOM il est refusé, l'échec
     * est visible et l'inventaire de la SBOM reste en place.
     */
    @Test
    void inv13S11ManifestesRefusesSurUnInventaireIssuDUneSbom() {
        verifierManifestesRefusesSurUneSbom();
    }

    /** INV-13-S11 : même refus quand l'inventaire issu d'une SBOM est celui du dépôt principal du projet. */
    @Test
    void inv13S11ManifestesRefusesSurLaSbomDuDepotPrincipal() {
        projets.ajouterDepot(projet, new RepositoryRef("GITHUB", "org/app", "main", null, "sbom/bom.json"), null);

        verifierManifestesRefusesSurUneSbom();

        assertEquals(1, baseDeTest.count("SELECT count(*) FROM repository_inventory i JOIN project_repository r"
                + " ON r.id = i.repository_id WHERE r.project_id = ? AND r.principal AND i.origin = 'SBOM'", projet));
    }

    private void verifierManifestesRefusesSurUneSbom() {
        importerSbom("hugo", sbom("alpha", "beta", "gamma")).body("status", equalTo("IMPORTED"));

        envoyerManifeste("hugo", chemin("/manifests")).statusCode(200).body("status", equalTo("REJECTED"))
                .body("reason", containsString("l'inventaire provient d'une SBOM"));

        Api.enTantQue("hugo").when().get(chemin("/components")).then().statusCode(200).body("total", equalTo(3));
        verifierComposants("alpha", "beta", "gamma");
        assertEquals(1, baseDeTest.count("SELECT count(*) FROM inventory WHERE project_id = ? AND origin = 'SBOM'", projet));
        Api.enTantQue("hugo").when().get(chemin("/failures")).then().statusCode(200).body("items", hasSize(1))
                .body("items[0].reason", containsString("l'inventaire provient d'une SBOM"));
    }

    @Test
    void inv13S5RelanceDepuisLesDepots() {
        Api.enTantQue("hugo").when().post(chemin("/refresh")).then().statusCode(409).body("code", equalTo("PROJET_SANS_DEPOT"));

        projets.ajouterDepot(projet, new RepositoryRef("GITHUB", "org/app", "main", null, "sbom/bom.json"), null);
        StubServer.programmer(GITHUB_SBOM, Stub.succes(sbom("alpha", "beta")));

        Api.enTantQue("hugo").when().post(chemin("/refresh"))
                .then().statusCode(200)
                .body("depots", hasSize(1)).body("depots[0].repository", equalTo("org/app"))
                .body("depots[0].result.status", equalTo("IMPORTED"));
        Api.enTantQue("hugo").when().get(chemin("/components")).then().statusCode(200).body("total", equalTo(2));
    }

    @Test
    void inv13S6Lecteur() {
        Api.enTantQue("ines").contentType(ContentType.JSON).body(sbom("alpha")).when().post(chemin("/sbom")).then().statusCode(403);
        Api.enTantQue("ines").when().post(chemin("/refresh")).then().statusCode(403);

        assertEquals(2, refus("ines", "ROLE_INSUFFISANT"));
        assertEquals(0, baseDeTest.count("SELECT count(*) FROM inventory"));
    }

    /** INV-13-S7 : un non-membre reçoit 404 pour chaque import, refus journalisé, sans échec d'import enregistré. */
    @Test
    void inv13S7AppelantDUnAutreEspace() {
        importerSbom("hugo", sbom("alpha", "beta")).body("status", equalTo("IMPORTED"));

        envoyerSbom("jules", chemin("/sbom"), sbom("intrus")).statusCode(404);
        envoyerManifeste("jules", chemin("/manifests")).statusCode(404);
        Api.enTantQue("jules").when().post(chemin("/refresh")).then().statusCode(404);

        assertEquals(3, refus("jules", "NON_MEMBRE"));
        verifierComposants("alpha", "beta");
        assertEquals(0, echecs());
    }

    /** INV-13-S8 : un projet inconnu répond 404 sans refus journalisé, faute d'espace à protéger. */
    @Test
    void inv13S8ProjetInconnu() {
        String inconnu = "/api/v1/projects/" + UUID.randomUUID() + "/inventory";

        envoyerSbom("hugo", inconnu + "/sbom", sbom("alpha")).statusCode(404);
        envoyerManifeste("hugo", inconnu + "/manifests").statusCode(404);
        Api.enTantQue("hugo").when().post(inconnu + "/refresh").then().statusCode(404);

        assertEquals(0, baseDeTest.count("SELECT count(*) FROM refus_acces"));
    }

    /** INV-13-S9 : une SBOM conforme de 20 Mio exactement est importée. */
    @Test
    void inv13S9DocumentALaTailleMaximale() {
        importerSbom("hugo", sbomDeTaille(TAILLE_MAX, "alpha")).body("status", equalTo("IMPORTED")).body("components", equalTo(1));
        verifierComposants("alpha");
    }

    /** INV-13-S10 : un octet de plus et la même SBOM est refusée, motif et échec citant sa taille. */
    @Test
    void inv13S10DocumentDUnOctetAuDelaDeLaTailleMaximale() {
        importerSbom("hugo", sbom("alpha", "beta")).body("status", equalTo("IMPORTED"));

        importerSbom("hugo", sbomDeTaille(TAILLE_MAX + 1, "gamma")).body("status", equalTo("REJECTED"))
                .body("reason", containsString("20971521 octets"));

        verifierComposants("alpha", "beta");
        Api.enTantQue("hugo").when().get(chemin("/failures")).then().statusCode(200)
                .body("items", hasSize(1)).body("items[0].reason", containsString("20971521 octets"));
    }

    /** INV-17-S6 : au plafond de production, une SBOM imbriquée sur 64 niveaux, objet racine compris, est importée. */
    @Test
    void inv17S6ImbricationAuPlafondImportee() {
        String imbriquee = "{\"extension\":" + "[".repeat(63) + "]".repeat(63) + "," + sbom("alpha").substring(1);

        importerSbom("hugo", imbriquee).body("status", equalTo("IMPORTED")).body("components", equalTo(1));
    }

    /** SBOM conforme de cette taille en octets, atteinte par des espaces entre deux jetons. */
    private static String sbomDeTaille(long octets, String nom) {
        String document = sbom(nom);
        return "{" + " ".repeat(Math.toIntExact(octets - document.length())) + document.substring(1);
    }

    private static ValidatableResponse envoyerSbom(String utilisateur, String adresse, String document) {
        return Api.enTantQue(utilisateur).contentType(ContentType.JSON).body(document).when().post(adresse).then();
    }

    private ValidatableResponse importerSbom(String utilisateur, String document) {
        return envoyerSbom(utilisateur, chemin("/sbom"), document).statusCode(200);
    }

    private static ValidatableResponse envoyerManifeste(String utilisateur, String adresse) {
        return Api.enTantQue(utilisateur).contentType(ContentType.JSON)
                .body(Map.of("manifestes", List.of(Map.of("chemin", "package.json", "contenu",
                        "{\"dependencies\":{\"express\":\"4.18.2\"}}"))))
                .when().post(adresse).then();
    }

    /** L'inventaire en place compte exactement ces composants. */
    private void verifierComposants(String... noms) {
        Api.enTantQue("hugo").when().get(chemin("/components")).then().statusCode(200).body("items.name", contains(noms));
    }

    /** Échecs d'import enregistrés pour le projet. */
    private long echecs() {
        return baseDeTest.count("SELECT count(*) FROM inventory_import_failure WHERE project_id = ?", projet);
    }

    /** Refus journalisés pour le compte de l'utilisateur, avec le motif donné. */
    private long refus(String utilisateur, String motif) {
        return baseDeTest.count("SELECT count(*) FROM refus_acces WHERE compte_id = ? AND motif = ?", Api.compte(utilisateur), motif);
    }
}
