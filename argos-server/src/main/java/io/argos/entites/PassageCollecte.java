package io.argos.entites;

import java.util.List;
import java.util.function.Consumer;

import org.jboss.logging.Logger;

import io.argos.observabilite.ErreursImprevues;

/**
 * Passage en cours d'une collecte d'entités (sorties TMDB, parutions MusicBrainz) : éléments collectés, échecs et motif
 * d'arrêt. Un passage interrompu ne collecte plus rien.
 */
class PassageCollecte {

    /** Éléments lus et écrits. */
    int collectes;

    /** Éléments ou entités que la source n'a pas pu donner. */
    int echecs;

    /** Motif de l'arrêt du passage ; {@code null} tant que le passage n'est pas interrompu. */
    String interruption;

    boolean interrompu() {
        return interruption != null;
    }

    /**
     * Collecte les entités suivies une à une jusqu'à l'interruption du passage. Une erreur imprévue sur une entité est
     * journalisée, comptée en échec et retenue, et les entités suivantes sont collectées (frontière d'erreur, arc42 §8.5).
     *
     * @return erreurs imprévues retenues, à relancer en fin de passage
     */
    List<RuntimeException> parcourir(Logger journal, List<IdentifiantEntite> suivies, Consumer<IdentifiantEntite> collecte) {
        ErreursImprevues imprevues = new ErreursImprevues();
        for (IdentifiantEntite suivie : suivies) {
            if (interrompu()) {
                break;
            }
            if (!imprevues.isolerHorsTransaction(journal, "collecte de " + suivie.texte(), () -> collecte.accept(suivie))) {
                echecs++;
            }
        }
        return imprevues.retenues();
    }
}
