package io.argos.signal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import jakarta.inject.Inject;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.argos.commun.Jdbc;
import io.argos.ingestion.AdvisorySink;
import io.argos.ingestion.NormalizedAdvisory;
import io.argos.observabilite.BilanPassage;
import io.argos.testsupport.JeuImpacts;
import io.argos.testsupport.JeuImpacts.Rangs;
import io.argos.testsupport.TestDb;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;

/**
 * Texte réduit du résumé d'un avis, calculé une fois et enregistré (PRF-07-S4, INV-4 de {@code fiabiliser-ma-veille}) :
 * le texte réduit enregistré à la création et à la mise à jour d'un signal, puis par la reprise des signaux enregistrés
 * sans lui, est celui que la lecture calculerait ({@link TexteSource#reduire}), et {@link SignalQueries#textesReduits}
 * le restitue.
 */
@QuarkusTest
class TexteReduitEnregistreTest {

    private static final String LONG = "## Impact\n\nUne **faille** dans `lib` ([détails](https://exemple.org/a)).\n\n"
            + "- point ".repeat(4_000);
    private static final String MODIFIE = "Résumé *corrigé* : <b>mettre à jour</b> en 2.0.";

    @Inject
    TestDb baseDeTest;

    @Inject
    SignalRecorder recorder;

    @Inject
    SignalQueries signaux;

    @Inject
    RepriseTextesAvis reprise;

    @Inject
    JeuImpacts jeu;

    @Inject
    Jdbc jdbc;

    @BeforeEach
    void preparer() {
        baseDeTest.reset();
    }

    private static NormalizedAdvisory avis(String resume, String modifie, String empreinte) {
        return new NormalizedAdvisory("GHSA-REDUIT-1", "Avis réduit", resume, "HIGH", Instant.parse("2026-11-01T00:00:00Z"),
                Instant.parse(modifie), List.of(), List.of(), null, "{\"resume\":\"" + empreinte + "\"}", empreinte.repeat(64));
    }

    private AdvisorySink.Outcome enregistrer(NormalizedAdvisory avis) {
        return QuarkusTransaction.requiringNew().call(() -> recorder.record("OSV", avis));
    }

    private String texteEnregistre(String reference) {
        return baseDeTest.string("SELECT summary_reduit FROM signal WHERE external_id = ?", reference);
    }

    /** INV-4 : texte réduit enregistré à la création puis à la mise à jour, égal à celui calculé à la lecture. */
    @Test
    void inv4TexteReduitEnregistreALaCreationEtALaMiseAJour() {
        assertEquals(AdvisorySink.Outcome.CREATED, enregistrer(avis(LONG, "2026-11-02T00:00:00Z", "a")));
        assertEquals(TexteSource.reduire(LONG), texteEnregistre("GHSA-REDUIT-1"));
        assertTrue(texteEnregistre("GHSA-REDUIT-1").endsWith(TexteSource.SUSPENSION), "texte lu en partie");

        assertEquals(AdvisorySink.Outcome.UPDATED, enregistrer(avis(MODIFIE, "2026-11-03T00:00:00Z", "b")));
        assertEquals(TexteSource.reduire(MODIFIE), texteEnregistre("GHSA-REDUIT-1"));
        UUID signal = baseDeTest.uuid("SELECT id FROM signal WHERE external_id = 'GHSA-REDUIT-1'");
        assertEquals(Map.of(signal, "Résumé corrigé : <b>mettre à jour</b> en 2.0."), signaux.textesReduits(List.of(signal)));
    }

    /**
     * Reprise des signaux enregistrés sans texte réduit : chacun reçoit celui que la lecture calculerait ; un signal sans
     * résumé n'est pas repris ; un second passage ne reprend rien.
     */
    @Test
    void repriseDesSignauxEnregistresSansTexteReduit() {
        int nombre = RepriseTextesAvis.LOT + 3;
        jeu.avis("GHSA-REPRISE", new Rangs(1, nombre));
        baseDeTest.exec("UPDATE signal SET summary = ? WHERE external_id = 'GHSA-REPRISE-1'", LONG);
        baseDeTest.exec("UPDATE signal SET summary = NULL WHERE external_id = 'GHSA-REPRISE-2'");
        UUID long1 = jeu.avisId("GHSA-REPRISE", 1);
        assertEquals(Map.of(), signaux.textesReduits(List.of(long1)), "texte réduit absent avant la reprise");

        assertEquals(nombre - 1, reprise.reprendre().resultats().size());

        assertEquals(TexteSource.reduire(LONG), texteEnregistre("GHSA-REPRISE-1"));
        assertNull(texteEnregistre("GHSA-REPRISE-2"), "signal sans résumé : rien à reprendre");
        assertEquals(nombre - 2, baseDeTest.count("SELECT count(*) FROM signal WHERE summary_reduit = ?",
                TexteSource.reduire("Résumé")));
        assertEquals(0, reprise.reprendre().resultats().size(), "second passage : rien à reprendre");
    }

    /**
     * Frontière d'erreur de la reprise (arc42 §8.5) : un résumé dont l'analyse échoue est journalisé et laissé sans texte
     * réduit, les autres signaux, au-delà d'un lot, sont repris, et le bilan du passage retient l'erreur.
     */
    @Test
    void repriseIsoleLeResumeDontLAnalyseEchoue() {
        int nombre = RepriseTextesAvis.LOT + 2;
        jeu.avis("GHSA-PIEGE", new Rangs(1, nombre));
        baseDeTest.exec("UPDATE signal SET summary = 'piège' WHERE external_id = 'GHSA-PIEGE-1'");
        RepriseTextesAvis isolee = new RepriseTextesAvis();
        isolee.jdbc = jdbc;
        isolee.reduction = resume -> {
            if (resume.equals("piège")) {
                throw new IllegalStateException("analyse du résumé en échec");
            }
            return TexteSource.reduire(resume);
        };

        BilanPassage<UUID> bilan = isolee.reprendre();

        assertEquals(nombre - 1, bilan.resultats().size());
        assertEquals(List.of(IllegalStateException.class),
                bilan.erreursImprevues().stream().map(Object::getClass).toList());
        assertThrows(IllegalStateException.class, bilan::relancerErreurImprevue);
        assertNull(texteEnregistre("GHSA-PIEGE-1"), "résumé en échec : laissé sans texte réduit");
        assertEquals(nombre - 1, baseDeTest.count("SELECT count(*) FROM signal WHERE summary_reduit IS NOT NULL"));
        BilanPassage<UUID> suivant = isolee.reprendre();
        assertEquals(List.of(), suivant.resultats(), "passage suivant : rien d'autre à reprendre");
        assertEquals(1, suivant.erreursImprevues().size(), "le résumé en échec est retenu à nouveau");
        assertEquals(nombre - 1, baseDeTest.count("SELECT count(*) FROM signal WHERE summary_reduit IS NOT NULL"));
    }
}
