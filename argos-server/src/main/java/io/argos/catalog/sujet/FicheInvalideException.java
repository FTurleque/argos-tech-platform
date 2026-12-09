package io.argos.catalog.sujet;

import java.util.List;

/**
 * Fiches refusées au chargement d'un catalogue (sujets, médias) : chaque erreur nomme le fichier et le champ fautifs.
 */
public class FicheInvalideException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public FicheInvalideException(List<String> erreurs) {
        this("sujets", erreurs, null);
    }

    /** Fiche de sujet refusée à cause d'une erreur de lecture, gardée en cause. */
    public FicheInvalideException(List<String> erreurs, Throwable cause) {
        this("sujets", erreurs, cause);
    }

    /**
     * Fiche refusée d'un catalogue donné.
     *
     * @param catalogue nom du catalogue au pluriel, par exemple {@code médias}
     * @param cause     erreur de lecture, ou {@code null}
     */
    public FicheInvalideException(String catalogue, List<String> erreurs, Throwable cause) {
        super("Catalogue de " + catalogue + " invalide : " + String.join(" ; ", erreurs), cause);
    }
}
