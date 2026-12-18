package io.argos.emploi;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;

import jakarta.inject.Inject;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.argos.commun.Page;
import io.argos.commun.Pagination;
import io.argos.testsupport.TestDb;
import io.quarkus.test.junit.QuarkusTest;

/**
 * Référentiel des métiers (EMP-02) : import versionné d'une copie du ROME, recherche par intitulé ou appellation sans tenir
 * compte de la casse ni des accents.
 */
@QuarkusTest
class ReferentielMetiersTest {

    private static final String RESSOURCE = "fixtures/emploi/rome-test.csv";

    @Inject
    TestDb baseDeTest;

    @Inject
    ReferentielMetiers referentiel;

    @BeforeEach
    void preparer() throws IOException {
        baseDeTest.reset();
        try (InputStream csv = getClass().getClassLoader().getResourceAsStream(RESSOURCE)) {
            referentiel.importer(csv, "test-1");
        }
    }

    private static InputStream texte(String contenu) {
        return new ByteArrayInputStream(contenu.getBytes(StandardCharsets.UTF_8));
    }

    private List<ReferentielMetiers.Metier> chercher(String texte) {
        return referentiel.chercher(texte, Pagination.PREMIERE).items();
    }

    /** EMP-02-S1 : « développeur Java » désigne le métier ROME, avec son code, son intitulé et l'appellation trouvée. */
    @Test
    void emp02S1RechercheParAppellation() {
        List<ReferentielMetiers.Metier> trouves = chercher("développeur Java");

        assertEquals(List.of(new ReferentielMetiers.Metier("M1805", "Études et développement informatique",
                "Développeur / Développeuse Java")), trouves);
    }

    /** Des espaces multiples ou une tabulation séparent les mots, sans mot vide : le résultat est celui d'un seul espace. */
    @Test
    void desBlancsMultiplesSeparentLesMotsSansMotifVide() {
        assertEquals(chercher("développeur Java"), chercher("  développeur   \tJava "));
    }

    @Test
    void rechercheParIntituleSansAppellation() {
        assertEquals(List.of(new ReferentielMetiers.Metier("D1102", "Boulangerie - viennoiserie", null)),
                chercher("boulangerie"));
    }

    @Test
    void rechercheSansCasseNiAccent() {
        assertEquals(List.of("D1104"), chercher("PATISSERIE").stream().map(ReferentielMetiers.Metier::codeRome).toList());
        assertEquals(List.of("M1805"), chercher("etudes").stream().map(ReferentielMetiers.Metier::codeRome).toList());
    }

    /** Un métier n'est rendu qu'une fois, même si plusieurs de ses appellations correspondent. */
    @Test
    void unMetierEstRenduUneSeuleFois() {
        List<ReferentielMetiers.Metier> trouves = chercher("developpeur");

        assertEquals(1, trouves.size());
        assertEquals("M1805", trouves.get(0).codeRome());
    }

    @Test
    void laPaginationDonneLeTotalEtTermineLeTriParLeCode() {
        Page<ReferentielMetiers.Metier> premiere = referentiel.chercher("ie", new Pagination(0, 2));
        Page<ReferentielMetiers.Metier> seconde = referentiel.chercher("ie", new Pagination(1, 2));

        assertEquals(3, premiere.total());
        assertEquals(2, premiere.items().size());
        assertEquals(1, seconde.items().size());
        assertEquals(List.of("D1102", "D1104", "M1805"), java.util.stream.Stream.concat(premiere.items().stream(),
                seconde.items().stream()).map(ReferentielMetiers.Metier::codeRome).toList());
    }

    /** Les caractères joker de SQL sont cherchés tels quels. */
    @Test
    void lesJokersDeLaRechercheSontNeutralises() {
        assertEquals(List.of(), chercher("%%"));
        assertEquals(List.of(), chercher("d_"));
    }

    @Test
    void unTexteTropCourtOuTropLongEstRefuse() {
        assertThrows(IllegalArgumentException.class, () -> referentiel.chercher("j", Pagination.PREMIERE));
        assertThrows(IllegalArgumentException.class, () -> referentiel.chercher("  ", Pagination.PREMIERE));
        assertThrows(IllegalArgumentException.class,
                () -> referentiel.chercher("x".repeat(ReferentielMetiers.TEXTE_MAX + 1), Pagination.PREMIERE));
    }

    /** Un texte fait de signes combinants seuls se normalise en rien : il est refusé, il ne retient pas tout le référentiel. */
    @Test
    void unTexteSansLettreApresNormalisationEstRefuse() {
        assertThrows(IllegalArgumentException.class, () -> referentiel.chercher("́́", Pagination.PREMIERE));
    }

    /** EMP-02-S2 : une lettre suivie d'un accent détaché compte pour un seul caractère une fois sans accents : refusée. */
    @Test
    void emp02S2UneLettreSuivieDUnAccentDetacheEstRefusee() {
        assertThrows(IllegalArgumentException.class, () -> referentiel.chercher("e\u0301", Pagination.PREMIERE));
    }

    /** Un caractère de contrôle n'est pas transmis à la base, qui rejette le NUL : le texte est refusé comme un texte trop long. */
    @Test
    void unCaractereDeControleEstRefuse() {
        assertThrows(IllegalArgumentException.class, () -> referentiel.chercher("\u0000\u0000", Pagination.PREMIERE));
        assertThrows(IllegalArgumentException.class, () -> referentiel.chercher("java\u0007dev", Pagination.PREMIERE));
    }

    @Test
    void unMetierConnuLeResteSeulementDansLeReferentiel() {
        assertTrue(referentiel.connu("M1805"));
        assertFalse(referentiel.connu("Z9999"));
        assertFalse(referentiel.connu(null));
        assertEquals(Optional.of("Études et développement informatique"), referentiel.intitule("M1805"));
        assertEquals(Optional.empty(), referentiel.intitule("Z9999"));
    }

    /** Un import remplace toute la copie et garde la version importée. */
    @Test
    void unImportRemplaceLaCopieEtGardeLaVersion() {
        assertEquals(Optional.of("test-1"), referentiel.versionImportee());

        ReferentielMetiers.BilanImport bilan = referentiel.importer(texte("""
                code_rome;intitule;appellation
                K2204;Nettoyage de locaux;Agent / Agente d'entretien
                """), "test-2");

        assertEquals(new ReferentielMetiers.BilanImport("test-2", 1, 1, 0), bilan);
        assertEquals(Optional.of("test-2"), referentiel.versionImportee());
        assertFalse(referentiel.connu("M1805"));
        assertTrue(referentiel.connu("K2204"));
    }

    @Test
    void lesLignesIllisiblesSontEcarteesSansBloquerLesAutres() {
        ReferentielMetiers.BilanImport bilan = referentiel.importer(texte("""
                code_rome;intitule;appellation
                k2204;Code en minuscules;
                K22;Code trop court;
                K2205;;Sans intitulé
                K2206;Intitulé seul
                K2207;Intitulé;Appellation;en trop
                K2208;Bon métier;Bonne appellation
                """), "test-3");

        assertEquals(new ReferentielMetiers.BilanImport("test-3", 1, 1, 5), bilan);
        assertTrue(referentiel.connu("K2208"));
    }

    /** Un fichier sans l'en-tête attendu est refusé en entier : la copie en place n'est pas touchée. */
    @Test
    void unFichierSansEnTeteEstRefuseEtLaCopieResteEnPlace() {
        assertThrows(IllegalArgumentException.class, () -> referentiel.importer(texte("M1805;Intitulé;Appellation\n"), "test-4"));
        assertThrows(IllegalArgumentException.class, () -> referentiel.importer(texte(""), "test-4"));
        assertThrows(IllegalArgumentException.class, () -> referentiel.importer(texte("code_rome;intitule;appellation\n"), " "));

        assertEquals(Optional.of("test-1"), referentiel.versionImportee());
        assertTrue(referentiel.connu("M1805"));
    }

    /** Un fichier qui ne contient aucun métier lisible n'efface pas la copie. */
    @Test
    void unFichierSansAucunMetierLisibleNEffacePasLaCopie() {
        assertThrows(IllegalArgumentException.class,
                () -> referentiel.importer(texte("code_rome;intitule;appellation\nx;y;z\n"), "test-5"));

        assertTrue(referentiel.connu("M1805"));
        assertEquals(Optional.of("test-1"), referentiel.versionImportee());
    }

    /** Un fichier trop volumineux est refusé : la lecture est bornée. */
    @Test
    void unFichierTropVolumineuxEstRefuse() {
        StringBuilder enorme = new StringBuilder("code_rome;intitule;appellation\n");
        String ligne = "K2204;Nettoyage de locaux;Agent d'entretien\n";
        for (int index = 0; index <= ReferentielMetiers.LIGNES_MAX; index++) {
            enorme.append(ligne);
        }

        assertThrows(IllegalArgumentException.class, () -> referentiel.importer(texte(enorme.toString()), "test-6"));

        assertEquals(Optional.of("test-1"), referentiel.versionImportee());
    }
}
