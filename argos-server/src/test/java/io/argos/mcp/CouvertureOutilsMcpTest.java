package io.argos.mcp;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

/** La règle de complétude de la matrice des outils MCP détecte un outil ou un argument d'identifiant sans ligne. */
class CouvertureOutilsMcpTest {

    private static final Map<String, List<String>> ANNONCES = Map.of("lire_projet", List.of("project_id", "limit"),
            "chercher", List.of("query", "project_ids"));

    @Test
    void matriceCompleteSansEcart() {
        assertEquals(Set.of(), CouvertureOutilsMcp.ecarts(ANNONCES, Map.of(
                "lire_projet", List.of("{\"project_id\":\"1\"}"),
                "chercher", List.of("{\"query\":\"a\"}", "{\"project_ids\":[\"1\"]}"))));
    }

    @Test
    void outilArgumentEtLigneEnTropDetectes() {
        Set<String> ecarts = CouvertureOutilsMcp.ecarts(ANNONCES, Map.of(
                "chercher", List.of("{\"query\":\"a\"}"),
                "disparu", List.of("{}")));

        assertEquals(Set.of("lire_projet : outil sans ligne",
                "chercher.project_ids : argument d'identifiant sans ligne",
                "disparu : ligne d'un outil non annoncé"), ecarts);
    }
}
