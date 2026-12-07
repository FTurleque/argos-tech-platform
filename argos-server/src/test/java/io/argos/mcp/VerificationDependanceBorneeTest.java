package io.argos.mcp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import jakarta.inject.Inject;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.argos.commun.securite.Caller;
import io.argos.ingestion.SourceSynchronizer;
import io.argos.testsupport.Api;
import io.argos.testsupport.CompteurInstructions;
import io.argos.testsupport.Fixtures;
import io.argos.testsupport.Mcp;
import io.argos.testsupport.StubServer;
import io.argos.testsupport.TestDb;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.response.ExtractableResponse;
import io.restassured.response.Response;

/**
 * Réponse de {@code check_dependency} bornée (MCP-09) et lectures indépendantes du nombre d'avis (PERF-08) : un avis
 * qui déclare un PURL affecte la version, un avis sans PURL est « à vérifier » (la clé n'est déduite que du nom).
 */
@QuarkusTest
@QuarkusTestResource(StubServer.class)
class VerificationDependanceBorneeTest {

    private static final String PAQUET = "pkg:maven/org.exemple/borne";
    private static final String VERSION = "1.0.0";
    private static final int BORNE = 50;
    private static final Map<String, Integer> RANGS = Map.of("LOW", 1, "MODERATE", 2, "HIGH", 3, "CRITICAL", 4);
    private static final List<String> GRAVITES = List.of("LOW", "MODERATE", "HIGH", "CRITICAL");

    @Inject
    TestDb baseDeTest;

    @Inject
    SourceSynchronizer synchronisation;

    @Inject
    OutilsSecurite outils;

    @BeforeEach
    void preparer() {
        baseDeTest.reset();
        Api.assurerCompte("oscar");
    }

    /** Publie les avis donnés (identifiant → avec PURL déclaré ou non) en une synchronisation. */
    private void publier(Map<String, Boolean> avis) {
        Map<String, String> contenus = new LinkedHashMap<>();
        Map<String, String> modifies = new LinkedHashMap<>();
        int rang = 0;
        for (Map.Entry<String, Boolean> avisDeclare : avis.entrySet()) {
            String id = avisDeclare.getKey();
            String modifie = String.format("2026-11-10T%02d:%02d:00Z", rang / 60, rang % 60);
            contenus.put(id, Fixtures.osv(id, modifie, "Maven", "org.exemple:borne", avisDeclare.getValue() ? PAQUET : null,
                    "0", "2.0.0"));
            modifies.put(id, modifie);
            rang++;
        }
        Fixtures.stubOsv(contenus, modifies);
        synchronisation.synchronize("OSV");
    }

    private void fixerGravite(String id, String gravite) {
        baseDeTest.exec("UPDATE signal SET severity = ? WHERE external_id = ?", gravite, id);
    }

    private static ExtractableResponse<Response> verifier() {
        return Mcp.appeler("oscar", "check_dependency", Map.of("ecosystem", "Maven", "name", "org.exemple:borne", "version", VERSION));
    }

    /** MCP-09-S1 : 51 failles dont une seule affecte la version, dernière par identifiant : elle est rendue en premier. */
    @Test
    void mcp09S1PaquetTouchePlusQueLaBorne() {
        Map<String, Boolean> avis = new LinkedHashMap<>();
        for (int rang = 1; rang <= BORNE; rang++) {
            avis.put(String.format("GHSA-B09-A%02d", rang), false);
        }
        avis.put("GHSA-B09-Z99", true);
        publier(avis);

        ExtractableResponse<Response> reponse = verifier();
        String base = "result.structuredContent.";
        assertEquals(Boolean.FALSE, reponse.path("result.isError"), reponse.asString());
        assertEquals(BORNE, (int) reponse.path(base + "failles.size()"));
        assertEquals("GHSA-B09-Z99", reponse.path(base + "failles[0].identifiant"));
        assertEquals("AFFECTEE", reponse.path(base + "failles[0].correspondance"));
        assertEquals(Boolean.TRUE, reponse.path(base + "tronquee"));
        assertEquals(BORNE + 1, (int) reponse.path(base + "totalFailles"));
        String constat = reponse.path(base + "constat");
        assertTrue(constat.startsWith("1 faille(s) connue(s) affectent cette version, 50 à vérifier"), constat);
    }

    /** MCP-09-S2 : sous la borne, toutes les failles sont rendues, sans troncature. */
    @Test
    void mcp09S2PaquetSousLaBorne() {
        Map<String, Boolean> avis = new LinkedHashMap<>();
        avis.put("GHSA-B09-B01", true);
        avis.put("GHSA-B09-B02", false);
        publier(avis);

        ExtractableResponse<Response> reponse = verifier();
        String base = "result.structuredContent.";
        assertEquals(2, (int) reponse.path(base + "failles.size()"), reponse.asString());
        assertEquals(2, (int) reponse.path(base + "totalFailles"));
        assertEquals(Boolean.FALSE, reponse.path(base + "tronquee"));
    }

    /** MCP-09-S3 : une dépendance inconnue porte un total de 0 et n'est pas tronquée. */
    @Test
    void mcp09S3DependanceInconnue() {
        ExtractableResponse<Response> reponse = Mcp.appeler("oscar", "check_dependency",
                Map.of("ecosystem", "npm", "name", "paquet-inconnu-borne", "version", "1.0.0"));
        String base = "result.structuredContent.";
        assertEquals(0, (int) reponse.path(base + "totalFailles"), reponse.asString());
        assertEquals(Boolean.FALSE, reponse.path(base + "tronquee"));
        assertTrue(((String) reponse.path(base + "constat")).startsWith("Aucune information connue"));
    }

    /** MCP-09-S4 : plus de 50 failles : affectées puis à vérifier, chacune par gravité décroissante puis identifiant. */
    @Test
    void mcp09S4OrdreDUneReponseTronquee() {
        Map<String, Boolean> avis = new LinkedHashMap<>();
        List<String> affectees = new ArrayList<>();
        List<String> averifier = new ArrayList<>();
        Map<String, String> gravites = new LinkedHashMap<>();
        for (int rang = 1; rang <= 35; rang++) {
            String affectee = String.format("GHSA-B09-V%02d", rang);
            String aVerifier = String.format("GHSA-B09-W%02d", rang);
            avis.put(affectee, true);
            avis.put(aVerifier, false);
            affectees.add(affectee);
            averifier.add(aVerifier);
            gravites.put(affectee, GRAVITES.get(rang % GRAVITES.size()));
            gravites.put(aVerifier, GRAVITES.get((rang / 2) % GRAVITES.size()));
        }
        publier(avis);
        gravites.forEach(this::fixerGravite);

        ExtractableResponse<Response> reponse = verifier();
        String base = "result.structuredContent.";
        List<String> attendus = new ArrayList<>(trier(affectees, gravites));
        attendus.addAll(trier(averifier, gravites));
        List<String> rendus = reponse.path(base + "failles.identifiant");
        assertEquals(attendus.subList(0, BORNE), rendus, reponse.asString());
        assertEquals(70, (int) reponse.path(base + "totalFailles"));
        assertEquals(Boolean.TRUE, reponse.path(base + "tronquee"));
        assertTrue(((String) reponse.path(base + "constat")).startsWith("35 faille(s) connue(s) affectent cette version, 35 à vérifier"));
    }

    private static List<String> trier(List<String> identifiants, Map<String, String> gravites) {
        return identifiants.stream()
                .sorted(Comparator.comparing((String id) -> -RANGS.get(gravites.get(id))).thenComparing(Comparator.naturalOrder()))
                .toList();
    }

    /** PERF-08-S1 : autant d'instructions SQL pour 5 avis que pour 50, enrichissements et exploitation compris. */
    @Test
    void perf08S1LecturesIndependantesDuNombreDAvis() {
        int petit = instructionsPour(5);
        baseDeTest.reset();
        int grand = instructionsPour(BORNE);

        assertEquals(petit, grand, "instructions SQL de check_dependency à 5 puis 50 avis");
        assertFalse(petit == 0, "le compteur voit les instructions");
    }

    private int instructionsPour(int avis) {
        Map<String, Boolean> publies = new LinkedHashMap<>();
        for (int rang = 1; rang <= avis; rang++) {
            publies.put(String.format("GHSA-P08-%02d", rang), true);
        }
        publier(publies);
        publies.keySet().forEach(id -> {
            baseDeTest.exec("INSERT INTO enrichment (signal_id, source, reference, data, fetched_at)"
                    + " SELECT id, 'KEV', external_id, '{}', now() FROM signal WHERE external_id = ?", id);
            baseDeTest.exec("INSERT INTO enrichment (signal_id, source, reference, data, fetched_at)"
                    + " SELECT id, 'NVD', 'CVE-2026-' || right(external_id, 2), '{}', now() FROM signal WHERE external_id = ?", id);
        });
        Caller appelant = new Caller(UUID.randomUUID(), Set.of(), Set.of(), false, Set.of());
        outils.verifier(appelant, PAQUET, VERSION);
        try (CompteurInstructions compteur = CompteurInstructions.demarrer()) {
            OutilsSecurite.VerificationDependance reponse = outils.verifier(appelant, PAQUET, VERSION);
            assertEquals(avis, reponse.failles().size());
            assertTrue(reponse.failles().stream().allMatch(OutilsSecurite.Faille::exploitationAveree));
            return compteur.nombre();
        }
    }
}
