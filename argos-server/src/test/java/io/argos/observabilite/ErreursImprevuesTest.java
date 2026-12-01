package io.argos.observabilite;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.util.List;

import org.jboss.logging.Logger;
import org.junit.jupiter.api.Test;

import io.argos.testsupport.Pannes;

/** Frontière d'erreur d'une unité dont l'échec se compte (arc42 §8.5) : seule l'erreur imprévue est retenue. */
class ErreursImprevuesTest {

    private static final Logger LOG = Logger.getLogger(ErreursImprevuesTest.class);

    private final ErreursImprevues imprevues = new ErreursImprevues();

    @Test
    void uniteReussieSansEchecCompte() {
        assertEquals("traitée", imprevues.isolerAvecRepli(LOG, "unité d'essai", () -> "traitée", erreur -> "en échec"));
        assertEquals(List.of(), imprevues.retenues());
    }

    @Test
    void panneRemiseALEchecSansEtreRetenue() {
        RuntimeException panne = Pannes.baseInjoignable();

        RuntimeException remise = imprevues.<RuntimeException>isolerAvecRepli(LOG, "unité d'essai", () -> {
            throw panne;
        }, erreur -> erreur);

        assertSame(panne, remise);
        assertEquals(List.of(), imprevues.retenues());
    }

    @Test
    void erreurImprevueRemiseALEchecEtRetenue() {
        IllegalArgumentException imprevue = new IllegalArgumentException("erreur imprévue simulée");

        RuntimeException remise = imprevues.<RuntimeException>isolerAvecRepli(LOG, "unité d'essai", () -> {
            throw imprevue;
        }, erreur -> erreur);

        assertSame(imprevue, remise);
        assertEquals(List.of(imprevue), imprevues.retenues());
    }
}
