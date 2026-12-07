package io.argos.signal.analyse;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.UUID;

import org.junit.jupiter.api.Test;

import io.argos.commun.RegleViolee;

/** WEB-09 : au plus une demande de veille web admise et non terminée par compte. */
class DemandesParCompteTest {

    private final DemandesParCompte demandes = new DemandesParCompte();

    @Test
    void secondeDemandeDuMemeCompteRefuseeSansEtreExecutee() {
        UUID compte = UUID.randomUUID();
        int[] executees = {0};

        String resultat = demandes.admettre(compte, () -> {
            RegleViolee refus = assertThrows(RegleViolee.class, () -> demandes.admettre(compte, () -> executees[0]++));
            assertEquals(DemandesParCompte.CODE, refus.code());
            return "premiere";
        });

        assertEquals("premiere", resultat);
        assertEquals(0, executees[0], "la demande refusée n'est pas commencée");
    }

    @Test
    void autreCompteAdmisPendantUneDemandeEnCours() {
        UUID premier = UUID.randomUUID();
        UUID second = UUID.randomUUID();

        String resultat = demandes.admettre(premier, () -> demandes.admettre(second, () -> "second"));

        assertEquals("second", resultat);
    }

    @Test
    void placeDuCompteRendueApresUneDemandeTerminee() {
        UUID compte = UUID.randomUUID();
        demandes.admettre(compte, () -> "terminee");

        assertEquals("suivante", demandes.admettre(compte, () -> "suivante"));
    }

    @Test
    void placeDuCompteRendueApresUneDemandeEnEchec() {
        UUID compte = UUID.randomUUID();
        assertThrows(IllegalArgumentException.class, () -> demandes.admettre(compte, () -> {
            throw new IllegalArgumentException("échec de la demande");
        }));

        assertEquals("suivante", demandes.admettre(compte, () -> "suivante"));
    }
}
