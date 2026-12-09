package io.argos.entites;

import java.util.Optional;

/**
 * Port de résolution d'une entité auprès d'une source (TMDB, fiches locales) : chaque source branchée répond pour les
 * identifiants qu'elle connaît. {@link RegistreEntites} interroge les sources branchées dans l'ordre où le conteneur les
 * donne, et garde la première réponse.
 */
@FunctionalInterface
public interface ResolutionEntites {

    /** Fiche de l'entité, ou vide si cette source ne connaît pas l'identifiant. */
    Optional<FicheEntite> resoudre(IdentifiantEntite identifiant);
}
