package io.argos.chain;

import static org.hamcrest.Matchers.equalTo;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import jakarta.inject.Inject;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.argos.inventory.InventoryService;
import io.argos.inventory.StatutImport;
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

/**
 * Liste des propriétaires admis selon la présence du jeton (INV-15-S6, INV-15-S7) : GitHub est doté d'un jeton sans
 * propriétaire admis, il refuse tout dépôt ; GitLab n'a pas de jeton, il n'est pas restreint et se lit sans
 * authentification.
 */
@QuarkusTest
@QuarkusTestResource(StubServer.class)
@TestProfile(ForgesSansListeTest.JetonGithubSansListe.class)
class ForgesSansListeTest {

    private static final String PROJETS = "/api/v1/projects";

    /** Jeton GitHub fictif, aucun propriétaire admis ; aucun jeton GitLab. */
    public static class JetonGithubSansListe implements QuarkusTestProfile {
        @Override
        public Map<String, String> getConfigOverrides() {
            return Map.of("argos.scm.github.token", "jeton-fictif-github-sans-liste");
        }
    }

    @Inject
    TestDb baseDeTest;

    @Inject
    InventoryService inventaire;

    private UUID espace;

    @BeforeEach
    void preparer() {
        baseDeTest.reset();
        StubServer.reset();
        espace = Api.nouvelEspace("alice", "Équipe A");
    }

    private static Map<String, Object> depot(String forge, String identifiant) {
        return Map.of("forge", forge, "depot", identifiant, "branche", "main", "jobSbom", "sbom", "cheminSbom", "bom.json");
    }

    /** INV-15-S6 : forge sans jeton exemptée, le dépôt est rattaché puis importé par une lecture sans jeton. */
    @Test
    void inv15S6ForgeSansJetonExemptee() {
        String chemin = "/gitlab/api/v4/projects/groupe%2Fprojet/jobs/artifacts/main/raw/bom.json?job=sbom";
        String sbom = Fixtures.cyclonedx("1.6", "2026-11-28T00:00:00Z", List.<String[]>of(new String[] {"left-pad",
                "pkg:npm/left-pad@1.3.0"}), List.of("left-pad"));
        StubServer.programmer(chemin, Stub.succes(sbom));

        UUID projet = UUID.fromString(Api.enTantQue("alice").contentType(ContentType.JSON)
                .body(Map.of("espaceId", espace.toString(), "nom", "portail", "depot", depot("GITLAB", "groupe/projet")))
                .when().post(PROJETS).then().statusCode(201).extract().path("id"));

        assertEquals(StatutImport.IMPORTED, inventaire.importerProjet(projet).depots().get(0).result().status());
        assertNull(StubServer.received(chemin).get(0).headers().get("Private-token"), "lecture sans jeton");
    }

    /** INV-15-S7 : jeton GitHub sans liste, tout dépôt GitHub est refusé, rien n'est enregistré ni demandé à la forge. */
    @Test
    void inv15S7JetonConfigureEtListeVide() {
        for (String identifiant : new String[] {"org/portail", "octocat/hello-world"}) {
            Api.enTantQue("alice").contentType(ContentType.JSON)
                    .body(Map.of("espaceId", espace.toString(), "nom", "portail", "depot", depot("GITHUB", identifiant)))
                    .when().post(PROJETS).then().statusCode(400)
                    .body("code", equalTo("DONNEE_INVALIDE")).body("attribut", equalTo("depot"));
        }

        assertEquals(0, baseDeTest.count("SELECT count(*) FROM project_repository"));
        assertEquals(0, StubServer.received("/github/").size());
    }
}
