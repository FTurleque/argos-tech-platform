package io.argos.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.InputStream;
import java.net.http.HttpResponse;
import java.util.List;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaAccess;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchRule;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import io.argos.architecture.exemples.CorpsHorsLectureBornee;
import io.argos.architecture.exemples.LectureSansEcheance;
import io.argos.architecture.exemples.LectureSansEcheanceParReference;
import io.argos.commun.http.LectureBornee;

/**
 * Lecture d'une réponse réseau sous échéance (EXP-30, ARCH-0053). {@code LectureBornee.octets} sans échéance, appelée ou
 * passée par référence, est réservée aux lectures locales, dont la liste est fermée ici : {@code LectureOsv} lit une
 * entrée d'une archive déjà copiée sur disque. Un corps ne se reçoit qu'en flux ({@code BodyHandlers.ofInputStream}),
 * les autres formes de {@code java.net.http} n'ayant ni taille ni échéance. Une lecture directe du flux
 * ({@code readAllBytes}) reste à la revue.
 */
class LectureSousEcheanceTest {

    private static final String LECTURE_LOCALE = "io.argos.ingestion.osv.LectureOsv";

    static ArchRule lectureSousEcheance() {
        return noClasses().that().doNotHaveFullyQualifiedName(LectureBornee.class.getName())
                .and().doNotHaveFullyQualifiedName(LECTURE_LOCALE)
                .should().accessTargetWhere(octetsSansEcheance())
                .because("EXP-30 : le corps d'une réponse réseau se lit sous le délai de sa source");
    }

    static ArchRule corpsEnFlux() {
        return noClasses().should().accessTargetWhere(corpsHorsFlux())
                .because("EXP-30 : seul un corps reçu en flux se lit sous une taille et une échéance");
    }

    private static DescribedPredicate<JavaAccess<?>> octetsSansEcheance() {
        String signature = LectureBornee.class.getName() + ".octets(" + InputStream.class.getName() + ", long)";
        return DescribedPredicate.describe("octets sans échéance", acces -> signature.equals(acces.getTarget().getFullName()));
    }

    private static DescribedPredicate<JavaAccess<?>> corpsHorsFlux() {
        return DescribedPredicate.describe("corps reçu autrement qu'en flux",
                acces -> acces.getTargetOwner().isEquivalentTo(HttpResponse.BodyHandlers.class)
                        && !"ofInputStream".equals(acces.getTarget().getName()));
    }

    @Test
    void chaqueCorpsRecuSeLitEnFluxSousUneEcheance() {
        JavaClasses classes = new ClassFileImporter().withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages("io.argos");
        lectureSousEcheance().check(classes);
        corpsEnFlux().check(classes);
    }

    /** La règle refuse une lecture sans échéance écrite ailleurs, appelée ou passée par référence. */
    @ParameterizedTest
    @ValueSource(classes = {LectureSansEcheance.class, LectureSansEcheanceParReference.class})
    void laRegleRefuseUneLectureSansEcheance(Class<?> fautive) {
        JavaClasses exemple = new ClassFileImporter().importClasses(List.of(fautive));
        assertThrows(AssertionError.class, () -> lectureSousEcheance().check(exemple));
    }

    @Test
    void laRegleRefuseUnCorpsRecuAutrementQuEnFlux() {
        JavaClasses exemple = new ClassFileImporter().importClasses(CorpsHorsLectureBornee.class);
        assertThrows(AssertionError.class, () -> corpsEnFlux().check(exemple));
    }
}
