package io.argos.aigateway;

import java.sql.Timestamp;
import java.time.Instant;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import io.argos.conservation.RegleConservation;
import io.argos.conservation.SuppressionParLots;

/**
 * Règle de conservation des résumés IA des éléments de veille ({@code argos.conservation.resumes-ia}, DATA-0056, EXP-17) :
 * un résumé créé avant la limite est supprimé par lots, lus par l'index {@code ia_resume_cree_le}. Un élément consulté
 * de nouveau après la purge obtient un nouveau résumé, demandé à la passerelle sous ses quotas.
 */
@ApplicationScoped
public class ConservationResumesIa implements RegleConservation {

    @Inject
    SuppressionParLots suppression;

    @Override
    public String nom() {
        return "resumes-ia";
    }

    @Override
    public long purger(Instant limite) {
        return suppression.supprimer("DELETE FROM ia_resume WHERE (nature, element_id, version_prompt) IN"
                + " (SELECT nature, element_id, version_prompt FROM ia_resume WHERE cree_le < ? LIMIT ?)",
                Timestamp.from(limite));
    }
}
