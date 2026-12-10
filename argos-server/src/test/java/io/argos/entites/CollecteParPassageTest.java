package io.argos.entites;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import io.argos.observabilite.BilanPassage;

/**
 * Passage planifié et collecte communs aux collectes d'entités (arc42 §8.5, règle 2) : le rapport est rendu ou journalisé
 * avant que la première erreur imprévue retenue soit relancée.
 */
class CollecteParPassageTest {

    /** Collecte dont le bilan est fixé par le test ; retient les rapports journalisés. */
    private static final class CollecteFixee extends CollecteParPassage<String> {

        private final BilanPassage<String> bilan;
        private final List<String> journalises = new ArrayList<>();

        CollecteFixee(BilanPassage<String> bilan) {
            this.bilan = bilan;
        }

        @Override
        BilanPassage<String> collecterAvecBilan() {
            return bilan;
        }

        @Override
        void journaliser(String rapport) {
            journalises.add(rapport);
        }
    }

    @Test
    void passagePlanifieJournaliseLeRapportPuisRelanceLErreurImprevue() {
        UnsupportedOperationException imprevue = new UnsupportedOperationException("erreur imprévue simulée");
        CollecteFixee collecte = new CollecteFixee(new BilanPassage<>(List.of("rapport"), List.of(imprevue)));

        assertSame(imprevue, assertThrows(UnsupportedOperationException.class, collecte::passagePlanifie));
        assertEquals(List.of("rapport"), collecte.journalises, "le rapport est journalisé avant la relance");
    }

    @Test
    void passagePlanifieSansErreurJournaliseLeRapport() {
        CollecteFixee collecte = new CollecteFixee(new BilanPassage<>(List.of("rapport"), List.of()));

        collecte.passagePlanifie();

        assertEquals(List.of("rapport"), collecte.journalises);
    }

    @Test
    void collecterRendLeRapportOuRelanceLErreurImprevueSansJournaliser() {
        CollecteFixee sansErreur = new CollecteFixee(new BilanPassage<>(List.of("rapport"), List.of()));
        IllegalArgumentException imprevue = new IllegalArgumentException("erreur imprévue simulée");
        CollecteFixee avecErreur = new CollecteFixee(new BilanPassage<>(List.of("rapport"), List.of(imprevue)));

        assertEquals("rapport", sansErreur.collecter());
        assertSame(imprevue, assertThrows(IllegalArgumentException.class, avecErreur::collecter));
        assertEquals(List.of(), sansErreur.journalises);
        assertEquals(List.of(), avecErreur.journalises);
    }
}
