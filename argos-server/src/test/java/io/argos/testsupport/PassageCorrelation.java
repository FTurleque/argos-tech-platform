package io.argos.testsupport;

import java.time.Clock;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import io.argos.impact.TraitementCorrelations;

/**
 * Passage de la tâche {@code impact-correlation}, que les tests appellent après une synchronisation : le planificateur
 * y est inactif et l'enregistrement d'un signal ne fait que le mettre en file (COR-14).
 */
@ApplicationScoped
public class PassageCorrelation {

    @Inject
    TraitementCorrelations traitement;

    @Inject
    Clock horloge;

    /** Corrèle les signaux échus de la file ; une erreur imprévue fait échouer le test. */
    public void executer() {
        traitement.correlerSignauxEchus(horloge.instant()).relancerErreurImprevue();
    }
}
