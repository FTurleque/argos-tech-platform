package io.argos.emploi;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;

import org.junit.jupiter.api.Test;

/** Identifiant d'un baromètre, {@code <code ROME>:<territoire>} (ABO-12, EMP-03) : forme stricte, aller-retour exact. */
class IdentifiantBarometreTest {

    @Test
    void unIdentifiantBienFormeSAnalyseEtSeReecrit() {
        for (String texte : new String[] {"M1805:FR", "M1805:REG-84", "M1805:DEP-69", "D1102:DEP-2A", "K2204:DEP-971"}) {
            IdentifiantBarometre identifiant = IdentifiantBarometre.analyser(texte).orElseThrow();

            assertEquals(texte, identifiant.texte(), texte);
        }
        assertEquals(new IdentifiantBarometre("M1805", "DEP-69"), IdentifiantBarometre.analyser("M1805:DEP-69").orElseThrow());
    }

    @Test
    void uneFormeInattendueNEstPasUnIdentifiant() {
        for (String texte : new String[] {"", " ", "M1805", "M1805:", ":FR", "m1805:FR", "M180:FR", "M18051:FR", "M1805:fr",
                "M1805:DEP-6", "M1805:DEP-6969", "M1805:REG-8", "M1805:CH-VD", "M1805:FR:FR", "M1805:FR ", " M1805:FR",
                "M1805:FR\n", "M1805/../x:FR"}) {
            assertEquals(Optional.empty(), IdentifiantBarometre.analyser(texte), "[" + texte + "]");
        }
        assertEquals(Optional.empty(), IdentifiantBarometre.analyser(null));
    }

    /** Le territoire d'un identifiant a la forme d'un territoire de France d'Argos ; le catalogue dit s'il existe. */
    @Test
    void laFormeDuTerritoireEstCelleDesTerritoiresDArgos() {
        assertTrue(IdentifiantBarometre.territoireBienForme("FR"));
        assertTrue(IdentifiantBarometre.territoireBienForme("DEP-999"));
        assertTrue(!IdentifiantBarometre.territoireBienForme("CH-VD"));
        assertTrue(!IdentifiantBarometre.territoireBienForme(null));
    }
}
