package io.argos.catalog;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** Comparaison de textes du catalogue : sans casse, sans accents, par mots entiers. */
class TexteComparableTest {

    @Test
    void laNormalisationIgnoreLaCasseLesAccentsEtLesEspacesDeBord() {
        assertEquals("elodie bouchez", TexteComparable.normaliser("  Élodie Bouchez "));
    }

    @Test
    void unTexteAbsentSeNormaliseEnTexteVide() {
        assertEquals("", TexteComparable.normaliser(null));
    }

    @Test
    void unTermeSeCompareParMotEntier() {
        assertTrue(TexteComparable.contientMot("entretien avec weaver sur alien", "alien"));
        assertFalse(TexteComparable.contientMot("aliens, le retour", "alien"));
        assertFalse(TexteComparable.contientMot("alienation", "alien"));
    }

    @Test
    void unTermeSeComparePonctuationIncluse() {
        assertTrue(TexteComparable.contientMot("alien : le huitieme passager", "alien"));
        assertTrue(TexteComparable.contientMot("star wars: les derniers jedi", "star wars"));
    }

    @Test
    void unTermeVideNeCorrespondAJamais() {
        assertFalse(TexteComparable.contientMot("n'importe quel texte", ""));
    }
}
