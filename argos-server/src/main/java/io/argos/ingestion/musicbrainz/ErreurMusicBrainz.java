package io.argos.ingestion.musicbrainz;

import java.time.Duration;

/**
 * Échec d'un appel à MusicBrainz. Le message nomme le motif et le statut, jamais l'adresse complète ni le contact du
 * {@code User-Agent} : il peut être journalisé et rendu tel quel.
 */
public class ErreurMusicBrainz extends RuntimeException {

    private static final long serialVersionUID = 1L;

    /** Cause de l'échec, de quoi décider d'attendre, d'arrêter un passage ou de renoncer. */
    public enum Motif {
        /** Aucun contact configuré pour le {@code User-Agent} : aucune requête n'est partie. */
        CONTACT_ABSENT,
        /** La file des requêtes de l'instance n'a pas libéré de créneau dans le délai accordé : aucune requête n'est partie. */
        FILE_PLEINE,
        /** Objet inconnu de MusicBrainz (404) : la source répond, l'objet n'existe pas ou plus. */
        INTROUVABLE,
        /** Débit refusé par MusicBrainz (503, 429) après les reprises. */
        LIMITEE,
        /** Erreur de MusicBrainz (5xx autre que 503). */
        ERREUR_SERVEUR,
        /** Requête refusée (400, 401, 403). */
        REFUSEE,
        /** Délai dépassé. */
        DELAI,
        /** Source injoignable ou appel interrompu. */
        INJOIGNABLE,
        /** Statut ou contenu inattendu, y compris une redirection que le client ne suit pas. */
        REPONSE_INVALIDE,
        /** Réponse au-delà de la taille maximale. */
        REPONSE_TROP_VOLUMINEUSE
    }

    private final Motif motif;
    private final transient Duration reessayerApres;

    public ErreurMusicBrainz(Motif motif, String message) {
        this(motif, message, null, null);
    }

    public ErreurMusicBrainz(Motif motif, String message, Throwable cause, Duration reessayerApres) {
        super(message, cause);
        this.motif = motif;
        this.reessayerApres = reessayerApres;
    }

    public Motif motif() {
        return motif;
    }

    /** Délai demandé par MusicBrainz avant de réessayer ({@code Retry-After}), ou {@code null}. */
    public Duration reessayerApres() {
        return reessayerApres;
    }
}
