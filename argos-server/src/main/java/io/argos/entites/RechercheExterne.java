package io.argos.entites;

import java.util.List;

/**
 * Port de recherche d'entités auprès d'une source externe (TMDB, ENT-02) : chaque source branchée répond pour les types
 * qu'elle connaît. {@link RechercheEntites} interroge les sources branchées ; une source qui ne répond pas, ou aucune source
 * branchée, fait restituer les fiches locales seules avec la mention « recherche externe indisponible » (ENT-02-S2).
 *
 * <p>Une implémentation interroge l'extérieur : elle borne sa durée et la taille des réponses, et rend des noms et des
 * indices en texte brut, données externes non fiables que l'appelant n'interprète jamais.
 */
@FunctionalInterface
public interface RechercheExterne {

    /**
     * Vrai si la source cherche des entités du type demandé ({@code null} pour tous) : une source qui n'en cherche pas n'est
     * pas interrogée et ne compte pas parmi celles qui ont répondu (ENT-02-S2). Par défaut, une source cherche tous les types.
     */
    default boolean concerne(TypeEntite type) {
        return true;
    }

    /**
     * Entités de la source dont le nom correspond au texte.
     *
     * @param texte texte cherché, de 2 à {@value RechercheEntites#TEXTE_MAX} caractères
     * @param type  type demandé, ou {@code null} pour tous
     * @throws RechercheExterneIndisponibleException si la source ne répond pas ou répond de façon inexploitable
     */
    List<CandidatExterne> chercher(String texte, TypeEntite type) throws RechercheExterneIndisponibleException;
}
