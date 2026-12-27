package io.argos.commun;

/**
 * Ressource absente du point de vue du compte courant, sans refus d'accès à un espace : réponse
 * « introuvable », non journalisée (par exemple une invitation qui ne lui est pas adressée).
 */
public class Introuvable extends RuntimeException {

    /**
     * Texte commun à une ressource absente et à une ressource hors du périmètre de l'appelant ({@link AccesRefuse}) : la
     * réponse ne dit pas si la ressource existe.
     */
    static final String MESSAGE_NEUTRE = "Ressource introuvable.";

    /** Ressource absente, avec la réponse d'une ressource existante hors du périmètre de l'appelant. */
    public Introuvable() {
        this(MESSAGE_NEUTRE);
    }

    public Introuvable(String message) {
        super(message);
    }
}
