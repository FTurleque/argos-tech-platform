package io.argos.mcp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import jakarta.inject.Inject;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import io.argos.testsupport.Api;
import io.argos.testsupport.JeuIsolation;
import io.argos.testsupport.Mcp;
import io.argos.testsupport.StubServer;
import io.quarkus.arc.Arc;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.response.ExtractableResponse;
import io.restassured.response.Response;

/**
 * Isolation des outils MCP (ACC-04, MCP-04) : chaque ligne de {@code securite/matrice-outils-mcp.tsv} appelle un outil
 * par un lecteur de l'espace E, qui reçoit la donnée témoin, puis par l'administrateur d'un autre espace, qui ne reçoit
 * aucune donnée de E. La matrice couvre chaque outil annoncé par {@code tools/list} et chacun de ses arguments
 * d'identifiant.
 */
@QuarkusTest
@QuarkusTestResource(StubServer.class)
class IsolationOutilsMcpTest {

    private static final String RESSOURCE = "/securite/matrice-outils-mcp.tsv";
    private static final String MEMBRE = "jules";
    private static final String ETRANGER = "karim";
    private static final String INTROUVABLE = "INTROUVABLE";

    private static Map<String, String> objets;

    @Inject
    JeuIsolation jeu;

    /**
     * Appel d'un outil.
     *
     * @param outil     nom de l'outil
     * @param arguments arguments JSON, avec les repères du jeu
     * @param temoin    texte que la réponse au membre contient
     * @param refus     {@code INTROUVABLE} (erreur de l'outil) ou {@code SANS_DONNEE} (réponse vide de E)
     */
    private record Appel(String outil, String arguments, String temoin, String refus) {
    }

    @AfterAll
    static void retirerLeJeu() {
        Arc.container().instance(JeuIsolation.class).get().retirer();
        objets = null;
    }

    @Test
    void chaqueOutilEtChaqueArgumentDIdentifiantFigurentDansLaMatrice() throws IOException {
        Map<String, List<String>> appels = lire().stream()
                .collect(Collectors.groupingBy(Appel::outil, Collectors.mapping(Appel::arguments, Collectors.toList())));
        ExtractableResponse<Response> reponseDesOutils = Mcp.lister(MEMBRE);
        List<Map<String, Object>> outils = reponseDesOutils.path("result.tools");
        assertFalse(outils.isEmpty(), reponseDesOutils.asString());
        Map<String, Set<String>> annonces = outils.stream().collect(Collectors.toMap(
                outil -> (String) outil.get("name"), IsolationOutilsMcpTest::arguments));

        assertEquals(Set.of(), CouvertureOutilsMcp.ecarts(annonces, appels), "matrice des outils MCP incomplète");
    }

    /** Arguments déclarés par le schéma d'entrée d'un outil de {@code tools/list}. */
    private static Set<String> arguments(Map<String, Object> outil) {
        Object schema = outil.get("inputSchema");
        Object proprietes = schema instanceof Map<?, ?> entree ? entree.get("properties") : null;
        return proprietes instanceof Map<?, ?> declarees
                ? declarees.keySet().stream().map(String::valueOf).collect(Collectors.toSet())
                : Set.of();
    }

    @TestFactory
    Stream<DynamicTest> aucunOutilNeRestitueLEspaceDAutrui() throws IOException {
        return lire().stream().map(appel -> DynamicTest.dynamicTest(appel.outil() + " " + appel.arguments(),
                () -> prouver(appel)));
    }

    private void prouver(Appel appel) throws IOException {
        if (objets == null) {
            objets = jeu.recreer();
            Api.compte(ETRANGER);
        }
        Map<String, Object> arguments = new ObjectMapper().readValue(
                JeuIsolation.substituer(appel.arguments(), objets), new TypeReference<Map<String, Object>>() {
                });
        String temoin = JeuIsolation.substituer(appel.temoin(), objets);

        ExtractableResponse<Response> duMembre = Mcp.appeler(MEMBRE, appel.outil(), arguments);
        assertTrue(duMembre.asString().contains(temoin), "témoin absent de la réponse au membre : " + duMembre.asString());

        ExtractableResponse<Response> deLEtranger = Mcp.appeler(ETRANGER, appel.outil(), arguments);
        String reponse = deLEtranger.asString();
        if (INTROUVABLE.equals(appel.refus())) {
            assertEquals(Boolean.TRUE, deLEtranger.path("result.isError"), reponse);
            assertTrue(((String) deLEtranger.path("result.content[0].text")).startsWith(INTROUVABLE), reponse);
        } else {
            assertFalse(Boolean.TRUE.equals(deLEtranger.path("result.isError")), reponse);
        }
        for (String donnee : List.of(temoin, JeuIsolation.MARQUE, objets.get("projet"), objets.get("espaceE"),
                objets.get("impact"), objets.get("ficheValidee"))) {
            assertFalse(reponse.contains(donnee), "donnée de l'espace E dans la réponse : " + reponse);
        }
    }

    private static List<Appel> lire() throws IOException {
        try (InputStream flux = IsolationOutilsMcpTest.class.getResourceAsStream(RESSOURCE)) {
            assertTrue(flux != null, "matrice des outils MCP absente : " + RESSOURCE);
            return new String(flux.readAllBytes(), StandardCharsets.UTF_8).lines()
                    .filter(ligne -> !ligne.isBlank() && !ligne.startsWith("#") && !ligne.startsWith("outil"))
                    .map(ligne -> ligne.split("\t", -1))
                    .map(cellules -> new Appel(cellules[0], cellules[1], cellules[2], cellules[3].strip()))
                    .toList();
        }
    }
}
