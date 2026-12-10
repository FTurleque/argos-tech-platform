package io.argos.aigateway;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Demande adressée à la passerelle (contrat interne, DC-1) : tâche (identifiant d'un prompt du
 * registre), espace imputé ({@code null} : instance seule), entrées classées, sources sur lesquelles
 * le résultat s'appuie (IAG-05) et compte qui a explicitement demandé le résultat ({@code null} pour un
 * traitement automatique), imputé à son quota journalier. Le sous-budget désigne la part du quota d'espace qui
 * borne une famille de traitements automatiques.
 */
public record DemandeIa(String tache, UUID espaceId, List<EntreeIa> entrees, List<String> sources, UUID compteId,
        SousBudget sousBudget) {

    /** Part du quota d'espace imputée à une famille de traitements automatiques. */
    public enum SousBudget {
        /** Aucune part réservée : seuls le plafond de l'instance et le quota de l'espace s'appliquent. */
        AUCUN,
        /** Résumés produits en arrière-plan pour « Ma veille » et « Actualités » (IAG-06), bornés par espace. */
        RESUMES_VEILLE
    }

    /** Demande d'un traitement automatique, sans compte demandeur. */
    public DemandeIa(String tache, UUID espaceId, List<EntreeIa> entrees, List<String> sources) {
        this(tache, espaceId, entrees, sources, null, SousBudget.AUCUN);
    }

    /** Demande explicite d'un compte, sans sous-budget. */
    public DemandeIa(String tache, UUID espaceId, List<EntreeIa> entrees, List<String> sources, UUID compteId) {
        this(tache, espaceId, entrees, sources, compteId, SousBudget.AUCUN);
    }

    public DemandeIa {
        Objects.requireNonNull(tache, "tache");
        Objects.requireNonNull(sousBudget, "sousBudget");
        entrees = List.copyOf(entrees);
        sources = sources == null ? List.of() : List.copyOf(sources);
        if (entrees.isEmpty()) {
            throw new IllegalArgumentException("demande sans entrée");
        }
    }
}
