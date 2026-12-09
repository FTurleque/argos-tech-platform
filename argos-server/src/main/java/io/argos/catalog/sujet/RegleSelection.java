package io.argos.catalog.sujet;

import java.util.List;

import io.argos.catalog.LectureCatalogue;
import io.argos.catalog.TexteComparable;

/**
 * Règle qui choisit, parmi les publications d'une source partagée, celles que retient un sujet (SUJ-09, D5).
 *
 * <p>Une publication est retenue quand sa rubrique figure parmi {@code rubriquesSource}, que son titre contient
 * au moins un des {@code termesInclus} et qu'il ne contient aucun des {@code termesExclus}. La comparaison ignore
 * la casse et les accents et porte sur des mots entiers. Les exemples sont rejoués par
 * {@link ValidateurSujets} à chaque chargement du catalogue.
 *
 * @param rubriquesSource   rubriques de la source que le sujet lit
 * @param termesInclus      termes dont l'un au moins figure dans le titre d'une publication retenue
 * @param termesExclus      termes dont la présence dans le titre écarte la publication
 * @param exemplesPertinents publications que la règle doit retenir
 * @param exemplesHorsSujet publications que la règle doit écarter
 */
public record RegleSelection(List<String> rubriquesSource, List<String> termesInclus, List<String> termesExclus,
        List<ExempleSelection> exemplesPertinents, List<ExempleSelection> exemplesHorsSujet) {

    public RegleSelection {
        rubriquesSource = LectureCatalogue.copie(rubriquesSource);
        termesInclus = LectureCatalogue.copie(termesInclus);
        termesExclus = LectureCatalogue.copie(termesExclus);
        exemplesPertinents = LectureCatalogue.copie(exemplesPertinents);
        exemplesHorsSujet = LectureCatalogue.copie(exemplesHorsSujet);
    }

    /**
     * Vrai si le sujet retient la publication de cette rubrique et de ce titre.
     *
     * @param rubrique rubrique de la source qui porte la publication
     * @param titre    titre de la publication
     */
    public boolean retient(String rubrique, String titre) {
        if (rubrique == null || titre == null) {
            return false;
        }
        String rubriqueNormalisee = TexteComparable.normaliser(rubrique);
        boolean rubriqueLue = rubriquesSource.stream()
                .anyMatch(lue -> rubriqueNormalisee.equals(TexteComparable.normaliser(lue)));
        String titreNormalise = TexteComparable.normaliser(titre);
        return rubriqueLue && TexteComparable.contientUnTerme(titreNormalise, termesInclus)
                && !TexteComparable.contientUnTerme(titreNormalise, termesExclus);
    }
}
