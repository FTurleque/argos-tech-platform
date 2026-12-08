package io.argos.catalog;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Lecture des fichiers JSON versionnés du catalogue (manifestes de profils, fiches de sujets) : ouverture d'une ressource
 * du classpath et copie des listes qu'ils déclarent. Ne porte aucune règle de validation : chaque catalogue contrôle ce
 * qu'il a lu.
 */
public final class LectureCatalogue {

    private LectureCatalogue() {
    }

    /**
     * Contenu d'une ressource du classpath, lu comme {@code type}.
     *
     * @param mapper    lecteur JSON, configuré par l'appelant
     * @param ressource chemin de la ressource, par exemple {@code catalog/sujets/java.json}
     * @param type      type du contenu
     * @throws FileNotFoundException si la ressource n'existe pas
     * @throws IOException           si la ressource est illisible ou ne correspond pas au type
     */
    public static <T> T ressource(ObjectMapper mapper, String ressource, Class<T> type) throws IOException {
        ClassLoader chargeur = Thread.currentThread().getContextClassLoader();
        try (InputStream flux = chargeur.getResourceAsStream(ressource)) {
            if (flux == null) {
                throw new FileNotFoundException(ressource);
            }
            return mapper.readValue(flux, type);
        }
    }

    /**
     * Copie non modifiable d'une liste lue, vide si elle est absente. Les éléments {@code null} sont conservés pour que
     * le validateur du catalogue les signale ({@code List.copyOf} les refuserait).
     */
    public static <T> List<T> copie(List<T> valeurs) {
        return valeurs == null ? List.of() : Collections.unmodifiableList(new ArrayList<>(valeurs));
    }
}
