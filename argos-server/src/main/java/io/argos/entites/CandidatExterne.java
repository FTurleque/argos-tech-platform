package io.argos.entites;

/**
 * Entité trouvée par une source externe.
 *
 * @param identifiant identifiant {@code <source>:<identifiant>}
 * @param nom         nom, donnée externe
 * @param indice      indice de désambiguïsation (métier, œuvre connue, années), donnée externe
 */
public record CandidatExterne(IdentifiantEntite identifiant, String nom, String indice) {
}
