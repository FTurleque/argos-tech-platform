package io.argos.aigateway;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

/**
 * Filtre des données sortantes (Q-4, QS-09) : secrets refusés, données personnelles masquées,
 * identifiants publics de veille conservés.
 */
class FiltreDonneesTest {

    @Test
    void secretsEtJetonsSontRefuses() {
        List<String> secrets = List.of(
                "clé : -----BEGIN RSA PRIVATE KEY-----\nMIIE...",
                "jeton eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxMjM0NTY3ODkwIn0.dozjgNryP4J3jVmNHl0w5N_XgL0n3I9PlFUP0THsR8U",
                "ghp_abcdefghijklmnopqrstuvwxyz0123456789",
                "glpat-abcdefghijklmnopqrstu",
                "AKIAABCDEFGHIJKLMNOP",
                "sk-abcdefghijklmnopqrstuvwxyz",
                "Authorization: Bearer abcdefghijklmnopqrstuvwxyz012345",
                "password=Sup3rSecret!",
                "mot de passe : hunter2hunter2");
        for (String secret : secrets) {
            assertTrue(FiltreDonnees.filtrer(secret).secret(), secret);
        }
    }

    @Test
    void donneesPersonnellesMasquees() {
        FiltreDonnees.Resultat resultat = FiltreDonnees.filtrer(
                "Contact : jean.dupont@exemple.fr ou 06 12 34 56 78, IBAN FR76 3000 6000 0112 3456 7890 189.");
        assertFalse(resultat.secret());
        assertEquals(3, resultat.masquees(), resultat.texte());
        assertFalse(resultat.texte().contains("jean.dupont"));
        assertFalse(resultat.texte().contains("06 12 34 56 78"));
        assertFalse(resultat.texte().contains("3000 6000"));
        assertTrue(resultat.texte().contains("[courriel masqué]"));
    }

    @Test
    void iag16S2IdentifiantsPublicsConserves() {
        String texte = "CVE-2026-12345 touche org.exemple:lib 1.2.3 (GHSA-abcd-efgh-ijkl), corrigé en 1.3.0 le 2026-11-15 ; "
                + "hôte 192.168.10.20.";
        FiltreDonnees.Resultat resultat = FiltreDonnees.filtrer(texte);
        assertFalse(resultat.secret());
        assertEquals(0, resultat.masquees(), resultat.texte());
        assertEquals(texte, resultat.texte());
    }
}
