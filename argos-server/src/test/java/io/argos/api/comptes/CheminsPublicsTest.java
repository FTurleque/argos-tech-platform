package io.argos.api.comptes;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.containsStringIgnoringCase;
import static org.hamcrest.Matchers.emptyOrNullString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;

import org.eclipse.microprofile.config.Config;
import org.eclipse.microprofile.config.ConfigProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import io.quarkus.test.junit.QuarkusTest;

/**
 * ACC-12 : chemins publics de la politique d'accès HTTP. Les ressources statiques de l'IHM se chargent sans session
 * (la page doit s'afficher pour ouvrir la session OIDC) ; toute autre route, API et routes techniques comprises,
 * reste refusée comme non authentifiée. Les ressources statiques de test sont dans
 * {@code src/test/resources/META-INF/resources} : l'IHM n'est copiée qu'à la construction de l'image.
 */
@QuarkusTest
class CheminsPublicsTest {

    private static final String PREFIXE_PERMISSIONS = "quarkus.http.auth.permission.";

    private static final String CLE_CHEMINS_PUBLICS = PREFIXE_PERMISSIONS + "public.paths";

    private static final String PREFIXE_REGLE_GENERALE = PREFIXE_PERMISSIONS + "authentifie.";

    private static final String CLE_INTERFACE_DE_GESTION = "quarkus.management.enabled";

    /** Fin des clés {@code quarkus.config.locations} et {@code smallrye.config.locations}. */
    private static final String CLE_EMPLACEMENTS_DE_CONFIGURATION = "config.locations";

    /** Ressources livrées avec le serveur, dont tout fichier {@code .properties} peut porter de la configuration. */
    private static final Path RESSOURCES_DE_PRODUCTION = Path.of("src", "main", "resources");

    private static final Path CONFIGURATION_COMMUNE = RESSOURCES_DE_PRODUCTION.resolve("application.properties");

    /**
     * Liste fermée des chemins publics : l'identité du serveur, sa vivacité, sa disponibilité (la santé détaillée est
     * réservée à l'administrateur plateforme, EXP-19) et les ressources statiques de l'IHM.
     */
    private static final Set<String> CHEMINS_PUBLICS_ADMIS = Set.of(
            "/api/v1/system/info", "/q/health/live", "/q/health/ready",
            "/", "/index.html", "/theme-initial.js", "/assets/*", "/licences-polices.txt");

    /** Fichiers que le build de l'IHM recopie tels quels à la racine du portail. */
    private static final Path FICHIERS_PUBLICS_DE_L_IHM = Path.of("..", "argos-ui", "public");

    /** ACC-12-S1 : la page, son script de thème, une ressource de build et l'avis de licence des polices. */
    @ParameterizedTest
    @ValueSource(strings = {"/", "/index.html", "/theme-initial.js", "/assets/test.js", "/licences-polices.txt"})
    void ressourcesDeLIhmSansSession(String chemin) {
        given().when().get(chemin)
                .then().statusCode(200)
                .body(containsStringIgnoringCase("test"));
    }

    /**
     * ACC-12-S1 : aucun fichier de {@code argos-ui/public} n'exige de session. Un fichier absent des ressources de
     * test répond 404 s'il est public, 401 sinon.
     */
    @Test
    void fichiersPublicsDeLIhmSansSession() throws IOException {
        List<String> chemins;
        try (Stream<Path> fichiers = Files.walk(FICHIERS_PUBLICS_DE_L_IHM)) {
            chemins = fichiers.filter(Files::isRegularFile)
                    .map(fichier -> "/" + FICHIERS_PUBLICS_DE_L_IHM.relativize(fichier).toString().replace('\\', '/'))
                    .toList();
        }
        assertFalse(chemins.isEmpty(), "l'IHM a des fichiers publics");
        for (String chemin : chemins) {
            int statut = given().when().get(chemin).statusCode();
            assertTrue(statut == 200 || statut == 404, "fichier public de l'IHM refusé (" + statut + ") : " + chemin);
        }
    }

    /** ACC-12-S1 : la page d'accueil ne porte aucune donnée de veille, d'espace ni d'utilisateur. */
    @Test
    void pageDAccueilSansDonneeDeVeille() {
        String corps = given().when().get("/").then().statusCode(200).extract().asString();
        for (String donnee : List.of("espace", "projet", "alerte", "@")) {
            assertFalse(corps.toLowerCase().contains(donnee), "la page publique ne doit pas contenir « " + donnee + " »");
        }
    }

    /** ACC-12-S2 : API, routes techniques et chemins inconnus, hors identité et santé : refus sans corps. */
    @ParameterizedTest
    @ValueSource(strings = {"/api/v1/moi", "/api/v1/espaces", "/api/v1/recherche", "/api/v1/me/veille",
            "/api/v1/ops/sources", "/api/v1/system", "/api/v1/system/info/autre", "/q/openapi", "/q/metrics",
            "/q/health", "/q/health/group/exploitation", "/q/health/started",
            "/assets/../api/v1/moi", "/api/v1/../v1/espaces", "/route-inconnue", "/autre/route-inconnue"})
    void routesProtegeesRefuseesSansSession(String chemin) {
        given().when().get(chemin)
                .then().statusCode(401)
                .body(emptyOrNullString());
    }

    /**
     * Invariant I-2 : les chemins de la permission {@code public} sont exactement ceux de la liste fermée. Tout chemin
     * ou joker en plus, sous quelque préfixe que ce soit, fait échouer ce test, comme tout chemin en moins.
     */
    @Test
    void cheminsPublicsLimitesALaListeFermee() {
        String configures = ConfigProvider.getConfig().getValue(CLE_CHEMINS_PUBLICS, String.class);
        List<String> chemins = Arrays.stream(configures.split(",")).map(String::trim).toList();
        assertEquals(CHEMINS_PUBLICS_ADMIS, Set.copyOf(chemins), "chemins publics hors de la liste fermée");
        assertEquals(chemins.size(), Set.copyOf(chemins).size(), "aucun chemin public en double");
    }

    /** Invariant I-2 : {@code public} est la seule permission de politique {@code permit}. */
    @Test
    void seuleLaPermissionPublicOuvreSansSession() {
        Config configuration = ConfigProvider.getConfig();
        Set<String> politiquesOuvertes = clesConfigurees(PREFIXE_PERMISSIONS)
                .filter(cle -> cle.endsWith(".policy"))
                .filter(cle -> configuration.getOptionalValue(cle, String.class).filter("permit"::equals).isPresent())
                .collect(Collectors.toSet());
        assertEquals(Set.of(PREFIXE_PERMISSIONS + "public.policy"), politiquesOuvertes,
                "permissions ouvertes sans session");
    }

    /**
     * Invariant I-2 : la permission {@code authentifie} couvre tout chemin, pour toute méthode, et exige une session.
     * Aucune autre clé (activation, méthodes, mécanisme) ne la complète.
     */
    @Test
    void toutAutreCheminExigeUneSession() {
        Config configuration = ConfigProvider.getConfig();
        Map<String, String> regle = clesConfigurees(PREFIXE_REGLE_GENERALE)
                .collect(Collectors.toMap(cle -> cle.substring(PREFIXE_REGLE_GENERALE.length()),
                        cle -> configuration.getValue(cle, String.class)));
        assertEquals(Map.of("paths", "/*", "policy", "authenticated"), regle, "règle d'authentification générale");
    }

    /**
     * Invariant I-2 : les permissions sont écrites en clair dans {@code application.properties}, sans préfixe
     * {@code %profil.}, sans expression et dans aucun autre fichier. Un profil ne peut donc pas les redéfinir, alors
     * que les autres tests ne voient que la configuration du profil de test.
     */
    @Test
    void aucunProfilNeSurchargeLesPermissions() throws IOException {
        Properties commune = lire(CONFIGURATION_COMMUNE);
        assertTrue(commune.containsKey(CLE_CHEMINS_PUBLICS), "les chemins publics sont dans la configuration lue");
        List<String> surcharges = new ArrayList<>(clesDesPermissions(commune)
                .filter(cle -> cle.startsWith("%") || commune.getProperty(cle).contains("${"))
                .toList());
        for (Path fichier : fichiersDeConfiguration()) {
            if (!fichier.equals(CONFIGURATION_COMMUNE)) {
                clesDesPermissions(lire(fichier)).forEach(cle -> surcharges.add(fichier.getFileName() + " : " + cle));
            }
        }
        assertEquals(List.of(), surcharges, "permissions surchargeables par profil");
    }

    /**
     * Invariant I-2 : aucun fichier de configuration livré n'active l'interface de gestion de Quarkus, sous aucun
     * profil. Activée, elle sert la santé et les métriques sur un autre port, soumis aux seules permissions
     * {@code quarkus.management.auth.permission.*} : les permissions de cette classe ne s'y appliquent pas. Seule la
     * valeur littérale {@code false} est admise, une expression pouvant valoir {@code true}.
     */
    @Test
    void interfaceDeGestionDesactivee() throws IOException {
        List<String> activations = reglagesLivres(CLE_INTERFACE_DE_GESTION).entrySet().stream()
                .filter(reglage -> !"false".equals(reglage.getValue().trim()))
                .map(Map.Entry::getKey)
                .toList();
        assertEquals(List.of(), activations, "interface de gestion activée");
    }

    /**
     * Invariant I-2 : la configuration livrée ne désigne aucun emplacement supplémentaire, dont les réglages
     * échapperaient aux contrôles de cette classe.
     */
    @Test
    void aucunEmplacementDeConfigurationSupplementaire() throws IOException {
        assertEquals(Set.of(), reglagesLivres(CLE_EMPLACEMENTS_DE_CONFIGURATION).keySet(),
                "emplacement de configuration non lu par cette classe");
    }

    /**
     * Réglages des fichiers livrés dont la clé finit ainsi, sous tout profil : {@code fichier : clé}, puis valeur.
     */
    private static Map<String, String> reglagesLivres(String finDeCle) throws IOException {
        Map<String, String> reglages = new TreeMap<>();
        for (Path fichier : fichiersDeConfiguration()) {
            Properties proprietes = lire(fichier);
            proprietes.stringPropertyNames().stream()
                    .filter(cle -> cle.endsWith(finDeCle))
                    .forEach(cle -> reglages.put(fichier.getFileName() + " : " + cle, proprietes.getProperty(cle)));
        }
        return reglages;
    }

    /** Clés de la configuration effective du test qui commencent par ce préfixe. */
    private static Stream<String> clesConfigurees(String prefixe) {
        return StreamSupport.stream(ConfigProvider.getConfig().getPropertyNames().spliterator(), false)
                .filter(cle -> cle.startsWith(prefixe));
    }

    private static Stream<String> clesDesPermissions(Properties proprietes) {
        return proprietes.stringPropertyNames().stream().filter(cle -> cle.contains(PREFIXE_PERMISSIONS));
    }

    /** application.properties, fichiers de profil, configuration MicroProfile et leurs variantes de profil. */
    private static List<Path> fichiersDeConfiguration() throws IOException {
        try (Stream<Path> fichiers = Files.walk(RESSOURCES_DE_PRODUCTION)) {
            return fichiers.filter(fichier -> fichier.toString().endsWith(".properties")).toList();
        }
    }

    private static Properties lire(Path fichier) throws IOException {
        Properties proprietes = new Properties();
        try (Reader lecteur = Files.newBufferedReader(fichier)) {
            proprietes.load(lecteur);
        }
        return proprietes;
    }
}
