package io.argos.catalog.sujet;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

import com.fasterxml.jackson.databind.ObjectMapper;

import io.argos.catalog.FicheInvalideException;
import io.argos.catalog.LectureCatalogue;

/**
 * Noms des icônes que peut désigner une fiche de sujet (SUJ-01-S3, SUJ-07).
 *
 * <p>La liste est la ressource {@value #RESSOURCE}, tableau JSON de noms en minuscules sans accent. L'IHM dessine
 * chaque nom par une icône neutre embarquée : la liste est partagée entre le validateur et l'IHM.
 */
final class IconesSujets {

    /** Ressource du classpath qui liste les noms d'icônes. */
    static final String RESSOURCE = "catalog/icones-sujets.json";

    private IconesSujets() {
    }

    /** Noms d'icônes connus ; {@link FicheInvalideException} si la ressource est absente ou illisible. */
    static Set<String> lire(ObjectMapper mapper) {
        try {
            return Set.copyOf(Arrays.asList(LectureCatalogue.ressource(mapper, RESSOURCE, String[].class)));
        } catch (FileNotFoundException absente) {
            throw new FicheInvalideException(List.of(RESSOURCE + " : ressource absente"), absente);
        } catch (IOException erreur) {
            throw new FicheInvalideException(List.of(RESSOURCE + " : lecture impossible : " + erreur.getMessage()),
                    erreur);
        }
    }
}
