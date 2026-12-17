package io.argos.catalog;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Stream;

import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Catalogue de fiches déclarées par identifiant et chargées au démarrage (médias, univers) : les fiches que la configuration
 * liste, validées ({@link FichesPubliees#chargees}), moins celles que l'exploitant retire. Une fiche invalide empêche le
 * serveur de démarrer ; sans fiche déclarée, le catalogue est vide. Chaque fiche publiée garde ses noms passés par
 * {@link TexteComparable#normaliser}, calculés au chargement, pour la recherche d'entités par nom (ENT-21-S8).
 *
 * @param <T> type des fiches
 */
public abstract class CatalogueDeFiches<T> {

    /**
     * Fiche publiée avec ses noms normalisés.
     *
     * @param fiche          fiche publiée
     * @param nomsNormalises noms de la fiche (libellé, identifiant, alias) passés par {@link TexteComparable#normaliser}
     * @param <T>            type des fiches
     */
    public record FicheNommee<T>(T fiche, List<String> nomsNormalises) {

        /** Vrai si un nom de la fiche contient le texte, déjà passé par {@link TexteComparable#normaliser}. */
        public boolean contient(String texteNormalise) {
            return nomsNormalises.stream().anyMatch(nom -> nom.contains(texteNormalise));
        }
    }

    /**
     * Fiches qu'un exploitant déclare pour un catalogue.
     *
     * @param fiches  identifiants déclarés en configuration, dans l'ordre de publication
     * @param retires identifiants que l'exploitant retire
     */
    public record Declaration(List<String> fiches, Set<String> retires) {
    }

    private final FichesPubliees<T> publiees;

    private final List<FicheNommee<T>> nommees;

    /**
     * @param lecture    lecture des fiches du catalogue, par identifiant
     * @param mapper     lecteur JSON de l'application, copié sans tolérance des propriétés inconnues
     * @param declaration fiches déclarées et retirées en configuration
     * @param validateur erreurs des fiches lues ; liste vide si elles sont valides
     * @param noms       noms d'une fiche sous lesquels la recherche d'entités la trouve
     */
    protected CatalogueDeFiches(LectureFiches<T> lecture, ObjectMapper mapper, Declaration declaration,
            Function<List<T>, List<String>> validateur, Function<T, Stream<String>> noms) {
        this.publiees = FichesPubliees.chargees(lecture, mapper, declaration.fiches(), declaration.retires(), validateur);
        this.nommees = publiees.publies().stream()
                .map(fiche -> new FicheNommee<>(fiche, noms.apply(fiche).map(TexteComparable::normaliser).toList()))
                .toList();
    }

    /**
     * Constructeur du mandataire CDI d'un catalogue {@code @ApplicationScoped} : le mandataire délègue chaque appel à
     * l'instance chargée et ne lit jamais ses propres fiches, vides.
     */
    protected CatalogueDeFiches() {
        this.publiees = new FichesPubliees<>(List.of(), Set.of(), Object::toString);
        this.nommees = List.of();
    }

    /** Fiches publiées, dans l'ordre de déclaration. */
    public List<T> publies() {
        return publiees.publies();
    }

    /** Fiches publiées avec leurs noms normalisés, dans l'ordre de déclaration. */
    public List<FicheNommee<T>> publiesNommees() {
        return nommees;
    }

    /** Fiche publiée de cet identifiant ; vide pour une fiche inconnue ou retirée. */
    public Optional<T> trouver(String identifiant) {
        return publiees.trouver(identifiant);
    }

    /** Fiche déclarée de cet identifiant, publiée ou retirée ; vide pour une fiche inconnue. */
    protected Optional<T> declaree(String identifiant) {
        return publiees.declaree(identifiant);
    }
}
