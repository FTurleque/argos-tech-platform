package io.argos.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.Connection;
import java.util.Set;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaCall;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchRule;
import org.junit.jupiter.api.Test;

import io.argos.architecture.exemples.PreparationDirecte;

/**
 * ARCH-0053 (arc42 §8.7) : seul le noyau commun écrit le squelette JDBC. Aucune classe hors de {@code io.argos.commun}
 * ne prépare d'instruction ni d'appel SQL sur une connexion.
 */
class AccesJdbcCommunTest {

    private static final Set<String> PREPARATIONS = Set.of("prepareStatement", "prepareCall");

    static ArchRule regle() {
        return noClasses().that().resideOutsideOfPackage("io.argos.commun..")
                .should().callMethodWhere(DescribedPredicate.describe("préparent une instruction sur une connexion",
                        (JavaCall<?> appel) -> appel.getTargetOwner().isAssignableTo(Connection.class)
                                && PREPARATIONS.contains(appel.getName())))
                .because("ARCH-0053 : le squelette JDBC et la traduction de SQLException sont dans io.argos.commun.Jdbc");
    }

    @Test
    void aucuneClasseHorsDuNoyauNePrepareDInstruction() {
        JavaClasses production = new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages("io.argos");
        regle().check(production);
    }

    /** La règle refuse une instruction préparée et un appel préparé hors du noyau. */
    @Test
    void laRegleRefuseUnePreparationHorsDuNoyau() {
        JavaClasses exemple = new ClassFileImporter().importClasses(PreparationDirecte.class);
        AssertionError refus = assertThrows(AssertionError.class, () -> regle().check(exemple));
        PREPARATIONS.forEach(preparation -> assertTrue(refus.getMessage().contains(preparation), preparation));
    }
}
