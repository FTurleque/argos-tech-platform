package io.argos.catalog.territoire;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.databind.ObjectMapper;

import io.argos.commun.DonneeInvalide;

/**
 * Territoires de France du catalogue (ABO-12-S3, ABO-12-S4, EMP-03-S3) : la France entière, les régions et les départements,
 * avec leur libellé ; un code étranger ou inconnu n'est pas un territoire.
 */
class CatalogueTerritoiresTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final CatalogueTerritoires catalogue = new CatalogueTerritoires(MAPPER);

    @Test
    void laFranceEntiereUneRegionEtUnDepartementSontConnus() {
        assertTrue(catalogue.connu("FR"));
        assertTrue(catalogue.connu("REG-84"));
        assertTrue(catalogue.connu("DEP-69"));
        assertTrue(catalogue.connu("DEP-2A"));
        assertTrue(catalogue.connu("DEP-971"));
    }

    /** ABO-12-S4 : le département 999 n'existe pas ; un code mal formé ou étranger non plus. */
    @Test
    void unCodeInconnuOuEtrangerNEstPasUnTerritoire() {
        for (String code : List.of("DEP-999", "REG-99", "CH-VD", "dep-69", "69", "", "FR-69")) {
            assertFalse(catalogue.connu(code), code);
        }
        assertFalse(catalogue.connu(null));
    }

    @Test
    void chaqueTerritoireADesLibellesLisibles() {
        assertEquals("France entière", catalogue.trouver("FR").orElseThrow().libelle());
        assertEquals("Auvergne-Rhône-Alpes", catalogue.trouver("REG-84").orElseThrow().libelle());
        assertEquals("Rhône", catalogue.trouver("DEP-69").orElseThrow().libelle());
        assertEquals(Optional.empty(), catalogue.trouver("DEP-999"));
    }

    @Test
    void leCatalogueCompteLaFranceLesRegionsEtLesDepartements() {
        List<Territoire> tous = catalogue.chercher(null);
        assertEquals(1 + 18 + 101, tous.size());
        assertEquals("FR", tous.get(0).code());
        assertEquals(18, tous.stream().filter(territoire -> territoire.type() == Territoire.Type.REGION).count());
        assertEquals(101, tous.stream().filter(territoire -> territoire.type() == Territoire.Type.DEPARTEMENT).count());
    }

    @Test
    void chaqueDepartementEstRattacheAUneRegionConnue() {
        for (Territoire departement : catalogue.chercher(null)) {
            if (departement.type() == Territoire.Type.DEPARTEMENT) {
                assertTrue(catalogue.connu("REG-" + departement.region()), departement.code());
            }
        }
    }

    /** La recherche ignore casse et accents, et reconnaît le libellé comme le code. */
    @Test
    void laRechercheIgnoreCasseEtAccents() {
        assertEquals(List.of("REG-84"), catalogue.chercher("auvergne").stream().map(Territoire::code).toList());
        assertTrue(catalogue.chercher("RHONE").stream().map(Territoire::code).toList().contains("DEP-69"));
        assertEquals(List.of("DEP-2A"), catalogue.chercher("DEP-2A").stream().map(Territoire::code).toList());
        assertEquals(List.of(), catalogue.chercher("Lausanne"));
    }

    /** EMP-03-S8 : un texte sans lettre ni chiffre une fois sans accents est refusé ; sans texte, tous les territoires. */
    @Test
    void emp03S8UnTexteVideUneFoisSansAccentsEstRefuse() {
        for (String texte : List.of("\u0301", " \u0302\u0302 ", "\u0e31")) {
            DonneeInvalide refus = assertThrows(DonneeInvalide.class, () -> catalogue.chercher(texte));
            assertEquals("q", refus.attribut());
        }
        assertEquals(catalogue.chercher(null), catalogue.chercher("   "));
        assertEquals(catalogue.chercher("e"), catalogue.chercher("E\u0301"));
    }

    @Test
    void uneRessourceAvecUnDepartementOrphelinOuUnDoublonEstRefusee() {
        String orphelin = """
                {"version":"v","source":"s","regions":[{"code":"84","libelle":"Auvergne-Rhône-Alpes"}],
                 "departements":[{"code":"69","libelle":"Rhône","region":"99"}]}""";
        String doublon = """
                {"version":"v","source":"s","regions":[{"code":"84","libelle":"A"},{"code":"84","libelle":"B"}],
                 "departements":[]}""";
        assertThrows(IllegalStateException.class, () -> analyser(orphelin));
        assertThrows(IllegalStateException.class, () -> analyser(doublon));
    }

    private static CatalogueTerritoires analyser(String json) throws IOException {
        return CatalogueTerritoires.depuis(MAPPER, new ByteArrayInputStream(json.getBytes(StandardCharsets.UTF_8)));
    }
}
