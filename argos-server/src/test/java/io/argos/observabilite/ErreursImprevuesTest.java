package io.argos.observabilite;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.function.Supplier;
import java.util.logging.Level;

import org.jboss.logging.Logger;
import org.junit.jupiter.api.Test;

import io.argos.testsupport.JournalCapture;
import io.argos.testsupport.Pannes;
import io.quarkus.narayana.jta.QuarkusTransactionException;

/**
 * Frontières d'erreur d'une unité (arc42 §8.5) : la panne prévue est journalisée, l'erreur imprévue est en outre
 * retenue. La panne de transaction n'est prévue que là où la frontière tient une transaction.
 */
class ErreursImprevuesTest {

    private static final Logger LOG = Logger.getLogger(ErreursImprevuesTest.class);
    private static final String UNITE = "unité d'essai";

    private final ErreursImprevues imprevues = new ErreursImprevues();

    @Test
    void uniteReussieSansEchecCompte() {
        assertEquals("traitée", imprevues.isolerAvecRepli(LOG, UNITE, () -> "traitée", erreur -> "en échec"));
        assertEquals(List.of(), imprevues.retenues());
    }

    @Test
    void panneRemiseALEchecSansEtreRetenue() {
        RuntimeException panne = Pannes.baseInjoignable();

        RuntimeException remise = imprevues.<RuntimeException>isolerAvecRepli(LOG, UNITE, echec(panne), erreur -> erreur);

        assertSame(panne, remise);
        assertEquals(List.of(), imprevues.retenues());
    }

    @Test
    void erreurImprevueRemiseALEchecEtRetenue() {
        IllegalArgumentException imprevue = new IllegalArgumentException("erreur imprévue simulée");

        RuntimeException remise = imprevues.<RuntimeException>isolerAvecRepli(LOG, UNITE, echec(imprevue), erreur -> erreur);

        assertSame(imprevue, remise);
        assertEquals(List.of(imprevue), imprevues.retenues());
    }

    @Test
    void horsTransactionUniteReussieRendSonResultat() {
        assertEquals("traitée", imprevues.isolerHorsTransaction(LOG, UNITE, () -> "traitée", "repli"));
        assertEquals(List.of(), imprevues.retenues());
    }

    @Test
    void horsTransactionPanneDAccesAuxDonneesJournaliseeSansEtreRetenue() {
        try (JournalCapture journal = JournalCapture.demarrer()) {
            assertEquals("repli",
                    imprevues.isolerHorsTransaction(LOG, UNITE, echec(Pannes.baseInjoignable()), "repli"));

            assertTrue(journal.contient(Level.SEVERE, "unité d'essai en échec"), journal.texte());
        }
        assertEquals(List.of(), imprevues.retenues());
    }

    @Test
    void horsTransactionPanneDeTransactionImprevue() {
        RuntimeException panne = new QuarkusTransactionException("transaction non validée");

        try (JournalCapture journal = JournalCapture.demarrer()) {
            assertEquals("repli", imprevues.isolerHorsTransaction(LOG, UNITE, echec(panne), "repli"));

            assertTrue(journal.contient(Level.SEVERE, "unité d'essai : erreur imprévue"), journal.texte());
        }
        assertEquals(List.of(panne), imprevues.retenues());
    }

    @Test
    void horsTransactionActionSansResultatIsolee() {
        IllegalArgumentException imprevue = new IllegalArgumentException("erreur imprévue simulée");
        Runnable action = () -> {
            throw imprevue;
        };

        assertFalse(imprevues.isolerHorsTransaction(LOG, UNITE, action));

        assertEquals(List.of(imprevue), imprevues.retenues());
        assertTrue(imprevues.isolerHorsTransaction(LOG, UNITE, () -> { }));
    }

    @Test
    void avantRepriseUniteReussieRendSonResultat() {
        assertEquals("traitée", imprevues.isolerAvantReprise(LOG, UNITE, () -> "traitée", () -> "reprise"));
        assertEquals(List.of(), imprevues.retenues());
    }

    @Test
    void avantReprisePannePrevueEnAvertissement() {
        for (RuntimeException panne : List.of(Pannes.baseInjoignable(),
                new QuarkusTransactionException("transaction non validée"))) {
            try (JournalCapture journal = JournalCapture.demarrer()) {
                assertEquals("reprise", imprevues.isolerAvantReprise(LOG, UNITE, echec(panne), () -> "reprise"));

                assertTrue(journal.contient(Level.WARNING, "unité d'essai en échec"), journal.texte());
            }
        }
        assertEquals(List.of(), imprevues.retenues());
    }

    @Test
    void avantRepriseErreurImprevueRetenue() {
        IllegalArgumentException imprevue = new IllegalArgumentException("erreur imprévue simulée");

        try (JournalCapture journal = JournalCapture.demarrer()) {
            assertEquals("reprise", imprevues.isolerAvantReprise(LOG, UNITE, echec(imprevue), () -> "reprise"));

            assertTrue(journal.contient(Level.SEVERE, "unité d'essai : erreur imprévue"), journal.texte());
        }
        assertEquals(List.of(imprevue), imprevues.retenues());
    }

    @Test
    void erreurDejaJournaliseeSansSecondePile() {
        IllegalArgumentException imprevue = new IllegalArgumentException("pile déjà écrite");
        ErreursImprevues.signalerJournalisee(imprevue);

        try (JournalCapture journal = JournalCapture.demarrer()) {
            imprevues.isolerHorsTransaction(LOG, UNITE, echec(imprevue), "repli");

            assertTrue(journal.contient("unité d'essai : erreur imprévue : java.lang.IllegalArgumentException"),
                    journal.texte());
            assertFalse(journal.contient("pile déjà écrite"), journal.texte());
        }
        assertEquals(List.of(imprevue), imprevues.retenues());
    }

    private static <T> Supplier<T> echec(RuntimeException erreur) {
        return () -> {
            throw erreur;
        };
    }
}
