package io.argos.catalog;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Catalogue de fiches déclarées par identifiant et chargées au démarrage (médias, univers) : les fiches que la configuration
 * liste, validées ({@link FichesPubliees#chargees}), moins celles que l'exploitant retire. Une fiche invalide empêche le
 * serveur de démarrer ; sans fiche déclarée, le catalogue est vide.
 *
 * @param <T> type des fiches
 */
public abstract class CatalogueDeFiches<T> {

    private final FichesPubliees<T> publiees;

    /**
     * @param lecture    lecture des fiches du catalogue, par identifiant
     * @param mapper     lecteur JSON de l'application, copié sans tolérance des propriétés inconnues
     * @param fiches     identifiants déclarés en configuration, dans l'ordre de publication
     * @param retires    identifiants que l'exploitant retire
     * @param validateur erreurs des fiches lues ; liste vide si elles sont valides
     */
    protected CatalogueDeFiches(LectureFiches<T> lecture, ObjectMapper mapper, List<String> fiches, Set<String> retires,
            Function<List<T>, List<String>> validateur) {
        this.publiees = FichesPubliees.chargees(lecture, mapper, fiches, retires, validateur);
    }

    /**
     * Constructeur du mandataire CDI d'un catalogue {@code @ApplicationScoped} : le mandataire délègue chaque appel à
     * l'instance chargée et ne lit jamais ses propres fiches, vides.
     */
    protected CatalogueDeFiches() {
        this.publiees = new FichesPubliees<>(List.of(), Set.of(), Object::toString);
    }

    /** Fiches publiées, dans l'ordre de déclaration. */
    public List<T> publies() {
        return publiees.publies();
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
