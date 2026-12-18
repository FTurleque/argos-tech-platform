package io.argos.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Set;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.domain.JavaMethodCall;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchRule;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import io.argos.architecture.exemples.AppelantDEtatDUnAbonnement;

/**
 * Abonnements de veille sans accès aux autorisations (ABO-05, invariant INV-D7, arc42 §5.5 règle 6) :
 * la gestion des abonnements ({@code io.argos.workspace.subscription}) ne dépend d'aucune classe de
 * rôle, d'appartenance ou de sécurité, ni du reste du module {@code workspace} où ces notions
 * peuvent vivre.
 */
class SubscriptionIsolationTest {

    private static final String PAQUET_ABONNEMENTS = "io.argos.workspace.subscription";
    private static final String SUBSCRIPTION = PAQUET_ABONNEMENTS + "..";

    private static JavaClasses classes;

    @BeforeAll
    static void importer() {
        classes = new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages("io.argos");
    }

    @Test
    void abonnementsNeDependentQueDeLeurPaquetEtDuSocleTechnique() {
        classes().that().resideInAPackage(SUBSCRIPTION)
                .should().onlyDependOnClassesThat().resideInAnyPackage(SUBSCRIPTION, "io.argos.commun", "java..", "javax.sql..",
                        "jakarta.enterprise..", "jakarta.inject..", "jakarta.transaction..", "com.fasterxml.jackson..")
                .because("INV-D7 : la gestion des abonnements ne lit ni n'écrit aucune donnée d'autorisation")
                .check(classes);
    }

    @Test
    void aucuneNotionDeRoleOuDeSecuriteDansLesAbonnements() {
        noClasses().that().resideInAPackage(SUBSCRIPTION)
                .should().dependOnClassesThat().haveSimpleNameContaining("Role")
                .orShould().dependOnClassesThat().haveSimpleNameContaining("Membership")
                .orShould().dependOnClassesThat().haveSimpleNameContaining("Permission")
                .orShould().dependOnClassesThat().haveSimpleNameContaining("Caller")
                .orShould().dependOnClassesThat().resideInAnyPackage("io.quarkus.security..", "jakarta.annotation.security..",
                        "org.eclipse.microprofile.jwt..", "io.argos.api..")
                .because("ABO-05 : un abonnement n'accorde aucun droit ; l'autorisation dépend des seuls rôles")
                .check(classes);
    }

    /**
     * ABO-07, ABO-08 (changement {@code automatiser-chaine-veille}) : seule la couche {@code API & Security},
     * qui contrôle le propriétaire et le rôle d'administrateur, suspend, réactive ou supprime un abonnement ;
     * {@code alerting} et la veille ne font que lire les abonnements actifs. La règle vise les méthodes
     * {@code suspend}, {@code reactivate} et {@code delete} de toute classe du paquet des abonnements, quelle que
     * soit la classe qui les porte.
     */
    static ArchRule regleDesChangementsDEtat() {
        return noClasses().that().resideOutsideOfPackages("io.argos.api..", SUBSCRIPTION)
                .should().callMethodWhere(appelDeChangementDEtat())
                .because("ABO-07, ABO-08 : l'état et la suppression d'un abonnement relèvent de son propriétaire ou "
                        + "d'un administrateur, contrôlés par l'API");
    }

    private static DescribedPredicate<JavaMethodCall> appelDeChangementDEtat() {
        return DescribedPredicate.describe(
                "suspend, reactivate ou delete d'une classe de io.argos.workspace.subscription",
                (JavaMethodCall appel) -> appel.getTargetOwner().getPackageName().equals(PAQUET_ABONNEMENTS)
                        && Set.of("suspend", "reactivate", "delete").contains(appel.getName()));
    }

    @Test
    void seuleLApiChangeLEtatOuSupprimeUnAbonnement() {
        regleDesChangementsDEtat().check(classes);
    }

    /** Le prédicat de la règle reconnaît aussi les méthodes d'état portées par une classe extraite du service. */
    @Test
    void laRegleVisePareillementLesClassesDuPaquet() {
        JavaClasses paquet = new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages(PAQUET_ABONNEMENTS);
        assertThrows(AssertionError.class, () -> noClasses().that().haveSimpleName("SubscriptionService")
                .should().callMethodWhere(DescribedPredicate.and(appelDeChangementDEtat(),
                        DescribedPredicate.describe("portée par EtatAbonnements",
                                (JavaMethodCall appel) -> appel.getTargetOwner().getSimpleName().equals("EtatAbonnements"))))
                .check(paquet));
    }

    /** La règle refuse une classe hors de l'API qui suspend un abonnement. */
    @Test
    void laRegleRefuseUnAppelDEtatHorsDeLApi() {
        JavaClasses exemple = new ClassFileImporter().importClasses(AppelantDEtatDUnAbonnement.class);
        assertThrows(AssertionError.class, () -> regleDesChangementsDEtat().check(exemple));
    }
}
