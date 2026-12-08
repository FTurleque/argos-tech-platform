package io.argos.catalog.sujet;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Set;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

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
        ClassLoader chargeur = Thread.currentThread().getContextClassLoader();
        try (InputStream flux = chargeur.getResourceAsStream(RESSOURCE)) {
            if (flux == null) {
                throw new FicheInvalideException(List.of(RESSOURCE + " : ressource absente"));
            }
            return Set.copyOf(mapper.readValue(flux, new TypeReference<List<String>>() { }));
        } catch (IOException erreur) {
            throw new FicheInvalideException(List.of(RESSOURCE + " : lecture impossible : " + erreur.getMessage()),
                    erreur);
        }
    }
}
