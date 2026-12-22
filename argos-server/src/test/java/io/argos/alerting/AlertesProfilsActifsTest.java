package io.argos.alerting;

import static org.hamcrest.Matchers.equalTo;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import jakarta.inject.Inject;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.argos.ingestion.SourceSynchronizer;
import io.argos.inventory.InventoryService;
import io.argos.inventory.ProjectDirectory;
import io.argos.testsupport.Api;
import io.argos.testsupport.Asynchrone;
import io.argos.testsupport.Fixtures;
import io.argos.testsupport.PassageCorrelation;
import io.argos.testsupport.StubServer;
import io.argos.testsupport.TestDb;
import io.quarkus.mailer.MockMailbox;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;

/**
 * Alertes et résumés limités aux profils actifs du destinataire (ALR-11, ARCH-0060). Chaîne réelle : collecte OSV simulée,
 * corrélation, choix des profils et abonnements par l'API, évaluation des règles, résumés et boîte aux lettres simulée.
 * jules est LECTEUR de l'espace d'alice et destinataire des messages.
 */
@QuarkusTest
@QuarkusTestResource(StubServer.class)
class AlertesProfilsActifsTest {

    private static final String LIB = "pkg:maven/org.exemple/lib";
    private static final String DESTINATAIRE = "jules";
    private static final String ADRESSE = "jules@argos.test";
    private static final String DEVELOPPEUR = "developpeur";
    private static final String EXPERT_METIER = "expert-metier";
    private static final List<Map<String, String>> GRAVITE_HAUTE = List.of(Map.of("type", "SEVERITY", "value", "HIGH"));

    /** Paquet npm à portée : le SBOM le déclare encodé, le critère et la clé du paquet portent « @ ». */
    private static final String NPM_DECLARE = "pkg:npm/%40exemple/lib";
    private static final List<Map<String, String>> PAQUET_NPM =
            List.of(Map.of("type", "PACKAGE", "value", "pkg:npm/@exemple/lib"));

    @Inject
    TestDb baseDeTest;

    @Inject
    Asynchrone asynchrone;

    @Inject
    ProjectDirectory projects;

    @Inject
    InventoryService inventories;

    @Inject
    SourceSynchronizer synchronizer;

    @Inject
    PassageCorrelation passageCorrelation;

    @Inject
    ResumesPeriodiques resumes;

    @Inject
    EnvoiAlertes envoi;

    @Inject
    MockMailbox mailbox;

    private UUID espace;
    private int versionAvis;

    @BeforeEach
    void preparer() {
        baseDeTest.reset();
        mailbox.clear();
        espace = Api.nouvelEspace("alice", "Espace des profils actifs");
        Api.compte(DESTINATAIRE);
        Api.ajouterMembre("alice", espace.toString(), DESTINATAIRE, "LECTEUR");
        activer(DEVELOPPEUR, EXPERT_METIER);
        UUID projet = projects.create(espace, "app", null, null);
        inventories.importSbom(projet, Fixtures.cyclonedx("1.6", Instant.now().minus(2, ChronoUnit.DAYS).toString(),
                List.<String[]>of(new String[] {"c0", LIB + "@1.2.0"},
                new String[] {"c1", NPM_DECLARE + "@1.2.0"}), List.of("c0", "c1")).getBytes(StandardCharsets.UTF_8), "ci");
        asynchrone.attendre();
        versionAvis = 10;
    }

    @AfterEach
    void retablirLeProfilParDefaut() {
        activer(DEVELOPPEUR);
    }

    private static void activer(String... profils) {
        Api.enTantQue(DESTINATAIRE).contentType(ContentType.JSON).body(Map.of("profilsActifs", List.of(profils)))
                .when().put("/api/v1/preferences/profils").then().statusCode(200);
    }

    /** Abonnement personnel du destinataire au canal e-mail, rattaché au profil donné. */
    private static String regle(String frequence, String profil) {
        return regle("email", frequence, profil, GRAVITE_HAUTE);
    }

    private static String regle(String canal, String frequence, String profil, List<Map<String, String>> filtres) {
        return Api.enTantQue(DESTINATAIRE).contentType(ContentType.JSON)
                .body(Map.of("scope", "PERSONAL", "filters", filtres, "channel", canal, "frequency", frequence,
                        "mandatory", false, "profil", profil))
                .when().post("/api/v1/subscriptions").then().statusCode(201).body("profil", equalTo(profil)).extract().path("id");
    }

    /** Abonnement obligatoire de l'espace au canal e-mail. */
    private void regleDEquipe(String frequence) {
        Api.enTantQue("alice").contentType(ContentType.JSON)
                .body(Map.of("scope", "TEAM", "teamWorkspaceId", espace.toString(), "filters", GRAVITE_HAUTE,
                        "channel", "email", "frequency", frequence, "mandatory", true))
                .when().post("/api/v1/subscriptions").then().statusCode(201);
    }

    private void publierNpm(String identifiant) {
        publier(identifiant, "CRITICAL", "npm", "@exemple/lib", NPM_DECLARE);
    }

    /** Collecte et corrèle un avis critique, évalue les règles, puis passe la tâche d'envoi (ALR-10-S2). */
    private void publier(String identifiant) {
        publier(identifiant, "CRITICAL", "Maven", "org.exemple:lib", LIB);
    }

    private void publier(String identifiant, String gravite, String ecosysteme, String nom, String purl) {
        String modifie = "2026-11-" + (versionAvis++) + "T00:00:00Z";
        Fixtures.stubOsv(identifiant, modifie, Fixtures.osv(identifiant, modifie, ecosysteme, nom, purl, "0", "1.3.0")
                .replace("\"severity\":\"HIGH\"", "\"severity\":\"" + gravite + "\""));
        synchronizer.synchronize("OSV");
        passageCorrelation.executer();
        asynchrone.attendre();
        envoi.traiterEnAttente(Instant.now());
        assertEquals(1, baseDeTest.count("SELECT count(*) FROM project_impact i JOIN signal s ON s.id = i.signal_id"
                + " WHERE s.external_id = ?", identifiant), "le signal est corrélé");
    }

    private long alertesDuSignal(String identifiant) {
        return baseDeTest.count("SELECT count(*) FROM alerte a JOIN signal s ON s.id = a.signal_id"
                + " WHERE a.nature = 'IMMEDIATE' AND s.external_id = ?", identifiant);
    }

    private long elementsDeResume() {
        return baseDeTest.count("SELECT count(*) FROM resume_element");
    }

    private List<UUID> composer(String frequence) {
        return resumes.composer(frequence, Instant.now().plus(1, ChronoUnit.DAYS)).resultats();
    }

    @Test
    void alr11S1AucuneAlerteImmediateAuTitreDUnProfilDesactive() {
        regle("immediate", DEVELOPPEUR);
        activer(EXPERT_METIER);

        publier("GHSA-PRF-IMM");

        assertEquals(0, alertesDuSignal("GHSA-PRF-IMM"));
        assertEquals(0, elementsDeResume(), "aucune mention dans un résumé non plus");
        assertTrue(mailbox.getMailsSentTo(ADRESSE).isEmpty());
    }

    @Test
    void alr11S2AucunElementDeResumeAuTitreDUnProfilDesactive() {
        regle("daily", DEVELOPPEUR);
        activer(EXPERT_METIER);

        publier("GHSA-PRF-RES");

        assertEquals(0, elementsDeResume());
        assertTrue(composer("DAILY").isEmpty());
    }

    @Test
    void alr12S1ElementEnAttenteRetireSiLeProfilEstDesactiveAvantLeResume() {
        regle("weekly", DEVELOPPEUR);
        publier("GHSA-PRF-ATT");
        assertEquals(1, elementsDeResume());

        activer(EXPERT_METIER);

        assertTrue(composer("WEEKLY").isEmpty());
        assertEquals(0, elementsDeResume(), "élément retiré du résumé");
        assertTrue(mailbox.getMailsSentTo(ADRESSE).isEmpty());
    }

    @Test
    void alr12S2ElementEnAttenteGardeSiUnAbonnementDUnProfilActifLeRetient() {
        regle("weekly", DEVELOPPEUR);
        regle("weekly", EXPERT_METIER);
        publier("GHSA-PRF-DEUX");

        activer(EXPERT_METIER);

        assertEquals(1, composer("WEEKLY").size());
        assertTrue(mailbox.getMailsSentTo(ADRESSE).get(0).getText().contains("GHSA-PRF-DEUX"));
    }

    /** Le critère de paquet se compare à la clé normalisée, comme à l'évaluation : l'élément du profil actif reste. */
    @Test
    void alr12S2PaquetNpmAPorteeRetenuParUnProfilActif() {
        regle("weekly", DEVELOPPEUR);
        regle("email", "weekly", EXPERT_METIER, PAQUET_NPM);
        publierNpm("GHSA-PRF-NPM-GARDE");
        publier("GHSA-PRF-NPM-AUTRE");
        assertEquals(2, elementsDeResume());

        activer(EXPERT_METIER);

        assertEquals(1, composer("WEEKLY").size());
        String corps = mailbox.getMailsSentTo(ADRESSE).get(0).getText();
        assertTrue(corps.contains("GHSA-PRF-NPM-GARDE"), corps);
        assertFalse(corps.contains("GHSA-PRF-NPM-AUTRE"), "élément du seul profil désactivé retiré");
    }

    @Test
    void alr12S1PaquetNpmAPorteeDUnProfilDesactive() {
        regle("email", "weekly", DEVELOPPEUR, PAQUET_NPM);
        publierNpm("GHSA-PRF-NPM-RETIRE");
        assertEquals(1, elementsDeResume());

        activer(EXPERT_METIER);

        assertTrue(composer("WEEKLY").isEmpty());
    }

    /** Seul un abonnement de même canal et de même fréquence garde l'élément dans le résumé. */
    @Test
    void alr12S1AutreFrequenceOuAutreCanalNeGardePasLElement() {
        regle("weekly", DEVELOPPEUR);
        regle("daily", EXPERT_METIER);
        regle("desktop", "weekly", EXPERT_METIER, GRAVITE_HAUTE);
        publier("GHSA-PRF-CROISE");
        assertEquals(3, elementsDeResume());

        activer(EXPERT_METIER);

        assertEquals(1, composer("WEEKLY").size(), "résumé du poste seulement");
        assertTrue(mailbox.getMailsSentTo(ADRESSE).isEmpty());
        assertEquals(1, composer("DAILY").size());
    }

    /** Règle immédiate dont la gravité minimale n'est pas atteinte : son élément attend dans le résumé quotidien. */
    @Test
    void alr12S1ElementDUneRegleImmediateSousLeSeuil() {
        regle("immediate", DEVELOPPEUR);
        publier("GHSA-PRF-SEUIL", "LOW", "Maven", "org.exemple:lib", LIB);
        assertEquals(1, elementsDeResume());

        activer(EXPERT_METIER);

        assertTrue(composer("DAILY").isEmpty());
    }

    @Test
    void alr12S2ElementRetenuParUnAbonnementDEquipe() {
        regle("weekly", DEVELOPPEUR);
        regleDEquipe("weekly");
        publier("GHSA-PRF-SOCLE");

        activer(EXPERT_METIER);

        assertEquals(1, composer("WEEKLY").stream().filter(alerte -> baseDeTest.count(
                "SELECT count(*) FROM alerte WHERE id = ? AND compte_id = ?", alerte, Api.compte(DESTINATAIRE)) == 1).count());
    }

    /** Suspendre un abonnement ne retire pas les éléments déjà en attente. */
    @Test
    void elementEnAttenteDUnAbonnementSuspenduGarde() {
        String abonnement = regle("weekly", DEVELOPPEUR);
        publier("GHSA-PRF-SUSPENDU");
        Api.enTantQue(DESTINATAIRE).when().post("/api/v1/subscriptions/" + abonnement + "/suspension").then().statusCode(200);

        assertEquals(1, composer("WEEKLY").size());
    }

    @Test
    void alr11S3ReactivationSansPerteNiRejeu() {
        String abonnement = regle("immediate", DEVELOPPEUR);
        activer(EXPERT_METIER);
        publier("GHSA-PRF-AVANT");

        activer(DEVELOPPEUR, EXPERT_METIER);
        publier("GHSA-PRF-APRES");

        Api.enTantQue(DESTINATAIRE).when().get("/api/v1/subscriptions").then().statusCode(200)
                .body("find { it.id == '" + abonnement + "' }.state", equalTo("ACTIVE"));
        assertEquals(1, alertesDuSignal("GHSA-PRF-APRES"));
        assertEquals(0, alertesDuSignal("GHSA-PRF-AVANT"), "la période d'inactivité n'est pas rejouée");
    }

    @Test
    void alr11S4AbonnementDEquipeIndependantDesProfils() {
        regleDEquipe("immediate");
        activer(EXPERT_METIER);

        publier("GHSA-PRF-EQUIPE");

        assertEquals(1, mailbox.getMailsSentTo(ADRESSE).size());
    }

    /** Un compte sans profil enregistré a les profils par défaut de la plateforme : ses alertes partent. */
    @Test
    void alr11S5ProfilsParDefautSansChoixEnregistre() {
        regle("immediate", DEVELOPPEUR);
        baseDeTest.exec("DELETE FROM workspace_preference_utilisateur WHERE compte_id = ?::uuid",
                Api.compte(DESTINATAIRE).toString());

        publier("GHSA-PRF-DEFAUT");

        assertEquals(1, alertesDuSignal("GHSA-PRF-DEFAUT"));
    }
}
