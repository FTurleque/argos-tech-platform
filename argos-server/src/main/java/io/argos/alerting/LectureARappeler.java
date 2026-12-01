package io.argos.alerting;

import java.util.List;
import java.util.function.Supplier;

import org.jboss.logging.Logger;

import io.argos.commun.ErreurBase;
import io.argos.observabilite.ErreursImprevues;

/**
 * Lecture des unités qu'une tâche de rappels parcourt : frontière d'erreur (arc42 §8.5) commune aux rappels
 * réglementaires et aux rappels du profil artiste.
 */
final class LectureARappeler {

    private LectureARappeler() {
    }

    /**
     * Unités lues par {@code source} ; illisibles, la liste est vide et l'exécution s'achève sans rappel. La panne d'accès
     * aux données ou l'erreur imprévue est journalisée avec sa cause ; l'erreur imprévue est retenue.
     *
     * @param journal journal de la tâche appelante
     * @param lecture désignation de la lecture dans le journal, par exemple « lecture des échéances »
     */
    static <T> List<T> ouJournaliser(Logger journal, String lecture, Supplier<List<T>> source, ErreursImprevues imprevues) {
        try {
            return source.get();
        } catch (ErreurBase erreur) {
            journal.errorf(erreur, "%s impossible", lecture);
            return List.of();
        } catch (RuntimeException imprevue) {
            journal.errorf(imprevue, "%s interrompue par une erreur imprévue", lecture);
            imprevues.retenir(imprevue);
            return List.of();
        }
    }
}
