package io.argos.signal;

import java.time.Instant;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import io.argos.commun.Conversions;
import io.argos.conservation.RegleConservation;
import io.argos.conservation.SuppressionParLots;

/**
 * Règle de conservation des versions d'avis ({@code argos.conservation.versions-avis}, DATA-0056, EXP-26) : une version
 * collectée avant la limite est supprimée, selon l'âge seul, sauf si elle est la version courante, une version
 * précédente ou une version citée par un impact. Les versions précédentes gardées (COL-03-S2) sont celle de numéro
 * immédiatement inférieur à la courante et la plus haute autre que la courante : la même quand la courante est la plus
 * haute, distinctes quand la source est revenue à un contenu antérieur.
 */
@ApplicationScoped
public class ConservationVersionsAvis implements RegleConservation {

    /** Un lot de versions supprimables ; paramètres : limite, taille du lot. */
    private static final String SUPPRESSION = """
            DELETE FROM signal_version WHERE id IN (SELECT v.id FROM signal_version v
              JOIN signal s ON s.id = v.signal_id
              JOIN signal_version courante ON courante.id = s.current_version_id
              WHERE v.collected_at < ? AND v.id <> s.current_version_id
                AND EXISTS (SELECT 1 FROM signal_version haute WHERE haute.signal_id = v.signal_id
                              AND haute.version_no > v.version_no AND haute.id <> s.current_version_id)
                AND (v.version_no > courante.version_no
                     OR EXISTS (SELECT 1 FROM signal_version entre WHERE entre.signal_id = v.signal_id
                                  AND entre.version_no > v.version_no AND entre.version_no < courante.version_no))
                AND NOT EXISTS (SELECT 1 FROM impact_version_citee_public citee WHERE citee.signal_version_id = v.id)
              LIMIT ?)
            """;

    @Inject
    SuppressionParLots suppression;

    @Override
    public String nom() {
        return "versions-avis";
    }

    @Override
    public long purger(Instant limite) {
        return suppression.supprimer(SUPPRESSION, Conversions.utc(limite));
    }
}
