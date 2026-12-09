package io.argos.entites;

/** La source externe de recherche ne répond pas, ou sa réponse est inexploitable (ENT-02-S2). */
public class RechercheExterneIndisponibleException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public RechercheExterneIndisponibleException(String message) {
        super(message);
    }

    public RechercheExterneIndisponibleException(String message, Throwable cause) {
        super(message, cause);
    }
}
