package io.argos.alerting;

import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.logging.Handler;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

import jakarta.inject.Inject;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.argos.commun.ErreurBase;
import io.argos.commun.Jdbc;
import io.argos.impact.CorrelationEngine;
import io.argos.impact.ImpactsTraites;
import io.argos.ingestion.SourceSynchronizer;
import io.argos.inventory.InventoryService;
import io.argos.inventory.ProjectDirectory;
import io.argos.testsupport.Api;
import io.argos.testsupport.DataSourceEnPanne;
import io.argos.testsupport.Substitution;
import io.argos.testsupport.Fixtures;
import io.argos.testsupport.PassageCorrelation;
import io.argos.testsupport.StubServer;
import io.argos.testsupport.Asynchrone;
import io.argos.testsupport.TestDb;
import io.quarkus.mailer.MockMailbox;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;

/**
 * Aucune alerte pour un impact écarté ou résolu (changement automatiser-chaine-veille, volet C, tâche 3.4 ; ALR-07,
 * décision J5 du porteur du projet, 2026-11-19). Chaîne réelle : collecte OSV simulée, corrélation, transitions par
 * l'API avec des jetons réels, évaluation des règles, résumés et envoi par la boîte aux lettres simulée.
 */
@QuarkusTest
@QuarkusTestResource(StubServer.class)
class AlertesImpactsTraitesTest {

    private static final String LIB = "pkg:maven/org.exemple/lib";
    private static final String HAUTE = "[{\"type\":\"SEVERITY\",\"value\":\"HIGH\"}]";

    /** Comptage des alertes par nature, canal et état ; un critère nul n'est pas appliqué. */
    private static final String ALERTES = """
            SELECT count(*) FROM alerte
            WHERE (?::varchar IS NULL OR nature = ?) AND (?::varchar IS NULL OR canal = ?) AND (?::varchar IS NULL OR etat = ?)
            """;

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
    CorrelationEngine engine;

    @Inject
    ResumesPeriodiques resumes;

    @Inject
    EnvoiAlertes envoi;

    @Inject
    MockMailbox mailbox;

    @Inject
    AlertesSansObjet alertesSansObjet;

    private UUID espace;
    private int versionAvis;

    /** alice administre l'espace ; jules y est LECTEUR (destinataire), karim CONTRIBUTEUR (traite les impacts). */
    @BeforeEach
    void reset() {
        baseDeTest.reset();
        espace = Api.nouvelEspace("alice", "Espace alertes traitées");
        Api.compte("jules");
        Api.compte("karim");
        Api.ajouterMembre("alice", espace.toString(), "jules", "LECTEUR");
        Api.ajouterMembre("alice", espace.toString(), "karim", "CONTRIBUTEUR");
        versionAvis = 10;
    }

    private UUID projet(String nom, Instant genere, String... purls) {
        UUID projet = projects.create(espace, nom, null, null);
        importer(projet, genere, purls);
        return projet;
    }

    private void importer(UUID projet, Instant genere, String... purls) {
        List<String[]> composants = new ArrayList<>();
        for (int indice = 0; indice < purls.length; indice++) {
            composants.add(new String[] {"c" + indice, purls[indice]});
        }
        inventories.importSbom(projet, Fixtures.cyclonedx("1.6", genere.toString(), composants, List.of("c0"))
                .getBytes(StandardCharsets.UTF_8), "ci");
        asynchrone.attendre();
    }

    private UUID publier(String id, String corrige) {
        String modifie = "2026-11-" + (versionAvis++) + "T00:00:00Z";
        String json = Fixtures.osv(id, modifie, "Maven", "org.exemple:lib", LIB, "0", corrige)
                .replace("\"severity\":\"HIGH\"", "\"severity\":\"CRITICAL\"");
        Fixtures.stubOsv(id, modifie, json);
        synchronizer.synchronize("OSV");
        passageCorrelation.executer();
        asynchrone.attendre();
        // Passage de la tâche planifiée d'envoi, qui diffuse les alertes en attente (ALR-10-S2).
        envoi.traiterEnAttente(Instant.now());
        return baseDeTest.uuid("SELECT id FROM signal WHERE external_id = ?", id);
    }

    private static void regle(String utilisateur, String canal, String frequence) {
        Api.enTantQue(utilisateur).contentType(ContentType.JSON)
                .body("{\"scope\":\"PERSONAL\",\"filters\":" + HAUTE + ",\"channel\":\"" + canal + "\",\"frequency\":\""
                        + frequence + "\",\"mandatory\":false}")
                .when().post("/api/v1/subscriptions").then().statusCode(201);
    }

    private static void transition(String utilisateur, UUID impact, Map<String, String> corps) {
        Api.enTantQue(utilisateur).contentType(ContentType.JSON).body(corps)
                .when().post("/api/v1/impacts/" + impact + "/transitions").then().statusCode(200);
    }

    /** Nombre d'alertes de la nature, du canal et de l'état donnés ; un critère nul n'est pas appliqué. */
    private long alertes(String nature, String canal, String etat) {
        return baseDeTest.count(ALERTES, nature, nature, canal, canal, etat, etat);
    }

    private static Instant recent() {
        return Instant.now().minus(2, ChronoUnit.DAYS);
    }

    @Test
    void alr07S1ImpactEcarteAvantLaRemiseAuPoste() {
        UUID projet = projet("app", recent(), LIB + "@1.2.0");
        regle("jules", "desktop", "immediate");
        publier("GHSA-ALR7-1", "1.3.0");
        assertEquals(1, alertes(null, "DESKTOP", "EN_ATTENTE"), "alerte en attente de remise au poste");
        UUID impact = baseDeTest.uuid("SELECT id FROM project_impact WHERE project_id = ?", projet);

        transition("karim", impact, Map.of("vers", "ECARTE", "motif", "Bibliothèque non chargée en production"));

        assertEquals(1, alertes(null, "DESKTOP", "ANNULEE"));
        Api.enTantQue("jules").queryParam("canal", "DESKTOP").queryParam("etat", "EN_ATTENTE")
                .when().get("/api/v1/alertes").then().statusCode(200).body("$", empty());
    }

    @Test
    void alr07S4ImpactRouvert() {
        UUID projet = projet("app", recent(), LIB + "@1.2.0");
        regle("jules", "desktop", "immediate");
        UUID signal = publier("GHSA-ALR7-ROUVERT", "1.3.0");
        UUID alerte = baseDeTest.uuid("SELECT id FROM alerte WHERE canal = 'DESKTOP'");
        UUID impact = baseDeTest.uuid("SELECT id FROM project_impact WHERE project_id = ?", projet);
        transition("karim", impact, Map.of("vers", "ECARTE", "motif", "Bibliothèque non chargée en production"));
        assertEquals(1, alertes(null, "DESKTOP", "ANNULEE"));

        // Rouvert par un contributeur puis recorrélé : l'impact redevient éligible (ALR-07, ALR-01).
        transition("karim", impact, Map.of("vers", "OUVERT"));
        engine.correlate(signal, Optional.empty());
        asynchrone.attendre();
        assertEquals(1, alertes(null, "DESKTOP", "EN_ATTENTE"), "alerte remise en attente");
        assertEquals(alerte, baseDeTest.uuid("SELECT id FROM alerte WHERE etat = 'EN_ATTENTE'"), "même alerte (ALR-03)");
        assertEquals(1, alertes("IMMEDIATE", null, null));
    }

    @Test
    void alr07S3RemiseConfirmeeApresLAnnulation() {
        UUID projet = projet("app", recent(), LIB + "@1.2.0");
        regle("jules", "desktop", "immediate");
        publier("GHSA-ALR7-REMISE", "1.3.0");
        String alerte = baseDeTest.string("SELECT id FROM alerte WHERE canal = 'DESKTOP'");
        UUID impact = baseDeTest.uuid("SELECT id FROM project_impact WHERE project_id = ?", projet);
        transition("karim", impact, Map.of("vers", "ECARTE", "motif", "Bibliothèque non chargée en production"));
        assertEquals(1, alertes(null, "DESKTOP", "ANNULEE"));

        // Le poste a lu l'alerte avant son annulation et confirme sa remise après.
        Api.enTantQue("jules").when().post("/api/v1/alertes/" + alerte + "/remise")
                .then().statusCode(200).body("etat", equalTo("ANNULEE")).body("envoyeLe", nullValue());

        assertEquals(1, alertes(null, "DESKTOP", "ANNULEE"), "une alerte annulée n'est pas marquée envoyée");
    }

    @Test
    void alr07S1AlerteEmailEnAttenteNonEnvoyee() {
        projet("app", recent(), LIB + "@1.2.0");
        regle("jules", "email", "immediate");
        publier("GHSA-ALR7-2", "1.3.0");
        assertEquals(1, alertes(null, "EMAIL", "ENVOYEE"));
        UUID impact = baseDeTest.uuid("SELECT id FROM project_impact");
        // Alerte en attente d'une nouvelle tentative d'envoi, comme après un échec SMTP.
        baseDeTest.exec("UPDATE alerte SET etat = 'EN_ATTENTE', envoye_le = NULL, prochain_essai = now() - interval '1 minute'");
        mailbox.clear();

        transition("karim", impact, Map.of("vers", "ECARTE", "motif", "Faux positif"));
        assertEquals(1, alertes(null, "EMAIL", "ANNULEE"));

        // Garde-fou de l'envoi, si l'annulation n'avait pas eu lieu : l'alerte n'est pas diffusée.
        baseDeTest.exec("UPDATE alerte SET etat = 'EN_ATTENTE'");
        Map<UUID, EnvoiAlertes.Issue> issues = envoi.traiterEnAttente(Instant.now());
        assertEquals(List.of(EnvoiAlertes.Issue.IGNOREE), List.copyOf(issues.values()));
        assertEquals(1, alertes(null, "EMAIL", "ANNULEE"));
        assertTrue(mailbox.getMailsSentTo("jules@argos.test").isEmpty(), "aucune alerte envoyée à jules");
    }

    @Test
    void impactEcarteJamaisEvalueParUneNouvelleCorrelation() {
        UUID projet = projet("app", recent(), LIB + "@1.2.0");
        publier("GHSA-ALR7-3", "1.3.0");
        UUID impact = baseDeTest.uuid("SELECT id FROM project_impact WHERE project_id = ?", projet);
        transition("karim", impact, Map.of("vers", "ECARTE", "motif", "Code mort"));
        regle("jules", "email", "immediate");

        publier("GHSA-ALR7-3", "1.4.0");

        assertEquals("ECARTE", baseDeTest.string("SELECT state FROM project_impact WHERE id = ?", impact));
        assertEquals(0, alertes("IMMEDIATE", null, null), "aucune alerte pour un impact écarté");
        assertTrue(mailbox.getMailsSentTo("jules@argos.test").isEmpty());
    }

    @Test
    void alr07S2ResumeSansImpactResolu() {
        UUID projet = projet("app", Instant.now().minus(40, ChronoUnit.DAYS), LIB + "@1.2.0", "pkg:maven/org.autre/outil@1.0.0");
        regle("jules", "email", "daily");
        publier("GHSA-ALR7-4", "1.3.0");
        UUID impact = baseDeTest.uuid("SELECT id FROM project_impact WHERE project_id = ?", projet);
        assertEquals("PROBABLE", baseDeTest.string("SELECT level FROM project_impact WHERE id = ?", impact));
        assertEquals(1, baseDeTest.count("SELECT count(*) FROM resume_element WHERE frequence = 'DAILY'"));

        // Résolu par le système avant l'heure du résumé : le composant quitte l'inventaire.
        importer(projet, recent(), "pkg:maven/org.autre/outil@1.0.0");
        assertEquals("RESOLU", baseDeTest.string("SELECT state FROM project_impact WHERE id = ?", impact));

        List<UUID> crees = resumes.composer("DAILY", Instant.now().plus(1, ChronoUnit.DAYS)).resultats();

        assertTrue(crees.isEmpty(), "aucun résumé sans élément restant (ALR-04)");
        assertEquals(0, alertes("DAILY", null, null));
        assertEquals(0, baseDeTest.count("SELECT count(*) FROM resume_element"), "élément retiré du résumé");
        assertTrue(mailbox.getMailsSentTo("jules@argos.test").isEmpty());
    }

    /** Retient les traces d'erreur émises par un journal, le temps d'un test. */
    private static final class Traces extends Handler {

        private final List<LogRecord> erreurs = new ArrayList<>();

        @Override
        public void publish(LogRecord trace) {
            if (trace.getThrown() != null) {
                erreurs.add(trace);
            }
        }

        @Override
        public void flush() {
            // Rien à vider : les traces sont gardées en mémoire.
        }

        @Override
        public void close() {
            // Rien à libérer.
        }
    }

    /**
     * Frontière d'erreur de l'observateur (arc42 §8.5) : une panne d'accès aux données pendant l'annulation est
     * journalisée avec sa cause et ne remonte pas au traitement des impacts, déjà validé.
     */
    @Test
    void panneDAccesAuxDonneesJournaliseeSansRemonter() {
        Jdbc enPanne = new Jdbc();
        Substitution.remplacer(enPanne, "dataSource", DataSourceEnPanne.creer());
        Logger journal = Logger.getLogger(AlertesSansObjet.class.getName());
        Traces traces = new Traces();
        journal.addHandler(traces);
        try (Substitution substitution = Substitution.remplacer(alertesSansObjet, "jdbc", enPanne)) {
            assertDoesNotThrow(() -> alertesSansObjet.surImpactsTraites(new ImpactsTraites(UUID.randomUUID())));
        } finally {
            journal.removeHandler(traces);
        }

        assertEquals(1, traces.erreurs.size());
        assertInstanceOf(ErreurBase.class, traces.erreurs.get(0).getThrown());
    }
}
