package io.argos.api;

import com.fasterxml.jackson.annotation.JsonInclude;

import org.eclipse.microprofile.openapi.annotations.media.Schema;

/**
 * Sujet du catalogue vu de l'appelant (SUJ-02) : sa fiche, son état de suivi et ses indicateurs.
 *
 * @param id          identifiant stable du sujet
 * @param libelle     nom affiché
 * @param description description d'une phrase
 * @param categorie   catégorie du catalogue
 * @param icone       nom d'une icône du jeu embarqué dans l'IHM (SUJ-07)
 * @param etatSuivi   état de suivi de l'appelant
 * @param elements30j éléments rapprochés sur les 30 derniers jours, absent tant que le recalcul n'a pas eu lieu
 * @param comptes     nombre de comptes qui suivent le sujet, absent sous le seuil de 5 (SUJ-06)
 */
@Schema(name = "SujetVue", description = "Sujet du catalogue avec l'état de suivi de l'appelant et ses indicateurs")
public record SujetVue(String id, String libelle, String description, String categorie, String icone, EtatSuivi etatSuivi,
        @JsonInclude(JsonInclude.Include.NON_NULL)
        @Schema(description = "Éléments rapprochés sur les 30 derniers jours ; absent avant le premier recalcul")
        Integer elements30j,
        @JsonInclude(JsonInclude.Include.NON_NULL)
        @Schema(description = "Nombre de comptes qui suivent le sujet ; absent sous le seuil de 5 (SUJ-06)")
        Integer comptes) {

    /** État de suivi d'un sujet pour l'appelant (SUJ-02, SUJ-05). */
    @Schema(name = "EtatSuivi")
    public enum EtatSuivi {
        /** L'appelant suit le sujet par un abonnement personnel actif. */
        SUIVI,
        /** Un abonnement d'équipe actif auquel l'appelant n'a pas renoncé couvre le sujet : aucun bouton. */
        INCLUS,
        /** Ni l'appelant ni son équipe ne suivent le sujet. */
        NON_SUIVI
    }
}
