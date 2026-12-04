package io.argos.api.veille;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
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

    @BeforeEach
    void preparer() {
        baseDeTest.reset();
        baseDeTest.exec("DELETE FROM workspace_preference_utilisateur WHERE compte_id = '" + Api.compte("ines") + "'");
        UUID espace = Api.nouvelEspace("ines", "Faits de la veille");
        UUID projet = projects.create(espace, "paie-app", null, null);
        inventories.importSbom(projet, Fixtures.cyclonedx("1.6", Instant.now().minus(2, ChronoUnit.DAYS).toString(),
                List.of(new String[] {"c", purl("corrige") + "@1.2.0"}, new String[] {"d", purl("ouvert") + "@1.2.0"}),
                List.of("c", "d")).getBytes(StandardCharsets.UTF_8), "ci");
        Fixtures.stubOsv(
                CORRIGE, "2026-11-10T00:00:00Z", avis(CORRIGE, "corrige", "1.3.0",
                        "### Impact\\n\\nUne **faille** `<script>` <script>alert(1)</script><img src=x onerror=alert(2)> ici."),
                SANS_CORRECTIF, "2026-11-10T00:00:00Z", avis(SANS_CORRECTIF, "ouvert", null, "Avis de test."));
        synchronizer.synchronize("OSV");
        passageCorrelation.executer();

        UUID ines = Api.compte("ines");
        reg.domaine(espace, "paie", "Paie", ines);
        reg.expert(espace, "paie", ines);
        reg.fiche(reg.texte(TEXTE, "Décret relatif à la paie", LocalDate.of(2026, 11, 2), null), espace, "paie", "VALIDEE",
                "Résumé relu par l'expert.", ines);
        baseDeTest.exec("UPDATE texte_officiel SET extrait = 'Notice : le décret fixe le taux.' WHERE identifiant = '"
                + TEXTE + "'");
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
                "plages", List.of(plageAvant("1.3.0")), "versions", List.of(), "autresVersions", 0,
                "corrigees", List.of("1.3.0"))), faits.get("paquets"));
        assertEquals("Mettre org.exemple:corrige à la version 1.3.0.", faits.get("action"));
    }

    private static Map<String, Object> plageAvant(String version) {
        Map<String, Object> plage = new java.util.HashMap<>();
        plage.put("depuis", null);
        plage.put("avant", version);
        plage.put("jusqua", null);
        return plage;
    }

    @Test
    void prf11S2AvisSansVersionCorrigee() {
        Map<String, Object> faits = faits(SANS_CORRECTIF);

        assertEquals("Avis de test.", faits.get("extrait"));
        assertEquals(List.of(), ((List<?>) ((Map<?, ?>) ((List<?>) faits.get("paquets")).get(0)).get("corrigees")));
        assertNull(faits.get("action"));
    }

    @Test
    void prf11S4TexteDeSourceMisEnForme() {
        assertEquals("Impact Une faille <script> ici.", faits(CORRIGE).get("extrait"));
    }

    @Test
    void prf11ExtraitDuTexteOfficiel() {
        Map<String, Object> faits = faits(TEXTE);

        assertEquals("Notice : le décret fixe le taux.", faits.get("extrait"));
        assertEquals(List.of(), faits.get("paquets"));
        assertNull(faits.get("action"));
    }
}
