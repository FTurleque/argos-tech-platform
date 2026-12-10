package io.argos.api;

import com.fasterxml.jackson.annotation.JsonInclude;

import org.eclipse.microprofile.openapi.annotations.media.Schema;

/**
 * Baromètre suivi par l'appelant (EMP-03) : un métier du ROME et un territoire de France, avec le nombre de personnes qui le
 * suivent à partir de 5 (EMP-07).
 *
 * @param codeRome         code ROME du métier
 * @param intitule         intitulé du métier dans la copie du ROME
 * @param territoire       code du territoire : {@code FR}, {@code REG-<code>} ou {@code DEP-<code>}
 * @param territoireLibelle nom du territoire
 * @param comptes          nombre de comptes qui suivent le baromètre, absent sous le seuil de 5
 */
@Schema(name = "BarometreVue", description = "Baromètre suivi : métier, territoire de France et nombre de personnes à partir de 5")
public record BarometreVue(String codeRome, String intitule, String territoire, String territoireLibelle,
        @JsonInclude(JsonInclude.Include.NON_NULL)
        @Schema(description = "Nombre de comptes qui suivent le baromètre ; absent sous le seuil de 5 (EMP-07)")
        Integer comptes) {
}
