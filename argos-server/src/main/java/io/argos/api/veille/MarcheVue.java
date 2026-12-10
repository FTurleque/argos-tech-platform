package io.argos.api.veille;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;

import org.eclipse.microprofile.openapi.annotations.media.Schema;

/**
 * Indicateurs d'un baromètre du marché du travail restitués dans la page « Actualités » (EMP-05, EMP-06) : les valeurs que
 * France Travail a publiées, avec leur période, la valeur de la période précédente de même durée et l'unité d'un salaire. Aucun
 * chiffre n'est calculé par Argos.
 *
 * @param codeRome         code ROME du métier
 * @param intitule         intitulé du métier
 * @param territoire       code du territoire : {@code FR}, {@code REG-<code>} ou {@code DEP-<code>}
 * @param territoireLibelle nom du territoire
 * @param aucuneDonnee     vrai si France Travail n'a rien publié pour ce couple : aucun zéro n'est restitué
 * @param indicateurs      indicateurs publiés, dans l'ordre des sept ressources de l'API
 */
@Schema(name = "MarcheVue", description = "Indicateurs publiés par France Travail pour un métier et un territoire de France")
public record MarcheVue(String codeRome, String intitule, String territoire, String territoireLibelle, boolean aucuneDonnee,
        List<IndicateurVue> indicateurs) {

    public MarcheVue {
        indicateurs = List.copyOf(indicateurs);
    }

    /**
     * Un indicateur.
     *
     * @param indicateur nom de l'indicateur ({@code DEMANDEURS_INSCRITS}, {@code SALAIRE_PROPOSE}, …)
     * @param libelle    nom affichable
     * @param derniere   dernière publication
     * @param precedente période précédente de même durée, absente si aucune n'est connue
     */
    @Schema(name = "IndicateurMarcheVue", description = "Indicateur publié, avec sa dernière valeur et la période précédente")
    public record IndicateurVue(String indicateur, String libelle, ValeurVue derniere,
            @JsonInclude(JsonInclude.Include.NON_NULL)
            @Schema(description = "Période précédente de même durée ; absente si aucune n'est connue (EMP-05-S2)")
            ValeurVue precedente) {
    }

    /**
     * Valeur publiée pour une période.
     *
     * @param nombre       valeur numérique, absente d'un indicateur textuel
     * @param texte        valeur textuelle, absente d'un indicateur numérique
     * @param unite        unité d'un salaire ({@code BRUT_ANNUEL}, {@code BRUT_MENSUEL}, {@code BRUT_HORAIRE}), absente sinon
     * @param uniteLibelle unité d'un salaire en toutes lettres, par exemple « brut mensuel »
     * @param periode      période en toutes lettres, par exemple « 3e trimestre 2026 »
     * @param debut        premier jour de la période
     * @param fin          dernier jour de la période
     * @param publieLe     date de publication par France Travail, absente si elle n'est pas donnée
     */
    @Schema(name = "ValeurMarcheVue", description = "Valeur d'un indicateur pour une période, telle que publiée")
    public record ValeurVue(
            @JsonInclude(JsonInclude.Include.NON_NULL) BigDecimal nombre,
            @JsonInclude(JsonInclude.Include.NON_NULL) String texte,
            @JsonInclude(JsonInclude.Include.NON_NULL) String unite,
            @JsonInclude(JsonInclude.Include.NON_NULL) String uniteLibelle,
            String periode, LocalDate debut, LocalDate fin,
            @JsonInclude(JsonInclude.Include.NON_NULL) LocalDate publieLe) {
    }
}
