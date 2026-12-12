package io.argos.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ForkJoinPool;
import java.util.function.Supplier;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.syntax.elements.ClassesShould;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import io.argos.architecture.exemples.TravailSurPoolCommun;

/**
 * Tests indépendants du pool commun de la JVM (arc42 §8.11). Quarkus pose le chargeur de classes de l'application de test
 * sur les fils du pool commun présents à son démarrage ; un fil créé plus tard a le chargeur système et ne lit pas la
 * configuration de l'application. Un travail parallèle passe par {@code testsupport.EnParallele} ou par un exécuteur du
 * test. Les classes d'exemple des règles d'architecture sont exclues.
 */
class TestsSansPoolCommunTest {

    private static final String EXEMPLES = "io.argos.architecture.exemples..";

    static ArchRule regle() {
        return interdire(noClasses().that().resideOutsideOfPackage(EXEMPLES).should());
    }

    private static ArchRule interdire(ClassesShould classes) {
        return classes.callMethod(CompletableFuture.class, "supplyAsync", Supplier.class)
                .orShould().callMethod(CompletableFuture.class, "runAsync", Runnable.class)
                .orShould().callMethod(ForkJoinPool.class, "commonPool")
                .because("arc42 §8.11 : un fil du pool commun ne garantit pas la configuration de l'application de test");
    }

    @Test
    void aucunTestNEmploieLePoolCommun() {
        JavaClasses tests = new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.ONLY_INCLUDE_TESTS)
                .importPackages("io.argos");
        regle().check(tests);
    }

    /** La condition détecte chaque accès au pool commun ; la règle n'exclut que les classes d'exemple. */
    @ParameterizedTest
    @ValueSource(classes = {TravailSurPoolCommun.ValeurSansExecuteur.class, TravailSurPoolCommun.TacheSansExecuteur.class,
            TravailSurPoolCommun.PoolNomme.class})
    void laConditionRefuseLePoolCommunEtLaRegleExclutLesExemples(Class<?> classeDExemple) {
        JavaClasses exemple = new ClassFileImporter().importClasses(classeDExemple);
        ArchRule sansExclusion = interdire(noClasses().should());
        assertThrows(AssertionError.class, () -> sansExclusion.check(exemple));
        regle().allowEmptyShould(true).check(exemple);
    }
}
