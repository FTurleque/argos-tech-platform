package io.argos.ingestion.francetravail;

import java.time.Duration;

import io.argos.ingestion.ErreurSource;
import io.argos.ingestion.MotifSource;
import io.argos.ingestion.NatureEchec;

/**
 * Échec d'un appel à l'API Marché du travail. Le message nomme le motif et le statut, jamais l'adresse, un identifiant du
 * client OAuth2, un jeton, un code de métier ni un territoire : il peut être journalisé et rendu tel quel.
 */
public class ErreurMarcheTravail extends ErreurSource {

    private static final long serialVersionUID = 1L;

    /** Cause de l'échec, de quoi décider de reporter, d'arrêter un passage ou de renoncer. */
    public enum Motif implements MotifSource {
        /** Adresse, identifiants ou ressource non réglés : aucune requête n'est partie. */
        NON_CONFIGUREE(NatureEchec.LOCAL),
        /** Débit local atteint : aucune requête n'est partie. */
        DEBIT_LOCAL(NatureEchec.LOCAL),
        /** Jeton refusé ou inexploitable : identifiants, portée ou service d'authentification en cause. */
        JETON_REFUSE(NatureEchec.ECHEC),
        /** Accès refusé aux données (401, 403) : le jeton est oublié. */
        REFUSEE(NatureEchec.ECHEC),
        /** Limite d'appels de l'API atteinte (429). */
        LIMITEE(NatureEchec.ECHEC),
        /** Erreur de l'API (5xx). */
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

    public ErreurMarcheTravail(Motif motif, String message) {
        this(motif, message, null, null);
    }

    public ErreurMarcheTravail(Motif motif, String message, Throwable cause, Duration reessayerApres) {
        super(message, cause, reessayerApres);
        this.motif = motif;
    }

    @Override
    public Motif motif() {
        return motif;
    }
}
