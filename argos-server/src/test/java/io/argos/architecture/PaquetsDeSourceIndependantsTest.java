package io.argos.architecture;

import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchRule;
import org.junit.jupiter.api.Test;

import io.argos.architecture.exemples.sources.emprunteuse.SourceEmprunteuse;
import io.argos.architecture.exemples.sources.preteuse.DebitPrete;

/**
 * Paquets de source indépendants (AUD-QUA-43, invariant RS-3 du changement {@code mutualiser-clients-sources-externes}) :
 * aucune classe d'un paquet {@code io.argos.ingestion.<source>} ne dépend d'une classe d'un autre paquet de source. Seule
 * la racine {@code io.argos.ingestion} est partagée (débit sortant, état, erreur, contrôle d'exploitation, appel borné,
 * adresse). Les arêtes sont internes au module {@code source-ingestion} : {@code ModuleBoundariesTest} ne les voit pas.
 */
class PaquetsDeSourceIndependantsTest {

    static ArchRule regle(String racine) {
        return slices().matching(racine + ".(*)..").namingSlices("source $1").should().notDependOnEachOther()
                .because("AUD-QUA-43 : ce que deux sources partagent vit à la racine de " + racine);
    }

    @Test
    void aucunPaquetDeSourceNeDependDUnAutre() {
        JavaClasses production = new ClassFileImporter().withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages("io.argos.ingestion");
        regle("io.argos.ingestion").check(production);
    }

    /** La règle refuse une source qui emprunte une classe d'une autre source. */
    @Test
    void laRegleRefuseUneSourceQuiEmprunteAUneAutre() {
        JavaClasses exemple = new ClassFileImporter().importClasses(SourceEmprunteuse.class, DebitPrete.class);
        assertThrows(AssertionError.class, () -> regle("io.argos.architecture.exemples.sources").check(exemple));
    }
}
