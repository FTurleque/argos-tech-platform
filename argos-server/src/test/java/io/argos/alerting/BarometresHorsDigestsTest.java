package io.argos.alerting;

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

import io.argos.impact.CorrelationEngine;
import io.argos.ingestion.SourceSynchronizer;
import io.argos.inventory.InventoryService;
import io.argos.inventory.ProjectDirectory;
import io.argos.testsupport.Api;
import io.argos.testsupport.Asynchrone;
import io.argos.testsupport.Fixtures;
import io.argos.testsupport.PassageCorrelation;
import io.argos.testsupport.StubServer;
import io.argos.testsupport.TestDb;
import io.quarkus.mailer.Mail;
import io.quarkus.mailer.MockMailbox;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;

/**
 * Digests, alertes et notifications du poste sans baromètre (EMP-08) : un compte qui suit un baromètre dont l'abonnement
 * porte le canal courriel et la fréquence hebdomadaire reçoit son digest pour ses autres règles, mais ce digest ne contient
 * aucun élément du profil {@code emploi} ; aucune alerte ni ligne de résumé n'est créée pour le baromètre.
 */
@QuarkusTest
@QuarkusTestResource(StubServer.class)
class BarometresHorsDigestsTest {

    private static final String LIB = "pkg:maven/org.exemple/lib";
    private static final String CODE_ROME = "M1805";
    private static final String TERRITOIRE = "DEP-69";

    @Inject
    TestDb baseDeTest;

    @Inject
    Asynchrone asynchrone;

    @Inject
    ProjectDirectory projets;

    @Inject
    InventoryService inventaires;

    @Inject
    SourceSynchronizer synchroniseur;

    @Inject
    PassageCorrelation passageCorrelation;

    @Inject
    CorrelationEngine moteurCorrelation;

    @Inject
    ResumesPeriodiques resumes;

    @Inject
    EnvoiAlertes envoi;

    @Inject
    MockMailbox boiteAuxLettres;

    private UUID espace;

    @BeforeEach
    void preparer() {
        baseDeTest.reset();
        espace = Api.nouvelEspace("alice", "Espace A");
        // Profil emploi actif : seul le critère BAROMETRE, et non l'inactivité du profil (ALR-11), écarte le baromètre.
        activer("developpeur", "emploi");
    }

    @AfterEach
    void retablirLeProfilParDefaut() {
        activer("developpeur");
    }

    private static void activer(String... profils) {
        Api.enTantQue("alice").contentType(ContentType.JSON).body(Map.of("profilsActifs", List.of(profils)))
                .when().put("/api/v1/preferences/profils").then().statusCode(200);
    }

    private void suivreUnProjetParCourrielHebdomadaire() {
        UUID projet = projets.create(espace, "portail-rh", null, null);
        inventaires.importSbom(projet, Fixtures.cyclonedx("1.6", Instant.now().minus(2, ChronoUnit.DAYS).toString(),
                List.<String[]>of(new String[] {"c0", LIB + "@1.2.0"}), List.of("c0")).getBytes(StandardCharsets.UTF_8), "ci");
        asynchrone.attendre();
        Api.enTantQue("alice").contentType(ContentType.JSON)
                .body("{\"scope\":\"PERSONAL\",\"filters\":[{\"type\":\"PROJECT\",\"value\":\"" + projet + "\"}],"
                        + "\"channel\":\"email\",\"frequency\":\"weekly\",\"mandatory\":false}")
                .when().post("/api/v1/subscriptions").then().statusCode(201);
    }

    private void suivreUnBarometreParCourrielHebdomadaire() {
        UUID alice = Api.compte("alice");
        baseDeTest.exec("""
                INSERT INTO subscription (id, scope, owner_user_id, filters, channel, frequency, mandatory, state, created_at, profil)
                VALUES (?, 'PERSONAL', ?, ?::jsonb, 'EMAIL', 'WEEKLY', false, 'ACTIVE', now(), 'emploi')
                """, UUID.randomUUID(), alice, "[{\"type\":\"BAROMETRE\",\"value\":\"" + CODE_ROME + ":" + TERRITOIRE + "\"}]");
        baseDeTest.exec("""
                INSERT INTO emploi_publication (id, code_rome, territoire, indicateur, periode_debut, periode_fin, valeur_texte,
                    publie_le, collecte_le)
                VALUES (?, ?, ?, 'DIFFICULTES_RECRUTEMENT', DATE '2026-07-01', DATE '2026-09-30', 'très fortes',
                    DATE '2026-09-30', now())
                """, UUID.randomUUID(), CODE_ROME, TERRITOIRE);
    }

    private void publierUnAvis() {
        String modifie = "2026-11-20T00:00:00Z";
        String json = Fixtures.osv("GHSA-EMP8", modifie, "Maven", "org.exemple:lib", LIB, "0", "1.3.0")
                .replace("\"severity\":\"HIGH\"", "\"severity\":\"LOW\"");
        Fixtures.stubOsv("GHSA-EMP8", modifie, json);
        synchroniseur.synchronize("OSV");
        passageCorrelation.executer();
        asynchrone.attendre();
        envoi.traiterEnAttente(Instant.now());
    }

    /** EMP-08-S1 : le digest hebdomadaire contient l'avis du projet suivi et aucun élément du profil emploi. */
    @Test
    void emp08S1LeDigestNeContientAucunElementEmploi() {
        suivreUnProjetParCourrielHebdomadaire();
        suivreUnBarometreParCourrielHebdomadaire();
        publierUnAvis();

        List<UUID> crees = resumes.composer("WEEKLY", Instant.now().plus(8, ChronoUnit.DAYS)).resultats();

        assertEquals(1, crees.size());
        List<Mail> courriels = boiteAuxLettres.getMailsSentTo("alice@argos.test");
        assertEquals(1, courriels.size());
        String contenu = courriels.get(0).getSubject() + "\n" + courriels.get(0).getText();
        assertTrue(contenu.contains("GHSA-EMP8"), contenu);
        for (String interdit : List.of(CODE_ROME, TERRITOIRE, "Rhône", "France Travail", "recrutement", "Emploi")) {
            assertFalse(contenu.contains(interdit), interdit + " dans " + contenu);
        }
        assertEquals(0, baseDeTest.count("SELECT count(*) FROM alerte WHERE contenu::text LIKE '%' || ? || '%'", CODE_ROME));
        assertEquals(1, baseDeTest.count("SELECT count(*) FROM resume_element"));
    }
}
