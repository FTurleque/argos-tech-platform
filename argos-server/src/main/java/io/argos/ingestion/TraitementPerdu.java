package io.argos.ingestion;

import java.util.UUID;

/**
 * Le traitement de synchronisation n'est plus {@code RUNNING} : il a expiré et un autre lancement l'a remplacé. Le fil
 * qui le portait s'arrête sans le modifier (COL-14).
 */
final class TraitementPerdu extends RuntimeException {

    private static final long serialVersionUID = 1L;

    TraitementPerdu(UUID runId) {
        super("traitement de synchronisation " + runId + " perdu");
    }
}
