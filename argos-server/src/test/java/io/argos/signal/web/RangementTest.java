package io.argos.signal.web;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import io.argos.catalog.sujet.CataloguesDeTest;
import io.argos.catalog.sujet.CriteresSujet;
import io.argos.catalog.sujet.FicheSujet;
import io.argos.catalog.sujet.SourceEditoriale;
import io.argos.signal.web.Rangement.Origine;

/** Règle d'attribution du thème d'une source (WEB-11), sans base ni réseau. */
class RangementTest {

    private static final String ADRESSE = "https://flux.test/feed.xml";
    private static final String ADRESSE_KOTLIN = "https://flux.test/kotlin.xml";

    /** WEB-11-S1 : le libellé du sujet l'emporte sur la catégorie du flux. */
    @Test
    void web11S1LeSujetLEmporteSurLaCategorie() {
        assertEquals(new Rangement("Java", Origine.SUJET), Rangement.attribuer(List.of("Java"), "Programmation"));
    }

    /** Plusieurs sujets : le premier dans l'ordre alphabétique français, où « Écran » précède « Python ». */
    @Test
    void premierSujetDansLOrdreAlphabetique() {
        assertEquals("Écran", Rangement.attribuer(List.of("Python", "Écran", "Quarkus"), null).theme());
    }

    /** Un libellé de sujet que WEB-08 refuse laisse la place au suivant, puis à la catégorie. */
    @Test
    void libelleDeSujetRefuseIgnore() {
        assertEquals("Java", Rangement.attribuer(List.of("Emploi", "Java"), null).theme());
        assertEquals(new Rangement("IA", Origine.CATEGORIE), Rangement.attribuer(List.of("Emploi"), "IA"));
    }

    /** WEB-11-S2 : sans sujet, la catégorie du flux, nettoyée. */
    @Test
    void web11S2CategorieDuFlux() {
        assertEquals(new Rangement("Intelligence artificielle", Origine.CATEGORIE),
                Rangement.attribuer(List.of(), "  Intelligence\n artificielle "));
    }

    /** WEB-11-S3 : une catégorie absente, vide, trop longue ou réservée ne donne aucun thème. */
    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "  ", "12345678901234567890123456789012345678901", "emploi", "Sans thème"})
    void web11S3CategorieRefusee(String categorie) {
        assertEquals(new Rangement(null, Origine.AUCUNE), Rangement.attribuer(List.of(), categorie));
    }

    /**
     * WEB-11-S1 : une source d'utilisateur est celle d'un sujet quand son adresse canonique est celle d'une source éditoriale
     * que désigne un sujet publié, y compris une source inactive, que l'instance ne collecte pas.
     */
    @Test
    void sourceReconnueParLAdresseDesSourcesEditoriales() {
        RangementAutomatique rangement = new RangementAutomatique();
        rangement.catalogue = CataloguesDeTest.avecSources(List.of(sujet("java", "flux"), sujet("kotlin", "flux-kotlin")),
                Set.of("kotlin"), List.of(new SourceEditoriale("flux", "Éditeur, CC BY 4.0", ADRESSE, false),
                        new SourceEditoriale("flux-kotlin", "Éditeur, CC BY 4.0", ADRESSE_KOTLIN, true)));
        rangement.indexerLesSujets();

        assertEquals("Sujet java", rangement.pour(ADRESSE, "IA").theme());
        assertEquals("IA", rangement.pour(ADRESSE_KOTLIN, "IA").theme(), "un sujet retiré ne compte pas");
        assertEquals("IA", rangement.pour("https://flux.test/autre.xml", "IA").theme());
        assertEquals("Sujet java", rangement.themeDesSujets(List.of("kotlin", "java", "inconnu")));
    }

    private static FicheSujet sujet(String identifiant, String source) {
        return CataloguesDeTest.fiche(identifiant, new CriteresSujet(null, null, null, null, List.of(source)), null);
    }
}
