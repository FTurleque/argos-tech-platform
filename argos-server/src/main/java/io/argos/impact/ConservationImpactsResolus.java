package io.argos.impact;

import java.time.Instant;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import io.argos.commun.Conversions;
import io.argos.conservation.RegleConservation;
import io.argos.conservation.SuppressionParLots;

/**
 * Règle de conservation des impacts résolus ({@code argos.conservation.impacts-resolus}, DATA-0056, EXP-26, COR-11) : un
 * impact {@code RESOLU} dont la dernière transition est une résolution par le système, antérieure à la limite, est
 * supprimé avec son historique ({@code ON DELETE CASCADE}). Un impact écarté ou résolu par un utilisateur porte une
 * décision humaine et n'est jamais supprimé ; un impact supprimé puis de nouveau vérifié est recréé ouvert (COR-07).
 */
@ApplicationScoped
public class ConservationImpactsResolus implements RegleConservation {

    /** Un lot d'impacts supprimables ; paramètres : limite (deux fois), taille du lot. */
    private static final String SUPPRESSION = """
            DELETE FROM project_impact WHERE id IN (SELECT i.id FROM project_impact i
              WHERE i.state = 'RESOLU' AND i.updated_at < ?
                AND EXISTS (SELECT 1 FROM (SELECT t.actor_system, t.to_state, t.occurred_at
                                           FROM project_impact_transition t WHERE t.impact_id = i.id
                                           ORDER BY t.occurred_at DESC, t.id DESC LIMIT 1) derniere
                            WHERE derniere.actor_system AND derniere.to_state = 'RESOLU' AND derniere.occurred_at < ?)
              LIMIT ?)
            """;

    @Inject
    SuppressionParLots suppression;

    @Override
    public String nom() {
        return "impacts-resolus";
    }

    @Override
    public long purger(Instant limite) {
        Object horodatage = Conversions.utc(limite);
        return suppression.supprimer(SUPPRESSION, horodatage, horodatage);
    }
}
