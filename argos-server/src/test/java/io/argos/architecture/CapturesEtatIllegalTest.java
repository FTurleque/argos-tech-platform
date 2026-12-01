package io.argos.architecture;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Map;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.domain.JavaCodeUnit;
import com.tngtech.archunit.core.domain.TryCatchBlock;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.Test;

import io.argos.architecture.exemples.CaptureEtatIllegal;

/**
 * Règle de capture d'arc42 §8.5 : la panne d'accès aux données se reconnaît à {@code ErreurBase} ; une
 * {@link IllegalStateException} est une erreur imprévue. Aucune classe de {@code io.argos} ne la capture, hors de la
 * liste fermée ci-dessous.
 */
class CapturesEtatIllegalTest {

    /** Captures admises, par méthode, avec leur raison : une API tierce lève ce type pour un cas prévu. */
    private static final Map<String, String> ADMISES = Map.of("io.argos.ingestion.web.LecteurFlux.lire",
            "Rome lève IllegalStateException pour un document qui n'est pas un flux lisible : refus FLUX_INVALIDE");

    /** Méthodes de {@code classes} qui capturent {@link IllegalStateException}, hors liste fermée. */
    private static List<String> captures(JavaClasses classes) {
        return classes.stream()
                .flatMap(classe -> classe.getCodeUnits().stream())
                .filter(unite -> unite.getTryCatchBlocks().stream().anyMatch(CapturesEtatIllegalTest::captureEtatIllegal))
                .map(CapturesEtatIllegalTest::nom)
                .filter(nom -> !ADMISES.containsKey(nom))
                .sorted()
                .toList();
    }

    private static boolean captureEtatIllegal(TryCatchBlock bloc) {
        return bloc.getCaughtThrowables().stream().anyMatch(type -> type.isEquivalentTo(IllegalStateException.class));
    }

    private static String nom(JavaCodeUnit unite) {
        return unite.getOwner().getName() + "." + unite.getName();
    }

    @Test
    void aucuneClasseDuServeurNeCaptureUnEtatIllegal() {
        JavaClasses production = new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages("io.argos");
        assertEquals(List.of(), captures(production));
    }

    /** La règle détecte une capture directe et une capture écrite dans une lambda. */
    @Test
    void laRegleDetecteUneCaptureDirecteEtDansUneLambda() {
        String exemple = CaptureEtatIllegal.class.getName();
        assertEquals(List.of(exemple + ".dansUneLambda", exemple + ".directe"),
                captures(new ClassFileImporter().importClasses(CaptureEtatIllegal.class)));
    }
}
