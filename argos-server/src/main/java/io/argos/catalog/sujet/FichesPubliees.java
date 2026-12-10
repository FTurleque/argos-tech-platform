package io.argos.catalog.sujet;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Fiches déclarées d'un catalogue (sujets, médias, univers), moins celles que l'exploitant retire : une fiche retirée
 * n'est plus publiée.
 *
 * @param <T> type des fiches
 */
public final class FichesPubliees<T> {

    private final List<T> declarees;
    private final Set<String> retires;
    private final Function<T, String> identifiantDe;

    /** Fiches déjà validées, dans l'ordre de déclaration. */
    public FichesPubliees(List<T> declarees, Set<String> retires, Function<T, String> identifiantDe) {
        this.declarees = List.copyOf(declarees);
        this.retires = Set.copyOf(retires);
        this.identifiantDe = identifiantDe;
    }

    /**
     * Fiches des identifiants déclarés, lues sans propriété inconnue puis validées : une erreur de validation lève
     * {@link FicheInvalideException} et empêche le serveur de démarrer.
     */
    public static <T> FichesPubliees<T> validees(LectureFiches<T> lecture, ObjectMapper mapper,
            List<String> identifiants, Set<String> retires, Function<List<T>, List<String>> validateur) {
        List<T> fiches = lecture.lire(mapper.copy().enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES), identifiants);
        List<String> erreurs = validateur.apply(fiches);
        if (!erreurs.isEmpty()) {
            throw new FicheInvalideException(lecture.catalogue(), erreurs, null);
        }
        return new FichesPubliees<>(fiches, retires, lecture.identifiantDe());
    }

    /** Fiches publiées, dans l'ordre de déclaration. */
    public List<T> publies() {
        return declarees.stream().filter(fiche -> !retires.contains(identifiantDe.apply(fiche))).toList();
    }

    /** Fiche publiée de cet identifiant ; vide pour une fiche inconnue ou retirée. */
    public Optional<T> trouver(String identifiant) {
        return publies().stream().filter(fiche -> identifiantDe.apply(fiche).equals(identifiant)).findFirst();
    }

    /**
     * Fiche déclarée de cet identifiant, publiée ou retirée : ce qu'elle décrit vaut encore pour les données déjà
     * collectées. Vide pour une fiche inconnue.
     */
    public Optional<T> declaree(String identifiant) {
        return declarees.stream().filter(fiche -> identifiantDe.apply(fiche).equals(identifiant)).findFirst();
    }
}
