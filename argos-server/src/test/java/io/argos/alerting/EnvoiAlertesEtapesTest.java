package io.argos.alerting;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import jakarta.inject.Inject;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.argos.testsupport.Api;
import io.argos.testsupport.JournalCapture;
import io.argos.testsupport.Pannes;
import io.argos.testsupport.TestDb;
import io.quarkus.test.junit.QuarkusMock;
import io.quarkus.test.junit.QuarkusTest;

/**
 * Les deux étapes d'une tentative d'envoi (ALR-06-S2) sont journalisées séparément : une panne dans le canal n'est pas
 * attribuée à l'enregistrement de l'envoi, et réciproquement. Dans les deux cas la tentative est comptée et reprise.
 */
@QuarkusTest
class EnvoiAlertesEtapesTest {

    private static final String PANNE_DU_CANAL = "sur le canal EMAIL";
    private static final String PANNE_DE_L_ENREGISTREMENT = "enregistrement de l'envoi";

    @Inject
    TestDb baseDeTest;

    @Inject
    EnvoiAlertes envoi;

    private UUID alerte;

    @BeforeEach
    void preparer() {
        baseDeTest.reset();
        Api.nouvelEspace("alice", "Étapes d'envoi");
        alerte = UUID.randomUUID();
        String contenu = "{\"elements\":[],\"resumeIa\":null,\"etatResumeIa\":\"SANS_OBJET\"}";
        baseDeTest.exec("INSERT INTO alerte(id, nature, compte_id, canal, fin_periode, titre, contenu, etat_resume_ia, etat, cree_le) "
                + "VALUES (?, 'DAILY', ?, 'EMAIL', now(), 'Résumé', ?::jsonb, 'SANS_OBJET', 'EN_ATTENTE', now())",
                alerte, Api.compte("alice"), contenu);
    }

    private String etat() {
        return baseDeTest.string("SELECT etat || '|' || tentatives || '|' || derniere_erreur FROM alerte WHERE id = ?", alerte);
    }

    @Test
    void panneDansLeCanalJournaliseeCommeTelle() {
        // Classe anonyme : une sous-classe nommée hériterait la portée CDI et deviendrait un second bean.
        QuarkusMock.installMockForType(new CanalEmail() {
            @Override
            public void diffuser(MessageAlerte message) {
                throw Pannes.baseInjoignable();
            }
        }, CanalEmail.class);

        try (JournalCapture journal = JournalCapture.demarrer()) {
            assertEquals(EnvoiAlertes.Issue.A_RETENTER, envoi.envoyer(List.of(alerte), Instant.now()).get(alerte));

            assertTrue(journal.contient(PANNE_DU_CANAL), journal.texte());
            assertFalse(journal.contient(PANNE_DE_L_ENREGISTREMENT), journal.texte());
        }
        assertEquals("EN_ATTENTE|1|diffusion impossible : ErreurBase", etat());
    }

    @Test
    void panneDeLEnregistrementJournaliseeCommeTelle() {
        QuarkusMock.installMockForType(new CanalEmail() {
            @Override
            public void diffuser(MessageAlerte message) {
                // Envoi réussi : seul l'enregistrement qui suit échoue.
            }
        }, CanalEmail.class);
        baseDeTest.exec("CREATE FUNCTION essai_refus_envoyee() RETURNS trigger LANGUAGE plpgsql AS "
                + "$$ BEGIN RAISE EXCEPTION 'enregistrement refusé par le test'; END $$");
        try (JournalCapture journal = JournalCapture.demarrer()) {
            baseDeTest.exec("CREATE TRIGGER essai_refus_envoyee BEFORE UPDATE ON alerte FOR EACH ROW "
                    + "WHEN (NEW.etat = 'ENVOYEE') EXECUTE FUNCTION essai_refus_envoyee()");

            assertEquals(EnvoiAlertes.Issue.A_RETENTER, envoi.envoyer(List.of(alerte), Instant.now()).get(alerte));

            assertTrue(journal.contient(PANNE_DE_L_ENREGISTREMENT), journal.texte());
            assertFalse(journal.contient(PANNE_DU_CANAL), journal.texte());
        } finally {
            baseDeTest.exec("DROP FUNCTION essai_refus_envoyee() CASCADE");
        }
        assertTrue(etat().startsWith("EN_ATTENTE|1|diffusion impossible : "), etat());
    }
}
