package io.argos.entites;

import java.util.List;
import java.util.Map;

/**
 * Ce qu'une source dit d'une entité : de quoi tenir la copie locale minimale (ENT-01).
 *
 * @param nom                   nom de l'entité
 * @param alias                 autres noms
 * @param identifiantsExternes  identifiants de l'entité dans d'autres sources, par nom de source
 */
public record FicheEntite(String nom, List<String> alias, Map<String, String> identifiantsExternes) {
}
