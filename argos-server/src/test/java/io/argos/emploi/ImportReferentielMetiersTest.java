package io.argos.emploi;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import jakarta.inject.Inject;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.argos.testsupport.JournalCapture;
import io.argos.testsupport.Substitution;
import io.argos.testsupport.TestDb;
import io.quarkus.test.junit.QuarkusTest;

/**
 * Import du référentiel des métiers au démarrage (EMP-02) : le fichier de l'exploitant et sa version sont réglés par
 * configuration ; un fichier de version déjà importée n'est pas relu, un fichier illisible laisse la copie en place.
 */
@QuarkusTest
class ImportReferentielMetiersTest {

    private static final Path FICHIER = Path.of("src/test/resources/fixtures/emploi/rome-test.csv");

    @Inject
    TestDb baseDeTest;

    @Inject
    ImportReferentielMetiers importation;

    @Inject
    ReferentielMetiers referentiel;

    private final List<Substitution> substitutions = new ArrayList<>();

    @BeforeEach
    void preparer() {
        baseDeTest.reset();
    }

    @AfterEach
    void rendre() {
        substitutions.forEach(Substitution::close);
        substitutions.clear();
    }

    private void regler(String fichier, String version) {
        substitutions.forEach(Substitution::close);
        substitutions.clear();
        substitutions.add(Substitution.remplacer(importation, "fichier", Optional.ofNullable(fichier)));
        substitutions.add(Substitution.remplacer(importation, "version", Optional.ofNullable(version)));
    }

    /** Sans fichier ou sans version réglés, rien n'est lu ni écrit. */
    @Test
    void sansConfigurationRienNEstImporte() {
        regler(null, null);
        assertEquals(ImportReferentielMetiers.Resultat.NON_CONFIGURE, importation.importerSiNouveau());
        regler(FICHIER.toString(), null);
        assertEquals(ImportReferentielMetiers.Resultat.NON_CONFIGURE, importation.importerSiNouveau());
        regler(null, "2026-12");
        assertEquals(ImportReferentielMetiers.Resultat.NON_CONFIGURE, importation.importerSiNouveau());

        assertEquals(Optional.empty(), referentiel.versionImportee());
    }

    /** Un fichier de version nouvelle est importé ; la même version n'est pas relue ; une version nouvelle remplace la copie. */
    @Test
    void uneVersionNouvelleEstImporteeUneSeuleFois() {
        regler(FICHIER.toString(), "2026-12");

        assertEquals(ImportReferentielMetiers.Resultat.IMPORTE, importation.importerSiNouveau());
        assertEquals(Optional.of("2026-12"), referentiel.versionImportee());
        assertTrue(referentiel.connu("M1805"));

        baseDeTest.exec("DELETE FROM rome_appellation WHERE code_rome = 'D1102'");
        assertEquals(ImportReferentielMetiers.Resultat.A_JOUR, importation.importerSiNouveau());
        assertEquals(0, baseDeTest.count("SELECT count(*) FROM rome_appellation WHERE code_rome = 'D1102'"));

        regler(FICHIER.toString(), "2027-03");
        assertEquals(ImportReferentielMetiers.Resultat.IMPORTE, importation.importerSiNouveau());
        assertEquals(Optional.of("2027-03"), referentiel.versionImportee());
        assertEquals(1, baseDeTest.count("SELECT count(*) FROM rome_appellation WHERE code_rome = 'D1102'"));
    }

    /** Un fichier absent ou sans l'en-tête attendu échoue sans toucher la copie en place ni écrire le fichier dans le journal. */
    @Test
    void unFichierIllisibleLaisseLaCopieEnPlace(@org.junit.jupiter.api.io.TempDir Path dossier) throws IOException {
        regler(FICHIER.toString(), "2026-12");
        importation.importerSiNouveau();
        Path sansEntete = Files.writeString(dossier.resolve("sans-entete.csv"), "M1805;Intitulé\n", StandardCharsets.UTF_8);

        try (JournalCapture journal = JournalCapture.demarrer()) {
            regler(sansEntete.toString(), "2027-03");
            assertEquals(ImportReferentielMetiers.Resultat.ECHEC, importation.importerSiNouveau());
            regler(dossier.resolve("absent.csv").toString(), "2027-03");
            assertEquals(ImportReferentielMetiers.Resultat.ECHEC, importation.importerSiNouveau());

            assertTrue(journal.contient("référentiel des métiers"), journal.texte());
            assertFalse(journal.contient(dossier.toString()), "le chemin du fichier n'est pas journalisé : " + journal.texte());
        }
        assertEquals(Optional.of("2026-12"), referentiel.versionImportee());
        assertTrue(referentiel.connu("M1805"));
    }
}
