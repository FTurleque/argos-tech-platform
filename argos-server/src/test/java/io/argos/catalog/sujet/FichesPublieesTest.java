package io.argos.catalog.sujet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

import org.junit.jupiter.api.Test;

/** Fiches publiées d'un catalogue : une fiche retirée n'est plus publiée, mais reste déclarée. */
class FichesPublieesTest {

    private static final FichesPubliees<String> FICHES = new FichesPubliees<>(List.of("critikat", "consequence"),
            Set.of("consequence"), Function.identity());

    @Test
    void uneFicheRetireeNEstPlusPubliee() {
        assertEquals(List.of("critikat"), FICHES.publies());
        assertEquals(Optional.empty(), FICHES.trouver("consequence"));
    }

    @Test
    void uneFicheRetireeResteDeclaree() {
        assertEquals(Optional.of("consequence"), FICHES.declaree("consequence"));
        assertEquals(Optional.of("critikat"), FICHES.declaree("critikat"));
        assertTrue(FICHES.declaree("inconnue").isEmpty());
    }
}
