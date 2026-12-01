package io.argos.mcp;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Règle de complétude de la matrice des outils MCP : chaque outil annoncé par {@code tools/list} a au moins une ligne,
 * chacun de ses arguments d'identifiant ({@code *_id}, {@code *_ids}) figure dans une de ses lignes, et la matrice ne
 * décrit aucun outil disparu.
 */
final class CouvertureOutilsMcp {

    private static final List<String> SUFFIXES_IDENTIFIANT = List.of("_id", "_ids");

    private CouvertureOutilsMcp() {
    }

    /**
     * Écarts entre les outils annoncés et les appels de la matrice.
     *
     * @param annonces arguments déclarés par outil annoncé
     * @param appels   arguments JSON des lignes, par outil décrit
     */
    static Set<String> ecarts(Map<String, ? extends Collection<String>> annonces, Map<String, List<String>> appels) {
        Set<String> ecarts = new LinkedHashSet<>();
        annonces.forEach((outil, arguments) -> {
            List<String> lignes = appels.getOrDefault(outil, List.of());
            if (lignes.isEmpty()) {
                ecarts.add(outil + " : outil sans ligne");
                return;
            }
            arguments.stream()
                    .filter(argument -> SUFFIXES_IDENTIFIANT.stream().anyMatch(argument::endsWith))
                    .filter(argument -> lignes.stream().noneMatch(ligne -> ligne.contains("\"" + argument + "\"")))
                    .forEach(argument -> ecarts.add(outil + "." + argument + " : argument d'identifiant sans ligne"));
        });
        appels.keySet().stream().filter(outil -> !annonces.containsKey(outil))
                .forEach(outil -> ecarts.add(outil + " : ligne d'un outil non annoncé"));
        return ecarts;
    }
}
