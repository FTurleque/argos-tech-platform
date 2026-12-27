package io.argos.alerting;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItems;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Collection;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

import javax.sql.DataSource;

import jakarta.inject.Inject;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.argos.impact.CorrelationEngine;
import io.argos.ingestion.SourceSynchronizer;
import io.argos.inventory.InventoryService;
import io.argos.inventory.ProjectDirectory;
import io.argos.testsupport.Api;
import io.argos.testsupport.Fixtures;
import io.argos.testsupport.Pannes;
import io.argos.testsupport.PassageCorrelation;
import io.argos.testsupport.SimulatedResumeIa;
import io.argos.testsupport.StubServer;
import io.argos.testsupport.Substitution;
import io.argos.testsupport.Asynchrone;
import io.argos.testsupport.TestDb;
import io.quarkus.mailer.Mail;
import io.quarkus.mailer.MockMailbox;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.argos.impact.ImpactQueries;
import io.argos.impact.ImpactQueries.ImpactView;
import io.argos.observabilite.BilanPassage;

/**
 * Alertes immédiates, regroupement, résumés périodiques, résumé IA non bloquant, e-mail et contrat
 * du client desktop (changement {@code diffuser-alertes-et-digests}, tâches 2.1 à 3.3 et 5.2).
 * Toute la chaîne est réelle : collecte OSV simulée par un serveur HTTP local, corrélation,
 * évaluation des règles, boîte aux lettres simulée de Quarkus Mailer.
 */
@QuarkusTest
@QuarkusTestResource(StubServer.class)
class AlertesTest {

    private static final String LIB = "pkg:maven/org.exemple/lib";
    private static final String HAUTE = "[{\"type\":\"SEVERITY\",\"value\":\"HIGH\"}]";
    private static final ZoneId PARIS = ZoneId.of("Europe/Paris");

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

    @Inject
    ResumesPeriodiques resumes;

    @Inject
    ImpactQueries impacts;

    @Inject
    EnvoiAlertes envoi;

    @Inject
    MoteurAlertes moteur;

    @Inject
    MockMailbox mailbox;

    @Inject
    SimulatedResumeIa resumeIa;

    private UUID spaceA;
    private int versionAvis;

    @BeforeEach
    void reset() {
        baseDeTest.reset();
        spaceA = Api.nouvelEspace("alice", "Espace A");
        versionAvis = 10;
    }

    // ------------------------------------------------------------------ outils

    private UUID projet(UUID espace, String nom, String purl) {
        UUID project = projects.create(espace, nom, null, null);
        inventories.importSbom(project, Fixtures.cyclonedx("1.6", Instant.now().minus(2, ChronoUnit.DAYS).toString(),
                List.<String[]>of(new String[] {"c0", purl}), List.of("c0")).getBytes(StandardCharsets.UTF_8), "ci");
        asynchrone.attendre();
        return project;
    }

    /** Publie un avis OSV de la gravité donnée ; {@code purl} nul : avis sans PURL (impact « à vérifier »). */
    private UUID publier(String id, String purl, String gravite) {
        String modifie = "2026-11-" + (versionAvis++) + "T00:00:00Z";
        String json = Fixtures.osv(id, modifie, "Maven", "org.exemple:lib", purl, "0", "1.3.0")
                .replace("\"severity\":\"HIGH\"", "\"severity\":\"" + gravite + "\"");
        Fixtures.stubOsv(id, modifie, json);
        synchronizer.synchronize("OSV");
        passageCorrelation.executer();
        asynchrone.attendre();
        // Passage de la tâche planifiée d'envoi, qui diffuse les alertes en attente (ALR-10-S2).
        envoi.traiterEnAttente(Instant.now());
        return baseDeTest.uuid("SELECT id FROM signal WHERE external_id = ?", id);
    }

    private static void regle(String utilisateur, String canal, String frequence, String filtres) {
        Api.enTantQue(utilisateur).contentType(ContentType.JSON)
                .body("{\"scope\":\"PERSONAL\",\"filters\":" + filtres + ",\"channel\":\"" + canal + "\",\"frequency\":\""
                        + frequence + "\",\"mandatory\":false}")
                .when().post("/api/v1/subscriptions").then().statusCode(201);
    }

    /** Nombre d'alertes de la nature, du canal et de l'état donnés ; un critère nul n'est pas appliqué. */
    private long alertes(String nature, String canal, String etat) {
        return baseDeTest.count(ALERTES, nature, nature, canal, canal, etat, etat);
    }

    private static Instant lundiProchain8h() {
        return ZonedDateTime.now(PARIS).with(TemporalAdjusters.next(DayOfWeek.MONDAY))
                .withHour(8).withMinute(0).withSecond(0).withNano(0).toInstant();
    }

    // ------------------------------------------------------------------ 2.1 unicité

    @Test
    void cleDIdempotenceUniqueParSignalCompteEtCanal() {
        projet(spaceA, "app", LIB + "@1.2.0");
        regle("alice", "email", "immediate", HAUTE);
        publier("GHSA-UNIQ", LIB, "CRITICAL");
        assertEquals(1, alertes("IMMEDIATE", null, null));

        SQLException doublon = assertThrows(SQLException.class, () -> {
            try (Connection connexion = dataSource.getConnection(); Statement instruction = connexion.createStatement()) {
                instruction.execute("""
                        INSERT INTO alerte(id, nature, compte_id, canal, signal_id, titre, contenu, etat_resume_ia, etat, cree_le)
                        SELECT gen_random_uuid(), 'IMMEDIATE', compte_id, canal, signal_id, 'doublon', contenu,
                               'SANS_OBJET', 'EN_ATTENTE', now() FROM alerte
                        """);
            }
        });
        assertEquals("23505", doublon.getSQLState(), "violation de la clé unique (signal, compte, canal)");
    }

    // ------------------------------------------------------------------ frontières d'erreur (arc42 §8.5)

    /** Une panne d'accès aux données pendant l'évaluation des alertes ne remonte pas à la corrélation. */
    @Test
    void evaluationEnPanneNeRemontePasALaCorrelation() {
        projet(spaceA, "app", LIB + "@1.2.0");
        regle("alice", "email", "immediate", HAUTE);

        try (Substitution substitution = Substitution.remplacer(moteur, "destinataires",
                destinatairesEnErreur(Pannes.baseInjoignable()))) {
            publier("GHSA-FR-EVAL", LIB, "CRITICAL");
        }

        assertEquals("SUCCEEDED", baseDeTest.string("SELECT state FROM sync_run WHERE source_id = 'OSV'"));
        assertEquals(1, baseDeTest.count("SELECT count(*) FROM project_impact"), "impacts de la corrélation enregistrés");
        assertEquals(0, alertes(null, null, null));
    }

    /**
     * Une erreur imprévue de l'évaluation remonte de l'observateur des impacts à la corrélation, observateur
     * transactionnel {@code AFTER_SUCCESS} : le conteneur CDI la journalise avec sa pile ; elle ne peut plus annuler
     * l'enregistrement de l'avis, déjà validé, ni les impacts de la corrélation (arc42 §8.5).
     */
    @Test
    void erreurImprevueDeLEvaluationNAnnulePasLAvisValide() {
        projet(spaceA, "app", LIB + "@1.2.0");
        regle("alice", "email", "immediate", HAUTE);

        try (Substitution substitution = Substitution.remplacer(moteur, "destinataires",
                destinatairesEnErreur(new IllegalArgumentException("erreur imprévue simulée")))) {
            publier("GHSA-FR-IMP", LIB, "CRITICAL");
        }

        assertEquals("SUCCEEDED", baseDeTest.string("SELECT state FROM sync_run WHERE source_id = 'OSV'"));
        assertEquals(1, baseDeTest.count("SELECT count(*) FROM project_impact"));
        assertEquals(0, alertes(null, null, null));
    }

    /**
     * EXP-24-S2 : une erreur imprévue sur le résumé d'un destinataire n'empêche pas le résumé du suivant ; elle est
     * retenue dans le bilan puis relancée.
     */
    @Test
    void exp24S2ResumeEnErreurImprevueNEmpechePasLeSuivant() {
        Api.ajouterMembre("alice", spaceA.toString(), "paul", "LECTEUR");
        projet(spaceA, "app", LIB + "@1.2.0");
        regle("alice", "email", "immediate", HAUTE);
        regle("paul", "email", "immediate", HAUTE);
        publier("GHSA-FR-RESUME", LIB, "LOW");
        UUID fautif = baseDeTest.uuid("SELECT compte_id FROM resume_element WHERE frequence = 'DAILY' ORDER BY compte_id LIMIT 1");
        IllegalArgumentException imprevue = new IllegalArgumentException("erreur imprévue simulée");
        ImpactQueries reel = Substitution.reel(impacts);
        ImpactQueries doublure = new ImpactQueries() {
            @Override
            public List<ImpactView> forSignals(Collection<UUID> signalIds, UUID accountId, Set<UUID> espaces) {
                if (accountId.equals(fautif)) {
                    throw imprevue;
                }
                return reel.forSignals(signalIds, accountId, espaces);
            }
        };

        try (Substitution substitution = Substitution.remplacer(resumes, "impacts", doublure)) {
            BilanPassage<UUID> bilan = resumes.composer("DAILY", Instant.now().plus(1, ChronoUnit.DAYS));

            assertEquals(1, bilan.resultats().size(), "résumé du second destinataire créé");
            assertSame(imprevue, assertThrows(IllegalArgumentException.class, bilan::relancerErreurImprevue));
        }
    }

    /** Diffusion : une erreur imprévue sur un message n'empêche pas l'envoi des suivants ; elle est relancée ensuite. */
    @Test
    void messageEnErreurImprevueNEmpechePasLesSuivants() {
        Api.ajouterMembre("alice", spaceA.toString(), "paul", "LECTEUR");
        projet(spaceA, "app", LIB + "@1.2.0");
        regle("alice", "email", "immediate", HAUTE);
        regle("paul", "email", "immediate", HAUTE);
        publier("GHSA-FR-ENVOI", LIB, "CRITICAL");
        assertEquals(2, alertes(null, null, "ENVOYEE"));
        baseDeTest.exec("UPDATE alerte SET etat = 'EN_ATTENTE', envoye_le = NULL, prochain_essai = NULL, tentatives = 0");
        List<UUID> ids = List.of(baseDeTest.uuid("SELECT id FROM alerte ORDER BY id LIMIT 1"),
                baseDeTest.uuid("SELECT id FROM alerte ORDER BY id DESC LIMIT 1"));
        DataSource reelle = Substitution.reel(dataSource);
        AtomicBoolean premiere = new AtomicBoolean(true);
        DataSource doublure = (DataSource) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[] {DataSource.class},
                (proxy, methode, arguments) -> {
                    if ("getConnection".equals(methode.getName()) && premiere.getAndSet(false)) {
                        throw new IllegalArgumentException("erreur imprévue simulée");
                    }
                    try {
                        return methode.invoke(reelle, arguments);
                    } catch (InvocationTargetException echec) {
                        throw echec.getCause();
                    }
                });

        try (Substitution substitution = Substitution.remplacer(envoi, "dataSource", doublure)) {
            assertThrows(IllegalArgumentException.class, () -> envoi.envoyer(ids, Instant.now()));
        }

        assertEquals(1, alertes(null, null, "ENVOYEE"), "le message suivant est envoyé");
        assertEquals(1, alertes(null, null, "EN_ATTENTE"), "le message en erreur reste en attente");
    }

    private static Destinataires destinatairesEnErreur(RuntimeException erreur) {
        return new Destinataires() {
            @Override
            public List<Membre> membresEtEspaces(Set<UUID> espaces) {
                throw erreur;
            }
        };
    }

    // ------------------------------------------------------------------ 2.2 règles

    @Test
    void alr01S1EtAlr06S1FailleCritiqueSurUnProjetSuiviEnvoyeeParEmail() {
        projet(spaceA, "portail-rh", LIB + "@1.2.0");
        regle("alice", "email", "immediate", HAUTE);

        UUID signal = publier("GHSA-ALR1", LIB, "CRITICAL");

        assertEquals(1, alertes("IMMEDIATE", "EMAIL", "ENVOYEE"));
        List<Mail> mails = mailbox.getMailsSentTo("alice@argos.test");
        assertEquals(1, mails.size());
        Mail mail = mails.get(0);
        assertTrue(mail.getSubject().contains("CRITICAL"), mail.getSubject());
        assertTrue(mail.getSubject().contains("GHSA-ALR1"), mail.getSubject());
        String corps = mail.getText();
        assertTrue(corps.contains("Vulnérabilité de test GHSA-ALR1"), "titre");
        assertTrue(corps.contains("Gravité : CRITICAL"), "gravité");
        assertTrue(corps.contains("portail-rh (EXACT)"), "projet autorisé du destinataire");
        assertTrue(corps.contains("OSV GHSA-ALR1 <https://osv.dev/vulnerability/GHSA-ALR1>"), "source");
        assertTrue(corps.contains("http://localhost:5173/#/signaux/" + signal), "lien vers la vue du signal (ALR-09-S1)");
    }

    @Test
    void alr01S2GraviteInsuffisanteDansLeProchainResume() {
        projet(spaceA, "app", LIB + "@1.2.0");
        regle("alice", "email", "immediate", HAUTE);

        UUID signal = publier("GHSA-LOW", LIB, "LOW");

        assertEquals(0, alertes("IMMEDIATE", null, null));
        assertTrue(mailbox.getMailsSentTo("alice@argos.test").isEmpty());
        assertEquals(1, baseDeTest.count("SELECT count(*) FROM resume_element WHERE frequence = 'DAILY' AND canal = 'EMAIL'"
                + " AND signal_id = ?", signal));

        List<UUID> crees = resumes.composer("DAILY", Instant.now().plus(1, ChronoUnit.DAYS)).resultats();
        assertEquals(1, crees.size());
        Mail resume = mailbox.getMailsSentTo("alice@argos.test").get(0);
        assertTrue(resume.getSubject().startsWith("[Argos] Résumé quotidien"), resume.getSubject());
        assertTrue(resume.getText().contains("GHSA-LOW"));
    }

    @Test
    void alr02S1CorrespondanceAVerifierSansAlerteEtVisibleDansLeFil() {
        UUID projet = projet(spaceA, "app", LIB + "@1.2.0");
        regle("alice", "email", "immediate", "[{\"type\":\"PROJECT\",\"value\":\"" + projet + "\"}]");

        UUID signal = publier("GHSA-NOPURL", null, "CRITICAL");

        assertEquals("A_VERIFIER", baseDeTest.string("SELECT level FROM project_impact WHERE signal_id = ?", signal));
        assertEquals(0, alertes(null, null, null));
        assertTrue(mailbox.getMailsSentTo("alice@argos.test").isEmpty());
        assertEquals(1, baseDeTest.count("SELECT count(*) FROM resume_element WHERE signal_id = ?", signal));
        Api.enTantQue("alice").when().get("/api/v1/me/watch")
                .then().statusCode(200)
                .body("items.find { it.signalId == '" + signal + "' }.impacts[0].level", equalTo("A_VERIFIER"));
    }

    @Test
    void cloisonnementLesProjetsCitesSontCeuxDesEspacesDuDestinataire() {
        UUID spaceB = Api.nouvelEspace("jules", "Espace B");
        Api.ajouterMembre("alice", spaceA.toString(), "karim", "LECTEUR");
        projet(spaceA, "projet-a", LIB + "@1.2.0");
        projet(spaceB, "projet-b", LIB + "@1.1.0");
        // Socle TEAM obligatoire de l'espace A : ses membres en héritent (ABO-03).
        Api.enTantQue("alice").contentType(ContentType.JSON)
                .body("{\"scope\":\"TEAM\",\"teamWorkspaceId\":\"" + spaceA + "\",\"filters\":" + HAUTE
                        + ",\"channel\":\"email\",\"frequency\":\"immediate\",\"mandatory\":true}")
                .when().post("/api/v1/subscriptions").then().statusCode(201);
        regle("jules", "email", "immediate", HAUTE);

        publier("GHSA-CLOIS", LIB, "HIGH");

        String karim = mailbox.getMailsSentTo("karim@argos.test").get(0).getText();
        assertTrue(karim.contains("projet-a"));
        assertFalse(karim.contains("projet-b"), "aucune donnée d'un espace non autorisé (ACC-04)");
        String jules = mailbox.getMailsSentTo("jules@argos.test").get(0).getText();
        assertTrue(jules.contains("projet-b"));
        assertFalse(jules.contains("projet-a"));
        assertEquals(1, mailbox.getMailsSentTo("alice@argos.test").size());
    }

    // ------------------------------------------------------------------ 2.3 regroupement

    @Test
    void alr03S1SignalTouchantTroisProjetsUneSeuleAlerte() {
        projet(spaceA, "alpha", LIB + "@1.0.0");
        projet(spaceA, "beta", LIB + "@1.1.0");
        projet(spaceA, "gamma", LIB + "@1.2.0");
        regle("alice", "email", "immediate", HAUTE);
        regle("alice", "email", "immediate", "[{\"type\":\"TECHNOLOGY\",\"value\":\"java\"}]");
        regle("alice", "desktop", "immediate", HAUTE);

        UUID signal = publier("GHSA-TROIS", LIB, "CRITICAL");
        // Rejeu de la corrélation : aucune seconde alerte (D2).
        engine.correlate(signal, Optional.empty());
        asynchrone.attendre();

        assertEquals(1, alertes(null, "EMAIL", null), "une seule alerte malgré deux règles et un rejeu");
        assertEquals(1, alertes(null, "DESKTOP", null), "une alerte par canal");
        assertEquals(1, mailbox.getMailsSentTo("alice@argos.test").size());
        String corps = mailbox.getMailsSentTo("alice@argos.test").get(0).getText();
        assertTrue(corps.contains("alpha (EXACT), beta (EXACT), gamma (EXACT)"), corps);
    }

    // ------------------------------------------------------------------ 2.4 IA non bloquante (QS-10)

    @Test
    void alr05S1PlafondIaAtteintAlerteEnvoyeeSansResume() {
        projet(spaceA, "app", LIB + "@1.2.0");
        regle("alice", "email", "immediate", HAUTE);
        resumeIa.configure(SimulatedResumeIa.Mode.BUDGET_EXHAUSTED);

        publier("GHSA-PLAFOND", LIB, "CRITICAL");

        assertEquals(1, baseDeTest.count("SELECT count(*) FROM alerte"
                + " WHERE etat = 'ENVOYEE' AND etat_resume_ia = 'PLAFOND_ATTEINT' AND resume_ia IS NULL"));
        assertTrue(resumeIa.calls().isEmpty(), "aucun appel au-delà du plafond");
        assertTrue(mailbox.getMailsSentTo("alice@argos.test").get(0).getText().contains("Résumé IA non disponible."));
    }

    @Test
    void qs10IaIndisponibleRefuseeOuTropLenteNeRetientPasLAlerte() {
        projet(spaceA, "app", LIB + "@1.2.0");
        regle("alice", "email", "immediate", HAUTE);

        resumeIa.configure(SimulatedResumeIa.Mode.UNAVAILABLE);
        publier("GHSA-PANNE", LIB, "CRITICAL");
        resumeIa.configure(SimulatedResumeIa.Mode.REFUSED);
        publier("GHSA-REFUS", LIB, "CRITICAL");
        resumeIa.configure(SimulatedResumeIa.Mode.SLOW);
        publier("GHSA-LENT", LIB, "CRITICAL");
        resumeIa.configure(SimulatedResumeIa.Mode.AVAILABLE);
        publier("GHSA-OK", LIB, "CRITICAL");

        assertEquals("INDISPONIBLE", etatIa("GHSA-PANNE"));
        assertEquals("REFUSE", etatIa("GHSA-REFUS"));
        assertEquals("INDISPONIBLE", etatIa("GHSA-LENT"));
        assertEquals("DISPONIBLE", etatIa("GHSA-OK"));
        assertEquals(4, alertes(null, null, "ENVOYEE"));
        assertTrue(mailbox.getMailsSentTo("alice@argos.test").stream()
                .anyMatch(message -> message.getText().contains("Résumé (produit par l'IA, à vérifier sur les sources)")));
    }

    @Test
    void alr05S2ResumeIaIndisponibleOuTropLent() {
        projet(spaceA, "app", LIB + "@1.2.0");
        regle("alice", "email", "immediate", HAUTE);

        resumeIa.configure(SimulatedResumeIa.Mode.UNAVAILABLE);
        publier("GHSA-PANNE", LIB, "CRITICAL");
        resumeIa.configure(SimulatedResumeIa.Mode.SLOW);
        publier("GHSA-LENT", LIB, "CRITICAL");

        assertEquals("INDISPONIBLE", etatIa("GHSA-PANNE"));
        assertEquals("INDISPONIBLE", etatIa("GHSA-LENT"));
        assertEquals(2, alertes("IMMEDIATE", "EMAIL", "ENVOYEE"));
        assertEmailSansResume("GHSA-PANNE");
        assertEmailSansResume("GHSA-LENT");
    }

    @Test
    void alr05S3ResumeIaRefuse() {
        projet(spaceA, "app", LIB + "@1.2.0");
        regle("alice", "email", "immediate", HAUTE);
        resumeIa.configure(SimulatedResumeIa.Mode.REFUSED);

        publier("GHSA-REFUS", LIB, "CRITICAL");

        assertEquals("REFUSE", etatIa("GHSA-REFUS"));
        assertEquals(1, alertes("IMMEDIATE", "EMAIL", "ENVOYEE"));
        assertEmailSansResume("GHSA-REFUS");
    }

    /** L'avis a donné un seul e-mail à alice, qui dit que le résumé IA n'est pas disponible. */
    private void assertEmailSansResume(String externe) {
        List<String> corps = mailbox.getMailsSentTo("alice@argos.test").stream()
                .filter(message -> message.getSubject().contains(externe)).map(Mail::getText).toList();
        assertEquals(1, corps.size(), externe);
        assertTrue(corps.get(0).contains("Résumé IA non disponible."), corps.get(0));
    }

    private String etatIa(String externe) {
        return baseDeTest.string("SELECT a.etat_resume_ia FROM alerte a JOIN signal s ON s.id = a.signal_id"
                + " WHERE s.external_id = ?", externe);
    }

    // ------------------------------------------------------------------ 3.1 résumés

    @Test
    void alr04S1ResumeHebdomadaireAvecSources() {
        projet(spaceA, "app", LIB + "@1.2.0");
        regle("alice", "email", "weekly", "[{\"type\":\"TECHNOLOGY\",\"value\":\"java\"}]");

        publier("GHSA-HEBDO1", LIB, "CRITICAL");
        publier("GHSA-HEBDO2", LIB, "MODERATE");
        assertEquals(0, alertes("IMMEDIATE", null, null), "une règle hebdomadaire n'alerte pas immédiatement");

        Instant lundi = lundiProchain8h();
        List<UUID> crees = resumes.composer("WEEKLY", lundi).resultats();

        assertEquals(1, crees.size());
        Mail mail = mailbox.getMailsSentTo("alice@argos.test").get(0);
        assertTrue(mail.getSubject().startsWith("[Argos] Résumé hebdomadaire : 2 éléments cette semaine"), mail.getSubject());
        assertTrue(mail.getText().contains("OSV GHSA-HEBDO1"));
        assertTrue(mail.getText().contains("OSV GHSA-HEBDO2"));
        Api.enTantQue("alice").when().get("/api/v1/alertes/" + crees.get(0))
                .then().statusCode(200)
                .body("nature", equalTo("WEEKLY"))
                .body("contenu.elements", hasSize(2))
                .body("contenu.elements[0].sources[0].nom", equalTo("OSV"));

        // La semaine suivante, rien de nouveau : aucun résumé (ALR-04-S2) et aucun doublon.
        assertTrue(resumes.composer("WEEKLY", lundi.plus(7, ChronoUnit.DAYS)).resultats().isEmpty());
        assertEquals(1, mailbox.getMailsSentTo("alice@argos.test").size());
    }

    @Test
    void alr04S2RienDeNouveauAucunResume() {
        projet(spaceA, "app", LIB + "@1.2.0");
        regle("alice", "email", "daily", HAUTE);

        assertTrue(resumes.composer("DAILY", Instant.now().plus(1, ChronoUnit.DAYS)).resultats().isEmpty());
        assertTrue(resumes.composer("WEEKLY", lundiProchain8h()).resultats().isEmpty());
        assertEquals(0, alertes(null, null, null));
        assertTrue(mailbox.getMailsSentTo("alice@argos.test").isEmpty());
    }

    // ------------------------------------------------------------------ 3.3 contrat desktop

    /** Émet une alerte immédiate d'alice au canal du poste ; rend son identifiant. */
    private String alerteDuPoste() {
        projet(spaceA, "app", LIB + "@1.2.0");
        regle("alice", "desktop", "immediate", HAUTE);
        publier("GHSA-POSTE", LIB, "CRITICAL");
        return baseDeTest.string("SELECT id FROM alerte WHERE canal = 'DESKTOP' AND etat = 'EN_ATTENTE'");
    }

    @Test
    void alr06S3AlerteMiseADispositionDuPoste() {
        String id = alerteDuPoste();

        Api.enTantQue("alice").queryParam("canal", "desktop").queryParam("etat", "EN_ATTENTE")
                .when().get("/api/v1/alertes")
                .then().statusCode(200)
                .body("$", hasSize(1))
                .body("[0].id", equalTo(id))
                .body("[0].nature", equalTo("IMMEDIATE"))
                .body("[0].canal", equalTo("DESKTOP"))
                .body("[0].titre", equalTo("Vulnérabilité de test GHSA-POSTE"))
                .body("[0].gravite", equalTo("CRITICAL"))
                .body("[0].contenu.elements[0].projets", hasSize(1))
                .body("[0].contenu.elements[0].projets[0].nom", equalTo("app"))
                .body("[0].contenu.elements[0].lien", containsString("/#/signaux/"))
                .body("[0].contenu.etatResumeIa", equalTo("DISPONIBLE"));
        assertTrue(mailbox.getMailsSentTo("alice@argos.test").isEmpty(), "aucun e-mail pour une règle desktop");
    }

    @Test
    void alr06S4AlerteDUnAutreCompte() {
        String id = alerteDuPoste();
        Api.compte("jules");
        long refus = baseDeTest.count("SELECT count(*) FROM refus_acces");

        Api.enTantQue("jules").when().get("/api/v1/alertes/" + id).then().statusCode(404);

        assertEquals(refus + 1, baseDeTest.count("SELECT count(*) FROM refus_acces"), "refus journalisé (ACC-06)");
        Api.enTantQue("jules").when().get("/api/v1/alertes").then().statusCode(200).body("$", hasSize(0));
        Api.enTantQue("alice").when().get("/api/v1/alertes/" + id).then().statusCode(200);
    }

    @Test
    void alr15S1RemiseConfirmee() {
        String id = alerteDuPoste();

        Api.enTantQue("alice").when().post("/api/v1/alertes/" + id + "/remise")
                .then().statusCode(200).body("etat", equalTo("ENVOYEE")).body("envoyeLe", notNullValue());

        Api.enTantQue("alice").queryParam("canal", "DESKTOP").queryParam("etat", "EN_ATTENTE")
                .when().get("/api/v1/alertes").then().statusCode(200).body("$", hasSize(0));
    }

    @Test
    void alr15S2RemiseConfirmeeUneSecondeFois() {
        String id = alerteDuPoste();
        String premiereRemise = Api.enTantQue("alice").when().post("/api/v1/alertes/" + id + "/remise")
                .then().statusCode(200).body("envoyeLe", notNullValue()).extract().path("envoyeLe");

        Api.enTantQue("alice").when().post("/api/v1/alertes/" + id + "/remise")
                .then().statusCode(200).body("etat", equalTo("ENVOYEE")).body("envoyeLe", equalTo(premiereRemise));
    }

    @Test
    void alr15S4AlerteDUnAutreCompte() {
        String id = alerteDuPoste();
        Api.compte("jules");
        long refus = baseDeTest.count("SELECT count(*) FROM refus_acces");

        Api.enTantQue("jules").when().post("/api/v1/alertes/" + id + "/remise").then().statusCode(404);

        assertEquals(refus + 1, baseDeTest.count("SELECT count(*) FROM refus_acces"), "refus journalisé (ACC-06)");
        assertEquals("EN_ATTENTE", baseDeTest.string("SELECT etat FROM alerte WHERE id = ?::uuid", id));
    }

    @Test
    void contratOpenApiDesAlertes() {
        Api.enTantQue("alice").queryParam("format", "json")
                .when().get("/q/openapi")
                .then().statusCode(200)
                .body("paths.'/api/v1/alertes'.get", notNullValue())
                .body("paths.'/api/v1/alertes/{id}'.get", notNullValue())
                .body("paths.'/api/v1/alertes/{id}/remise'.post", notNullValue())
                .body("components.schemas.AlerteVue.properties.keySet()", hasItems("id", "nature", "canal", "etat",
                        "titre", "gravite", "contenu", "creeLe", "envoyeLe"))
                .body("components.schemas.ContenuAlerte.properties.keySet()", hasItems("elements", "resumeIa",
                        "etatResumeIa"));
    }

    @Test
    void alr15S3AlerteDuCanalEmail() {
        projet(spaceA, "app", LIB + "@1.2.0");
        regle("alice", "email", "immediate", HAUTE);
        publier("GHSA-MAIL", LIB, "CRITICAL");
        String id = baseDeTest.string("SELECT id FROM alerte");
        // En attente d'une nouvelle tentative d'envoi : l'état qu'une remise acceptée à tort changerait.
        baseDeTest.exec("UPDATE alerte SET etat = 'EN_ATTENTE', envoye_le = NULL");

        Api.enTantQue("alice").when().post("/api/v1/alertes/" + id + "/remise")
                .then().statusCode(409).body("code", equalTo("CANAL_NON_DESKTOP"));

        assertEquals(1, baseDeTest.count("SELECT count(*) FROM alerte WHERE etat = 'EN_ATTENTE' AND envoye_le IS NULL"),
                "alerte inchangée");
    }

    // ------------------------------------------------------------------ RLS sous argos_app

    @Test
    void rlsUnCompteNeVoitQueSesAlertes() throws Exception {
        projet(spaceA, "app", LIB + "@1.2.0");
        regle("alice", "email", "immediate", HAUTE);
        regle("alice", "desktop", "immediate", HAUTE);
        publier("GHSA-RLSALR", LIB, "CRITICAL");
        UUID alice = Api.compte("alice");
        UUID jules = Api.compte("jules");
        try (Connection connexion = dataSource.getConnection(); Statement instruction = connexion.createStatement()) {
            connexion.setAutoCommit(false);
            instruction.execute("SET LOCAL ROLE argos_app");
            assertEquals("argos_app", string(instruction, "SELECT current_user"));
            assertEquals(0, count(instruction, "SELECT count(*) FROM alerte"), "sans contexte, aucune ligne");
            compteCourant(connexion, jules);
            assertEquals(0, count(instruction, "SELECT count(*) FROM alerte"));
            assertEquals(0, instruction.executeUpdate("UPDATE alerte SET etat = 'ENVOYEE'"), "aucune alerte d'autrui modifiable");
            compteCourant(connexion, alice);
            assertEquals(2, count(instruction, "SELECT count(*) FROM alerte"));
            assertEquals(1, instruction.executeUpdate("UPDATE alerte SET etat = 'ENVOYEE'"), "seule l'alerte DESKTOP est remise");
            SQLException ecriture = assertThrows(SQLException.class,
                    () -> instruction.execute("UPDATE alerte SET titre = 'modifié'"));
            assertEquals("42501", ecriture.getSQLState(), "seuls l'état et la date de remise sont modifiables");
            connexion.rollback();
            connexion.setAutoCommit(true);
        }
    }

    // ------------------------------------------------------------------ 5.2 parcours

    @Test
    void parcoursFailleCritiqueAlerteEmailEtDesktopPuisResumeDuLendemainSansDoublon() {
        projet(spaceA, "portail", LIB + "@1.2.0");
        regle("alice", "email", "immediate", HAUTE);
        regle("alice", "desktop", "immediate", HAUTE);
        regle("alice", "email", "daily", "[{\"type\":\"TECHNOLOGY\",\"value\":\"java\"}]");

        Instant debut = Instant.now();
        UUID critique = publier("GHSA-E2E-CRIT", LIB, "CRITICAL");
        Instant fin = Instant.now();

        assertEquals("EXACT", baseDeTest.string("SELECT level FROM project_impact WHERE signal_id = ?", critique));
        assertEquals(1, alertes(null, "EMAIL", "ENVOYEE"));
        assertEquals(1, alertes(null, "DESKTOP", "EN_ATTENTE"));
        Duration delai = Duration.between(debut, fin);
        assertTrue(delai.compareTo(Duration.ofHours(1)) < 0, "alerte en moins de la cible (Q-4) : " + delai);
        System.out.printf("[parcours ALR] collecte → alerte e-mail et desktop : %d ms%n", delai.toMillis());

        UUID faible = publier("GHSA-E2E-LOW", LIB, "LOW");
        List<UUID> lendemain = resumes.composer("DAILY", Instant.now().plus(1, ChronoUnit.DAYS)).resultats();

        // Un résumé par canal des règles concernées : e-mail et desktop.
        assertEquals(2, lendemain.size());
        assertEquals(1, alertes("DAILY", "EMAIL", "ENVOYEE"));
        assertEquals(1, alertes("DAILY", "DESKTOP", "EN_ATTENTE"));
        List<Mail> mails = mailbox.getMailsSentTo("alice@argos.test");
        assertEquals(2, mails.size(), "une alerte puis un résumé");
        String resume = mails.get(1).getText();
        assertTrue(resume.contains("GHSA-E2E-LOW"), "l'élément non alerté figure dans le résumé");
        assertFalse(resume.contains("GHSA-E2E-CRIT"), "l'élément déjà alerté n'est pas répété");
        assertEquals(0, baseDeTest.count("SELECT count(*) FROM resume_element WHERE signal_id = ?", critique));
        assertEquals(2, baseDeTest.count("SELECT count(*) FROM resume_element WHERE signal_id = ? AND alerte_id IS NOT NULL",
                faible));
        assertTrue(resumes.composer("DAILY", Instant.now().plus(2, ChronoUnit.DAYS)).resultats().isEmpty(), "rien de nouveau");
        // Diffusion répétée : aucun second envoi.
        envoi.traiterEnAttente(Instant.now().plus(2, ChronoUnit.DAYS));
        assertEquals(2, mailbox.getMailsSentTo("alice@argos.test").size());
    }

    /** Compte courant de la transaction, lu par les politiques RLS. */
    private static void compteCourant(Connection connexion, UUID compte) throws SQLException {
        try (PreparedStatement contexte = connexion.prepareStatement("SELECT set_config('argos.compte_courant', ?, true)")) {
            contexte.setString(1, compte.toString());
            contexte.execute();
        }
    }

    private static String string(Statement instruction, String sql) throws Exception {
        try (ResultSet resultat = instruction.executeQuery(sql)) {
            resultat.next();
            return resultat.getString(1);
        }
    }

    private static long count(Statement instruction, String sql) throws Exception {
        try (ResultSet resultat = instruction.executeQuery(sql)) {
            resultat.next();
            return resultat.getLong(1);
        }
    }
}
