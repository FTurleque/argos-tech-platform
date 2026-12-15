package io.argos.aigateway;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import jakarta.inject.Inject;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.argos.aigateway.heimdall.FournisseurHeimdall;
import io.argos.testsupport.StubServer;
import io.argos.testsupport.StubServer.Stub;
import io.argos.testsupport.TestDb;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;

/**
 * T10, retour arrière par la seule configuration : avec la configuration par défaut de l'application, HEIMDALL est
 * désactivé même si son adresse est configurée et que le faux HEIMDALL répond ; les trois résumés suivent le chemin
 * Ollama direct et HEIMDALL ne reçoit aucune demande.
 */
@QuarkusTest
@QuarkusTestResource(StubServer.class)
class RetourOllamaTest {

    private static final String RESUMES = "/heimdall/v1/summaries";
    private static final String CHAT = "/ollama/api/chat";
    private static final String TITRE = "Faille de sécurité dans une bibliothèque de lecture";

    @Inject
    PasserelleIa passerelle;

    @Inject
    FournisseurHeimdall heimdall;

    @Inject
    TestDb baseDeTest;

    @BeforeEach
    void reset() {
        baseDeTest.reset();
        StubServer.reset();
    }

    /** HEIMDALL est désactivé par défaut ; les trois résumés vont à Ollama et le journal nomme Ollama. */
    @Test
    void t10SansActivationLesResumesSuiventLeCheminOllama() {
        assertFalse(heimdall.actif(), "argos.ia.heimdall.active vaut false par défaut");
        StubServer.programmer(RESUMES, Stub.succes("{\"requestId\":\"7c1d36d9-089b-469d-836c-443cb22a8cdc\","
                + "\"output\":{\"resume\":\"Résumé venu de HEIMDALL : ne doit jamais être lu.\"}}"));
        StubServer.programmer(CHAT, Stub.succes("{\"model\":\"qwen2.5:1.5b\",\"message\":{\"role\":\"assistant\","
                + "\"content\":\"{\\\"resume\\\":\\\"La bibliothèque est touchée par une faille ; mettre à jour.\\\"}\"},"
                + "\"done\":true,\"prompt_eval_count\":30,\"eval_count\":12}"));

        for (String tache : List.of(RegistrePrompts.RESUME_ALERTE, RegistrePrompts.RESUME_ACTUALITE, RegistrePrompts.RESUME_AVIS)) {
            ReponseIa reponse = passerelle.demander(new DemandeIa(tache, null, List.of(EntreeIa.publique("titre", TITRE)),
                    List.of("https://exemple.test/avis")));

            assertTrue(reponse.produit(), tache);
            assertEquals("qwen2.5:1.5b", reponse.modele(), tache);
        }

        assertEquals(3, StubServer.received(CHAT).size());
        assertTrue(StubServer.received(RESUMES).isEmpty(), "HEIMDALL ne reçoit rien tant qu'il n'est pas activé");
        assertEquals(3, baseDeTest.count("SELECT count(*) FROM ia_appel WHERE fournisseur = 'OLLAMA' AND issue = 'PRODUIT'"));
        assertEquals(0, baseDeTest.count("SELECT count(*) FROM ia_appel WHERE fournisseur = 'HEIMDALL'"));
    }
}
