package io.argos.ingestion;

import java.time.Duration;

/**
 * Échec d'un appel à une source externe : un motif propre à la source et, le cas échéant, le délai que la source demande
 * avant de réessayer. Le message nomme la source, le motif ou le statut, jamais l'adresse complète ni un secret : il peut
 * être journalisé et rendu tel quel.
 */
public abstract class ErreurSource extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final transient Duration reessayerApres;

    protected ErreurSource(String message, Throwable cause, Duration reessayerApres) {
        super(message, cause);
        this.reessayerApres = reessayerApres;
    }

    /** Cause de l'échec, de quoi décider de reporter, d'arrêter un passage ou de renoncer. */
    public abstract MotifSource motif();

    /** Délai demandé par la source avant de réessayer ({@code Retry-After}), ou {@code null}. */
    public Duration reessayerApres() {
        return reessayerApres;
    }
}
