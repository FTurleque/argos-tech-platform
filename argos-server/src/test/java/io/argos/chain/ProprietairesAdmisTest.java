package io.argos.chain;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import jakarta.inject.Inject;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.argos.inventory.ImportPlanifie;
import io.argos.inventory.ProjectDirectory;
import io.argos.projectintel.CollecteActivite;
import io.argos.scm.RepositoryRef;
import io.argos.testsupport.Api;
import io.argos.testsupport.Fixtures;
import io.argos.testsupport.ReglementaireFixtures;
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
 * Dépôts lus pour les seuls propriétaires admis par l'exploitant (INV-15, PIN-07, REG-10) : les deux forges sont dotées
 * d'un jeton ; GitHub admet {@code org} et {@code CycloneDX}, GitLab admet le groupe {@code editeur}. Le serveur de forge
 * simulé compte les requêtes reçues : un dépôt hors liste n'en provoque aucune.
 */
@QuarkusTest
@QuarkusTestResource(StubServer.class)
@TestProfile(ProprietairesAdmisTest.ForgesAvecListe.class)
class ProprietairesAdmisTest {

    private static final String JETON_GITHUB = "jeton-fictif-github-admis";
    private static final String PROJETS = "/api/v1/projects";
    private static final String DEPOT_HORS_LISTE = "autre/prive";

    /** Jetons fictifs et propriétaires admis des deux forges. */
    public static class ForgesAvecListe implements QuarkusTestProfile {
        @Override
        public Map<String, String> getConfigOverrides() {
            return Map.of("argos.scm.github.token", JETON_GITHUB,
                    "argos.scm.gitlab.token", "jeton-fictif-gitlab-admis",
                    "argos.scm.github.proprietaires-admis", "org, CycloneDX",
                    "argos.scm.gitlab.proprietaires-admis", "editeur");
        }
    }

    @Inject
    TestDb baseDeTest;

    @Inject
    ProjectDirectory projets;

    @Inject
    ImportPlanifie importPlanifie;

    @Inject
    CollecteActivite collecte;

    @Inject
    ReglementaireFixtures reg;

    private UUID espace;

    @BeforeEach
    void preparer() {
        baseDeTest.reset();
        StubServer.reset();
        espace = Api.nouvelEspace("alice", "Équipe A");
        Api.ajouterMembre("alice", espace.toString(), "hugo", "CONTRIBUTEUR");
    }

    private static Map<String, Object> depot(String forge, String identifiant) {
        return Map.of("forge", forge, "depot", identifiant, "branche", "main");
    }

    private ValidatableResponse creer(Map<String, Object> depot) {
        return Api.enTantQue("alice").contentType(ContentType.JSON)
                .body(Map.of("espaceId", espace.toString(), "nom", "portail", "depot", depot)).when().post(PROJETS).then();
    }

    private ValidatableResponse rattacher(UUID projet, Map<String, Object> depot) {
        return Api.enTantQue("alice").contentType(ContentType.JSON).body(depot)
                .when().post(PROJETS + "/" + projet + "/repositories").then();
    }

    private static int requetesVers(String prefixe) {
        return StubServer.received(prefixe).size();
    }

    /** INV-15-S1 : un dépôt d'un propriétaire admis est rattaché, quelle que soit la casse saisie. */
    @Test
    void inv15S1ProprietaireAdmis() {
        UUID projet = UUID.fromString(creer(depot("GITHUB", "org/portail")).statusCode(201).extract().path("id"));

        rattacher(projet, depot("GITHUB", "CYCLONEDX/outil")).statusCode(201);
        rattacher(projet, depot("GITLAB", "editeur/produit/portail")).statusCode(201);

        assertEquals(3, baseDeTest.count("SELECT count(*) FROM project_repository WHERE project_id = ?", projet));
    }

    /** INV-15-S2 : rattachement hors liste refusé, propriétaire nommé, rien enregistré, aucune requête vers la forge. */
    @Test
    void inv15S2RattachementHorsListe() {
        UUID projet = UUID.fromString(creer(depot("GITHUB", "org/portail")).statusCode(201).extract().path("id"));

        rattacher(projet, depot("GITHUB", DEPOT_HORS_LISTE)).statusCode(400)
                .body("code", equalTo("DONNEE_INVALIDE")).body("attribut", equalTo("depot"))
                .body("message", containsString("« autre »")).body("message", not(containsString("CycloneDX")));
        rattacher(projet, depot("GITLAB", "editeur-bis/portail")).statusCode(400).body("attribut", equalTo("depot"));

        assertEquals(1, baseDeTest.count("SELECT count(*) FROM project_repository WHERE project_id = ?", projet));
        assertEquals(0, requetesVers("/github/") + requetesVers("/gitlab/"), "aucune requête vers les forges");
    }

    /** INV-15-S3 : la création d'un projet dont le premier dépôt est hors liste n'enregistre ni projet ni dépôt. */
    @Test
    void inv15S3CreationAvecUnPremierDepotHorsListe() {
        creer(depot("GITHUB", DEPOT_HORS_LISTE)).statusCode(400)
                .body("code", equalTo("DONNEE_INVALIDE")).body("attribut", equalTo("depot"));

        assertEquals(0, baseDeTest.count("SELECT count(*) FROM project"));
        assertEquals(0, baseDeTest.count("SELECT count(*) FROM project_repository"));
    }

    /** INV-15-S4 : identifiant GitLab numérique refusé, le chemin groupe/projet est demandé. */
    @Test
    void inv15S4ProprietaireIndeterminable() {
        UUID projet = UUID.fromString(creer(depot("GITHUB", "org/portail")).statusCode(201).extract().path("id"));

        rattacher(projet, depot("GITLAB", "4242")).statusCode(400)
                .body("attribut", equalTo("depot")).body("message", containsString("groupe/projet"));

        assertEquals(1, baseDeTest.count("SELECT count(*) FROM project_repository WHERE project_id = ?", projet));
    }

    /**
     * INV-15-S5 : un dépôt rattaché avant la mise à jour et devenu non admis donne REJECTED au passage planifié comme à la
     * relance, motif visible ; il reste rattaché, la forge n'est pas interrogée pour lui et l'autre dépôt est importé.
     */
    @Test
    void inv15S5DepotDejaRattacheDevenuNonAdmis() {
        RepositoryRef admis = new RepositoryRef("GITHUB", "CycloneDX/cyclonedx-node-npm", "main", null,
                "demo/dev-dependencies/example-results/flat/bom.1.6.json");
        StubServer.programmer("/github/repos/CycloneDX/cyclonedx-node-npm/contents/demo/dev-dependencies/example-results/flat"
                + "/bom.1.6.json?ref=main", Fixtures.reponseEnregistree("scm/enregistrees/github/200-sbom-cyclonedx.http"));
        UUID projet = projets.create(espace, "outil", admis, List.of());
        projets.ajouterDepot(projet, new RepositoryRef("GITHUB", DEPOT_HORS_LISTE, "main", null, "bom.json"), List.of());

        ImportPlanifie.Bilan bilan = importPlanifie.importer(Instant.parse("2026-11-29T02:00:00Z"));

        assertEquals(1, bilan.importes());
        assertEquals(1, bilan.refuses());
        assertEquals(5, baseDeTest.count("SELECT count(*) FROM component WHERE project_id = ?", projet), "l'autre dépôt est importé");
        String motif = baseDeTest.string("SELECT reason FROM inventory_import_failure f JOIN project_repository r"
                + " ON r.id = f.repository_id WHERE r.repository = ?", DEPOT_HORS_LISTE);
        assertTrue(motif.contains("propriétaire non admis"), motif);
        assertFalse(motif.contains(JETON_GITHUB), "aucun jeton dans le motif");
        assertEquals(2, baseDeTest.count("SELECT count(*) FROM project_repository WHERE project_id = ?", projet),
                "le dépôt reste rattaché");

        Api.enTantQue("hugo").when().post(PROJETS + "/" + projet + "/inventory/refresh").then().statusCode(200)
                .body("depots.find { it.repository == '" + DEPOT_HORS_LISTE + "' }.result.status", equalTo("REJECTED"));
        assertEquals(0, requetesVers("/github/repos/autre/"), "aucune requête pour le dépôt non admis");
    }

    /** PIN-07-S1 : collecte immédiate d'un dépôt non admis, issue NON_ADMIS, aucune requête, aucun état écrit. */
    @Test
    void pin07S1CollecteImmediateDUnDepotNonAdmis() {
        UUID projet = projets.create(espace, "app", new RepositoryRef("GITHUB", DEPOT_HORS_LISTE, "main", null, null), List.of());

        Api.enTantQue("hugo").when().post(PROJETS + "/" + projet + "/activite/collecte").then().statusCode(200)
                .body("issue", equalTo("NON_ADMIS"));

        assertEquals(0, baseDeTest.count("SELECT count(*) FROM activite_collecte WHERE project_id = ?", projet));
        assertEquals(0, requetesVers("/github/"));
    }

    /** PIN-07-S2 : la collecte planifiée met à jour le projet admis et n'interroge pas la forge pour l'autre. */
    @Test
    void pin07S2CollectePlanifiee() {
        UUID admis = projets.create(espace, "admis", new RepositoryRef("GITHUB", "org/actif", "main", null, null), List.of());
        UUID refuse = projets.create(espace, "refuse", new RepositoryRef("GITHUB", DEPOT_HORS_LISTE, "main", null, null), List.of());
        servirActiviteVide("/github/repos/org/actif");

        CollecteActivite.Bilan bilan = collecte.collecter(Instant.now());

        assertEquals(1, bilan.aJour());
        assertEquals(0, bilan.echecs(), "le refus n'est pas un échec de forge");
        assertEquals(1, baseDeTest.count("SELECT count(*) FROM activite_collecte WHERE project_id = ?", admis));
        assertEquals(0, baseDeTest.count("SELECT count(*) FROM activite_collecte WHERE project_id = ?", refuse));
        assertEquals(0, requetesVers("/github/repos/autre/"));
    }

    /** Activité GitHub vide : tickets, exécutions, versions et jalons sans élément. */
    private static void servirActiviteVide(String depot) {
        StubServer.programmer(depot + "/issues", Stub.succes("[]"));
        StubServer.programmer(depot + "/actions/runs", Stub.succes("{\"total_count\": 0, \"workflow_runs\": []}"));
        StubServer.programmer(depot + "/releases", Stub.succes("[]"));
        StubServer.programmer(depot + "/milestones", Stub.succes("[]"));
    }

    // ------------------------------------------------------------------ demandes d'évolution (REG-10)

    private String ficheImpactProduit() {
        UUID expert = Api.compte("hugo");
        reg.domaine(espace, "carriere", "Carrière", Api.compte("alice"));
        reg.expert(espace, "carriere", expert);
        UUID texte = reg.texte("JORFTEXT000099400001", "Décret de test", LocalDate.of(2026, 11, 2), LocalDate.of(2027, 1, 1));
        UUID fiche = reg.fiche(texte, espace, "carriere", "VALIDEE", "Résumé relu", expert);
        String url = "/api/v1/reglementaire/fiches/" + fiche;
        Api.enTantQue("hugo").contentType(ContentType.JSON).body(Map.of("etat", "IMPACT_PRODUIT"))
                .when().post(url + "/transitions").then().statusCode(200);
        return url;
    }

    private static ValidatableResponse associer(String utilisateur, String url, String adresse) {
        return Api.enTantQue(utilisateur).contentType(ContentType.JSON).body(Map.of("adresse", adresse))
                .when().put(url + "/demande-evolution").then();
    }

    private String demandeEnregistree(String urlFiche) {
        return baseDeTest.string("SELECT demande_url FROM fiche_reglementaire WHERE id = ?",
                UUID.fromString(urlFiche.substring(urlFiche.lastIndexOf('/') + 1)));
    }

    /** REG-10-S1 : demande d'un dépôt non admis refusée, propriétaire nommé, fiche inchangée, aucune requête. */
    @Test
    void reg10S1DemandeDUnDepotNonAdmis() {
        String fiche = ficheImpactProduit();

        associer("hugo", fiche, "https://github.com/autre/prive/issues/7").statusCode(400)
                .body("code", equalTo("DEMANDE_NON_ADMISE")).body("attribut", equalTo("adresse"))
                .body("message", containsString("« autre »"));

        assertNull(demandeEnregistree(fiche), "la fiche n'est pas modifiée");
        assertEquals(0, requetesVers("/github/"));
    }

    /** REG-10-S2 : demande de fusion d'un projet d'un groupe admis, associée avec l'état lu et historisée. */
    @Test
    void reg10S2DemandeDUnDepotAdmis() {
        String fiche = ficheImpactProduit();
        StubServer.programmer("/gitlab/api/v4/projects/editeur%2Fproduit%2Fportail/merge_requests/5",
                Stub.succes("{\"iid\": 5, \"state\": \"merged\"}"));
        String adresse = StubServer.base() + "/gitlab/editeur/produit/portail/-/merge_requests/5";

        associer("hugo", fiche, adresse).statusCode(200)
                .body("demande.forge", equalTo("GITLAB")).body("demande.etat", equalTo("merged"))
                .body("historique.action", hasItem("DEMANDE_EVOLUTION"));
    }

    /** REG-10-S4 : un non-membre reçoit la réponse d'une fiche inexistante, sans mention du propriétaire ni requête. */
    @Test
    void reg10S4AppelantNonAutoriseEtDepotNonAdmis() {
        String fiche = ficheImpactProduit();
        Api.assurerCompte("karim");

        String reponse = associer("karim", fiche, "https://github.com/autre/prive/issues/7").statusCode(404).extract().asString();

        assertFalse(reponse.contains("autre"), reponse);
        assertFalse(reponse.contains("DEMANDE_NON_ADMISE"), reponse);
        assertEquals(0, requetesVers("/github/"));
    }
}
