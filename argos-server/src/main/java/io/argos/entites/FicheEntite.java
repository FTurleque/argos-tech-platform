package io.argos.entites;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Ce qu'une source dit d'une entité : de quoi tenir la copie locale minimale (ENT-01).
 *
 * @param nom                   nom de l'entité
 * @param alias                 autres noms
 * @param identifiantsExternes  identifiants de l'entité dans d'autres sources, par nom de source
 *
 * <p>Ces données viennent d'une source externe : le nom et chaque alias sont bornés à {@value #LONGUEUR_MAX} caractères, les
 * alias à {@value #ALIAS_MAX} et les identifiants externes à {@value #IDENTIFIANTS_MAX} (une copie locale reste minimale).
 */
public record FicheEntite(String nom, List<String> alias, Map<String, String> identifiantsExternes) {

    /** Longueur maximale du nom, d'un alias, d'un nom de source et d'un identifiant externe. */
    public static final int LONGUEUR_MAX = 200;

    /** Nombre maximal d'alias gardés. */
    public static final int ALIAS_MAX = 20;

    /** Nombre maximal d'identifiants externes gardés. */
    public static final int IDENTIFIANTS_MAX = 10;

    public FicheEntite {
        nom = borner(nom);
        alias = alias == null ? List.of() : alias.stream().filter(Objects::nonNull).map(FicheEntite::borner)
                .filter(autre -> !autre.isEmpty()).limit(ALIAS_MAX).toList();
        Map<String, String> gardes = new LinkedHashMap<>();
        if (identifiantsExternes != null) {
            identifiantsExternes.entrySet().stream().filter(entree -> entree.getKey() != null && entree.getValue() != null)
                    .limit(IDENTIFIANTS_MAX).forEach(entree -> gardes.put(borner(entree.getKey()), borner(entree.getValue())));
        }
        identifiantsExternes = Map.copyOf(gardes);
    }

    private static String borner(String texte) {
        if (texte == null) {
            return "";
        }
        String propre = texte.strip();
        return propre.length() <= LONGUEUR_MAX ? propre : propre.substring(0, LONGUEUR_MAX);
    }
}
