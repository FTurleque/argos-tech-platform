package io.argos.ingestion.francetravail;

import java.time.Duration;

/**
 * Échec d'un appel à l'API Marché du travail. Le message nomme le motif et le statut, jamais l'adresse, un identifiant du
 * client OAuth2, un jeton, un code de métier ni un territoire : il peut être journalisé et rendu tel quel.
 */
public class ErreurMarcheTravail extends RuntimeException {

    private static final long serialVersionUID = 1L;

    /** Cause de l'échec, de quoi décider de reporter, d'arrêter un passage ou de renoncer. */
    public enum Motif {
        /** Adresse, identifiants ou ressource non réglés : aucune requête n'est partie. */
        NON_CONFIGUREE,
        /** Débit local atteint : aucune requête n'est partie. */
        DEBIT_LOCAL,
        /** Jeton refusé ou inexploitable : identifiants, portée ou service d'authentification en cause. */
        JETON_REFUSE,
        /** Accès refusé aux données (401, 403) : le jeton est oublié. */
        REFUSEE,
        /** Limite d'appels de l'API atteinte (429). */
        LIMITEE,
        /** Erreur de l'API (5xx). */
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

    public ErreurMarcheTravail(Motif motif, String message) {
        this(motif, message, null, null);
    }

    public ErreurMarcheTravail(Motif motif, String message, Throwable cause, Duration reessayerApres) {
        super(message, cause);
        this.motif = motif;
        this.reessayerApres = reessayerApres;
    }

    public Motif motif() {
        return motif;
    }

    /** Délai demandé par l'API avant de réessayer ({@code Retry-After}), ou {@code null}. */
    public Duration reessayerApres() {
        return reessayerApres;
    }
}
