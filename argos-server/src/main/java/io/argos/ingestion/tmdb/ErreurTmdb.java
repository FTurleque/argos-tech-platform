package io.argos.ingestion.tmdb;

import java.time.Duration;

import io.argos.ingestion.ErreurSource;
import io.argos.ingestion.MotifSource;
import io.argos.ingestion.NatureEchec;

/**
 * Échec d'un appel à TMDB. Le message nomme le motif et le statut, jamais l'adresse complète ni la clé d'API : il peut
 * être journalisé et rendu tel quel.
 */
public class ErreurTmdb extends ErreurSource {

    private static final long serialVersionUID = 1L;

    /** Cause de l'échec, de quoi décider de reporter, d'arrêter un passage ou de renoncer. */
    public enum Motif implements MotifSource {
        /** Aucune clé d'API configurée : aucune requête n'est partie. */
        CLE_ABSENTE(NatureEchec.LOCAL),
        /** Débit local atteint : aucune requête n'est partie. */
        DEBIT_LOCAL(NatureEchec.LOCAL),
        /** Clé refusée (401, 403). */
        REFUSEE(NatureEchec.ECHEC),
        /** Objet inconnu de TMDB (404) : la source répond, l'objet n'existe pas ou plus. */
        INTROUVABLE(NatureEchec.ABSENCE),
        /** Limite de débit de TMDB atteinte (429). */
        LIMITEE(NatureEchec.ECHEC),
        /** Erreur de TMDB (5xx). */
        ERREUR_SERVEUR(NatureEchec.ECHEC),
        /** Délai dépassé. */
        DELAI(NatureEchec.ECHEC),
        /** Source injoignable ou appel interrompu. */
        INJOIGNABLE(NatureEchec.ECHEC),
        /** Statut ou contenu inattendu, y compris une redirection, qui n'est jamais suivie. */
        REPONSE_INVALIDE(NatureEchec.ECHEC),
        /** Réponse au-delà de la taille maximale. */
        REPONSE_TROP_VOLUMINEUSE(NatureEchec.ECHEC);

        private final NatureEchec nature;

        Motif(NatureEchec nature) {
            this.nature = nature;
        }

        @Override
        public NatureEchec nature() {
            return nature;
        }
    }

    private final Motif motif;

    public ErreurTmdb(Motif motif, String message) {
        this(motif, message, null, null);
    }

    public ErreurTmdb(Motif motif, String message, Throwable cause, Duration reessayerApres) {
        super(message, cause, reessayerApres);
        this.motif = motif;
    }

    @Override
    public Motif motif() {
        return motif;
    }
}
