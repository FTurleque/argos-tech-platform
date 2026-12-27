package io.argos.chain;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItems;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import javax.sql.DataSource;

import jakarta.inject.Inject;

import org.awaitility.Awaitility;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;

import io.argos.impact.CorrelationEngine;
import io.argos.ingestion.SourceSynchronizer;
import io.argos.inventory.InventoryService;
import io.argos.inventory.ProjectDirectory;
import io.argos.testsupport.Api;
import io.argos.testsupport.EnParallele;
import io.argos.testsupport.Fixtures;
import io.argos.testsupport.ParametresSql;
import io.argos.testsupport.PassageCorrelation;
import io.argos.testsupport.StubServer;
import io.argos.testsupport.TestDb;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.response.Response;

/**
 * État de traitement des impacts (changement automatiser-chaine-veille, volet C, tâches 3.1 et 3.2 ; décision J5 du
 * porteur du projet, 2026-11-19) : niveau et état distincts (COR-09), transitions par un membre CONTRIBUTEUR ou
 * ADMINISTRATEUR avec refus 400, 403, 404 et 409 (COR-10), historique et filtre par état (COR-12), longueur des textes
 * (COR-17), impact sans composant (COR-18), demandes concurrentes (COR-19), garde-fou RLS sous {@code argos_app} et
 * contrat OpenAPI. Jetons réels du Keycloak des Dev Services ; source OSV simulée.
 */
@QuarkusTest
@QuarkusTestResource(StubServer.class)
class EtatTraitementImpactTest {

    private static final String LIB = "pkg:maven/org.exemple/lib";
    private static final String AUTRE_COMPOSANT = "pkg:maven/org.autre/outil@1.0.0";
    private static final int LONGUEUR_MAX = 1000;
    private static final Duration ATTENTE_MAX = Duration.ofSeconds(30);

    @Inject
    TestDb baseDeTest;

    @Inject
    DataSource dataSource;

    @Inject
    ProjectDirectory projects;

    @Inject
    InventoryService inventories;

    @Inject
    SourceSynchronizer synchronizer;

    @Inject
    PassageCorrelation passageCorrelation;

    @Inject
    CorrelationEngine engine;

    private UUID spaceA;
    private UUID spaceB;

    /** alice administre A, jules y est CONTRIBUTEUR, karim LECTEUR ; ines administre B. */
    @BeforeEach
    void reset() {
        baseDeTest.reset();
        spaceA = Api.nouvelEspace("alice", "Espace traitement A");
        spaceB = Api.nouvelEspace("ines", "Espace traitement B");
        Api.compte("jules");
        Api.compte("karim");
        Api.ajouterMembre("alice", spaceA.toString(), "jules", "CONTRIBUTEUR");
        Api.ajouterMembre("alice", spaceA.toString(), "karim", "LECTEUR");
    }

    private UUID projet(UUID espace, String nom, Instant genere, String... purls) {
        UUID projet = projects.create(espace, nom, null, null);
        importer(projet, genere, purls);
        return projet;
    }

    private void importer(UUID projet, Instant genere, String... purls) {
        List<String[]> composants = new ArrayList<>();
        for (int rang = 0; rang < purls.length; rang++) {
            composants.add(new String[] {"c" + rang, purls[rang]});
        }
        inventories.importSbom(projet, Fixtures.cyclonedx("1.6", genere.toString(), composants, List.of("c0"))
                .getBytes(StandardCharsets.UTF_8), "ci");
    }

    private UUID publier(String id, String purl, String introduit, String corrige) {
        String json = Fixtures.osv(id, "2026-11-10T00:00:00Z", "Maven", "org.exemple:lib", purl, introduit, corrige);
        Fixtures.stubOsv(id, "2026-11-10T00:00:00Z", json);
        synchronizer.synchronize("OSV");
        passageCorrelation.executer();
        return baseDeTest.uuid("SELECT id FROM signal WHERE external_id = ?", id);
    }

    private static Instant recent() {
        return Instant.now().minus(2, ChronoUnit.DAYS);
    }

    private UUID impactDe(UUID projet) {
        return baseDeTest.uuid("SELECT id FROM project_impact WHERE project_id = ?", projet);
    }

    /** Impact ouvert d'un projet de l'espace A, créé par cet avis. */
    private UUID impactOuvert(String avis) {
        UUID projet = projet(spaceA, "app", recent(), LIB + "@1.2.0");
        publier(avis, LIB, "0", "1.3.0");
        return impactDe(projet);
    }

    private boolean sansComposant(UUID impact) {
        return baseDeTest.count("SELECT count(*) FROM project_impact WHERE id = ? AND component_id IS NULL", impact) == 1;
    }

    private long refusNonMembre(String utilisateur, String ressource) {
        return baseDeTest.count("SELECT count(*) FROM refus_acces WHERE compte_id = ? AND ressource = ?"
                + " AND motif = 'NON_MEMBRE'", Api.compte(utilisateur), ressource);
    }

    private static io.restassured.response.ValidatableResponse transition(String utilisateur, UUID impact,
            Map<String, ?> corps) {
        return Api.enTantQue(utilisateur).contentType(ContentType.JSON).body(corps)
                .when().post("/api/v1/impacts/" + impact + "/transitions").then();
    }

    private String etat(UUID impact) {
        return baseDeTest.string("SELECT state FROM project_impact WHERE id = ?", impact);
    }

    private long transitions(UUID impact) {
        return baseDeTest.count("SELECT count(*) FROM project_impact_transition WHERE impact_id = ?", impact);
    }

    @Test
    void cor09S1ImpactCreeOuvertAvecSonNiveau() {
        UUID projet = projet(spaceA, "app", recent(), LIB + "@1.2.0");
        publier("GHSA-ETAT-1", LIB, "0", "1.3.0");
        UUID impact = impactDe(projet);

        assertEquals("OUVERT", etat(impact));
        Api.enTantQue("karim").when().get("/api/v1/impacts/" + impact)
                .then().statusCode(200)
                .body("level", equalTo("EXACT"))
                .body("etat", equalTo("OUVERT"))
                .body("historique", empty())
                .body("transitionsPossibles", empty());
        Api.enTantQue("jules").when().get("/api/v1/impacts/" + impact)
                .then().statusCode(200)
                .body("transitionsPossibles", equalTo(List.of("CONFIRME", "ECARTE", "RESOLU")));
    }

    @Test
    void cor09S2NiveauRecalculeSansEffetSurLEtat() {
        UUID projet = projet(spaceA, "app", recent(), LIB + "@1.2.0");
        UUID signal = publier("GHSA-ETAT-2", LIB, "0", "1.3.0");
        UUID impact = impactDe(projet);
        transition("jules", impact, Map.of("vers", "CONFIRME")).statusCode(200).body("etat", equalTo("CONFIRME"));

        // SBOM devenue obsolète (plus de 30 jours) : le niveau passe probable, l'état reste confirmé.
        importer(projet, Instant.now().minus(40, ChronoUnit.DAYS), LIB + "@1.2.0");
        engine.correlate(signal, java.util.Optional.of(projet));

        assertEquals(impact, impactDe(projet), "même impact (COR-07)");
        assertEquals("PROBABLE", baseDeTest.string("SELECT level FROM project_impact WHERE id = ?", impact));
        assertEquals("CONFIRME", etat(impact));
    }

    @Test
    void cor09S3EtCor10S1ConfirmationParUnContributeurSansEffetSurLeNiveau() {
        UUID projet = projet(spaceA, "app", recent(), LIB + "@1.2.0");
        publier("GHSA-ETAT-3", null, "0", "1.3.0");
        UUID impact = impactDe(projet);
        assertEquals("A_VERIFIER", baseDeTest.string("SELECT level FROM project_impact WHERE id = ?", impact));

        transition("jules", impact, Map.of("vers", "CONFIRME", "commentaire", "Version confirmée en production"))
                .statusCode(200)
                .body("etat", equalTo("CONFIRME"))
                .body("level", equalTo("A_VERIFIER"))
                .body("historique", hasSize(1))
                .body("historique[0].de", equalTo("OUVERT"))
                .body("historique[0].vers", equalTo("CONFIRME"))
                .body("historique[0].auteur", notNullValue())
                .body("historique[0].auteurCompteId", equalTo(Api.compte("jules").toString()))
                .body("historique[0].systeme", equalTo(false))
                .body("historique[0].commentaire", equalTo("Version confirmée en production"))
                .body("historique[0].date", notNullValue())
                .body("transitionsPossibles", equalTo(List.of("ECARTE", "RESOLU")));
        assertEquals(1, transitions(impact));
    }

    @Test
    void cor10S2LecteurRefuseEtRefusJournalise() {
        UUID projet = projet(spaceA, "app", recent(), LIB + "@1.2.0");
        publier("GHSA-ETAT-4", LIB, "0", "1.3.0");
        UUID impact = impactDe(projet);

        transition("karim", impact, Map.of("vers", "ECARTE", "motif", "Non utilisé")).statusCode(403);

        assertEquals("OUVERT", etat(impact));
        assertEquals(0, transitions(impact));
        assertEquals(1, baseDeTest.count("SELECT count(*) FROM refus_acces WHERE compte_id = ? AND ressource = ?"
                + " AND motif = 'ROLE_INSUFFISANT'", Api.compte("karim"),
                "POST /api/v1/impacts/" + impact + "/transitions"));
    }

    @Test
    void cor10S3TransitionNonPrevueEt409Idempotent() {
        UUID projet = projet(spaceA, "app", recent(), LIB + "@1.2.0");
        publier("GHSA-ETAT-5", LIB, "0", "1.3.0");
        UUID impact = impactDe(projet);
        transition("alice", impact, Map.of("vers", "ECARTE", "motif", "Composant non déployé")).statusCode(200);

        transition("jules", impact, Map.of("vers", "CONFIRME"))
                .statusCode(409)
                .body("code", equalTo("TRANSITION_INTERDITE"))
                .body("message", containsString("Transitions possibles : OUVERT"));
        assertEquals("ECARTE", etat(impact));
        assertEquals(1, transitions(impact), "aucune transition historisée pour la demande refusée");
    }

    /** COR-19-S3 : une transition vers l'état courant est refusée sans être historisée. */
    @Test
    void cor19S3DemandeRepeteeVersLEtatCourant() {
        UUID impact = impactOuvert("GHSA-ETAT-19-3");
        transition("alice", impact, Map.of("vers", "ECARTE", "motif", "Composant non déployé")).statusCode(200);

        transition("jules", impact, Map.of("vers", "ECARTE", "motif", "encore")).statusCode(409)
                .body("code", equalTo("TRANSITION_INTERDITE"));

        assertEquals("ECARTE", etat(impact));
        assertEquals(1, transitions(impact));
    }

    @Test
    void cor10S4EcarterSansMotifEtDonneesInvalides() {
        UUID projet = projet(spaceA, "app", recent(), LIB + "@1.2.0");
        publier("GHSA-ETAT-6", LIB, "0", "1.3.0");
        UUID impact = impactDe(projet);

        transition("jules", impact, Map.of("vers", "ECARTE")).statusCode(400)
                .body("code", equalTo("DONNEE_INVALIDE")).body("attribut", equalTo("motif"));
        transition("jules", impact, Map.of("vers", "ECARTE", "motif", "   ")).statusCode(400)
                .body("code", equalTo("DONNEE_INVALIDE"));
        transition("jules", impact, Map.of("vers", "CLOS")).statusCode(400)
                .body("code", equalTo("DONNEE_INVALIDE")).body("attribut", equalTo("vers"));
        assertEquals("OUVERT", etat(impact));
        assertEquals(0, transitions(impact));
    }

    @Test
    void cor10S5ImpactDUnAutreEspace() {
        UUID projetB = projet(spaceB, "b", recent(), LIB + "@1.2.0");
        publier("GHSA-ETAT-7", LIB, "0", "1.3.0");
        UUID impactB = impactDe(projetB);

        String corps = transition("alice", impactB, Map.of("vers", "CONFIRME")).statusCode(404).extract().asString();

        assertTrue(!corps.contains(projetB.toString()) && !corps.contains("GHSA-ETAT-7"), "le refus ne révèle rien");
        assertEquals("OUVERT", etat(impactB));
        assertEquals(1, baseDeTest.count("SELECT count(*) FROM refus_acces WHERE compte_id = ? AND ressource = ?"
                + " AND motif = 'NON_MEMBRE'", Api.compte("alice"),
                "POST /api/v1/impacts/" + impactB + "/transitions"));
        transition("alice", UUID.randomUUID(), Map.of("vers", "CONFIRME")).statusCode(404);
        given().contentType(ContentType.JSON).body(Map.of("vers", "CONFIRME"))
                .when().post("/api/v1/impacts/" + impactB + "/transitions").then().statusCode(401);
    }

    @Test
    void cor12S1HistoriqueConsulteParUnLecteur() {
        UUID projet = projet(spaceA, "app", recent(), LIB + "@1.2.0", "pkg:maven/org.autre/outil@1.0.0");
        UUID signal = publier("GHSA-ETAT-8", LIB, "0", "1.3.0");
        UUID impact = impactDe(projet);
        transition("jules", impact, Map.of("vers", "CONFIRME", "commentaire", "Confirmé")).statusCode(200);

        // Le composant quitte l'inventaire : la recorrélation du projet résout l'impact (COR-11-S1).
        importer(projet, recent(), "pkg:maven/org.autre/outil@1.0.0");

        assertEquals("RESOLU", etat(impact));
        Api.enTantQue("karim").when().get("/api/v1/impacts/" + impact)
                .then().statusCode(200)
                .body("etat", equalTo("RESOLU"))
                .body("signalId", equalTo(signal.toString()))
                .body("componentId", nullValue())
                .body("componentPurl", equalTo(LIB + "@1.2.0"))
                .body("componentVersion", equalTo("1.2.0"))
                .body("historique", hasSize(2))
                .body("historique[0].vers", equalTo("CONFIRME"))
                .body("historique[0].commentaire", equalTo("Confirmé"))
                .body("historique[1].de", equalTo("CONFIRME"))
                .body("historique[1].vers", equalTo("RESOLU"))
                .body("historique[1].auteur", equalTo("SYSTEME"))
                .body("historique[1].systeme", equalTo(true))
                .body("historique[1].motif", equalTo("COMPOSANT_RETIRE"));
    }

    /**
     * J5 : une résolution décidée par un utilisateur autorisé n'est pas annulée par la recorrélation (import suivant ou
     * nouvelle corrélation du signal) ; seule une résolution système peut redevenir « ouvert » (COR-11-S5).
     */
    @Test
    void j5ResolutionHumaineConserveeALaRecorrelation() {
        UUID projet = projet(spaceA, "app", recent(), LIB + "@1.2.0");
        UUID signal = publier("GHSA-ETAT-J5", LIB, "0", "1.3.0");
        UUID impact = impactDe(projet);
        transition("jules", impact, Map.of("vers", "RESOLU", "commentaire", "Atténué hors SBOM")).statusCode(200);

        importer(projet, Instant.now().minus(1, ChronoUnit.DAYS), LIB + "@1.2.0");
        engine.correlateProject(projet);
        engine.correlate(signal, Optional.empty());

        assertEquals("RESOLU", etat(impact));
        assertEquals(1, transitions(impact), "aucune réouverture système");
    }

    /**
     * COR-18-S1, COR-18-S2, INV-C3 (J5) : un impact dont le composant a quitté l'inventaire ne peut pas redevenir
     * ouvert par une transition utilisateur (409), et la transition n'est pas proposée.
     */
    @Test
    void cor18S1EtS2ImpactResoluSansComposantNonReactive() {
        UUID projet = projet(spaceA, "app", recent(), LIB + "@1.2.0", "pkg:maven/org.autre/outil@1.0.0");
        publier("GHSA-ETAT-C3", LIB, "0", "1.3.0");
        UUID impact = impactDe(projet);
        importer(projet, Instant.now().minus(1, ChronoUnit.DAYS), "pkg:maven/org.autre/outil@1.0.0");
        assertEquals("RESOLU", etat(impact));
        assertEquals("COMPOSANT_RETIRE", baseDeTest.string("SELECT reason FROM project_impact_transition WHERE impact_id = '"
                + impact + "' AND actor_system"));

        transition("jules", impact, Map.of("vers", "OUVERT"))
                .statusCode(409).body("code", equalTo("TRANSITION_INTERDITE"));
        assertEquals("RESOLU", etat(impact));
        assertEquals(1, transitions(impact));
        Api.enTantQue("jules").when().get("/api/v1/impacts/" + impact)
                .then().statusCode(200).body("transitionsPossibles", hasSize(0));
    }

    @Test
    void cor12S2ListeFiltreeParEtat() {
        UUID projet = projet(spaceA, "app", recent(), LIB + "@1.0.0", LIB + "@1.1.0", LIB + "@1.2.0");
        UUID signal = publier("GHSA-ETAT-9", LIB, "0", "1.3.0");
        List<UUID> ids = new ArrayList<>();
        for (String version : List.of("1.0.0", "1.1.0", "1.2.0")) {
            ids.add(baseDeTest.uuid("SELECT i.id FROM project_impact i JOIN component c ON c.id = i.component_id"
                    + " WHERE i.project_id = ? AND c.version = ?", projet, version));
        }
        transition("jules", ids.get(1), Map.of("vers", "ECARTE", "motif", "Code mort")).statusCode(200);
        transition("jules", ids.get(2), Map.of("vers", "RESOLU", "commentaire", "Corrigé")).statusCode(200);
        String chemin = "/api/v1/signals/" + signal + "/impacts";

        Api.enTantQue("jules").queryParam("etat", "OUVERT").when().get(chemin)
                .then().statusCode(200).body("total", equalTo(1)).body("items[0].id", equalTo(ids.get(0).toString()))
                .body("items[0].etat", equalTo("OUVERT"));
        Api.enTantQue("jules").when().get(chemin)
                .then().statusCode(200).body("total", equalTo(1)).body("items[0].etat", equalTo("OUVERT"))
                .body("items[0].historique", nullValue());
        Api.enTantQue("jules").queryParam("etat", "ECARTE").queryParam("etat", "resolu").when().get(chemin)
                .then().statusCode(200).body("total", equalTo(2));

        // Liste des impacts du projet (COR-12-S2 au sens strict) : même filtre, même défaut.
        String projetChemin = "/api/v1/projects/" + projet + "/impacts";
        Api.enTantQue("jules").queryParam("etat", "OUVERT").when().get(projetChemin)
                .then().statusCode(200).body("items", hasSize(1)).body("items[0].id", equalTo(ids.get(0).toString()))
                .body("total", equalTo(1));
        Api.enTantQue("karim").when().get(projetChemin)
                .then().statusCode(200).body("items", hasSize(1)).body("items[0].etat", equalTo("OUVERT"));
        Api.enTantQue("jules").queryParam("etat", "ECARTE").queryParam("etat", "RESOLU").when().get(projetChemin)
                .then().statusCode(200).body("items", hasSize(2));
    }

    /** COR-12-S3 : un filtre inconnu est refusé, pour les impacts d'un signal comme pour ceux d'un projet. */
    @Test
    void cor12S3EtatDeFiltreInconnu() {
        UUID projet = projet(spaceA, "app", recent(), LIB + "@1.2.0");
        UUID signal = publier("GHSA-ETAT-12-3", LIB, "0", "1.3.0");

        for (String chemin : List.of("/api/v1/signals/" + signal + "/impacts", "/api/v1/projects/" + projet + "/impacts")) {
            Api.enTantQue("jules").queryParam("etat", "INCONNU").when().get(chemin)
                    .then().statusCode(400).body("code", equalTo("DONNEE_INVALIDE")).body("attribut", equalTo("etat"))
                    .body("items", nullValue());
        }
    }

    /** COR-12-S4 : les impacts d'un projet d'un autre espace sont introuvables, avec ou sans filtre. */
    @Test
    void cor12S4ImpactsDuProjetDUnAutreEspace() {
        UUID projet = projet(spaceA, "app", recent(), LIB + "@1.2.0");
        publier("GHSA-ETAT-12-4", LIB, "0", "1.3.0");
        String chemin = "/api/v1/projects/" + projet + "/impacts";
        Api.enTantQue("karim").when().get(chemin).then().statusCode(200).body("items", hasSize(1));

        String sansFiltre = Api.enTantQue("ines").when().get(chemin).then().statusCode(404).extract().asString();
        assertEquals(1, refusNonMembre("ines", "GET " + chemin));
        String avecFiltre = Api.enTantQue("ines").queryParam("etat", "OUVERT").when().get(chemin)
                .then().statusCode(404).extract().asString();
        assertEquals(2, refusNonMembre("ines", "GET " + chemin));

        assertTrue(!(sansFiltre + avecFiltre).contains(impactDe(projet).toString())
                && !(sansFiltre + avecFiltre).contains("GHSA-ETAT-12-4"), "le refus ne révèle aucun impact");
    }

    /** COR-17-S1 : à 1 000 caractères, le motif et le commentaire sont acceptés et historisés entiers. */
    @Test
    void cor17S1MotifEtCommentaireDeMilleCaracteres() {
        UUID impact = impactOuvert("GHSA-ETAT-17-1");
        String motif = "m".repeat(LONGUEUR_MAX);
        String commentaire = "c".repeat(LONGUEUR_MAX);

        transition("jules", impact, Map.of("vers", "ECARTE", "motif", motif, "commentaire", commentaire))
                .statusCode(200)
                .body("etat", equalTo("ECARTE"))
                .body("historique", hasSize(1))
                .body("historique[0].motif", equalTo(motif))
                .body("historique[0].commentaire", equalTo(commentaire));
    }

    @Test
    void cor17S2MotifDeMilleUnCaracteres() {
        UUID impact = impactOuvert("GHSA-ETAT-17-2");

        transition("jules", impact, Map.of("vers", "ECARTE", "motif", "m".repeat(LONGUEUR_MAX + 1))).statusCode(400)
                .body("code", equalTo("DONNEE_INVALIDE")).body("attribut", equalTo("motif"));

        assertEquals("OUVERT", etat(impact));
        assertEquals(0, transitions(impact));
    }

    @Test
    void cor17S3CommentaireDeMilleUnCaracteres() {
        UUID impact = impactOuvert("GHSA-ETAT-17-3");

        transition("jules", impact, Map.of("vers", "CONFIRME", "commentaire", "x".repeat(LONGUEUR_MAX + 1))).statusCode(400)
                .body("code", equalTo("DONNEE_INVALIDE")).body("attribut", equalTo("commentaire"));

        assertEquals("OUVERT", etat(impact));
        assertEquals(0, transitions(impact));
    }

    /** COR-17-S4 : les espaces de bord ne comptent pas et ne sont pas historisés. */
    @Test
    void cor17S4EspacesDeBordNonComptes() {
        UUID impact = impactOuvert("GHSA-ETAT-17-4");
        String motif = "m".repeat(LONGUEUR_MAX);

        transition("jules", impact, Map.of("vers", "ECARTE", "motif", "   " + motif + "   ")).statusCode(200)
                .body("etat", equalTo("ECARTE"))
                .body("historique[0].motif", equalTo(motif));
    }

    /** COR-17-S5 : l'appelant d'un autre espace reçoit 404 avant tout contrôle de saisie. */
    @Test
    void cor17S5AutreEspaceAvantLaSaisie() {
        UUID projetB = projet(spaceB, "b", recent(), LIB + "@1.2.0");
        publier("GHSA-ETAT-17-5", LIB, "0", "1.3.0");
        UUID impactB = impactDe(projetB);

        transition("alice", impactB, Map.of("vers", "ECARTE", "motif", "m".repeat(LONGUEUR_MAX + 1))).statusCode(404);

        assertEquals("OUVERT", etat(impactB));
        assertEquals(1, refusNonMembre("alice", "POST /api/v1/impacts/" + impactB + "/transitions"));
    }

    /** COR-18-S3 : un impact écarté dont le composant est retiré ensuite ne se rouvre pas. */
    @Test
    void cor18S3ImpactEcarteSansComposant() {
        UUID projet = projet(spaceA, "app", recent(), LIB + "@1.2.0", AUTRE_COMPOSANT);
        publier("GHSA-ETAT-18-3", LIB, "0", "1.3.0");
        UUID impact = impactDe(projet);
        transition("jules", impact, Map.of("vers", "ECARTE", "motif", "Code mort")).statusCode(200);
        importer(projet, Instant.now().minus(1, ChronoUnit.DAYS), AUTRE_COMPOSANT);
        assertTrue(sansComposant(impact), "le composant a quitté l'inventaire");

        transition("jules", impact, Map.of("vers", "OUVERT")).statusCode(409).body("code", equalTo("TRANSITION_INTERDITE"));

        assertEquals("ECARTE", etat(impact));
        assertEquals(1, transitions(impact));
    }

    /**
     * COR-18-S4 : entre l'import qui retire le composant et la recorrélation, l'impact est encore ouvert ; cet état
     * transitoire est posé en base.
     */
    @Test
    void cor18S4ImpactOuvertSansComposantNonConfirme() {
        UUID impact = impactOuvert("GHSA-ETAT-18-4");
        baseDeTest.exec("UPDATE project_impact SET component_id = NULL WHERE id = ?", impact);

        transition("jules", impact, Map.of("vers", "CONFIRME")).statusCode(409)
                .body("code", equalTo("TRANSITION_INTERDITE"))
                .body("message", containsString("Transitions possibles : ECARTE, RESOLU."));

        assertEquals("OUVERT", etat(impact));
        assertEquals(0, transitions(impact));
    }

    /** COR-18-S5 : le composant étant présent, la réouverture refusée par COR-18-S3 est acceptée. */
    @Test
    void cor18S5ComposantPresentReouvertureAcceptee() {
        UUID impact = impactOuvert("GHSA-ETAT-18-5");
        transition("jules", impact, Map.of("vers", "ECARTE", "motif", "Code mort")).statusCode(200);

        transition("jules", impact, Map.of("vers", "OUVERT")).statusCode(200)
                .body("etat", equalTo("OUVERT"))
                .body("historique", hasSize(2))
                .body("historique[1].de", equalTo("ECARTE"))
                .body("historique[1].vers", equalTo("OUVERT"));
    }

    /** COR-18-S6 : l'appelant d'un autre espace reçoit 404 avant tout contrôle de la transition. */
    @Test
    void cor18S6AutreEspaceAvantLaTransition() {
        UUID projetB = projet(spaceB, "b", recent(), LIB + "@1.2.0", AUTRE_COMPOSANT);
        publier("GHSA-ETAT-18-6", LIB, "0", "1.3.0");
        UUID impactB = impactDe(projetB);
        importer(projetB, Instant.now().minus(1, ChronoUnit.DAYS), AUTRE_COMPOSANT);
        assertEquals("RESOLU", etat(impactB));
        assertTrue(sansComposant(impactB), "le composant a quitté l'inventaire");

        transition("alice", impactB, Map.of("vers", "OUVERT")).statusCode(404);

        assertEquals("RESOLU", etat(impactB));
        assertEquals(1, transitions(impactB), "seulement la résolution par le système");
        assertEquals(1, refusNonMembre("alice", "POST /api/v1/impacts/" + impactB + "/transitions"));
    }

    /** COR-19-S1 : deux confirmations lues dans le même état ; une seule est appliquée. */
    @RepeatedTest(10)
    void cor19S1DeuxConfirmationsSimultanees() throws Exception {
        UUID impact = impactOuvert("GHSA-ETAT-19-1");

        List<Response> reponses = demanderEnsemble(impact, Map.of("vers", "CONFIRME"), Map.of("vers", "CONFIRME"));

        reponseAcceptee(reponses);
        reponseRefusee(reponses).then().body("message", containsString("Transitions possibles : ECARTE, RESOLU."));
        assertEquals("CONFIRME", etat(impact));
        assertEquals(1, transitions(impact));
    }

    /** COR-19-S2 : deux demandes vers deux états, lues dans le même état ; l'impact porte celui de la demande acceptée. */
    @RepeatedTest(10)
    void cor19S2DemandesSimultaneesVersDeuxEtats() throws Exception {
        UUID impact = impactOuvert("GHSA-ETAT-19-2");

        List<Response> reponses = demanderEnsemble(impact, Map.of("vers", "CONFIRME"),
                Map.of("vers", "ECARTE", "motif", "Code mort"));

        String accepte = reponseAcceptee(reponses).path("etat");
        reponseRefusee(reponses);
        assertEquals(accepte, etat(impact));
        assertEquals(accepte, reponses.get(0).statusCode() == 200 ? "CONFIRME" : "ECARTE", "état de la demande acceptée");
        assertEquals(1, transitions(impact));
        assertEquals(accepte, baseDeTest.string("SELECT to_state FROM project_impact_transition WHERE impact_id = ?", impact));
    }

    /**
     * COR-18-S1, COR-19 : l'impact est résolu et perd son composant pendant qu'une confirmation attend d'écrire. Le refus ne
     * propose pas la réouverture : il est celui d'une demande faite après la résolution.
     */
    @Test
    void cor18ResolutionSansComposantPendantUneConfirmation() throws Exception {
        UUID impact = impactOuvert("GHSA-ETAT-18-7");
        CompletableFuture<Response> demande;
        try (Connection verrou = baseDeTest.connexionProprietaire();
                PreparedStatement instruction = ParametresSql.preparer(verrou,
                        "UPDATE project_impact SET state = 'RESOLU', component_id = NULL WHERE id = ?", impact)) {
            verrou.setAutoCommit(false);
            instruction.execute();
            demande = EnParallele.lancer(() -> transition("jules", impact, Map.of("vers", "CONFIRME")).extract().response());
            Awaitility.await("demande en attente du verrou de l'impact").atMost(ATTENTE_MAX)
                    .until(() -> baseDeTest.count("SELECT count(DISTINCT pid) FROM pg_locks WHERE NOT granted"),
                            enAttente -> enAttente >= 1);
            verrou.commit();
        }

        Response refus = demande.get(ATTENTE_MAX.toSeconds(), TimeUnit.SECONDS);

        refus.then().statusCode(409).body("code", equalTo("TRANSITION_INTERDITE"));
        assertEquals(transition("jules", impact, Map.of("vers", "CONFIRME")).statusCode(409).extract().asString(),
                refus.asString(), "même réponse qu'après la résolution");
        assertEquals("RESOLU", etat(impact));
    }

    /**
     * Réponses de deux demandes, de jules puis d'alice, retenues par un verrou de la ligne de l'impact : toutes deux ont
     * lu l'état de départ et attendent d'écrire quand le verrou est levé.
     */
    private List<Response> demanderEnsemble(UUID impact, Map<String, ?> deJules, Map<String, ?> dAlice) throws Exception {
        CompletableFuture<Response> premiere;
        CompletableFuture<Response> seconde;
        try (Connection verrou = baseDeTest.connexionProprietaire();
                PreparedStatement instruction = ParametresSql.preparer(verrou,
                        "SELECT 1 FROM project_impact WHERE id = ? FOR UPDATE", impact)) {
            verrou.setAutoCommit(false);
            instruction.execute();
            premiere = EnParallele.lancer(() -> transition("jules", impact, deJules).extract().response());
            seconde = EnParallele.lancer(() -> transition("alice", impact, dAlice).extract().response());
            Awaitility.await("deux demandes en attente du verrou de l'impact").atMost(ATTENTE_MAX)
                    .until(() -> baseDeTest.count("SELECT count(DISTINCT pid) FROM pg_locks WHERE NOT granted"),
                            enAttente -> enAttente >= 2);
            verrou.rollback();
        }
        return List.of(premiere.get(ATTENTE_MAX.toSeconds(), TimeUnit.SECONDS),
                seconde.get(ATTENTE_MAX.toSeconds(), TimeUnit.SECONDS));
    }

    private static Response reponseAcceptee(List<Response> reponses) {
        return seuleReponse(reponses, 200);
    }

    private static Response reponseRefusee(List<Response> reponses) {
        Response refusee = seuleReponse(reponses, 409);
        refusee.then().body("code", equalTo("TRANSITION_INTERDITE"));
        return refusee;
    }

    private static Response seuleReponse(List<Response> reponses, int statut) {
        List<Response> trouvees = reponses.stream().filter(reponse -> reponse.statusCode() == statut).toList();
        assertEquals(1, trouvees.size(), () -> "une seule réponse " + statut + " attendue, statuts : "
                + reponses.stream().map(Response::statusCode).toList());
        return trouvees.get(0);
    }

    /**
     * Garde-fou en base (COR-10-S2) : sous argos_app, un LECTEUR ou un non-membre ne peut ni modifier l'état ni écrire
     * l'historique, même par une requête directe ; un CONTRIBUTEUR le peut. L'historique n'est lisible que des membres.
     */
    @Test
    void rlsLecteurNePeutPasModifierLEtat() throws Exception {
        UUID projet = projet(spaceA, "app", recent(), LIB + "@1.2.0");
        publier("GHSA-ETAT-RLS", LIB, "0", "1.3.0");
        UUID impact = impactDe(projet);
        String majEtat = "UPDATE project_impact SET state = 'ECARTE' WHERE id = '" + impact + "'";

        assertEquals(0, (int) this.<Integer>sousArgosApp(Api.compte("karim"), instruction -> instruction.executeUpdate(majEtat)),
                "lecteur : aucune ligne");
        assertEquals(0, (int) this.<Integer>sousArgosApp(Api.compte("ines"), instruction -> instruction.executeUpdate(majEtat)),
                "non-membre : aucune ligne");
        assertEquals("OUVERT", etat(impact));
        UUID karim = Api.compte("karim");
        SQLException refus = assertThrows(SQLException.class, () -> sousArgosApp(karim, instruction -> instruction.executeUpdate(
                "INSERT INTO project_impact_transition(id, impact_id, workspace_id, from_state, to_state, actor_account_id,"
                        + " actor_system, reason, occurred_at) VALUES (gen_random_uuid(), '" + impact + "', '" + spaceA
                        + "', 'OUVERT', 'ECARTE', '" + karim + "', false, 'forcé', now())")));
        assertEquals("42501", refus.getSQLState(), "politique d'insertion de l'historique");
        SQLException colonne = assertThrows(SQLException.class, () -> sousArgosApp(Api.compte("jules"),
                instruction -> instruction.executeUpdate("UPDATE project_impact SET level = 'EXACT' WHERE id = '" + impact + "'")));
        assertEquals("42501", colonne.getSQLState(), "seule la colonne state est modifiable");

        assertEquals(1, (int) this.<Integer>sousArgosApp(Api.compte("jules"), instruction -> instruction.executeUpdate(
                "UPDATE project_impact SET state = 'CONFIRME' WHERE id = '" + impact + "'")), "contributeur");

        transition("jules", impact, Map.of("vers", "RESOLU")).statusCode(200);
        assertEquals(1L, (long) sousArgosApp(Api.compte("karim"), instruction -> compter(instruction,
                "SELECT count(*) FROM project_impact_transition")), "historique lisible d'un membre");
        assertEquals(0L, (long) sousArgosApp(Api.compte("ines"), instruction -> compter(instruction,
                "SELECT count(*) FROM project_impact_transition")), "historique invisible d'un non-membre");
    }

    /**
     * Migration V20 : un impact écrit sans état est OUVERT, son instantané paquet / PURL / version suit le composant,
     * le retrait du composant met la référence à nul sans supprimer l'impact, et l'état est contraint.
     */
    @Test
    void migrationV20EtatParDefautInstantaneEtRetraitDuComposant() {
        UUID projet = projet(spaceA, "app", recent(), LIB + "@1.2.0");
        publier("GHSA-ETAT-V20", LIB, "0", "1.3.0");
        UUID impact = impactDe(projet);
        baseDeTest.exec("DELETE FROM project_impact_transition");
        baseDeTest.exec("""
                CREATE TEMP TABLE copie AS SELECT * FROM project_impact;
                DELETE FROM project_impact;
                INSERT INTO project_impact(id, signal_id, signal_version_id, project_id, workspace_id, component_id, level,
                       method, transitive, inventory_origin, inventory_date, provenance, created_at, updated_at)
                SELECT id, signal_id, signal_version_id, project_id, workspace_id, component_id, level, method, transitive,
                       inventory_origin, inventory_date, provenance, created_at, updated_at FROM copie;
                DROP TABLE copie;
                """);

        assertEquals("OUVERT", etat(impact));
        assertEquals(LIB + "|" + LIB + "@1.2.0|1.2.0", baseDeTest.string("SELECT package_key || '|' || component_purl || '|'"
                + " || component_version FROM project_impact WHERE id = ?", impact));
        baseDeTest.exec("UPDATE project_impact SET state = 'RESOLU' WHERE id = ?", impact);
        baseDeTest.exec("DELETE FROM component WHERE project_id = ?", projet);
        assertEquals(1, baseDeTest.count("SELECT count(*) FROM project_impact WHERE id = ? AND component_id IS NULL"
                + " AND component_purl = ?", impact, LIB + "@1.2.0"));
        IllegalStateException erreur = assertThrows(IllegalStateException.class,
                () -> baseDeTest.exec("UPDATE project_impact SET state = 'CLOS'"));
        assertEquals("23514", ((SQLException) erreur.getCause()).getSQLState());
        IllegalStateException motif = assertThrows(IllegalStateException.class, () -> baseDeTest.exec(
                "INSERT INTO project_impact_transition(id, impact_id, workspace_id, from_state, to_state, actor_system,"
                        + " occurred_at) VALUES (gen_random_uuid(), ?, ?, 'OUVERT', 'ECARTE', true, now())",
                impact, spaceA));
        assertEquals("23514", ((SQLException) motif.getCause()).getSQLState(), "écarter sans motif refusé en base");
    }

    @Test
    void contratOpenApiDesTransitions() {
        Api.enTantQue("alice").queryParam("format", "json")
                .when().get("/q/openapi")
                .then().statusCode(200)
                .body("paths.'/api/v1/impacts/{id}/transitions'.post.responses.keySet()",
                        hasItems("200", "400", "403", "404", "409"))
                .body("paths.'/api/v1/signals/{id}/impacts'.get.parameters.name", hasItems("etat", "page", "size"))
                .body("components.schemas.DemandeTransitionImpact.properties.keySet()",
                        hasItems("vers", "motif", "commentaire"))
                .body("components.schemas.ImpactView.properties.keySet()",
                        hasItems("level", "etat", "historique", "transitionsPossibles"))
                .body("components.schemas.TransitionView.properties.keySet()",
                        hasItems("de", "vers", "auteur", "motif", "commentaire", "date"));
    }

    private interface Requete<T> {
        T executer(Statement instruction) throws SQLException;
    }

    /** Exécute la requête sous argos_app avec le compte donné, dans une transaction validée si elle réussit. */
    private <T> T sousArgosApp(UUID compte, Requete<T> requete) throws SQLException {
        try (Connection connexion = dataSource.getConnection(); Statement instruction = connexion.createStatement()) {
            connexion.setAutoCommit(false);
            try {
                instruction.execute("SET LOCAL ROLE argos_app");
                instruction.execute("SELECT set_config('argos.compte_courant', '" + compte + "', true)");
                T resultat = requete.executer(instruction);
                connexion.commit();
                return resultat;
            } catch (SQLException erreur) {
                connexion.rollback();
                throw erreur;
            } finally {
                connexion.setAutoCommit(true);
            }
        }
    }

    private static long compter(Statement instruction, String sql) throws SQLException {
        try (ResultSet resultat = instruction.executeQuery(sql)) {
            resultat.next();
            return resultat.getLong(1);
        }
    }
}
