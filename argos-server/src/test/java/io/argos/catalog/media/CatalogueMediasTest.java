package io.argos.catalog.media;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import io.argos.catalog.sujet.FicheInvalideException;

/**
 * Chargement des fiches de médias (ENT-08-S1) : les fiches de test et de production se chargent et se publient, une fiche
 * sans flux ou d'une famille inconnue empêche le démarrage en nommant le fichier. La famille range les articles d'un média
 * suivi dans un thème (F-Q60).
 */
class CatalogueMediasTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private static CatalogueMedias catalogue(String... identifiants) {
        return new CatalogueMedias(MAPPER, Optional.of(List.of(identifiants)), Optional.empty());
    }

    @Test
    void sansFicheDeclareeLeCatalogueEstVide() {
        assertEquals(List.of(), new CatalogueMedias(MAPPER, Optional.empty(), Optional.empty()).publies());
    }

    /** Les fiches de test se chargent dans l'ordre de la configuration, la règle de sélection comprise. */
    @Test
    void lesFichesDeTestSeChargentEtSePublient() {
        CatalogueMedias catalogue = catalogue("media-factice-complet", "media-factice-simple");

        List<FicheMedia> publies = catalogue.publies();

        assertEquals(List.of("media-factice-complet", "media-factice-simple"),
                publies.stream().map(FicheMedia::identifiant).toList());
        assertEquals("https://flux.exemple.invalid/media-factice-complet.xml", publies.get(0).flux());
        assertEquals(List.of("cinéma", "série"), publies.get(0).regleSelection().termesInclus());
        assertEquals(null, publies.get(1).regleSelection());
    }

    @Test
    void unMediaSeTrouveParSonIdentifiant() {
        CatalogueMedias catalogue = catalogue("media-factice-complet");

        assertEquals("Média factice complet", catalogue.trouver("media-factice-complet").orElseThrow().libelle());
        assertTrue(catalogue.trouver("inconnu").isEmpty());
    }

    /** Un média listé dans {@code retires} n'est plus publié. */
    @Test
    void unMediaRetireNEstPlusPublie() {
        CatalogueMedias catalogue = new CatalogueMedias(MAPPER,
                Optional.of(List.of("media-factice-complet", "media-factice-simple")), Optional.of(Set.of("media-factice-simple")));

        assertEquals(List.of("media-factice-complet"), catalogue.publies().stream().map(FicheMedia::identifiant).toList());
        assertFalse(catalogue.trouver("media-factice-simple").isPresent());
    }

    /** ENT-08-S1 : une fiche sans flux empêche le démarrage ; le message nomme le fichier et le champ {@code flux}. */
    @Test
    void ent08S1UneFicheSansFluxEmpecheLeDemarrage() {
        FicheInvalideException refus = assertThrows(FicheInvalideException.class,
                () -> catalogue("media-factice-simple", "media-factice-sans-flux"));

        assertTrue(refus.getMessage().contains("catalog/medias/media-factice-sans-flux.json"), refus.getMessage());
        assertTrue(refus.getMessage().contains("« flux »"), refus.getMessage());
        assertTrue(refus.getMessage().startsWith("Catalogue de médias invalide"), refus.getMessage());
    }

    @Test
    void uneFicheListeeSansFichierEmpecheLeDemarrage() {
        FicheInvalideException refus = assertThrows(FicheInvalideException.class, () -> catalogue("media-introuvable"));

        assertTrue(refus.getMessage().contains("catalog/medias/media-introuvable.json : ressource absente"),
                refus.getMessage());
    }

    @Test
    void unIdentifiantDifferentDuNomDeFichierEstRefuse() {
        FicheInvalideException refus = assertThrows(FicheInvalideException.class,
                () -> catalogue("media-factice-identifiant-different"));

        assertTrue(refus.getMessage().contains("catalog/medias/media-factice-identifiant-different.json"), refus.getMessage());
        assertTrue(refus.getMessage().contains("diffère du nom du fichier"), refus.getMessage());
    }

    /** Une famille inconnue (la valeur attendue est en minuscules) empêche le démarrage ; le message nomme le fichier. */
    @Test
    void uneFamilleInconnueEmpecheLeDemarrage() {
        FicheInvalideException refus = assertThrows(FicheInvalideException.class,
                () -> catalogue("media-factice-famille-inconnue"));

        assertTrue(refus.getMessage().contains("catalog/medias/media-factice-famille-inconnue.json : lecture impossible"),
                refus.getMessage());
    }

    /** F-Q60 : un média de la famille musique est musical, même retiré, pour que ses articles restent sous « Musique ». */
    @Test
    void unMediaEstMusicalSelonSaFamille() {
        CatalogueMedias catalogue = new CatalogueMedias(MAPPER,
                Optional.of(List.of("media-factice-complet", "media-factice-musique")), Optional.empty());
        CatalogueMedias sansLaMusique = new CatalogueMedias(MAPPER,
                Optional.of(List.of("media-factice-complet", "media-factice-musique")), Optional.of(Set.of("media-factice-musique")));

        assertTrue(catalogue.musical("media-factice-musique"));
        assertFalse(catalogue.musical("media-factice-complet"));
        assertFalse(catalogue.musical("inconnu"));
        assertTrue(sansLaMusique.musical("media-factice-musique"));
    }

    /** Les fiches livrées (tâches 4.1 du cinéma et 3.1 de la musique) sont valides, chacune de sa famille. */
    @Test
    void lesFichesLivreesSontValides() {
        CatalogueMedias catalogue = catalogue("critikat", "consequence");

        assertEquals(FamilleMedia.CINEMA, catalogue.trouver("critikat").orElseThrow().famille());
        assertEquals(FamilleMedia.MUSIQUE, catalogue.trouver("consequence").orElseThrow().famille());
        assertEquals("https://www.critikat.com/feed/", catalogue.trouver("critikat").orElseThrow().flux());
        assertEquals("https://consequence.net/feed/", catalogue.trouver("consequence").orElseThrow().flux());
    }
}
