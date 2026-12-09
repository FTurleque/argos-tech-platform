package io.argos.catalog.univers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Optional;
import java.util.Properties;
import java.util.Set;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import io.argos.catalog.sujet.FicheInvalideException;

/**
 * Chargement des fiches d'univers (ENT-04) : les sept univers livrés se chargent, une liste sans œuvre empêche le démarrage
 * en nommant le fichier et le champ (ENT-04-S2). La composition de chaque univers est provisoire, à confirmer par le porteur
 * du projet (question D-Q27).
 */
class CatalogueUniversTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private static final List<String> LIVRES = List.of("marvel-mcu", "marvel-adaptations", "dc", "star-wars", "star-trek",
            "alien", "le-seigneur-des-anneaux");

    private static CatalogueUnivers catalogue(String... identifiants) {
        return new CatalogueUnivers(MAPPER, Optional.of(List.of(identifiants)), Optional.empty());
    }

    private static List<String> identifiants(CatalogueUnivers catalogue) {
        return catalogue.publies().stream().map(FicheUnivers::identifiant).toList();
    }

    @Test
    void sansFicheDeclareeLeCatalogueEstVide() {
        assertEquals(List.of(), new CatalogueUnivers(MAPPER, Optional.empty(), Optional.empty()).publies());
    }

    /** ENT-04-S3 : la configuration livrée déclare les sept univers de départ, et leurs fiches sont valides. */
    @Test
    void ent04S3LesSeptUniversLivresSeChargent() throws IOException {
        Properties proprietes = new Properties();
        try (InputStream flux = getClass().getClassLoader().getResourceAsStream("application.properties")) {
            proprietes.load(flux);
        }
        List<String> declares = List.of(proprietes.getProperty("argos.catalogue.univers.fiches").split(","));
        assertEquals(LIVRES, declares);

        CatalogueUnivers catalogue = catalogue(declares.toArray(String[]::new));

        assertEquals(LIVRES, identifiants(catalogue));
        assertTrue(catalogue.publies().stream().allMatch(fiche -> !fiche.membres().isEmpty()));
        assertEquals("Alien", catalogue.trouver("alien").orElseThrow().libelle());
    }

    /** Les fiches de test se chargent dans l'ordre de la configuration, membres et alias compris. */
    @Test
    void lesFichesDeTestSeChargentEtSePublient() {
        CatalogueUnivers catalogue = catalogue("univers-factice-complet");

        FicheUnivers fiche = catalogue.publies().get(0);

        assertEquals("Univers factice complet", fiche.libelle());
        assertEquals(List.of("Le monde factice"), fiche.alias());
        assertEquals(List.of("tmdb-collection:9001", "tmdb-societe:9002"),
                fiche.membres().stream().map(FicheUnivers.Membre::entite).toList());
        assertEquals("Collection factice", fiche.membres().get(0).libelle());
    }

    @Test
    void unUniversSeTrouveParSonIdentifiant() {
        CatalogueUnivers catalogue = catalogue("univers-factice-complet");

        assertEquals("Univers factice complet", catalogue.trouver("univers-factice-complet").orElseThrow().libelle());
        assertTrue(catalogue.trouver("inconnu").isEmpty());
    }

    /** Un univers listé dans {@code retires} n'est plus publié. */
    @Test
    void unUniversRetireNEstPlusPublie() {
        CatalogueUnivers catalogue = new CatalogueUnivers(MAPPER, Optional.of(List.of("univers-factice-complet")),
                Optional.of(Set.of("univers-factice-complet")));

        assertEquals(List.of(), catalogue.publies());
        assertFalse(catalogue.trouver("univers-factice-complet").isPresent());
    }

    /** ENT-04-S2 : une liste sans œuvre empêche le démarrage ; le message nomme le fichier et le champ {@code membres}. */
    @Test
    void ent04S2UneListeSansOeuvreEmpecheLeDemarrage() {
        FicheInvalideException refus = assertThrows(FicheInvalideException.class,
                () -> catalogue("univers-factice-complet", "univers-factice-sans-membre"));

        assertTrue(refus.getMessage().contains("catalog/univers/univers-factice-sans-membre.json"), refus.getMessage());
        assertTrue(refus.getMessage().contains("« membres »"), refus.getMessage());
        assertTrue(refus.getMessage().startsWith("Catalogue de univers invalide"), refus.getMessage());
    }

    @Test
    void uneFicheListeeSansFichierEmpecheLeDemarrage() {
        FicheInvalideException refus = assertThrows(FicheInvalideException.class, () -> catalogue("univers-introuvable"));

        assertTrue(refus.getMessage().contains("catalog/univers/univers-introuvable.json : ressource absente"),
                refus.getMessage());
    }

    @Test
    void unIdentifiantDifferentDuNomDeFichierEstRefuse() {
        FicheInvalideException refus = assertThrows(FicheInvalideException.class,
                () -> catalogue("univers-factice-identifiant-different"));

        assertTrue(refus.getMessage().contains("catalog/univers/univers-factice-identifiant-different.json"),
                refus.getMessage());
        assertTrue(refus.getMessage().contains("diffère du nom du fichier"), refus.getMessage());
    }
}
