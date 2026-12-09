package io.argos.api.veille;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import io.argos.api.veille.VeilleProfilsResource.ElementVue;
import io.argos.commun.DonneeInvalide;
import io.argos.impact.AvisImpactants;

/**
 * Ordre de « Ma veille » (PRF-09, PRF-14). {@link #DATE} : la date la plus récente d'abord. {@link #PRIORITE} : les avis
 * qui impactent un projet visible d'abord, du plus grave au moins grave, puis les fiches réglementaires, puis tout le
 * reste ; à rang égal, la date la plus récente d'abord. Dans les deux cas le type puis l'identifiant (texte) départagent,
 * pour que deux lectures de la même veille donnent la même suite.
 */
enum OrdreVeille {
    DATE,
    PRIORITE;

    private static final int GROUPE_AVIS_IMPACTANTS = 0;
    private static final int GROUPE_FICHES = 1;
    private static final int GROUPE_AUTRES = 2;

    /** Ordre demandé : {@link #DATE} s'il est absent, refusé (400) s'il n'est ni {@code DATE} ni {@code PRIORITE}. */
    static OrdreVeille demande(String valeur) {
        if (valeur == null || valeur.isBlank()) {
            return DATE;
        }
        try {
            return valueOf(valeur.strip().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException inconnu) {
            throw new DonneeInvalide("DONNEE_INVALIDE", "L'ordre doit valoir DATE ou PRIORITE.", "ordre");
        }
    }

    /** Ordre dans lequel la base lit les avis impactants dont la page a besoin. */
    AvisImpactants.Tri triDesAvis() {
        return this == PRIORITE ? AvisImpactants.Tri.GRAVITE : AvisImpactants.Tri.DATE;
    }

    /** Comparateur des éléments de la veille ; {@code impactants} sont les avis impactants lus dans {@link #triDesAvis()}. */
    Comparator<ElementVue> comparateur(List<AvisImpactants.Avis> impactants) {
        if (this == DATE) {
            return VeilleProfilsResource.ORDRE;
        }
        Map<UUID, Integer> gravites = impactants.stream()
                .collect(Collectors.toMap(AvisImpactants.Avis::signalId, AvisImpactants.Avis::gravite, Math::max));
        return Comparator.comparingInt((ElementVue element) -> groupe(element, gravites))
                .thenComparing(Comparator.comparingInt((ElementVue element) -> gravites.getOrDefault(element.id(), 0))
                        .reversed())
                .thenComparing(VeilleProfilsResource.ORDRE);
    }

    private static int groupe(ElementVue element, Map<UUID, Integer> gravites) {
        if (CompositionVeille.estAvis(element) && gravites.containsKey(element.id())) {
            return GROUPE_AVIS_IMPACTANTS;
        }
        return CompositionVeille.estFiche(element) ? GROUPE_FICHES : GROUPE_AUTRES;
    }
}
