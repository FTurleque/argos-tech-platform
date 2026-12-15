package io.argos.ingestion.musicbrainz;

import java.time.Duration;

import io.argos.ingestion.ErreurSource;
import io.argos.ingestion.MotifSource;
import io.argos.ingestion.NatureEchec;

/**
 * Échec d'un appel à MusicBrainz. Le message nomme le motif et le statut, jamais l'adresse complète ni le contact du
 * {@code User-Agent} : il peut être journalisé et rendu tel quel.
 */
public class ErreurMusicBrainz extends ErreurSource {

    private static final long serialVersionUID = 1L;

    /** Cause de l'échec, de quoi décider d'attendre, d'arrêter un passage ou de renoncer. */
    public enum Motif implements MotifSource {
        /** Aucun contact configuré pour le {@code User-Agent} : aucune requête n'est partie. */
        CONTACT_ABSENT(NatureEchec.LOCAL),
        /** La file des requêtes de l'instance n'a pas libéré de créneau dans le délai accordé : aucune requête n'est partie. */
        FILE_PLEINE(NatureEchec.LOCAL),
        /** Objet inconnu de MusicBrainz (404) : la source répond, l'objet n'existe pas ou plus. */
        INTROUVABLE(NatureEchec.ABSENCE),
        /** Débit refusé par MusicBrainz (503, 429) après les reprises. */
        LIMITEE(NatureEchec.ECHEC),
        /** Erreur de MusicBrainz (5xx autre que 503). */
        ERREUR_SERVEUR(NatureEchec.ECHEC),
        /** Requête refusée (400, 401, 403). */
        REFUSEE(NatureEchec.ECHEC),
        /** Délai dépassé. */
        DELAI(NatureEchec.ECHEC),
        /** Source injoignable ou appel interrompu. */
        INJOIGNABLE(NatureEchec.ECHEC),
        /** Statut ou contenu inattendu, y compris une redirection que le client ne suit pas. */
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

    public ErreurMusicBrainz(Motif motif, String message) {
        this(motif, message, null, null);
    }

    public ErreurMusicBrainz(Motif motif, String message, Throwable cause, Duration reessayerApres) {
        super(message, cause, reessayerApres);
        this.motif = motif;
    }

    @Override
    public Motif motif() {
        return motif;
    }
}
