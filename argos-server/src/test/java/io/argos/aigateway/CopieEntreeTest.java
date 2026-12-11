package io.argos.aigateway;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

/**
 * Détection d'une sortie qui recopie son entrée (IAG-08-S1) : un résumé qui reprend le titre de l'élément, ou l'essentiel
 * de son texte, à la casse et à la ponctuation près, n'apporte aucun résumé et est refusé.
 */
class CopieEntreeTest {

    private static final String TITRE = "Glob: `ignore` pattern silently bypassed when `root`/`cwd` path contains braces";

    /** Le titre recopié tel quel, ou à la casse et à la ponctuation près, est une copie. */
    @Test
    void iag08S1TitreRecopieEstUneCopie() {
        assertTrue(CopieEntree.reprend(TITRE, List.of(TITRE)));
        assertTrue(CopieEntree.reprend("glob - ignore pattern silently bypassed when root cwd path contains braces.",
                List.of(TITRE)));
    }

    /** Une grande part de l'entrée recopiée, avec quelques mots ajoutés ou retirés, reste une copie. */
    @Test
    void iag08S1GrandePartDeLEntreeRecopieeEstUneCopie() {
        String extrait = "Keycloak 4.0.0 is vulnerable to authorization bypass via incorrect URI comparison when the"
                + " redirect validation compares the prefix of the registered address";
        assertTrue(CopieEntree.reprend("Keycloak 4.0.0 is vulnerable to authorization bypass via incorrect URI comparison"
                + " when the redirect validation compares the prefix", List.of("titre", extrait)));
    }

    /** Une reformulation en français d'un titre anglais n'est pas une copie, ni un résumé qui cite un identifiant. */
    @Test
    void iag08S1ReformulationNEstPasUneCopie() {
        assertFalse(CopieEntree.reprend("Les fichiers sensibles de Vite sont lisibles malgré server.fs.deny.",
                List.of("Vite: `server.fs.deny` bypassed, sensitive files accessible via queries")));
        assertFalse(CopieEntree.reprend("Keycloak 4.0.0 compare mal les adresses de redirection.",
                List.of("Keycloak 4.0.0 vulnerable to authorization bypass via incorrect URI comparison")));
    }

    /** Une quasi-copie d'une source courte, au plus deux courts groupes de mots retirés, est une copie. */
    @Test
    void iag08S1QuasiCopieDUneSourceCourteEstUneCopie() {
        String source = "Le gouvernement annonce un plan de 5 milliards d'euros pour la rénovation des bâtiments publics"
                + " d'ici 2030.";
        assertTrue(CopieEntree.reprend("Le gouvernement annonce un plan de 5 milliards pour la rénovation des bâtiments"
                + " publics.", List.of(source)));
        assertFalse(CopieEntree.reprend("Le gouvernement prévoit 5 milliards d'euros pour rénover les bâtiments publics.",
                List.of(source)));
    }

    /** Les accents décomposés (NFD) et composés (NFC) d'un même texte se comparent comme identiques. */
    @Test
    void iag08S1AccentsDecomposesComparesAuxAccentsComposes() {
        String compose = "Élévation de privilèges générée à travers l'élément référencé";
        String decompose = java.text.Normalizer.normalize(compose, java.text.Normalizer.Form.NFD);
        assertTrue(CopieEntree.reprend(compose, List.of(decompose)));
    }

    /** Un texte trop court pour être jugé, ou sans entrée à comparer, n'est jamais une copie. */
    @Test
    void iag08S1TexteTropCourtOuSansEntreeNEstPasUneCopie() {
        assertFalse(CopieEntree.reprend("Faille Keycloak", List.of("Faille Keycloak")));
        assertFalse(CopieEntree.reprend(TITRE, List.of()));
    }
}
