package io.argos.catalog.sujet;

import java.util.List;

/** Fiches de sujets refusées au chargement du catalogue : chaque erreur nomme le fichier et le champ fautifs. */
public class FicheInvalideException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public FicheInvalideException(List<String> erreurs) {
        this(erreurs, null);
    }

    /** Fiche refusée à cause d'une erreur de lecture, gardée en cause. */
    public FicheInvalideException(List<String> erreurs, Throwable cause) {
        super("Catalogue de sujets invalide : " + String.join(" ; ", erreurs), cause);
    }
}
