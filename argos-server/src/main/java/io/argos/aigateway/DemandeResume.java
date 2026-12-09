package io.argos.aigateway;

import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Demande de résumé d'un élément de veille, adressée à {@link ProductionResumes} (IAG-06, design D1).
 *
 * @param nature nature de l'élément
 * @param elementId identifiant de l'élément
 * @param tache tâche du registre des prompts qui produit le résumé
 * @param entrees contenu transmis au modèle : donnée externe non fiable, classée publique
 * @param sources adresses sur lesquelles le résumé s'appuie (IAG-05)
 * @param espaceImpute espace auquel l'appel est imputé, {@code null} pour l'instance seule ; lu au moment de la
 *        production, hors de la requête qui a déclenché la demande
 */
public record DemandeResume(NatureResume nature, UUID elementId, String tache, List<EntreeIa> entrees,
        List<String> sources, Supplier<UUID> espaceImpute) {

    public DemandeResume {
        Objects.requireNonNull(nature, "nature");
        Objects.requireNonNull(elementId, "elementId");
        Objects.requireNonNull(tache, "tache");
        Objects.requireNonNull(espaceImpute, "espaceImpute");
        entrees = List.copyOf(entrees);
        sources = sources == null ? List.of() : List.copyOf(sources);
    }
}
