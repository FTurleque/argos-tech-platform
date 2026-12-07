package io.argos.api.veille;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import jakarta.inject.Inject;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.argos.ingestion.SourceSynchronizer;
import io.argos.inventory.InventoryService;
import io.argos.inventory.ProjectDirectory;
import io.argos.testsupport.Api;
import io.argos.testsupport.Fixtures;
import io.argos.testsupport.PassageCorrelation;
import io.argos.testsupport.ReglementaireFixtures;
import io.argos.testsupport.StubServer;
import io.argos.testsupport.TestDb;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.path.json.JsonPath;

/**
 * Faits de la source rendus avec chaque élément de {@code GET /api/v1/me/veille} (PRF-11) : avis collectés par la source
 * OSV simulée et rapprochés par le moteur d'impact, fiche réglementaire validée.
 */
@QuarkusTest
@QuarkusTestResource(StubServer.class)
class VeilleFaitsTest {

    private static final String CORRIGE = "GHSA-FAITS-CORRIGE";
    private static final String SANS_CORRECTIF = "GHSA-FAITS-OUVERT";
    private static final String TEXTE = "JORFTEXT000097100011";
    private static final String DEUX_PAQUETS = "GHSA-FAITS-DEUX";
    private static final String VERSION_INCONNUE = "GHSA-FAITS-VERSION";

    @Inject
    TestDb baseDeTest;

    @Inject
    ReglementaireFixtures reg;

    @Inject
    ProjectDirectory projects;

    @Inject
    InventoryService inventories;

    @Inject
    SourceSynchronizer synchronizer;

    @Inject
    PassageCorrelation passageCorrelation;

    private static String purl(String nom) {
        return "pkg:maven/org.exemple/" + nom;
    }

    private static String avis(String identifiant, String nom, String corrigee, String details) {
        return Fixtures.osv(identifiant, "2026-11-10T00:00:00Z", "Maven", "org.exemple:" + nom, purl(nom), "0", corrigee)
                .replace("Avis de test.", details);
    }

    /** Avis qui touche d'abord le paquet d'un autre espace, puis un paquet du projet d'ines. */
    private static String avisSurDeuxPaquets() {
        return """
                {"id": "%s", "modified": "2026-11-10T00:00:00Z", "published": "2026-11-10T00:00:00Z",
                 "summary": "Deux paquets", "details": "Avis de test.", "affected": [%s, %s]}
                """.formatted(DEUX_PAQUETS, touche("ailleurs"), touche("corrige"));
    }

    private static String touche(String nom) {
        return """
                {"package": {"ecosystem": "Maven", "name": "org.exemple:%s", "purl": "%s"},
                 "ranges": [{"type": "ECOSYSTEM", "events": [{"introduced": "0"}, {"fixed": "1.3.0"}]}]}
                """.formatted(nom, purl(nom));
    }

    private UUID espace;

    @BeforeEach
    void preparer() {
        baseDeTest.reset();
        baseDeTest.exec("DELETE FROM workspace_preference_utilisateur WHERE compte_id = ?", Api.compte("ines"));
        espace = Api.nouvelEspace("ines", "Faits de la veille");
        UUID projet = projects.create(espace, "paie-app", null, null);
        inventories.importSbom(projet, Fixtures.cyclonedx("1.6", Instant.now().minus(2, ChronoUnit.DAYS).toString(),
                List.of(new String[] {"c", purl("corrige") + "@1.2.0"}, new String[] {"d", purl("ouvert") + "@1.2.0"},
                        new String[] {"f", purl("sansversion")}),
                List.of("c", "d", "f")).getBytes(StandardCharsets.UTF_8), "ci");
        UUID ailleurs = Api.nouvelEspace("marc", "Autre équipe");
        UUID projetAilleurs = projects.create(ailleurs, "autre-app", null, null);
        inventories.importSbom(projetAilleurs, Fixtures.cyclonedx("1.6", Instant.now().minus(2, ChronoUnit.DAYS).toString(),
                List.<String[]>of(new String[] {"e", purl("ailleurs") + "@1.2.0"}), List.of("e"))
                .getBytes(StandardCharsets.UTF_8), "ci");
        Fixtures.stubOsv(
                CORRIGE, "2026-11-10T00:00:00Z", avis(CORRIGE, "corrige", "1.3.0",
                        "### Impact\\n\\nUne **faille** `<script>` ici.\\n\\n<script>alert(1)</script><img src=x onerror=alert(2)>"),
                SANS_CORRECTIF, "2026-11-10T00:00:00Z", avis(SANS_CORRECTIF, "ouvert", null, "Avis de test."),
                DEUX_PAQUETS, "2026-11-10T00:00:00Z", avisSurDeuxPaquets(),
                VERSION_INCONNUE, "2026-11-10T00:00:00Z",
                avis(VERSION_INCONNUE, "sansversion", "1.3.0", "Avis de test."));
        synchronizer.synchronize("OSV");
        passageCorrelation.executer();

        UUID ines = Api.compte("ines");
        reg.domaine(espace, "paie", "Paie", ines);
        reg.expert(espace, "paie", ines);
        reg.fiche(reg.texte(TEXTE, "Décret relatif à la paie", LocalDate.of(2026, 11, 2), null), espace, "paie", "VALIDEE",
                "Résumé relu par l'expert.", ines);
        baseDeTest.exec("UPDATE texte_officiel SET extrait = ? WHERE identifiant = ?", "Notice : le décret fixe le taux.",
                TEXTE);
        Api.enTantQue("ines").contentType(ContentType.JSON)
                .body(Map.of("profilsActifs", List.of("developpeur", "expert-metier")))
                .when().put("/api/v1/preferences/profils").then().statusCode(200);
    }

    private static Map<String, Object> faits(String identifiant) {
        JsonPath veille = Api.enTantQue("ines").when().get("/api/v1/me/veille").then().statusCode(200).extract().jsonPath();
        return veille.getMap("items.find { it.identifiant == '" + identifiant + "' }.faits");
    }

    @Test
    void prf11S1AvisAvecVersionCorrigee() {
        Map<String, Object> faits = faits(CORRIGE);

        assertEquals(List.of(Map.of("paquet", "org.exemple:corrige", "ecosysteme", "Maven",
                "plages", decrireListeComplete(plageAvant("1.3.0")), "versions", decrireListeComplete(),
                "corrigees", decrireListeComplete("1.3.0"),
                "sansCorrectif", decrireListeComplete())), faits.get("paquets"));
        assertEquals("Mettre org.exemple:corrige à la version 1.3.0.", faits.get("action"));
    }

    @Test
    void prf11S5SeulLePaquetDUnProjetVisibleEstDetaille() {
        Map<String, Object> faits = faits(DEUX_PAQUETS);

        assertEquals(List.of("org.exemple:corrige"), ((List<?>) faits.get("paquets")).stream()
                .map(paquet -> ((Map<?, ?>) paquet).get("paquet"))
                .toList());
        assertEquals(1, faits.get("autresPaquets"));
        assertEquals("Mettre org.exemple:corrige à la version 1.3.0.", faits.get("action"));
    }

    @Test
    void prf11S11VersionUtiliseeInconnueConsigneDeVerification() {
        Map<String, Object> faits = faits(VERSION_INCONNUE);

        assertEquals("Vérifier la version de org.exemple:sansversion : corrigée en 1.3.0.", faits.get("action"));
    }

    @Test
    void uneVersionToucheeDansUnAutreProjetSuffitALaMiseAJour() {
        UUID autre = projects.create(espace, "compta-app", null, null);
        inventories.importSbom(autre, Fixtures.cyclonedx("1.6", Instant.now().minus(2, ChronoUnit.DAYS).toString(),
                List.<String[]>of(new String[] {"g", purl("sansversion") + "@1.2.0"}), List.of("g"))
                .getBytes(StandardCharsets.UTF_8), "ci");
        passageCorrelation.executer();

        assertEquals("Mettre org.exemple:sansversion à la version 1.3.0.", faits(VERSION_INCONNUE).get("action"));
    }

    /**
     * RM-3 : l'avis est modifié (versions touchées désormais plus récentes que celle du projet) sans que la corrélation
     * ne passe : le niveau affiché est celui de l'impact enregistré, et la consigne suit le même verdict.
     */
    @Test
    void rm3AvisModifieSansRecorrelationConsigneCoherenteAvecLeNiveau() {
        Fixtures.stubOsv(CORRIGE, "2026-11-12T00:00:00Z", Fixtures.osv(CORRIGE, "2026-11-12T00:00:00Z", "Maven",
                "org.exemple:corrige", purl("corrige"), "1.5.0", "1.7.0"));
        synchronizer.synchronize("OSV");

        JsonPath veille = Api.enTantQue("ines").when().get("/api/v1/me/veille").then().statusCode(200).extract().jsonPath();
        String avis = "items.find { it.identifiant == '" + CORRIGE + "' }.";
        assertEquals(List.of("EXACT"), veille.getList(avis + "projets.niveau"));
        assertEquals("Mettre org.exemple:corrige à la version 1.7.0.", veille.getString(avis + "faits.action"));
    }

    private static Map<String, Object> decrireListeComplete(Object... montrees) {
        return Map.of("montrees", List.of(montrees), "autres", 0);
    }

    private static Map<String, Object> plageAvant(String version) {
        Map<String, Object> plage = new HashMap<>();
        plage.put("depuis", null);
        plage.put("avant", version);
        plage.put("jusqua", null);
        return plage;
    }

    @Test
    void prf11S2AvisSansVersionCorrigee() {
        Map<String, Object> faits = faits(SANS_CORRECTIF);

        assertEquals("Avis de test.", faits.get("extrait"));
        assertEquals(decrireListeComplete(), ((Map<?, ?>) ((List<?>) faits.get("paquets")).get(0)).get("corrigees"));
        assertNull(faits.get("action"));
    }

    @Test
    void prf11S4TexteDeSourceMisEnForme() {
        assertEquals("Impact Une faille <script> ici. <script>alert(1)</script><img src=x onerror=alert(2)>",
                faits(CORRIGE).get("extrait"));
    }

    @Test
    void prf11ExtraitDuTexteOfficiel() {
        Map<String, Object> faits = faits(TEXTE);

        assertEquals("Notice : le décret fixe le taux.", faits.get("extrait"));
        assertEquals(List.of(), faits.get("paquets"));
        assertNull(faits.get("action"));
    }
}
