package io.argos.catalog.sujet;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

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

    private static final Pattern DIACRITIQUES = Pattern.compile("\\p{M}+");

    public RegleSelection {
        rubriquesSource = copie(rubriquesSource);
        termesInclus = copie(termesInclus);
        termesExclus = copie(termesExclus);
        exemplesPertinents = copie(exemplesPertinents);
        exemplesHorsSujet = copie(exemplesHorsSujet);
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
        String rubriqueNormalisee = normaliser(rubrique);
        boolean rubriqueLue = rubriquesSource.stream().anyMatch(lue -> rubriqueNormalisee.equals(normaliser(lue)));
        String titreNormalise = normaliser(titre);
        return rubriqueLue && contientUn(titreNormalise, termesInclus) && !contientUn(titreNormalise, termesExclus);
    }

    private static boolean contientUn(String texteNormalise, List<String> termes) {
        return termes.stream().anyMatch(terme -> contientMot(texteNormalise, normaliser(terme)));
    }

    /** Vrai si le terme figure dans le texte comme mot entier (ni lettre ni chiffre de part et d'autre). */
    private static boolean contientMot(String texteNormalise, String termeNormalise) {
        return !termeNormalise.isEmpty() && Pattern
                .compile("(?<![\\p{L}\\p{N}])" + Pattern.quote(termeNormalise) + "(?![\\p{L}\\p{N}])")
                .matcher(texteNormalise).find();
    }

    private static String normaliser(String texte) {
        String decompose = Normalizer.normalize(texte == null ? "" : texte, Normalizer.Form.NFD);
        return DIACRITIQUES.matcher(decompose).replaceAll("").toLowerCase(Locale.ROOT).strip();
    }

    private static <T> List<T> copie(List<T> valeurs) {
        // List.copyOf refuse les éléments null : le validateur doit pouvoir les signaler.
        return valeurs == null ? List.of() : Collections.unmodifiableList(new ArrayList<>(valeurs));
    }
}
