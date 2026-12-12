package io.argos.architecture.exemples;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ForkJoinPool;

/**
 * Travaux confiés au pool commun de la JVM, contre lesquels {@code TestsSansPoolCommunTest} vérifie que sa règle les
 * refuse. Jamais exécutés.
 */
public final class TravailSurPoolCommun {

    private TravailSurPoolCommun() {
    }

    /** Valeur calculée sans exécuteur nommé. */
    public static final class ValeurSansExecuteur {

        private ValeurSansExecuteur() {
        }

        public static CompletableFuture<String> lancer() {
            return CompletableFuture.supplyAsync(() -> "calcul");
        }
    }

    /** Tâche exécutée sans exécuteur nommé. */
    public static final class TacheSansExecuteur {

        private TacheSansExecuteur() {
        }

        public static CompletableFuture<Void> lancer() {
            return CompletableFuture.runAsync(Thread::onSpinWait);
        }
    }

    /** Pool commun pris par son nom. */
    public static final class PoolNomme {

        private PoolNomme() {
        }

        public static void lancer() {
            ForkJoinPool.commonPool().execute(Thread::onSpinWait);
        }
    }
}
