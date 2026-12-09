package io.argos.entites;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import io.argos.catalog.TexteComparable;

/**
 * Indices qui rattachent un article à une entité suivie (ENT-09) : le nom ou un alias de l'entité (un seul indice, même si
 * le nom et un alias sont cités), une œuvre de l'entité, et pour une personne une fonction (un seul indice, même si
 * plusieurs sont citées). Un article se rattache à
 * partir de {@value #INDICES_MINIMUM} indices. Les termes se comparent sans casse ni accents, par mots entiers ; l'indice
 * rendu garde la graphie de l'entité.
 */
final class IndicesRattachement {

    /** Nombre d'indices à partir duquel un article se rattache à une entité. */
    static final int INDICES_MINIMUM = 2;

    /**
     * Entité candidate au rattachement.
     *
     * @param identifiant identifiant de l'entité
     * @param nom         nom
     * @param alias       autres noms
     * @param oeuvres     titres de ses œuvres
     */
    record CandidatEntite(IdentifiantEntite identifiant, String nom, List<String> alias, List<String> oeuvres) {
    }

    private IndicesRattachement() {
    }

    /** Indices de l'entité cités dans le texte, dans l'ordre nom, œuvres, fonction. */
    static List<String> indices(CandidatEntite candidat, String texte) {
        return indicesDansTexteNormalise(candidat, TexteComparable.normaliser(texte));
    }

    /**
     * Indices de l'entité cités dans un texte déjà passé par {@link TexteComparable#normaliser}. Une personne n'a aucun
     * indice si son nom ou un alias n'est pas cité : ses œuvres et sa fonction sont communes à beaucoup d'autres
     * personnes ; pour elle, plusieurs fonctions citées ne font qu'un indice.
     */
    static List<String> indicesDansTexteNormalise(CandidatEntite candidat, String normalise) {
        Optional<String> nom = nom(candidat, normalise);
        boolean personne = candidat.identifiant().source() == SourceEntite.TMDB_PERSONNE;
        if (personne && nom.isEmpty()) {
            return List.of();
        }
        List<String> indices = new ArrayList<>();
        nom.ifPresent(indices::add);
        indices.addAll(oeuvres(candidat, normalise));
        if (personne) {
            fonction(normalise).ifPresent(indices::add);
        }
        return indices;
    }

    private static Optional<String> nom(CandidatEntite candidat, String texte) {
        return noms(candidat).stream().filter(nom -> cite(texte, nom)).findFirst();
    }

    private static List<String> noms(CandidatEntite candidat) {
        List<String> noms = new ArrayList<>();
        noms.add(candidat.nom());
        noms.addAll(candidat.alias());
        return noms;
    }

    /** Œuvres citées, hors celles qui portent le nom ou un alias de l'entité : un même mot ne fait pas deux indices. */
    private static List<String> oeuvres(CandidatEntite candidat, String texte) {
        List<String> noms = noms(candidat).stream().map(TexteComparable::normaliser).toList();
        return candidat.oeuvres().stream()
                .filter(oeuvre -> !noms.contains(TexteComparable.normaliser(oeuvre)) && cite(texte, oeuvre))
                .distinct().toList();
    }

    /** Premier terme de fonction cité, dans l'ordre des fonctions puis de leurs termes. */
    private static Optional<String> fonction(String texte) {
        return Arrays.stream(FonctionPersonne.values()).flatMap(fonction -> fonction.termes().stream())
                .filter(terme -> cite(texte, terme)).findFirst();
    }

    private static boolean cite(String texteNormalise, String terme) {
        return TexteComparable.contientMot(texteNormalise, TexteComparable.normaliser(terme));
    }
}
