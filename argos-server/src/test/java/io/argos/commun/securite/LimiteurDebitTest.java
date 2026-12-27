package io.argos.commun.securite;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;

import org.junit.jupiter.api.Test;

import io.argos.testsupport.ProprietesApplication;

/** Limiteur de débit commun au serveur MCP (MCP-06) et à la veille web : fenêtre glissante par compte. */
class LimiteurDebitTest {

    private static final String CLE_VEILLE_WEB = "argos.veille-web.debit.requetes-par-minute";
    /** Demandes de veille web admises par compte et par minute (WEB-16). */
    private static final int DEMANDES_VEILLE_WEB = 10;

    /** Fenêtre glissante : un appel redevient possible une minute après le plus ancien (SUJ-16-S5). */
    @Test
    void fenetreGlissante() {
        long[] maintenant = {1_000_000L};
        LimiteurDebit limiteur = new LimiteurDebit(2, () -> maintenant[0]);
        UUID compte = UUID.randomUUID();
        assertTrue(limiteur.admettre(compte));
        maintenant[0] += 30_000;
        assertTrue(limiteur.admettre(compte));
        assertFalse(limiteur.admettre(compte));
        maintenant[0] += 30_001;
        assertTrue(limiteur.admettre(compte));
        assertFalse(limiteur.admettre(compte));
        assertTrue(limiteur.admettre(UUID.randomUUID()));
    }

    /** Les fenêtres échues sont retirées : la mémoire du limiteur ne croît pas avec les comptes inactifs. */
    @Test
    void fenetresEchuesRetirees() {
        long[] maintenant = {0};
        LimiteurDebit limiteur = new LimiteurDebit(60, () -> maintenant[0]);
        for (int tentative = 0; tentative < 255; tentative++) {
            limiteur.admettre(UUID.randomUUID());
        }
        assertEquals(255, limiteur.comptesSuivis());
        maintenant[0] = 61_000;
        limiteur.admettre(UUID.randomUUID());
        assertEquals(1, limiteur.comptesSuivis());
    }

    /** Exiger compte l'appel comme admettre, et refuse au-delà de la limite par l'erreur traduite en 429. */
    @Test
    void exigerRefuseAuDelaDeLaLimite() {
        LimiteurDebit limiteur = new LimiteurDebit(1, () -> 0L);
        UUID compte = UUID.randomUUID();
        limiteur.exiger(compte);
        assertThrows(LimiteDebitAtteinte.class, () -> limiteur.exiger(compte));
        assertFalse(limiteur.admettre(compte));
    }

    /** WEB-16-S1, WEB-16-S2 : à la valeur livrée de la veille web, la dixième demande est admise et la onzième refusée. */
    @Test
    void web16S1EtS2DixiemeAdmiseOnziemeRefuseeALaValeurLivree() {
        int limite = Integer.parseInt(ProprietesApplication.parDefaut(CLE_VEILLE_WEB));
        assertEquals(DEMANDES_VEILLE_WEB, limite);
        LimiteurDebit limiteur = new LimiteurDebit(limite, () -> 0L);
        UUID compte = UUID.randomUUID();
        for (int demande = 1; demande <= DEMANDES_VEILLE_WEB; demande++) {
            assertTrue(limiteur.admettre(compte), "demande " + demande);
        }
        assertFalse(limiteur.admettre(compte), "onzième demande de la minute");
    }

    /** WEB-16-S7 : une demande est de nouveau admise quand la plus ancienne date d'une minute exactement, pas avant. */
    @Test
    void web16S7DemandeAdmiseUneMinutePlusTard() {
        long[] maintenant = {1_000_000L};
        LimiteurDebit limiteur = new LimiteurDebit(DEMANDES_VEILLE_WEB, () -> maintenant[0]);
        UUID compte = UUID.randomUUID();
        assertTrue(limiteur.admettre(compte), "demande la plus ancienne");
        maintenant[0] += 59_999;
        for (int demande = 2; demande <= DEMANDES_VEILLE_WEB; demande++) {
            assertTrue(limiteur.admettre(compte), "demande " + demande);
        }
        assertFalse(limiteur.admettre(compte), "59 999 ms après la plus ancienne");
        maintenant[0] += 1;
        assertTrue(limiteur.admettre(compte), "60 000 ms après la plus ancienne");
        assertFalse(limiteur.admettre(compte), "une seule demande est sortie de la fenêtre");
    }

    /** PIN-08-S5 : septième collecte immédiate refusée à 59 999 ms de la première, admise à 60 000 ms. */
    @Test
    void pin08S5DebitRetrouveApresUneMinute() {
        verifierDebitRetrouve("argos.forges.debit.requetes-par-minute", 6);
    }

    /** PIN-10-S5 : onzième demande de synthèse refusée à 59 999 ms de la première, admise à 60 000 ms. */
    @Test
    void pin10S5DebitRetrouveApresUneMinute() {
        verifierDebitRetrouve("argos.activite.synthese.debit.requetes-par-minute", 10);
    }

    /** Vérifie la valeur livrée de la propriété, puis l'appel de trop autour de la minute qui suit le premier appel. */
    private static void verifierDebitRetrouve(String cle, int appelsAdmis) {
        assertEquals(appelsAdmis, Integer.parseInt(ProprietesApplication.parDefaut(cle)), "valeur livrée de " + cle);
        long[] maintenant = {1_000_000L};
        LimiteurDebit limiteur = new LimiteurDebit(appelsAdmis, () -> maintenant[0]);
        UUID compte = UUID.randomUUID();
        for (int appel = 1; appel <= appelsAdmis; appel++) {
            assertTrue(limiteur.admettre(compte), "appel " + appel);
        }
        maintenant[0] += 59_999;
        assertFalse(limiteur.admettre(compte), "59 999 ms après le premier appel");
        maintenant[0] += 1;
        assertTrue(limiteur.admettre(compte), "60 000 ms après le premier appel");
    }

    @Test
    void limiteNulleRefusee() {
        assertThrows(IllegalArgumentException.class, () -> new LimiteurDebit(0));
    }
}
