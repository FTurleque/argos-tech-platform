package io.argos.catalog.media;

import java.util.List;

import io.argos.catalog.LectureCatalogue;
import io.argos.catalog.TexteComparable;

/**
 * Règle qui choisit, parmi les articles du flux d'un média, ceux qu'il retient (ENT-08, SUJ-09).
 *
 * <p>Un article est retenu quand son titre contient au moins un des {@code termesInclus} et aucun des
 * {@code termesExclus}. La comparaison ignore la casse et les accents et porte sur des mots entiers. Les exemples sont
 * rejoués par {@link ValidateurMedias} à chaque chargement du catalogue ; les signalements « hors sujet » de l'exploitant
 * viennent s'y ajouter (ENT-09-S4).
 *
 * @param termesInclus        termes dont l'un au moins figure dans le titre d'un article retenu
 * @param termesExclus        termes dont la présence dans le titre écarte l'article
 * @param exemplesPertinents  titres d'articles que la règle doit retenir
 * @param exemplesHorsSujet   titres d'articles que la règle doit écarter
 */
public record RegleMedia(List<String> termesInclus, List<String> termesExclus, List<String> exemplesPertinents,
        List<String> exemplesHorsSujet) {

    public RegleMedia {
        termesInclus = LectureCatalogue.copie(termesInclus);
        termesExclus = LectureCatalogue.copie(termesExclus);
        exemplesPertinents = LectureCatalogue.copie(exemplesPertinents);
        exemplesHorsSujet = LectureCatalogue.copie(exemplesHorsSujet);
    }

    /** Vrai si le média retient l'article de ce titre ; un titre absent n'est jamais retenu. */
    public boolean retient(String titre) {
        if (titre == null) {
            return false;
        }
        String titreNormalise = TexteComparable.normaliser(titre);
        return TexteComparable.contientUnTerme(titreNormalise, termesInclus)
                && !TexteComparable.contientUnTerme(titreNormalise, termesExclus);
    }
}
