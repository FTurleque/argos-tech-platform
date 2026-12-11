package io.argos.signal.web;

import java.util.UUID;

/**
 * Périmètre d'une actualité, celui de la source qui la reçoit : un espace, un propriétaire, ou aucun pour une source
 * éditoriale du catalogue de sujets (ADR-0050). Il fixe l'index unique partiel visé à l'insertion et la lecture de
 * l'actualité existante de même empreinte.
 *
 * @param conflit clause {@code ON CONFLICT} de l'insertion
 * @param lecture requête de l'actualité existante, liée à la clé (si elle existe) puis à l'empreinte
 * @param cle     espace ou propriétaire ; {@code null} pour le catalogue
 */
record PerimetreActualite(String conflit, String lecture, UUID cle) {

    private static final PerimetreActualite CATALOGUE = new PerimetreActualite(
            "ON CONFLICT (empreinte) WHERE espace_id IS NULL AND proprietaire_id IS NULL DO NOTHING",
            "SELECT id FROM actualite WHERE espace_id IS NULL AND proprietaire_id IS NULL AND empreinte = ?", null);

    /** Périmètre de la source : son espace, sinon son propriétaire, sinon le catalogue. */
    static PerimetreActualite deLaSource(UUID espaceId, UUID proprietaireId) {
        if (espaceId != null) {
            return new PerimetreActualite("ON CONFLICT (espace_id, empreinte) WHERE espace_id IS NOT NULL DO NOTHING",
                    "SELECT id FROM actualite WHERE espace_id = ? AND empreinte = ?", espaceId);
        }
        if (proprietaireId != null) {
            return new PerimetreActualite(
                    "ON CONFLICT (proprietaire_id, empreinte) WHERE proprietaire_id IS NOT NULL DO NOTHING",
                    "SELECT id FROM actualite WHERE proprietaire_id = ? AND empreinte = ?", proprietaireId);
        }
        return CATALOGUE;
    }
}
