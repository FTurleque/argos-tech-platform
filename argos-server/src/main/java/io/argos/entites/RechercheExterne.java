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
     * Entités de la source dont le nom correspond au texte.
     *
     * @param texte texte cherché, de 2 à {@value RechercheEntites#TEXTE_MAX} caractères
     * @param type  type demandé, ou {@code null} pour tous
     * @throws RechercheExterneIndisponibleException si la source ne répond pas ou répond de façon inexploitable
     */
    List<CandidatExterne> chercher(String texte, TypeEntite type) throws RechercheExterneIndisponibleException;
}
