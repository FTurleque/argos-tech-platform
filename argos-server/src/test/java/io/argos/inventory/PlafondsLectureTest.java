package io.argos.inventory;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;

/**
 * Plafonds de lecture des documents d'inventaire (INV-17) : nombre de composants lus, imbriqués et écartés compris,
 * et profondeur d'imbrication du JSON, pour une SBOM CycloneDX et pour les manifestes.
 */
class PlafondsLectureTest {

    private static final long TAILLE_MAX = 1_000_000;
    private static final int COMPOSANTS_MAX = 3;
    private static final int PROFONDEUR_MAX = 8;
    private static final PlafondsLecture PLAFONDS = new PlafondsLecture(COMPOSANTS_MAX, PROFONDEUR_MAX);

    private static byte[] octets(String texte) {
        return texte.getBytes(StandardCharsets.UTF_8);
    }

    private static String composant(String nom, String enfants) {
        return "{\"name\": \"" + nom + "\", \"purl\": \"pkg:npm/" + nom + "@1.0.0\"" + enfants + "}";
    }

    private static String bom(int nombre) {
        String composants = IntStream.rangeClosed(1, nombre).mapToObj(rang -> composant("paquet-" + rang, ""))
                .collect(Collectors.joining(","));
        return "{\"bomFormat\": \"CycloneDX\", \"specVersion\": \"1.6\", \"components\": [" + composants + "]}";
    }

    /** INV-17-S1 : une SBOM au-delà du plafond est refusée, le motif cite le plafond. */
    @Test
    void inv17S1SbomAuDelaDuPlafondDeComposants() {
        PlafondDepasse refus = assertThrows(PlafondDepasse.class,
                () -> CycloneDxParser.parse(octets(bom(COMPOSANTS_MAX + 1)), TAILLE_MAX, PLAFONDS));
        assertEquals("plus de 3 composants (plafond argos.inventory.composants-max)", refus.getMessage());
    }

    /** INV-17-S1, INV-2 de la conception : les composants imbriqués et écartés comptent dans le plafond. */
    @Test
    void composantsImbriquesEtEcartesComptes() {
        String imbriques = "{\"bomFormat\": \"CycloneDX\", \"specVersion\": \"1.6\", \"components\": ["
                + composant("parent", ", \"components\": [" + composant("enfant", "") + ", {\"name\": \"sans-purl\"}]")
                + ", {\"name\": \"autre-sans-purl\"}]}";

        assertThrows(PlafondDepasse.class, () -> CycloneDxParser.parse(octets(imbriques), TAILLE_MAX, PLAFONDS));
    }

    /** INV-17-S5 : un document exactement au plafond est lu. */
    @Test
    void inv17S5DocumentAuPlafond() {
        ParsedInventory inventaire = CycloneDxParser.parse(octets(bom(COMPOSANTS_MAX)), TAILLE_MAX, PLAFONDS);
        assertEquals(COMPOSANTS_MAX, inventaire.components().size());
    }

    /** INV-17-S3 : une imbrication au-delà du plafond est refusée par le lecteur JSON, motif citant le plafond. */
    @Test
    void inv17S3ImbricationExcessive() {
        String profond = "[".repeat(PROFONDEUR_MAX + 1) + "]".repeat(PROFONDEUR_MAX + 1);
        String document = "{\"bomFormat\": \"CycloneDX\", \"specVersion\": \"1.6\", \"extension\": " + profond + "}";

        PlafondDepasse refus = assertThrows(PlafondDepasse.class,
                () -> CycloneDxParser.parse(octets(document), TAILLE_MAX, PLAFONDS));
        assertTrue(refus.getMessage().contains("plus de 8 niveaux (plafond argos.inventory.profondeur-max)"), refus.getMessage());
    }

    /** Un JSON illisible reste refusé pour illisibilité, pas pour plafond. */
    @Test
    void jsonIllisibleRefuseSansPlafond() {
        InvalidDocumentException refus = assertThrows(InvalidDocumentException.class,
                () -> CycloneDxParser.parse(octets("{"), TAILLE_MAX, PLAFONDS));
        assertEquals("JSON illisible", refus.getMessage());
        assertFalse(refus instanceof PlafondDepasse);
    }

    /** INV-17-S2 : un manifeste au-delà du plafond est refusé, package.json comme requirements.txt. */
    @Test
    void inv17S2ManifestesAuDelaDuPlafond() {
        String dependances = IntStream.rangeClosed(1, COMPOSANTS_MAX + 1).mapToObj(rang -> "\"paquet-" + rang + "\": \"1.0.0\"")
                .collect(Collectors.joining(","));
        assertThrows(PlafondDepasse.class,
                () -> ManifestParser.parse("package.json", octets("{\"dependencies\": {" + dependances + "}}"), PLAFONDS));
        String exigences = IntStream.rangeClosed(1, COMPOSANTS_MAX + 1).mapToObj(rang -> "paquet" + rang + "==1.0")
                .collect(Collectors.joining("\n"));
        assertThrows(PlafondDepasse.class, () -> ManifestParser.parse("requirements.txt", octets(exigences), PLAFONDS));
        String profond = "{\"a\":".repeat(PROFONDEUR_MAX + 1) + "1" + "}".repeat(PROFONDEUR_MAX + 1);
        assertThrows(PlafondDepasse.class, () -> ManifestParser.parse("package.json", octets(profond), PLAFONDS));
    }

    @Test
    void plafondsStrictementPositifs() {
        assertThrows(IllegalArgumentException.class, () -> new PlafondsLecture(0, PROFONDEUR_MAX));
        assertThrows(IllegalArgumentException.class, () -> new PlafondsLecture(COMPOSANTS_MAX, 0));
    }
}
