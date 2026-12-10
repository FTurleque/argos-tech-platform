package io.argos.entites;

import java.time.Clock;

import jakarta.inject.Inject;

import io.argos.commun.Jdbc;
import io.argos.observabilite.BilanPassage;

/**
 * Collecte planifiée des entités suivies, un passage à la fois (sorties TMDB, parutions MusicBrainz) : chaque passage rend
 * un seul rapport. Une erreur imprévue sur une entité est journalisée et comptée en échec, les entités suivantes sont
 * collectées, puis l'erreur est relancée en fin de passage (arc42 §8.5, règle 2).
 *
 * @param <R> rapport d'un passage
 */
abstract class CollecteParPassage<R> {

    @Inject
    Jdbc jdbc;

    /** Horloge commune du serveur (producteur {@code io.argos.horloge}), remplaçable par les tests. */
    @Inject
    Clock horloge;

    /** Passage complet, sans relancer les erreurs imprévues : elles sont dans le bilan. */
    abstract BilanPassage<R> collecterAvecBilan();

    /** Journalise le rapport d'un passage planifié. */
    abstract void journaliser(R rapport);

    /** Passage déclenché par la tâche planifiée : rapport journalisé, puis première erreur imprévue relancée. */
    void passagePlanifie() {
        BilanPassage<R> bilan = collecterAvecBilan();
        journaliser(bilan.resultats().get(0));
        bilan.relancerErreurImprevue();
    }

    /** Collecte les entités que désigne au moins un abonnement actif, une fois chacune ; relance l'erreur imprévue retenue. */
    R collecter() {
        BilanPassage<R> bilan = collecterAvecBilan();
        bilan.relancerErreurImprevue();
        return bilan.resultats().get(0);
    }
}
