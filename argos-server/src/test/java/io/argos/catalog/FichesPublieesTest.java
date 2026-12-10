package io.argos.catalog;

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

    /**
     * Une fiche publiée se trouve par l'identifiant qu'elle déclare ; une fiche retirée, une fiche inconnue ou un autre
     * champ de la fiche ne trouvent rien.
     */
    @Test
    void trouverNeRendQueLaFichePublieeDeLIdentifiant() {
        Fiche critikat = new Fiche("critikat", "Critikat");
        FichesPubliees<Fiche> fiches = new FichesPubliees<>(List.of(critikat, new Fiche("consequence", "Consequence")),
                Set.of("consequence"), Fiche::identifiant);

        assertEquals(Optional.of(critikat), fiches.trouver("critikat"));
        assertEquals(Optional.empty(), fiches.trouver("consequence"));
        assertEquals(Optional.empty(), fiches.trouver("inconnue"));
        assertEquals(Optional.empty(), fiches.trouver("Critikat"));
    }

    private record Fiche(String identifiant, String libelle) {
    }

    @Test
    void uneFicheRetireeResteDeclaree() {
        assertEquals(Optional.of("consequence"), FICHES.declaree("consequence"));
        assertEquals(Optional.of("critikat"), FICHES.declaree("critikat"));
        assertTrue(FICHES.declaree("inconnue").isEmpty());
    }
}
