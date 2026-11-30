package io.argos.alerting;

import java.time.Instant;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import io.argos.commun.Conversions;
import io.argos.conservation.RegleConservation;
import io.argos.conservation.SuppressionParLots;

/**
 * Règle de conservation des alertes ({@code argos.conservation.alertes}, ADR-0041, EXP-26) : sont supprimés, au-delà de
 * la durée, les résumés envoyés ou annulés avec leurs éléments, et les alertes immédiates annulées. Une alerte immédiate
 * envoyée, en attente ou en échec porte l'idempotence d'ALR-03 et n'est jamais supprimée ; les rappels et les annonces
 * du radar, dont la clé évite un second envoi, ne le sont pas non plus (décision du porteur du projet, 2026-11-29).
 *
 * <p>Les éléments d'un résumé partent avant lui : sa suppression les remettrait en attente
 * ({@code ON DELETE SET NULL}) et ils seraient renvoyés. Un résumé qui a encore des éléments n'est pas supprimé.
 */
@ApplicationScoped
public class ConservationAlertes implements RegleConservation {

    private static final String RESUMES_SUPPRIMABLES =
            "a.nature IN ('DAILY', 'WEEKLY') AND a.etat IN ('ENVOYEE', 'ANNULEE') AND a.cree_le < ?";

    /** Un lot d'éléments des résumés supprimables ; paramètres : limite, taille du lot. */
    private static final String SUPPRESSION_ELEMENTS = """
            DELETE FROM resume_element WHERE (compte_id, signal_id, frequence, canal) IN
              (SELECT e.compte_id, e.signal_id, e.frequence, e.canal FROM resume_element e
               JOIN alerte a ON a.id = e.alerte_id
               WHERE\s""" + RESUMES_SUPPRIMABLES + " LIMIT ?)";

    /** Un lot de résumés supprimables, leurs éléments déjà supprimés ; paramètres : limite, taille du lot. */
    private static final String SUPPRESSION_RESUMES = "DELETE FROM alerte WHERE id IN (SELECT a.id FROM alerte a WHERE "
            + RESUMES_SUPPRIMABLES
            + " AND NOT EXISTS (SELECT 1 FROM resume_element e WHERE e.alerte_id = a.id) LIMIT ?)";

    /** Un lot d'alertes immédiates annulées ; paramètres : limite, taille du lot. */
    private static final String SUPPRESSION_IMMEDIATES_ANNULEES = "DELETE FROM alerte WHERE id IN (SELECT a.id FROM alerte a"
            + " WHERE a.nature = 'IMMEDIATE' AND a.etat = 'ANNULEE' AND a.cree_le < ? LIMIT ?)";

    @Inject
    SuppressionParLots suppression;

    @Override
    public String nom() {
        return "alertes";
    }

    @Override
    public long purger(Instant limite) {
        Object horodatage = Conversions.utc(limite);
        long elements = suppression.supprimer(SUPPRESSION_ELEMENTS, horodatage);
        long resumes = suppression.supprimer(SUPPRESSION_RESUMES, horodatage);
        long immediates = suppression.supprimer(SUPPRESSION_IMMEDIATES_ANNULEES, horodatage);
        return elements + resumes + immediates;
    }
}
