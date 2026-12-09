package io.argos.catalog.sujet;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

import com.fasterxml.jackson.databind.ObjectMapper;

import io.argos.catalog.LectureCatalogue;

/**
 * Lecture des fiches d'un catalogue déclarées par identifiant (sujets, médias, univers) : la fiche {@code <identifiant>}
 * est la ressource {@code <dossier><identifiant>.json}, et son champ « identifiant » reprend le nom du fichier. Une fiche
 * absente, illisible ou mal nommée lève {@link FicheInvalideException} ; les autres règles restent au validateur de chaque
 * catalogue.
 *
 * @param catalogue     nom du catalogue au pluriel, repris dans l'erreur, par exemple {@code médias}
 * @param dossier       dossier des fiches dans le classpath, terminé par une barre oblique
 * @param type          type des fiches
 * @param identifiantDe identifiant déclaré par une fiche lue
 * @param <T>           type des fiches
 */
public record LectureFiches<T>(String catalogue, String dossier, Class<T> type, Function<T, String> identifiantDe) {

    /** Fiches des identifiants, dans l'ordre de déclaration. */
    public List<T> lire(ObjectMapper mapper, List<String> identifiants) {
        List<T> fiches = new ArrayList<>();
        for (String identifiant : identifiants) {
            fiches.add(lire(mapper, identifiant));
        }
        return fiches;
    }

    private T lire(ObjectMapper mapper, String identifiant) {
        String ressource = dossier + identifiant + ".json";
        try {
            T fiche = LectureCatalogue.ressource(mapper, ressource, type);
            String declare = identifiantDe.apply(fiche);
            if (!identifiant.equals(declare)) {
                throw refus(ressource + " : champ « identifiant » : " + declare + " diffère du nom du fichier", null);
            }
            return fiche;
        } catch (FileNotFoundException absente) {
            throw refus(ressource + " : ressource absente", null);
        } catch (IOException erreur) {
            throw refus(ressource + " : lecture impossible : " + erreur.getMessage(), erreur);
        }
    }

    private FicheInvalideException refus(String erreur, Throwable cause) {
        return new FicheInvalideException(catalogue, List.of(erreur), cause);
    }
}
