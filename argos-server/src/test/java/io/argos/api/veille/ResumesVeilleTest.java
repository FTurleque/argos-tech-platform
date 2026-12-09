package io.argos.api.veille;

import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import javax.sql.DataSource;

import jakarta.inject.Inject;

import org.awaitility.Awaitility;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.databind.ObjectMapper;

import io.argos.aigateway.DemandeResume;
import io.argos.aigateway.EntreeIa;
import io.argos.aigateway.ExecuteurResumesIa;
import io.argos.aigateway.NatureResume;
import io.argos.aigateway.ProductionResumes;
import io.argos.aigateway.RegistrePrompts;
import io.argos.aigateway.ResumesConserves;
import io.argos.testsupport.Api;
import io.argos.testsupport.JeuRecherche;
import io.argos.testsupport.StubServer;
import io.argos.testsupport.StubServer.Stub;
import io.argos.testsupport.TestDb;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;

/**
 * Résumé en français d'un élément de veille (IAG-06-S1, -S2, -S3, -S4) rendu par {@code GET /api/v1/me/actualites} et
 * {@code GET /api/v1/me/veille} avec le modèle simulé : la page part avant tout appel au modèle, le résumé paraît à la
 * consultation suivante avec la mention « produit par l'IA », les faits restent ; avec les faits seuls (défaut), aucun
 * résumé n'est lu et le modèle n'est jamais appelé ; le résumé d'un élément invisible n'est jamais lu.
 */
@QuarkusTest
@QuarkusTestResource(StubServer.class)
class ResumesVeilleTest {

    private static final String ACTUALITES = "/api/v1/me/actualites";
    private static final String VEILLE = "/api/v1/me/veille";
    private static final String CHAT = "/ollama/api/chat";
    private static final String RESUME = "Quarkus 3.40 corrige plusieurs défauts et améliore le démarrage.";
    private static final Instant JOUR = Instant.parse("2026-11-20T10:00:00Z");
    private static final Duration ATTENTE_MAX = Duration.ofSeconds(30);

    @Inject
    TestDb baseDeTest;

    @Inject
    DataSource dataSource;

    @Inject
    JeuRecherche jeu;

    @Inject
    ExecuteurResumesIa executeur;

    @Inject
    ResumesConserves conserves;

    @Inject
    ProductionResumes production;

    @ConfigProperty(name = "argos.ia.fuseau")
    ZoneId fuseau;

    private UUID source;

    @BeforeEach
    void preparer() {
        baseDeTest.reset();
        StubServer.reset();
        source = jeu.sourcePersonnelle(Api.compte("lina"));
    }

    private static Stub modele(String contenu) {
        try {
            return Stub.succes(new ObjectMapper().writeValueAsString(Map.of("model", "qwen2.5:1.5b",
                    "message", Map.of("role", "assistant", "content", contenu), "done", true,
                    "prompt_eval_count", 30, "eval_count", 12)));
        } catch (com.fasterxml.jackson.core.JsonProcessingException erreur) {
            throw new IllegalStateException(erreur);
        }
    }

    private static Stub resumeProduit() {
        return modele("{\"resume\": \"" + RESUME + "\"}");
    }

    private static void contenu(String utilisateur, String valeur) {
        Api.enTantQue(utilisateur).contentType(ContentType.JSON).body("{\"contenu\":\"" + valeur + "\"}")
                .when().put("/api/v1/preferences/contenu").then().statusCode(200);
    }

    private void attendreLaFin() {
        Awaitility.await().atMost(ATTENTE_MAX).until(executeur::inactif);
    }

    private static void attendreRequeteRecue() {
        Awaitility.await().atMost(ATTENTE_MAX).until(() -> !StubServer.received(CHAT).isEmpty());
    }

    /** IAG-06-S4 : faits seuls par défaut, aucun résumé ni appel au modèle, même une fois la production possible. */
    @Test
    void iag06S4FaitsSeulsAucuneLectureNiAppel() {
        jeu.actualite(source, "Quarkus 3.40", "Le texte de la source.", "https://exemple.test/quarkus", JOUR);
        StubServer.programmer(CHAT, resumeProduit());

        Api.enTantQue("lina").when().get(ACTUALITES).then().statusCode(200)
                .body("items[0].faits.extrait", equalTo("Le texte de la source."))
                .body("items[0].resume", nullValue())
                .body("items[0].mentionIa", nullValue());
        attendreLaFin();

        assertTrue(StubServer.received(CHAT).isEmpty(), "aucun appel au modèle pour un utilisateur aux faits seuls");
        assertEquals(0, baseDeTest.count("SELECT count(*) FROM ia_resume"));
    }

    /**
     * IAG-06-S2 puis -S1 : la page part pendant que le modèle tarde, sans résumé et avec les faits ; à la consultation
     * suivante le résumé et la mention paraissent, les faits restent au-dessus, et le modèle n'est plus sollicité.
     */
    @Test
    void iag06S2ResumeAbsentPuisS1ResumeDisponible() {
        jeu.actualite(source, "Quarkus 3.40", "Le texte de la source.", "https://exemple.test/quarkus", JOUR);
        contenu("lina", "FAITS_ET_RESUME");
        StubServer.programmer(CHAT, Stub.retenue(200, resumeProduit().body(), Map.of()));

        Api.enTantQue("lina").when().get(ACTUALITES).then().statusCode(200)
                .body("items", hasSize(1))
                .body("items[0].faits.extrait", equalTo("Le texte de la source."))
                .body("items[0].resume", nullValue())
                .body("items[0].mentionIa", nullValue());
        attendreRequeteRecue();
        StubServer.liberer();
        attendreLaFin();

        Api.enTantQue("lina").when().get(ACTUALITES).then().statusCode(200)
                .body("items[0].faits.extrait", equalTo("Le texte de la source."))
                .body("items[0].resume", equalTo(RESUME))
                .body("items[0].mentionIa", equalTo("produit par l'IA"))
                .body("items[0].sources", hasSize(1));
        assertEquals(1, StubServer.received(CHAT).size(), "le résumé conservé n'est pas redemandé au modèle");
        String envoye = StubServer.received(CHAT).get(0).body();
        assertTrue(envoye.contains("Quarkus 3.40") && envoye.contains("Le texte de la source."), envoye);
    }

    /** Un élément qui ne donne que son titre n'a rien à résumer : aucun appel, aucun résumé fabriqué. */
    @Test
    void elementSansTexteAucuneDemande() {
        jeu.actualite(source, "Titre seul", "", null, JOUR);
        contenu("lina", "FAITS_ET_RESUME");
        StubServer.programmer(CHAT, resumeProduit());

        Api.enTantQue("lina").when().get(ACTUALITES).then().statusCode(200).body("items[0].resume", nullValue());
        attendreLaFin();

        assertTrue(StubServer.received(CHAT).isEmpty());
    }

    /** IAG-06-S3 : plafond de l'instance atteint, les faits restent, aucun appel, l'issue est journalisée. */
    @Test
    void iag06S3PlafondDeLInstanceAtteint() {
        jeu.actualite(source, "Quarkus 3.40", "Le texte de la source.", null, JOUR);
        contenu("lina", "FAITS_ET_RESUME");
        baseDeTest.exec("INSERT INTO ia_quota_jour (jour, portee, appels) VALUES (?, 'INSTANCE', 1000)",
                LocalDate.now(fuseau));
        StubServer.programmer(CHAT, resumeProduit());

        Api.enTantQue("lina").when().get(ACTUALITES).then().statusCode(200)
                .body("items[0].faits.extrait", equalTo("Le texte de la source."))
                .body("items[0].resume", nullValue());
        attendreLaFin();

        assertTrue(StubServer.received(CHAT).isEmpty(), "aucun appel au-delà du plafond de l'instance");
        assertEquals(1, baseDeTest.count("SELECT count(*) FROM ia_appel WHERE tache = 'resume-actualite'"
                + " AND issue = 'PLAFOND_INSTANCE'"));
    }

    /** IAG-06-S3 : modèle en panne, la page reste complète sans résumé et la production est redemandée plus tard. */
    @Test
    void iag06S3ModeleEnPanneFaitsSeuls() {
        jeu.actualite(source, "Quarkus 3.40", "Le texte de la source.", null, JOUR);
        contenu("lina", "FAITS_ET_RESUME");
        StubServer.programmer(CHAT, Stub.status(503));

        Api.enTantQue("lina").when().get(ACTUALITES).then().statusCode(200).body("items[0].resume", nullValue());
        attendreLaFin();
        Api.enTantQue("lina").when().get(ACTUALITES).then().statusCode(200)
                .body("items[0].faits.extrait", equalTo("Le texte de la source."))
                .body("items[0].resume", nullValue());

        assertEquals(1, baseDeTest.count("SELECT count(*) FROM ia_appel WHERE issue = 'INDISPONIBLE'"));
        assertEquals(0, baseDeTest.count("SELECT count(*) FROM ia_resume"));
    }

    /** Le résumé d'une actualité n'est lu que par un compte qui voit l'actualité (RLS alignée sur l'élément). */
    @Test
    void resumeLuSeulementParUnCompteQuiVoitLActualite() {
        UUID actualite = jeu.actualite(source, "Quarkus 3.40", "Le texte de la source.", null, JOUR);
        int version = production.version(RegistrePrompts.RESUME_ACTUALITE);
        String empreinte = DemandeResume.empreinte(List.of(EntreeIa.publique("titre", "Quarkus 3.40"),
                EntreeIa.publique("texte", "Le texte de la source.")));
        assertTrue(conserves.conserver(NatureResume.ACTUALITE, actualite, version, empreinte, RESUME, "qwen2.5:1.5b", JOUR));
        Api.assurerCompte("jules");
        contenu("jules", "FAITS_ET_RESUME");

        assertEquals(Map.of(actualite, RESUME),
                conserves.lire(NatureResume.ACTUALITE, Map.of(actualite, empreinte), version, Api.compte("lina")));
        assertEquals(Map.of(), conserves.lire(NatureResume.ACTUALITE, Map.of(actualite, empreinte), version, Api.compte("jules")),
                "un compte qui ne voit pas l'actualité ne lit pas son résumé");
        Api.enTantQue("jules").when().get(ACTUALITES).then().statusCode(200).body("items", hasSize(0));
        assertTrue(StubServer.received(CHAT).isEmpty());
    }

    /** Le rôle applicatif ne lit que ce que la RLS lui montre et n'écrit jamais dans les résumés conservés. */
    @Test
    void roleApplicatifSansDroitDEcritureSurLesResumes() throws SQLException {
        for (String ecriture : List.of(
                "INSERT INTO ia_resume (nature, element_id, version_prompt, resume, modele, cree_le)"
                        + " VALUES ('ACTUALITE', gen_random_uuid(), 1, 'Résumé.', 'modele', now())",
                "UPDATE ia_resume SET resume = 'Autre.'",
                "DELETE FROM ia_resume")) {
            try (Connection connexion = dataSource.getConnection(); Statement instruction = connexion.createStatement()) {
                connexion.setAutoCommit(false);
                try {
                    instruction.execute("SET LOCAL ROLE argos_app");
                    SQLException refus = assertThrows(SQLException.class, () -> instruction.execute(ecriture));
                    assertEquals("42501", refus.getSQLState(), ecriture + " : " + refus.getMessage());
                } finally {
                    connexion.rollback();
                    connexion.setAutoCommit(true);
                }
            }
        }
    }

    /** IAG-06-S2, -S1 pour un avis de « Ma veille » : résumé demandé en arrière-plan, puis lu avec sa mention. */
    @Test
    void avisDeMaVeilleAvecResume() {
        UUID espace = Api.nouvelEspace("ines", "Résumés de la veille");
        UUID projet = jeu.projet(espace, "paie-app");
        UUID avis = jeu.signal("GHSA-RESUME-1", "Faille dans la bibliothèque lib", "Une faille permet l'exécution de code.",
                "HIGH", JOUR, "pkg:maven/org.exemple/lib");
        jeu.impact(avis, projet);
        baseDeTest.exec("UPDATE signal SET summary_reduit = summary WHERE id = ?", avis);
        contenu("ines", "FAITS_ET_RESUME");
        StubServer.programmer(CHAT, Stub.retenue(200, resumeProduit().body(), Map.of()));

        Api.enTantQue("ines").when().get(VEILLE).then().statusCode(200)
                .body("items", hasSize(1))
                .body("items[0].resume", nullValue())
                .body("items[0].mentionIa", nullValue());
        attendreRequeteRecue();
        StubServer.liberer();
        attendreLaFin();

        Api.enTantQue("ines").when().get(VEILLE).then().statusCode(200)
                .body("items[0].resume", equalTo(RESUME))
                .body("items[0].mentionIa", equalTo("produit par l'IA"))
                .body("items[0].titre", equalTo("Faille dans la bibliothèque lib"));
        assertEquals(1, StubServer.received(CHAT).size());
        assertEquals(1, baseDeTest.count("SELECT count(*) FROM ia_appel WHERE tache = 'resume-avis' AND issue = 'PRODUIT'"
                + " AND espace_id = '" + espace + "'"));
    }

    /** Un avis révisé par sa source n'est pas servi avec son ancien résumé : il est résumé de nouveau. */
    @Test
    void avisReviseResumeDeNouveau() {
        UUID espace = Api.nouvelEspace("ines", "Résumés des avis révisés");
        UUID projet = jeu.projet(espace, "paie-app");
        UUID avis = jeu.signal("GHSA-RESUME-2", "Faille dans la bibliothèque lib", "Une faille permet l'exécution de code.",
                "HIGH", JOUR, "pkg:maven/org.exemple/lib");
        jeu.impact(avis, projet);
        baseDeTest.exec("UPDATE signal SET summary_reduit = summary WHERE id = ?", avis);
        contenu("ines", "FAITS_ET_RESUME");
        StubServer.programmer(CHAT, resumeProduit());

        Api.enTantQue("ines").when().get(VEILLE).then().statusCode(200).body("items[0].resume", nullValue());
        attendreLaFin();
        Api.enTantQue("ines").when().get(VEILLE).then().statusCode(200).body("items[0].resume", equalTo(RESUME));

        baseDeTest.exec("UPDATE signal SET summary_reduit = 'La source a corrigé la gravité et le correctif.' WHERE id = ?",
                avis);
        Api.enTantQue("ines").when().get(VEILLE).then().statusCode(200)
                .body("items[0].resume", nullValue())
                .body("items[0].mentionIa", nullValue());
        attendreLaFin();

        Api.enTantQue("ines").when().get(VEILLE).then().statusCode(200).body("items[0].resume", equalTo(RESUME));
        assertEquals(2, StubServer.received(CHAT).size(), "l'avis révisé est résumé de nouveau");
        assertEquals(1, baseDeTest.count("SELECT count(*) FROM ia_resume WHERE nature = 'AVIS_SECURITE'"));
    }

    /** IAG-06-S4 pour « Ma veille » : faits seuls, ni résumé ni appel. */
    @Test
    void avisDeMaVeilleFaitsSeuls() {
        UUID espace = Api.nouvelEspace("ines", "Faits seuls");
        UUID projet = jeu.projet(espace, "paie-app");
        UUID avis = jeu.signal("GHSA-RESUME-2", "Faille dans lib", "Une faille permet l'exécution de code.", "HIGH", JOUR,
                "pkg:maven/org.exemple/lib");
        jeu.impact(avis, projet);
        baseDeTest.exec("UPDATE signal SET summary_reduit = summary WHERE id = ?", avis);
        StubServer.programmer(CHAT, resumeProduit());

        Api.enTantQue("ines").when().get(VEILLE).then().statusCode(200)
                .body("items", hasSize(1))
                .body("items[0].resume", nullValue())
                .body("items[0].mentionIa", nullValue());
        attendreLaFin();

        assertTrue(StubServer.received(CHAT).isEmpty());
        assertEquals(0, baseDeTest.count("SELECT count(*) FROM ia_resume"));
    }
}
