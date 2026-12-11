package io.argos.api;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

import io.argos.catalog.sujet.CataloguesDeTest;
import io.argos.catalog.sujet.CriteresSujet;
import io.argos.catalog.sujet.SourceEditoriale;
import io.argos.commun.ErreurBase;
import io.argos.signal.web.SourcesDuCatalogue;

/** Pont du démarrage entre le catalogue des sujets et les sources web du catalogue (SUJ-12, ADR-0050). */
class SynchronisationSourcesEditorialesTest {

    private static final SourceEditoriale FLUX = new SourceEditoriale("flux-quarkus", "Quarkus, CC BY 3.0",
            "https://quarkus.test/feed.xml", true);

    /** Doublure qui retient les déclarations reçues, ou échoue comme une base indisponible. */
    private static final class SourcesRetenues extends SourcesDuCatalogue {

        private final List<List<Declaration>> recues = new ArrayList<>();
        private final RuntimeException panne;

        SourcesRetenues(RuntimeException panne) {
            this.panne = panne;
        }

        @Override
        public Bilan synchroniser(List<Declaration> declarations) {
            if (panne != null) {
                throw panne;
            }
            recues.add(declarations);
            return new Bilan(declarations.size(), 0);
        }
    }

    private static SynchronisationSourcesEditoriales pont(boolean active, SourcesRetenues sources) {
        SynchronisationSourcesEditoriales pont = new SynchronisationSourcesEditoriales();
        pont.active = active;
        pont.sources = sources;
        pont.catalogue = CataloguesDeTest.avecSources(List.of(CataloguesDeTest.fiche("quarkus",
                new CriteresSujet(null, null, null, null, List.of("flux-quarkus")), null)), Set.of(), List.of(FLUX));
        return pont;
    }

    @Test
    void lesSourcesDesigneesDeviennentDesDeclarations() {
        SourcesRetenues sources = new SourcesRetenues(null);
        pont(true, sources).auDemarrage(null);
        assertEquals(List.of(List.of(new SourcesDuCatalogue.Declaration("flux-quarkus", "Quarkus, CC BY 3.0",
                "https://quarkus.test/feed.xml", List.of("quarkus")))), sources.recues);
    }

    @Test
    void synchronisationDesactiveeNeTouchePasLaBase() {
        SourcesRetenues sources = new SourcesRetenues(null);
        pont(false, sources).auDemarrage(null);
        assertTrue(sources.recues.isEmpty());
    }

    /** Panne d'accès aux données : journalisée, elle ne bloque pas le démarrage ; les sources en place sont gardées. */
    @Test
    void baseIndisponibleNeBloquePasLeDemarrage() {
        SourcesRetenues sources = new SourcesRetenues(
                new ErreurBase("Accès à la base impossible", new SQLException("connexion refusée")));
        assertDoesNotThrow(() -> pont(true, sources).auDemarrage(null));
        assertTrue(sources.recues.isEmpty());
    }

    /** Erreur imprévue d'un observateur synchrone (arc42 §8.5, règle 3) : propagée, le démarrage échoue visiblement. */
    @Test
    void erreurImprevuePropageeAuDemarrage() {
        IllegalStateException imprevue = new IllegalStateException("état incohérent");
        SourcesRetenues sources = new SourcesRetenues(imprevue);
        SynchronisationSourcesEditoriales pont = pont(true, sources);
        assertSame(imprevue, assertThrows(IllegalStateException.class, () -> pont.auDemarrage(null)));
    }
}
