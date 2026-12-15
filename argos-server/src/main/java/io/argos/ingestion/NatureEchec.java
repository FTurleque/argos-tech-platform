package io.argos.ingestion;

/** Nature d'un motif d'échec d'une source externe : ce qu'il dit de l'état de santé de la source ({@link EtatSource}). */
public enum NatureEchec {
    /** Aucune requête n'est partie (configuration absente, débit local, file pleine) : l'état de la source est inchangé. */
    LOCAL,
    /** La source répond que l'objet n'existe pas (404) : c'est une réponse, comptée comme une réussite. */
    ABSENCE,
    /** La source a échoué : l'échec est compté et journalisé. */
    ECHEC
}
