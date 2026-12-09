package io.argos.entites;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Copie locale minimale d'une entité suivie (ENT-01) : son identifiant, son nom, ses alias, ses autres identifiants
 * externes et la date de mise à jour. Le type se lit sur la source de l'identifiant.
 *
 * @param identifiant           identifiant {@code <source>:<identifiant>}
 * @param nom                   nom
 * @param alias                 autres noms
 * @param identifiantsExternes  identifiants dans d'autres sources, par nom de source
 * @param misAJourLe            instant de la dernière mise à jour de la copie
 */
public record Entite(IdentifiantEntite identifiant, String nom, List<String> alias,
        Map<String, String> identifiantsExternes, Instant misAJourLe) {
}
