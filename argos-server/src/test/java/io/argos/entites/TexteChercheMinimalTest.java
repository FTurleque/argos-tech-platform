package io.argos.entites;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;

import org.junit.jupiter.api.Test;

import io.argos.commun.DonneeInvalide;

/**
 * ENT-22-S1 : un texte qui compte moins de 2 caractères une fois sans accents est refusé avant toute lecture. ENT-22-S2 : les
 * signes combinants non latins sont retirés comme des accents, le refus vaut donc aussi pour eux.
 */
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

    @Test
    void ent22S2UnTexteDontLesSignesCombinantsNonLatinsSontRetiresEstRefuse() {
        for (String texte : List.of("\u0e31\u0e31", "\u0915\u093e")) {
            DonneeInvalide refus = assertThrows(DonneeInvalide.class, () -> recherche.chercher(texte, null));
            assertEquals("q", refus.attribut());
        }
    }
}
