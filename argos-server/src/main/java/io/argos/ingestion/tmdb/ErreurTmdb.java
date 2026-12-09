package io.argos.ingestion.tmdb;

import java.time.Duration;

/**
 * Échec d'un appel à TMDB. Le message nomme le motif et le statut, jamais l'adresse complète ni la clé d'API : il peut
 * être journalisé et rendu tel quel.
 */
public class ErreurTmdb extends RuntimeException {

    private static final long serialVersionUID = 1L;

    /** Cause de l'échec, de quoi décider de reporter, d'arrêter un passage ou de renoncer. */
    public enum Motif {
        /** Aucune clé d'API configurée : aucune requête n'est partie. */
        CLE_ABSENTE,
        /** Débit local atteint : aucune requête n'est partie. */
        DEBIT_LOCAL,
        /** Clé refusée (401, 403). */
        REFUSEE,
        /** Objet inconnu de TMDB (404) : la source répond, l'objet n'existe pas ou plus. */
        INTROUVABLE,
        /** Limite de débit de TMDB atteinte (429). */
        LIMITEE,
        /** Erreur de TMDB (5xx). */
        ERREUR_SERVEUR,
        /** Délai dépassé. */
        DELAI,
        /** Source injoignable ou appel interrompu. */
        INJOIGNABLE,
        /** Statut ou contenu inattendu, y compris une redirection, qui n'est jamais suivie. */
        REPONSE_INVALIDE,
        /** Réponse au-delà de la taille maximale. */
        REPONSE_TROP_VOLUMINEUSE
    }

    private final Motif motif;
    private final transient Duration reessayerApres;

    public ErreurTmdb(Motif motif, String message) {
        this(motif, message, null, null);
    }

    public ErreurTmdb(Motif motif, String message, Throwable cause, Duration reessayerApres) {
        super(message, cause);
        this.motif = motif;
        this.reessayerApres = reessayerApres;
    }

    public Motif motif() {
        return motif;
    }

    /** Délai demandé par TMDB avant de réessayer ({@code Retry-After}), ou {@code null}. */
    public Duration reessayerApres() {
        return reessayerApres;
    }
}
