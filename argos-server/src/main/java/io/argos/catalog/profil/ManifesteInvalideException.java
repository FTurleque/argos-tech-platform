package io.argos.catalog.profil;

import java.util.List;

/** Manifeste de profil refusé au chargement du catalogue. */
public class ManifesteInvalideException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final transient List<String> erreurs;

    public ManifesteInvalideException(String source, List<String> erreurs) {
        this(source, erreurs, null);
    }

    /** Manifeste refusé à cause d'une erreur, gardée en cause. */
    public ManifesteInvalideException(String source, List<String> erreurs, Throwable cause) {
        super("Manifeste de profil invalide (" + source + ") : " + String.join(" ; ", erreurs), cause);
        this.erreurs = List.copyOf(erreurs);
    }

    List<String> erreurs() {
        return erreurs;
    }
}
