package io.argos.entites;

import java.util.List;

/**
 * Port des œuvres d'une entité (crédits d'une personne, films d'une saga ou d'un univers), qui fournissent des indices de
 * rattachement d'un article (ENT-09). Chaque source branchée répond pour les entités qu'elle connaît ; les réponses de
 * toutes les sources branchées s'ajoutent. Sans source branchée, une entité n'a aucune œuvre et ne se rattache qu'par son
 * nom ou sa fonction.
 */
@FunctionalInterface
public interface ReferentielOeuvres {

    /** Titres des œuvres de l'entité ; vide si cette source n'en connaît aucune. */
    List<String> oeuvres(IdentifiantEntite entite);
}
