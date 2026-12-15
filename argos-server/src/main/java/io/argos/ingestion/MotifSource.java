package io.argos.ingestion;

/**
 * Motif d'échec d'une source externe. Chaque source déclare ses motifs dans sa propre énumération, dont les noms sont
 * visibles (contrôle d'exploitation, rapports de collecte, journaux), et dit la nature de chacun.
 */
public interface MotifSource {

    /** Nom du motif, rendu tel quel par le contrôle d'exploitation. */
    String name();

    /** Ce que le motif dit de l'état de santé de la source. */
    NatureEchec nature();
}
