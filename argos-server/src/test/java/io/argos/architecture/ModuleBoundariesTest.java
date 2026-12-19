package io.argos.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.core.domain.JavaCall.Predicates.target;
import static com.tngtech.archunit.core.domain.properties.HasOwner.Predicates.With.owner;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchRule;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClass;

import io.argos.architecture.exemples.ClasseHorsModule;
import io.argos.architecture.exemples.api.ApiAppelantLaRegleDeRapprochement;
import io.argos.architecture.exemples.noyau.NoyauDependantDUnModule;
import io.argos.architecture.exemples.transverse.TransverseLisantUneLigne;
import io.argos.impact.MatchRules;

/**
 * Frontières du monolithe modulaire (ARCH-0053, arc42 §5, dossier v2.4 §B.5).
 *
 * <p>La table {@link #ALLOWED} est la liste fermée des modules : toute classe de {@code io.argos} réside dans
 * un paquet de premier niveau qui y figure, et chaque module ne peut dépendre que des modules listés pour lui.
 * Elle n'autorise que des dépendances que le code utilise, en Java ou par une vue lue en SQL. Toute nouvelle
 * dépendance entre modules, ou tout nouveau module, doit d'abord être ajouté à cette table, puis à arc42 §5 : le test
 * échoue sinon. Chaque module a un {@code package-info.java} dont la phrase « Dépendances autorisées » reprend la table
 * ({@link ConcordancePackageInfo}).
 *
 * <p>Les modules techniques transverses ({@link #TRANSVERSES}) ne dépendent d'aucun module métier et sont accessibles
 * à tous ; le noyau commun ({@code commun}, ARCH-0053) ne dépend en outre d'aucun autre module.
 */
class ModuleBoundariesTest {

    private static final String ROOT = "io.argos";
    private static final Path SOURCES = Path.of("src/main/java/io/argos");

    /** Module → modules dont il peut dépendre (paquets sous {@code io.argos}). */
    static final Map<String, Set<String>> ALLOWED = Map.ofEntries(
            Map.entry("workspace", Set.of()),
            // catalog demande à workspace le rôle d'un compte dans un espace (workspace.LectureMembres).
            Map.entry("catalog", Set.of("workspace")),
            // inventory -> workspace : lecture de la seule vue espace_nom_public, sans usage Java.
            Map.entry("inventory", Set.of("workspace", "catalog", "scm")),
            // signal.web demande le résumé IA d'une actualité par le contrat de la passerelle (encadrer-appels-ia).
            Map.entry("signal", Set.of("ingestion", "catalog", "aigateway")),
            Map.entry("vulnintel", Set.of("signal")),
            Map.entry("releaseradar", Set.of("catalog")),
            // regintel lit les archives JORF (ingestion.legi), reconnaît les demandes d'évolution GitHub et GitLab
            // (scm).
            Map.entry("regintel", Set.of("catalog", "aigateway", "ingestion", "scm")),
            // impact lit le référentiel des standards pour la dette de version et les annonces (radar-standards).
            Map.entry("impact", Set.of("signal", "releaseradar", "inventory", "aigateway", "catalog")),
            // alerting demande le résumé IA d'une alerte par le contrat de la passerelle (encadrer-appels-ia)
            // et rappelle les entrées en vigueur réglementaires (suivre-veille-reglementaire).
            Map.entry("alerting", Set.of("impact", "workspace", "aigateway", "regintel")),
            // entites lit les univers et les médias du catalogue, et interroge les sources externes d'ingestion
            // (suivre-des-entites-cinema, ADR-0045) ; il ne lit aucun abonnement hors des fonctions
            // SECURITY DEFINER de V43 (entités à collecter, comptes qui suivent). Il prend une place d'analyse de
            // signal.analyse.PlacesAnalyse pour lire un flux reçu (R-19) : une seule analyse de contenu web à la fois.
            Map.entry("entites", Set.of("catalog", "ingestion", "signal")),
            // emploi lit les territoires de France du catalogue et interroge l'API Marché du travail d'ingestion
            // (barometres-emploi, ARCH-0046) ; il ne lit aucun abonnement hors des fonctions SECURITY DEFINER de V51
            // (couples à collecter, nombre de comptes qui suivent).
            Map.entry("emploi", Set.of("catalog", "ingestion")),
            Map.entry("api", Set.of("workspace", "catalog", "inventory", "signal", "vulnintel", "releaseradar",
                    "regintel", "impact", "alerting", "projectintel", "audit", "entites", "emploi")),
            Map.entry("mcp", Set.of("workspace", "catalog", "inventory", "signal", "vulnintel", "releaseradar",
                    "regintel", "impact", "alerting", "audit")),
            Map.entry("projectintel", Set.of("inventory", "scm")),
            Map.entry("ingestion", Set.of()),
            Map.entry("scm", Set.of()),
            Map.entry("aigateway", Set.of("audit")),
            Map.entry("audit", Set.of()),
            // Mécanismes techniques transverses : corrélation des journaux, observation des tâches planifiées,
            // producteur de l'horloge commune, exécuteurs bornés possédés par des beans CDI.
            Map.entry("observabilite", Set.of()),
            Map.entry("horloge", Set.of()),
            Map.entry("execution", Set.of()),
            // Conservation bornée des données journalisées (DATA-0056) : contrat implémenté par chaque module, purge unique.
            Map.entry("conservation", Set.of()),
            // Noyau commun (ARCH-0053) : contexte RLS, transaction, JDBC, erreurs du domaine, appelant et limiteur.
            Map.entry("commun", Set.of()));

    /**
     * Modules techniques sans dépendance métier, dont tout module peut dépendre (arc42 §5, socle technique) ; ils
     * peuvent dépendre les uns des autres ({@code execution} propage la corrélation d'{@code observabilite}).
     */
    static final Set<String> TRANSVERSES = Set.of("observabilite", "horloge", "execution", "conservation", "commun");

    private static JavaClasses classes;

    @BeforeAll
    static void importer() {
        classes = new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages(ROOT);
    }

    /** Règle du module déclaré : aucune classe hors d'un module de la table, ni directement dans {@code io.argos}. */
    static ArchRule regleModuleDeclare() {
        String[] modules = ALLOWED.keySet().stream().map(module -> ROOT + "." + module + "..").toArray(String[]::new);
        return classes().that().resideInAPackage(ROOT + "..")
                .should().resideInAnyPackage(modules)
                .because("arc42 §5 : tout paquet de premier niveau de " + ROOT
                        + " est un module déclaré dans la table ALLOWED de ModuleBoundariesTest");
    }

    /** Règle NC-3 : le paquet du noyau ne dépend d'aucun paquet de {@code io.argos} hors de lui-même. */
    static ArchRule regleNoyauSansModule(String paquetNoyau) {
        return noClasses().that().resideInAPackage(paquetNoyau + "..")
                .should().dependOnClassesThat(DescribedPredicate.describe("classes d'un autre module de " + ROOT,
                        (JavaClass classe) -> classe.getPackageName().startsWith(ROOT + ".")
                                && !classe.getPackageName().startsWith(paquetNoyau)))
                .because("ARCH-0053 : le noyau commun ne dépend d'aucun module")
                .allowEmptyShould(true);
    }

    @Test
    void leNoyauCommunNeDependDAucunModule() {
        regleNoyauSansModule(ROOT + ".commun").check(classes);
    }

    /** La règle du noyau refuse une classe de noyau qui dépend d'un module. */
    @Test
    void laRegleDuNoyauRefuseUneDependanceVersUnModule() {
        JavaClasses exemple = new ClassFileImporter().importClasses(NoyauDependantDUnModule.class);
        assertThrows(AssertionError.class,
                () -> regleNoyauSansModule("io.argos.architecture.exemples.noyau").check(exemple));
    }

    /** Règle RM-1 : seul le noyau commun lit le JDBC ; les autres modules transverses n'en portent aucune notion. */
    static ArchRule regleTransversesSansJdbc(String... paquets) {
        return noClasses().that().resideInAnyPackage(paquets)
                .should().dependOnClassesThat().resideInAPackage("java.sql..")
                .because("arc42 §5.6 : un module transverse autre que commun ne lit pas de ligne SQL, la lecture d'une"
                        + " ligne revient au module qui possède la requête")
                .allowEmptyShould(true);
    }

    @Test
    void lesTransversesAutresQueCommunNeDependentPasDeJdbc() {
        String[] paquets = TRANSVERSES.stream().filter(module -> !module.equals("commun"))
                .map(module -> ROOT + "." + module + "..").toArray(String[]::new);
        regleTransversesSansJdbc(paquets).check(classes);
    }

    /** La règle RM-1 refuse une classe de module transverse qui lit une ligne SQL. */
    @Test
    void laRegleRm1RefuseUneLectureDeLigneDansUnTransverse() {
        JavaClasses exemple = new ClassFileImporter().importClasses(TransverseLisantUneLigne.class);
        assertThrows(AssertionError.class,
                () -> regleTransversesSansJdbc("io.argos.architecture.exemples.transverse..").check(exemple));
    }

    /**
     * Règle RM-2 : la couche {@code api} n'appelle aucune méthode de la règle de rapprochement {@link MatchRules} ; le type
     * {@link MatchRules.Level}, champ de vues, reste lisible.
     */
    static ArchRule regleApiSansRegleDeRapprochement(String paquetApi) {
        return noClasses().that().resideInAPackage(paquetApi + "..")
                .should().callMethodWhere(target(owner(JavaClass.Predicates.equivalentTo(MatchRules.class))))
                .because("arc42 §5.6 : la règle d'atteinte des versions vit dans impact, l'API n'en porte que la présentation")
                .allowEmptyShould(true);
    }

    @Test
    void lApiNAppellePasLaRegleDeRapprochement() {
        regleApiSansRegleDeRapprochement(ROOT + ".api").check(classes);
    }

    /** La règle RM-2 refuse une classe d'API qui appelle {@code MatchRules}. */
    @Test
    void laRegleRm2RefuseUnAppelDeLaRegleDeRapprochementDansApi() {
        JavaClasses exemple = new ClassFileImporter().importClasses(ApiAppelantLaRegleDeRapprochement.class);
        assertThrows(AssertionError.class,
                () -> regleApiSansRegleDeRapprochement("io.argos.architecture.exemples.api").check(exemple));
    }

    @Test
    void chaqueClasseResideDansUnModuleDeclare() {
        regleModuleDeclare().check(classes);
    }

    /** La règle du module déclaré refuse une classe d'un paquet de premier niveau absent de la table. */
    @Test
    void laRegleRefuseUnModuleNonDeclare() {
        JavaClasses exemple = new ClassFileImporter().importClasses(ClasseHorsModule.class);
        assertThrows(AssertionError.class, () -> regleModuleDeclare().check(exemple));
    }

    @TestFactory
    Stream<DynamicTest> chaqueModuleRespecteSesDependances() {
        return ALLOWED.keySet().stream().sorted().map(module -> DynamicTest.dynamicTest(module, () -> {
            String[] interdits = ALLOWED.keySet().stream()
                    .filter(autre -> !autre.equals(module))
                    .filter(autre -> !ALLOWED.get(module).contains(autre))
                    .filter(autre -> !TRANSVERSES.contains(autre))
                    .map(autre -> ROOT + "." + autre + "..")
                    .toArray(String[]::new);
            noClasses().that().resideInAPackage(ROOT + "." + module + "..")
                    .should().dependOnClassesThat().resideInAnyPackage(interdits)
                    .because("arc42 §5 : " + module + " ne peut dépendre que de " + ALLOWED.get(module))
                    .allowEmptyShould(true)
                    .check(classes);
        }));
    }

    /** La phrase « Dépendances autorisées » du {@code package-info.java} de chaque module reprend la table. */
    @TestFactory
    Stream<DynamicTest> chaquePackageInfoConcordeAvecLaTable() {
        ConcordancePackageInfo concordance = new ConcordancePackageInfo(ALLOWED, TRANSVERSES);
        return ALLOWED.keySet().stream().sorted().map(module -> DynamicTest.dynamicTest("package-info " + module, () -> {
            List<String> ecarts = concordance.ecarts(module, SOURCES);
            assertTrue(ecarts.isEmpty(), () -> String.join(System.lineSeparator(), ecarts));
        }));
    }

    /**
     * Seule la passerelle IA connaît le fournisseur de modèles (arc42 §5.5 règle 3, ADR-0004) : aucune
     * classe hors de {@code aigateway} ne dépend des adaptateurs Ollama et HEIMDALL ni du contrat du fournisseur ;
     * les modules appelants n'utilisent que {@code PasserelleIa}, {@code DemandeIa} et {@code ReponseIa}.
     */
    @Test
    void seuleLaPasserelleConnaitLeFournisseur() {
        noClasses().that().resideOutsideOfPackage(ROOT + ".aigateway..")
                .should().dependOnClassesThat(DescribedPredicate.describe("fournisseur de modèles",
                        (JavaClass classe) -> classe.getPackageName().startsWith(ROOT + ".aigateway.ollama")
                                || classe.getPackageName().startsWith(ROOT + ".aigateway.heimdall")
                                || classe.getName().startsWith(ROOT + ".aigateway.FournisseurModele")
                                || classe.getName().equals(ROOT + ".aigateway.QuotasIa")))
                .because("arc42 §5.5 : seule l'AI Gateway appelle le fournisseur et tient les quotas")
                .check(classes);
    }
}
