package io.argos.entites;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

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

    /**
     * Titres des œuvres de chacune des entités. Une source qui lit en base surcharge cette méthode pour répondre en un
     * nombre constant de requêtes ; la version par défaut interroge l'entité une à une.
     */
    default Map<IdentifiantEntite, List<String>> oeuvresDe(Collection<IdentifiantEntite> entites) {
        Map<IdentifiantEntite, List<String>> oeuvres = new LinkedHashMap<>();
        entites.forEach(entite -> oeuvres.put(entite, oeuvres(entite)));
        return oeuvres;
    }
}
