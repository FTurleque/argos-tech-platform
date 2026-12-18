package io.argos.catalog;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

import io.argos.commun.DonneeInvalide;

/** ENT-22 : le refus d'un texte trop court une fois sans accents est le même pour toute recherche. */
class TexteChercheTest {

    @Test
    void unTexteAssezLongRestitueSaFormeComparable() {
        assertEquals("rhone", TexteCherche.normaliser(" Rhône ", 2));
        assertEquals("e", TexteCherche.normaliser("É", 1));
    }

    @Test
    void unTexteTropCourtUneFoisSansAccentsEstRefuseEnNommantLeParametre() {
        DonneeInvalide refus = assertThrows(DonneeInvalide.class, () -> TexteCherche.normaliser("é", 2));
        assertEquals("DONNEE_INVALIDE", refus.code());
        assertEquals("q", refus.attribut());
        assertEquals("Le paramètre « q » compte au moins 2 caractères, accents non comptés.", refus.getMessage());
        assertThrows(DonneeInvalide.class, () -> TexteCherche.normaliser(null, 1));
        assertThrows(DonneeInvalide.class, () -> TexteCherche.normaliser("́", 1));
    }

    @Test
    void leMessageAccordeLeNomDeLaLongueurMinimale() {
        assertEquals("Le paramètre « q » compte au moins 1 caractère, accents non comptés.", TexteCherche.message(1));
    }
}
