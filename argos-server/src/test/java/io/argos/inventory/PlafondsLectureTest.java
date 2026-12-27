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
 * Plafonds de lecture des documents d'inventaire (INV-17, INV-18) : nombre de composants lus, imbriqués et écartés
 * compris, et profondeur d'imbrication du JSON, pour une SBOM CycloneDX et pour les manifestes. Un document dont la fin
 * n'est pas du JSON valide prouve que le refus intervient pendant la pré-lecture en flux, avant toute construction de
 * l'arbre : un arbre complet aurait échoué sur cette fin, avec le motif « JSON illisible ».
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

    /** Fin de document qui n'est pas du JSON : jamais atteinte quand la lecture s'arrête au plafond. */
    private static final String FIN_ILLISIBLE = ", @@@ fin illisible";

    private static final String MOTIF_PLAFOND_COMPOSANTS = "plus de 3 composants (plafond argos.inventory.composants-max)";

    private static String composants(int nombre) {
        return IntStream.rangeClosed(1, nombre).mapToObj(rang -> composant("paquet-" + rang, ""))
                .collect(Collectors.joining(","));
    }

    /** SBOM dont le tableau de composants s'ouvre puis se poursuit par une fin illisible. */
    private static String bomTronquee(String composantsLus) {
        return "{\"bomFormat\": \"CycloneDX\", \"specVersion\": \"1.6\", \"components\": [" + composantsLus + FIN_ILLISIBLE;
    }

    private static String bom(int nombre) {
        return "{\"bomFormat\": \"CycloneDX\", \"specVersion\": \"1.6\", \"components\": [" + composants(nombre) + "]}";
    }

    /** SBOM conforme d'un composant dont le JSON est imbriqué sur ce nombre de niveaux, objet racine compris. */
    private static String bomImbriquee(int niveaux) {
        return "{\"bomFormat\": \"CycloneDX\", \"specVersion\": \"1.6\", \"components\": [" + composants(1) + "], \"extension\": "
                + "[".repeat(niveaux - 1) + "]".repeat(niveaux - 1) + "}";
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

    /** INV-18-S5 : un document exactement au plafond est lu, avec tous ses composants. */
    @Test
    void inv18S5DocumentAuPlafondLu() {
        ParsedInventory inventaire = CycloneDxParser.parse(octets(bom(COMPOSANTS_MAX)), TAILLE_MAX, PLAFONDS);
        assertEquals(COMPOSANTS_MAX, inventaire.components().size());
    }

    /** INV-17-S3 : un niveau de plus que le plafond est refusé par le lecteur JSON, motif citant le plafond. */
    @Test
    void inv17S3ImbricationExcessive() {
        String profond = "[".repeat(PROFONDEUR_MAX) + "]".repeat(PROFONDEUR_MAX);
        String document = "{\"bomFormat\": \"CycloneDX\", \"specVersion\": \"1.6\", \"extension\": " + profond + "}";

        PlafondDepasse refus = assertThrows(PlafondDepasse.class,
                () -> CycloneDxParser.parse(octets(document), TAILLE_MAX, PLAFONDS));
        assertTrue(refus.getMessage().contains("plus de 8 niveaux (plafond argos.inventory.profondeur-max)"), refus.getMessage());
    }

    /** INV-17-S6 : une SBOM conforme imbriquée sur le plafond exactement, objet racine compris, est lue ; pas au-delà. */
    @Test
    void inv17S6ImbricationAuPlafond() {
        verifierBorneDImbrication(PLAFONDS, PROFONDEUR_MAX);
        verifierBorneDImbrication(PlafondsLecture.PAR_DEFAUT, 64);
    }

    private static void verifierBorneDImbrication(PlafondsLecture plafonds, int niveaux) {
        assertEquals(1, CycloneDxParser.parse(octets(bomImbriquee(niveaux)), TAILLE_MAX, plafonds).components().size());
        assertThrows(PlafondDepasse.class, () -> CycloneDxParser.parse(octets(bomImbriquee(niveaux + 1)), TAILLE_MAX, plafonds));
    }

    /** Une autre borne du lecteur JSON que l'imbrication (un nombre démesuré) n'est pas annoncée comme une imbrication. */
    @Test
    void autreBorneDuLecteurRefuseePourIllisibilite() {
        String document = "{\"bomFormat\": \"CycloneDX\", \"specVersion\": \"1.6\", \"version\": " + "1".repeat(1_001) + "}";

        InvalidDocumentException refus = assertThrows(InvalidDocumentException.class,
                () -> CycloneDxParser.parse(octets(document), TAILLE_MAX, PLAFONDS));

        assertEquals("JSON illisible", refus.getMessage());
        assertFalse(refus instanceof PlafondDepasse);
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

    /** INV-18-S1 : au plafond de production, une SBOM de 10 001 composants est refusée avant la fin du document. */
    @Test
    void inv18S1SbomAuDelaDuPlafondRefuseeSansLectureComplete() {
        String document = bomTronquee(composants(PlafondsLecture.COMPOSANTS_MAX_PAR_DEFAUT + 1));

        PlafondDepasse refus = assertThrows(PlafondDepasse.class,
                () -> CycloneDxParser.parse(octets(document), TAILLE_MAX, PlafondsLecture.PAR_DEFAUT));
        assertEquals("plus de 10000 composants (plafond argos.inventory.composants-max)", refus.getMessage());
    }

    /** INV-18-S1 : sous le plafond, la même fin illisible reste refusée pour illisibilité. */
    @Test
    void inv18S1FinIllisibleSousLePlafond() {
        InvalidDocumentException refus = assertThrows(InvalidDocumentException.class,
                () -> CycloneDxParser.parse(octets(bomTronquee(composants(COMPOSANTS_MAX))), TAILLE_MAX, PLAFONDS));
        assertEquals("JSON illisible", refus.getMessage());
    }

    /** INV-18-S2 : les composants imbriqués sont comptés pendant la pré-lecture. */
    @Test
    void inv18S2ComposantsImbriquesComptesPendantLaLecture() {
        String imbriques = composant("parent", ", \"components\": [" + composant("enfant-1", "") + "," + composant("enfant-2", "")
                + "," + composant("enfant-3", "") + "]");

        PlafondDepasse refus = assertThrows(PlafondDepasse.class,
                () -> CycloneDxParser.parse(octets(bomTronquee(imbriques)), TAILLE_MAX, PLAFONDS));
        assertEquals(MOTIF_PLAFOND_COMPOSANTS, refus.getMessage());
    }

    /**
     * INV-18-S2, INV-18-S5 : la pré-lecture compte le même ensemble que la lecture de l'arbre ; un document imbriqué au
     * plafond est lu, le composant de la métadonnée n'est pas compté.
     */
    @Test
    void inv18S5ImbriquesAuPlafondLus() {
        String metadonnee = "\"metadata\": {\"component\": " + composant("application", ", \"components\": ["
                + composant("module", "") + "]") + "}, ";
        String document = "{\"bomFormat\": \"CycloneDX\", \"specVersion\": \"1.6\", " + metadonnee + "\"components\": ["
                + composant("parent", ", \"components\": [" + composant("enfant", "") + ", {\"name\": \"sans-purl\"}]") + "]}";

        ParsedInventory inventaire = CycloneDxParser.parse(octets(document), TAILLE_MAX, PLAFONDS);
        assertEquals(2, inventaire.components().size());
        assertEquals(1, inventaire.ignoredCount());
    }

    /** INV-18-S3 : un package.json au-delà du plafond est refusé avant la fin du document. */
    @Test
    void inv18S3ManifesteAuDelaDuPlafondRefuseSansLectureComplete() {
        String dependances = IntStream.rangeClosed(1, COMPOSANTS_MAX + 1).mapToObj(rang -> "\"paquet-" + rang + "\": \"1.0.0\"")
                .collect(Collectors.joining(","));

        PlafondDepasse refus = assertThrows(PlafondDepasse.class, () -> ManifestParser.parse("package.json",
                octets("{\"dependencies\": {" + dependances + FIN_ILLISIBLE), PLAFONDS));
        assertEquals(MOTIF_PLAFOND_COMPOSANTS, refus.getMessage());
    }

    @Test
    void plafondsStrictementPositifs() {
        assertThrows(IllegalArgumentException.class, () -> new PlafondsLecture(0, PROFONDEUR_MAX));
        assertThrows(IllegalArgumentException.class, () -> new PlafondsLecture(COMPOSANTS_MAX, 0));
    }
}
