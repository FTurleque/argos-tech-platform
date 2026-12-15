package io.argos.entites;

import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

import org.jboss.logging.Logger;

import io.argos.observabilite.ErreursImprevues;

/**
 * Passage en cours d'une collecte d'entités (sorties TMDB, parutions MusicBrainz) : éléments collectés, échecs, motif
 * d'arrêt et entités non commencées. Un passage interrompu ne collecte plus rien ; un passage qui a une échéance ne commence
 * plus d'entité une fois l'échéance atteinte, l'entité en cours allant au bout (ENT-20).
 */
class PassageCollecte {

    /** Motif d'arrêt d'un passage qui a atteint son échéance. */
    static final String DUREE_MAX_PASSAGE = "DUREE_MAX_PASSAGE";

    /** Éléments lus et écrits. */
    int collectes;

    /** Éléments ou entités que la source n'a pas pu donner. */
    int echecs;

    /** Motif de l'arrêt du passage ; {@code null} tant que le passage n'est pas interrompu. */
    String interruption;

    /** Entités de la liste du passage qui n'ont pas été commencées, quel que soit le motif d'arrêt ; 0 s'il va au bout. */
    int restantes;

    boolean interrompu() {
        return interruption != null;
    }

    /**
     * Collecte les entités suivies une à une jusqu'à l'interruption du passage, sans échéance.
     *
     * @return erreurs imprévues retenues, à relancer en fin de passage
     */
    List<RuntimeException> parcourir(Logger journal, List<IdentifiantEntite> suivies, Consumer<IdentifiantEntite> collecte) {
        return parcourir(journal, suivies, collecte, () -> false);
    }

    /**
     * Collecte les entités suivies une à une jusqu'à l'interruption du passage ou jusqu'à son échéance, relue avant chaque
     * entité (motif {@value #DUREE_MAX_PASSAGE}). Une erreur imprévue sur une entité est journalisée, comptée en échec et
     * retenue, et les entités suivantes sont collectées (frontière d'erreur, arc42 §8.5).
     *
     * @param echue vrai quand l'échéance du passage est atteinte
     * @return erreurs imprévues retenues, à relancer en fin de passage
     */
    List<RuntimeException> parcourir(Logger journal, List<IdentifiantEntite> suivies, Consumer<IdentifiantEntite> collecte,
            BooleanSupplier echue) {
        ErreursImprevues imprevues = new ErreursImprevues();
        int commencees = 0;
        for (IdentifiantEntite suivie : suivies) {
            if (!interrompu() && echue.getAsBoolean()) {
                interruption = DUREE_MAX_PASSAGE;
            }
            if (interrompu()) {
                break;
            }
            commencees++;
            if (!imprevues.isolerHorsTransaction(journal, "collecte de " + suivie.texte(), () -> collecte.accept(suivie))) {
                echecs++;
            }
        }
        restantes = suivies.size() - commencees;
        return imprevues.retenues();
    }
}
