package io.argos.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import org.junit.jupiter.api.Test;

/**
 * Ressource inscrite au journal des refus (ACC-06, EMP-09) : méthode et chemin, sans métier ni territoire suivi. Le chemin de
 * la suppression d'un baromètre porte le code ROME et le territoire : il est écrit sous la forme de son gabarit.
 */
class GestionErreursRessourceTest {

    @Test
    void emp09LeCheminDUnBarometreEstEcritSousSaForme() {
        String ressource = GestionErreurs.ressource("DELETE", "api/v1/emploi/barometres/M1805:DEP-69");

        assertEquals("DELETE api/v1/emploi/barometres/{barometre}", ressource);
        assertFalse(ressource.contains("M1805"));
        assertFalse(ressource.contains("DEP-69"));
    }

    @Test
    void emp09LeCheminEncodeDUnBarometreEstMasqueLuiAussi() {
        assertEquals("DELETE /api/v1/emploi/barometres/{barometre}",
                GestionErreurs.ressource("DELETE", "/api/v1/emploi/barometres/M1805%3ADEP-69"));
    }

    @Test
    void lesAutresCheminsRestentInchanges() {
        assertEquals("POST api/v1/emploi/barometres", GestionErreurs.ressource("POST", "api/v1/emploi/barometres"));
        assertEquals("GET api/v1/me/actualites", GestionErreurs.ressource("GET", "api/v1/me/actualites"));
    }
}
