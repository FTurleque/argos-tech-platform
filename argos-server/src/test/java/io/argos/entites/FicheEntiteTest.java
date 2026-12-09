package io.argos.entites;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

/** Les données d'une fiche viennent d'une source externe : la copie locale reste minimale (ENT-01). */
class FicheEntiteTest {

    @Test
    void unNomEtDesAliasDemesuresSontBornes() {
        List<String> alias = new ArrayList<>();
        for (int rang = 0; rang < 500; rang++) {
            alias.add("alias-" + rang + "x".repeat(1000));
        }
        alias.add("  ");

        FicheEntite fiche = new FicheEntite("n".repeat(1_000_000), alias, Map.of());

        assertEquals(FicheEntite.LONGUEUR_MAX, fiche.nom().length());
        assertEquals(FicheEntite.ALIAS_MAX, fiche.alias().size());
        assertTrue(fiche.alias().stream().allMatch(autre -> autre.length() <= FicheEntite.LONGUEUR_MAX));
    }

    @Test
    void lesIdentifiantsExternesSontBornesEtLesValeursAbsentesIgnorees() {
        Map<String, String> externes = new LinkedHashMap<>();
        for (int rang = 0; rang < 50; rang++) {
            externes.put("source-" + rang, "v".repeat(1000));
        }

        FicheEntite fiche = new FicheEntite("Alien", null, externes);

        assertEquals(FicheEntite.IDENTIFIANTS_MAX, fiche.identifiantsExternes().size());
        assertTrue(fiche.identifiantsExternes().values().stream().allMatch(valeur -> valeur.length() == FicheEntite.LONGUEUR_MAX));
        assertEquals(List.of(), fiche.alias());
    }

    @Test
    void uneFicheCourteResteInchangee() {
        FicheEntite fiche = new FicheEntite(" Alien ", List.of("Alien, le huitième passager"), Map.of("imdb", "tt0078748"));

        assertEquals("Alien", fiche.nom());
        assertEquals(List.of("Alien, le huitième passager"), fiche.alias());
        assertEquals(Map.of("imdb", "tt0078748"), fiche.identifiantsExternes());
    }
}
