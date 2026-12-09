package io.argos.entites;

/** Option de suivi refusée : l'option fautive est nommée (ENT-03-S3). */
public class OptionInvalideException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final String option;

    public OptionInvalideException(String option, String message) {
        super(message);
        this.option = option;
    }

    /** Nom de l'option refusée : {@code evenements}, {@code territoire}, {@code fonctions} ou {@code formats}. */
    public String option() {
        return option;
    }
}
