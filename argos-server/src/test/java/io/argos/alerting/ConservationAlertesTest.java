package io.argos.alerting;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

import jakarta.inject.Inject;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.argos.conservation.PurgesConservation;
import io.argos.ingestion.SourceSynchronizer;
import io.argos.inventory.InventoryService;
import io.argos.inventory.ProjectDirectory;
import io.argos.observabilite.BilanPassage;
import io.argos.testsupport.Api;
import io.argos.testsupport.Asynchrone;
import io.argos.testsupport.Fixtures;
import io.argos.testsupport.PassageCorrelation;
import io.argos.testsupport.StubServer;
import io.argos.testsupport.TestDb;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;

/**
 * Conservation des alertes (EXP-26-S3, S4, S7 à S9) : les résumés envoyés et les alertes annulées de plus de 180 jours sont
 * supprimés avec leurs éléments, sans nouvel envoi ; une alerte immédiate envoyée reste et n'est jamais réémise
 * (ALR-03). Chaîne réelle : collecte OSV simulée, corrélation, évaluation des règles, composition des résumés.
 */
@QuarkusTest
@QuarkusTestResource(StubServer.class)
class ConservationAlertesTest {

    private static final String LIB = "pkg:maven/org.exemple/conservee";
    private static final String AVIS = "GHSA-CONSERVATION";
    private static final int ANCIENNE_JOURS = 200;
    private static final int RECENTE_JOURS = 30;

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
    PurgesConservation purges;

    @Inject
    EnvoiAlertes envoi;

    private int revision;

    @BeforeEach
    void preparer() {
        baseDeTest.reset();
        revision = 10;
        UUID espace = Api.nouvelEspace("alice", "Espace conservation des alertes");
        UUID projet = projects.create(espace, "app", null, null);
        inventories.importSbom(projet, Fixtures.cyclonedx("1.6", Instant.now().minus(2, ChronoUnit.DAYS).toString(),
                List.<String[]>of(new String[] {"c0", LIB + "@1.2.0"}), List.of("c0")).getBytes(StandardCharsets.UTF_8), "ci");
        asynchrone.attendre();
    }

    private static void abonnement(String type, String valeur, String frequence) {
        Api.enTantQue("alice").contentType(ContentType.JSON)
                .body("{\"scope\":\"PERSONAL\",\"filters\":[{\"type\":\"" + type + "\",\"value\":\"" + valeur
                        + "\"}],\"channel\":\"email\",\"frequency\":\"" + frequence + "\",\"mandatory\":false}")
                .when().post("/api/v1/subscriptions").then().statusCode(201);
    }

    /** Publie l'avis, ou une nouvelle version dont la plage va jusqu'à {@code corrige}. */
    private UUID publier(String id, String gravite, String corrige) {
        String modifie = "2026-11-" + (revision++) + "T00:00:00Z";
        String json = Fixtures.osv(id, modifie, "Maven", "org.exemple:conservee", LIB, "0", corrige)
                .replace("\"severity\":\"HIGH\"", "\"severity\":\"" + gravite + "\"");
        Fixtures.stubOsv(id, modifie, json);
        synchronizer.synchronize("OSV");
        passageCorrelation.executer();
        asynchrone.attendre();
        // Passage de la tâche planifiée d'envoi, qui diffuse les alertes en attente.
        envoi.traiterEnAttente(Instant.now());
        return baseDeTest.uuid("SELECT id FROM signal WHERE external_id = ?", id);
    }

    private void vieillirLesAlertes(int jours) {
        baseDeTest.exec("UPDATE alerte SET cree_le = now() - make_interval(days => ?)", jours);
    }

    private void vieillirLesResumes(int jours) {
        baseDeTest.exec("UPDATE alerte SET cree_le = now() - make_interval(days => ?) WHERE nature = 'DAILY'", jours);
    }

    private void vieillir(UUID alerte, int jours) {
        baseDeTest.exec("UPDATE alerte SET cree_le = now() - make_interval(days => ?) WHERE id = ?", jours, alerte);
    }

    private long purger() {
        return purger(Instant.now());
    }

    private long purger(Instant instant) {
        return purges.executer(instant).bilans().stream()
                .collect(Collectors.toMap(PurgesConservation.Bilan::regle, bilan -> bilan))
                .get("alertes").supprimees();
    }

    private long immediates(UUID signal) {
        return baseDeTest.count("SELECT count(*) FROM alerte WHERE nature = 'IMMEDIATE' AND signal_id = ?", signal);
    }

    private List<UUID> composerDemain() {
        BilanPassage<UUID> bilan = resumes.composer("DAILY", Instant.now().plus(1, ChronoUnit.DAYS));
        bilan.relancerErreurImprevue();
        return bilan.resultats();
    }

    /** EXP-26-S3 : l'alerte immédiate envoyée de 400 jours reste, et la recorrélation n'en émet pas de seconde. */
    @Test
    void exp26S3AlerteImmediateEnvoyeeJamaisSupprimee() {
        abonnement("SEVERITY", "HIGH", "immediate");
        UUID signal = publier(AVIS, "CRITICAL", "1.3.0");
        assertEquals(1, immediates(signal));
        vieillirLesAlertes(400);

        assertEquals(0, purger());
        publier(AVIS, "CRITICAL", "1.4.0");

        assertEquals(1, immediates(signal));
        assertEquals("ENVOYEE", baseDeTest.string("SELECT etat FROM alerte WHERE signal_id = ?", signal));
    }

    /** EXP-26-S4 : résumé envoyé et alerte annulée échus supprimés avec les éléments, qui ne repartent pas. */
    @Test
    void exp26S4AlertesPurgeables() {
        abonnement("TECHNOLOGY", "java", "daily");
        publier(AVIS, "LOW", "1.3.0");
        List<UUID> resume = composerDemain();
        assertEquals(1, resume.size());
        UUID annuleeEchue = alerteAnnulee("GHSA-ANNULEE-ECHUE");
        UUID annuleeRecente = alerteAnnulee("GHSA-ANNULEE-RECENTE");
        vieillir(resume.get(0), ANCIENNE_JOURS);
        vieillir(annuleeEchue, ANCIENNE_JOURS);
        vieillir(annuleeRecente, RECENTE_JOURS);

        assertEquals(3, purger(), "un élément de résumé, le résumé et l'alerte annulée échue");

        assertEquals(0, baseDeTest.count("SELECT count(*) FROM alerte WHERE id IN (?, ?)", resume.get(0), annuleeEchue));
        assertEquals(1, baseDeTest.count("SELECT count(*) FROM alerte WHERE id = ?", annuleeRecente));
        assertEquals(0, baseDeTest.count("SELECT count(*) FROM resume_element"));
        assertTrue(composerDemain().isEmpty(), "aucun élément du résumé supprimé n'est renvoyé");
    }

    /** Alerte immédiate annulée d'un avis public, enregistrée directement. */
    private UUID alerteAnnulee(String reference) {
        UUID signal = baseDeTest.uuid("SELECT id FROM signal WHERE external_id = ?", AVIS);
        UUID alerte = UUID.randomUUID();
        baseDeTest.exec("INSERT INTO alerte (id, nature, compte_id, canal, signal_id, titre, contenu, etat_resume_ia, etat,"
                + " cree_le) VALUES (?, 'IMMEDIATE', ?, ?, ?, ?, '{}', 'SANS_OBJET', 'ANNULEE', now())",
                alerte, Api.compte("alice"), reference.endsWith("ECHUE") ? "DESKTOP" : "EMAIL", signal, reference);
        return alerte;
    }

    /** Alertes supprimées par une purge quand la seule alerte, immédiate et annulée, a exactement l'âge donné. */
    private long supprimeesAvecAnnuleeAgeeDe(Duration age) {
        publier(AVIS, "LOW", "1.3.0");
        Instant purge = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        UUID annulee = alerteAnnulee("GHSA-ANNULEE-BORNE");
        baseDeTest.exec("UPDATE alerte SET cree_le = ? WHERE id = ?", purge.minus(age).atOffset(ZoneOffset.UTC), annulee);
        long supprimees = purger(purge);
        assertEquals(1 - supprimees, baseDeTest.count("SELECT count(*) FROM alerte WHERE id = ?", annulee));
        return supprimees;
    }

    @Test
    void exp26S8AlerteALaDureeExacteConservee() {
        assertEquals(0, supprimeesAvecAnnuleeAgeeDe(Duration.ofDays(180)));
    }

    @Test
    void exp26S9AlerteJusteAuDelaSupprimee() {
        assertEquals(1, supprimeesAvecAnnuleeAgeeDe(Duration.ofDays(180).plusSeconds(1)));
    }

    /**
     * EXP-26-S7 : après la purge du résumé qui le citait, un nouvel événement cite l'avis dans le résumé suivant ;
     * l'alerte immédiate envoyée pour cet avis reste et n'est pas émise de nouveau (ALR-03). Le moteur ne met pas en
     * résumé un avis qui a une alerte immédiate pour le destinataire : les deux effets se constatent l'un après l'autre.
     */
    @Test
    void exp26S7AvisCiteDeNouveauApresLaPurge() {
        abonnement("SEVERITY", "HIGH", "immediate");
        abonnement("TECHNOLOGY", "java", "daily");
        UUID signal = publier(AVIS, "LOW", "1.3.0");
        assertEquals(1, composerDemain().size());
        vieillirLesResumes(ANCIENNE_JOURS);
        purger();
        assertEquals(0, baseDeTest.count("SELECT count(*) FROM alerte WHERE nature = 'DAILY'"));

        publier(AVIS, "LOW", "1.4.0");

        assertEquals(1, composerDemain().size(), "l'avis est cité dans le résumé suivant");

        publier(AVIS, "CRITICAL", "1.5.0");
        assertEquals(1, immediates(signal));
        vieillirLesAlertes(ANCIENNE_JOURS);
        purger();
        publier(AVIS, "CRITICAL", "1.6.0");

        assertEquals(1, immediates(signal), "aucune seconde alerte immédiate (ALR-03)");
        assertEquals("ENVOYEE", baseDeTest.string("SELECT etat FROM alerte WHERE signal_id = ?", signal));
    }
}
