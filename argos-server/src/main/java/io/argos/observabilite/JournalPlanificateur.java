package io.argos.observabilite;

import java.util.concurrent.CompletionException;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;

import io.quarkus.runtime.StartupEvent;

/**
 * Le planificateur de Quarkus journalise avec sa pile toute erreur qu'une méthode planifiée relance. Les erreurs des
 * tâches observées étant déjà journalisées ({@link IntercepteurTaches}), cet événement est écarté pour elles : une
 * erreur d'exécution planifiée n'a qu'une pile dans les journaux (EXP-25).
 */
@ApplicationScoped
public class JournalPlanificateur {

    /** Catégorie sous laquelle le planificateur journalise l'échec d'une exécution. */
    static final String CATEGORIE = "io.quarkus.scheduler.common.runtime.StatusEmitterInvoker";

    /** Référence gardée par le bean : le filtre reste posé tant que le journal est référencé. */
    private final Logger journal = Logger.getLogger(CATEGORIE);

    void installer(@Observes StartupEvent demarrage) {
        journal.setFilter(JournalPlanificateur::apporteUnePile);
    }

    /** Faux pour l'échec d'une exécution dont la pile est déjà journalisée. */
    static boolean apporteUnePile(LogRecord evenement) {
        Throwable erreur = evenement.getThrown();
        if (erreur instanceof CompletionException enveloppe) {
            erreur = enveloppe.getCause();
        }
        return erreur == null || !ErreursImprevues.dejaJournalisee(erreur);
    }
}
