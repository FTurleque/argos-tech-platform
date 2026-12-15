package io.argos.aigateway;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;

import jakarta.inject.Inject;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.argos.testsupport.JournalCapture;
import io.argos.testsupport.StubServer;
import io.argos.testsupport.StubServer.Stub;
import io.argos.testsupport.TestDb;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.QuarkusTestProfile;
import io.quarkus.test.junit.TestProfile;

/**
 * Fournisseur HEIMDALL activé par la configuration seule, face à un faux HEIMDALL sur la boucle locale : les trois
 * tâches de résumé passent par HEIMDALL, les autres par Ollama ; une panne ou un refus de HEIMDALL donne une absence
 * (« indisponible ») sans exception et sans repli sur Ollama, et le quota n'est rendu que pour un refus antérieur à
 * l'inférence (T05). Corpus synthétique ; aucun jeton réel.
 */
@QuarkusTest
@TestProfile(ParcoursHeimdallTest.HeimdallActif.class)
@QuarkusTestResource(StubServer.class)
class ParcoursHeimdallTest {

    private static final String RESUMES = "/heimdall/v1/summaries";
    private static final String CHAT = "/ollama/api/chat";
    private static final String JETON = "jeton-factice-de-test";
    private static final String RESUME = "La bibliothèque est touchée par une faille ; mettre à jour vers la version corrigée.";
    private static final String REPONSE_HEIMDALL = "{\"requestId\":\"7c1d36d9-089b-469d-836c-443cb22a8cdc\","
            + "\"output\":{\"resume\":\"" + RESUME + "\"}}";
    private static final String TITRE = "Faille de sécurité dans une bibliothèque de lecture";

    /** HEIMDALL activé, avec un jeton factice ; l'adresse du faux HEIMDALL vient de {@link StubServer}. */
    public static class HeimdallActif implements QuarkusTestProfile {

        @Override
        public Map<String, String> getConfigOverrides() {
            return Map.of("argos.ia.heimdall.active", "true", "argos.ia.heimdall.jeton", JETON);
        }
    }

    @Inject
    PasserelleIa passerelle;

    @Inject
    TestDb baseDeTest;

    @BeforeEach
    void reset() {
        baseDeTest.reset();
        StubServer.reset();
    }

    private static DemandeIa demande(String tache) {
        return new DemandeIa(tache, null, List.of(EntreeIa.publique("titre", TITRE)), List.of("https://exemple.test/avis"));
    }

    private long appelsInstance() {
        return baseDeTest.count("SELECT coalesce(sum(appels), 0) FROM ia_quota_jour WHERE portee = ?", QuotasIa.INSTANCE);
    }

    private long journal(String fournisseur, String issue) {
        return baseDeTest.count("SELECT count(*) FROM ia_appel WHERE fournisseur = ? AND issue = ?", fournisseur, issue);
    }

    /** Les trois tâches de résumé sont produites par HEIMDALL, avec le jeton porteur ; Ollama ne reçoit rien. */
    @Test
    void lesTroisResumesPassentParHeimdall() {
        StubServer.programmer(RESUMES, Stub.succes(REPONSE_HEIMDALL));

        for (String tache : List.of(RegistrePrompts.RESUME_ALERTE, RegistrePrompts.RESUME_ACTUALITE, RegistrePrompts.RESUME_AVIS)) {
            ReponseIa reponse = passerelle.demander(demande(tache));

            assertTrue(reponse.produit(), tache);
            assertEquals(RESUME, reponse.champ("resume"), tache);
            assertEquals("heimdall", reponse.modele(), tache);
        }

        List<StubServer.Received> recues = StubServer.received(RESUMES);
        assertEquals(3, recues.size());
        assertTrue(recues.stream().allMatch(recue -> recue.headers().entrySet().stream().anyMatch(entete ->
                entete.getKey().equalsIgnoreCase("Authorization") && entete.getValue().contains("Bearer " + JETON))));
        assertTrue(StubServer.received(CHAT).isEmpty(), "Ollama ne reçoit aucun des trois résumés");
        assertEquals(3, journal("HEIMDALL", "PRODUIT"));
        assertEquals(3, appelsInstance());
    }

    /** Les tâches qui ne sont pas des résumés restent sur Ollama direct, même HEIMDALL actif. */
    @Test
    void lesAutresTachesRestentSurOllama() {
        StubServer.programmer(CHAT, Stub.succes("{\"model\":\"qwen2.5:0.5b\",\"message\":{\"role\":\"assistant\","
                + "\"content\":\"{\\\"resume\\\":\\\"Le texte impose une déclaration annuelle.\\\","
                + "\\\"dateEffet\\\":\\\"2027-01-01\\\"}\"},\"done\":true}"));

        ReponseIa reponse = passerelle.demander(demande(RegistrePrompts.FICHE_REGLEMENTAIRE));

        assertTrue(reponse.produit());
        assertEquals(1, StubServer.received(CHAT).size());
        assertTrue(StubServer.received(RESUMES).isEmpty(), "HEIMDALL ne reçoit pas la fiche réglementaire");
        assertEquals(1, journal("OLLAMA", "PRODUIT"));
    }

    /** T05 : HEIMDALL ou son moteur indisponible (502, 503, 504) : absence sans exception, quota compté, aucun repli. */
    @Test
    void t05MoteurIndisponibleDonneUneAbsenceSansRepli() {
        for (int statut : List.of(502, 503, 504, 500)) {
            StubServer.reset();
            baseDeTest.reset();
            StubServer.programmer(RESUMES, Stub.status(statut));

            ReponseIa reponse = passerelle.demander(demande(RegistrePrompts.RESUME_AVIS));

            assertEquals(ReponseIa.Issue.INDISPONIBLE, reponse.issue(), "statut " + statut);
            assertTrue(reponse.champs().isEmpty());
            assertEquals(1, StubServer.received(RESUMES).size(), "aucune répétition, statut " + statut);
            assertTrue(StubServer.received(CHAT).isEmpty(), "aucun repli sur Ollama, statut " + statut);
            assertEquals(1, appelsInstance(), "issue inconnue : le quota reste compté, statut " + statut);
            assertEquals(1, journal("HEIMDALL", "INDISPONIBLE"));
        }
    }

    /** Refus antérieurs à l'inférence (400, 401, 403, 413, 415, 422, 429) : absence, et le quota est rendu. */
    @Test
    void refusAvantInferenceRendLeQuota() {
        for (int statut : List.of(400, 401, 403, 413, 415, 422, 429)) {
            StubServer.reset();
            baseDeTest.reset();
            StubServer.programmer(RESUMES, Stub.status(statut));

            ReponseIa reponse = passerelle.demander(demande(RegistrePrompts.RESUME_ACTUALITE));

            assertEquals(ReponseIa.Issue.INDISPONIBLE, reponse.issue(), "statut " + statut);
            assertEquals(0, appelsInstance(), "refus avant inférence : quota rendu, statut " + statut);
            assertEquals(1, StubServer.received(RESUMES).size());
            assertTrue(StubServer.received(CHAT).isEmpty());
        }
    }

    /** Une réponse 200 non conforme au schéma de la tâche est rejetée par la passerelle comme avec Ollama. */
    @Test
    void sortieNonConformeRejeteeParLaPasserelle() {
        StubServer.programmer(RESUMES, Stub.succes("{\"requestId\":\"7c1d36d9-089b-469d-836c-443cb22a8cdc\","
                + "\"output\":{\"autre\":\"texte\"}}"));

        ReponseIa reponse = passerelle.demander(demande(RegistrePrompts.RESUME_AVIS));

        assertEquals(ReponseIa.Issue.SORTIE_INVALIDE, reponse.issue());
        assertEquals(1, journal("HEIMDALL", "SORTIE_INVALIDE"));
    }

    /** Ni le jeton ni le titre ne figurent au journal du serveur pendant une panne. */
    @Test
    void niJetonNiTexteAuJournalPendantUnePanne() {
        StubServer.programmer(RESUMES, Stub.status(503));
        try (JournalCapture trace = JournalCapture.demarrer()) {
            passerelle.demander(demande(RegistrePrompts.RESUME_AVIS));

            assertFalse(trace.contient(JETON), trace.texte());
            assertFalse(trace.contient(TITRE), trace.texte());
            assertTrue(trace.contient("HEIMDALL a répondu 503"), trace.texte());
        }
    }
}
