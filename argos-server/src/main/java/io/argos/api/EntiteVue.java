package io.argos.api;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;

import org.eclipse.microprofile.openapi.annotations.media.Schema;

import io.argos.api.SujetVue.EtatSuivi;
import io.argos.entites.TypeEntite;

/**
 * Entité vue de l'appelant (ENT-02) : son identifiant, son type, son nom et un indice de désambiguïsation. Le nom, l'indice
 * et les alias viennent de sources externes : données non fiables, à rendre comme du texte.
 *
 * @param id                  identifiant {@code <source>:<identifiant>}
 * @param type                type de l'entité
 * @param nom                 nom
 * @param indice              indice de désambiguïsation (métier, œuvre connue, années, ou nature de la fiche locale)
 * @param etatSuivi           {@code SUIVI} si l'appelant suit l'entité par un abonnement personnel actif, sinon {@code NON_SUIVI}
 * @param comptes             nombre de comptes qui suivent l'entité, pour un univers ou un média seulement et à partir de 5
 *                            (ENT-11) ; absent sinon
 * @param externeIndisponible vrai si la recherche externe n'a pas répondu : seules les fiches locales sont restituées
 * @param localesIncompletes  vrai si plus de 200 fiches locales correspondent : seules les 200 premières sont restituées
 *                            (ENT-21)
 */
@Schema(name = "EntiteVue", description = "Entité suivable avec l'état de suivi de l'appelant")
public record EntiteVue(String id, TypeEntite type, String nom, String indice, EtatSuivi etatSuivi,
        @JsonInclude(JsonInclude.Include.NON_NULL)
        @Schema(description = "Nombre de comptes qui suivent l'univers ou le média ; absent sous 5 et pour toute autre entité")
        Integer comptes,
        @Schema(description = "Vrai si la recherche externe n'a pas répondu : fiches locales seules") boolean externeIndisponible,
        @Schema(description = "Vrai si plus de 200 fiches locales correspondent : seules les 200 premières sont restituées")
        boolean localesIncompletes) {

    /**
     * Options d'un suivi proposées pour un type d'entité (ENT-03).
     *
     * @param evenements        types d'événements parmi lesquels choisir
     * @param territoireParDefaut territoire choisi sans autre précision
     * @param fonctions         fonctions parmi lesquelles choisir, pour une personne seulement
     * @param formats           formats d'édition parmi lesquels choisir, pour un artiste ou un label seulement
     * @param evenementsParDefaut types d'événements cochés sans autre précision
     */
    @Schema(name = "OptionsDisponibles")
    public record OptionsDisponibles(List<String> evenements, String territoireParDefaut, List<String> fonctions,
            List<String> formats, List<String> evenementsParDefaut) {
    }

    /**
     * Options d'un suivi choisies par l'appelant.
     *
     * @param evenements types d'événements retenus
     * @param territoire code pays
     * @param fonctions  fonctions retenues, pour une personne
     * @param formats    formats d'édition suivis, pour un artiste ou un label
     */
    @Schema(name = "OptionsChoisies")
    public record OptionsChoisies(List<String> evenements, String territoire, List<String> fonctions, List<String> formats) {
    }

    /**
     * Détail d'une entité (ENT-03) : les champs de {@link EntiteVue}, les options disponibles et, si l'appelant la suit, ses
     * options choisies.
     */
    @Schema(name = "EntiteDetail", description = "Entité avec les options de suivi de son type")
    public record Detail(String id, TypeEntite type, String nom, String indice, List<String> alias, EtatSuivi etatSuivi,
            @JsonInclude(JsonInclude.Include.NON_NULL) Integer comptes, OptionsDisponibles options,
            @JsonInclude(JsonInclude.Include.NON_NULL) OptionsChoisies optionsChoisies) {
    }
}
