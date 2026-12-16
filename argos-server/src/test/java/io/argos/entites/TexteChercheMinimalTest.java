package io.argos.entites;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;

import org.junit.jupiter.api.Test;

import io.argos.commun.DonneeInvalide;

/** ENT-22-S1 : un texte qui compte moins de 2 caractères une fois sans accents est refusé avant toute lecture. */
class TexteChercheMinimalTest {

    /** Ni base ni catalogue : un refus qui précède toute lecture n'en a pas besoin. */
    private final RechercheEntites recherche = new RechercheEntites();

    @Test
    void ent22S1UnTexteDeMoinsDeDeuxCaracteresHorsAccentsEstRefuse() {
        for (String texte : List.of("́́", " ̂ ", "é")) {
            DonneeInvalide refus = assertThrows(DonneeInvalide.class, () -> recherche.chercher(texte, null));
            assertEquals("q", refus.attribut());
        }
    }
}
