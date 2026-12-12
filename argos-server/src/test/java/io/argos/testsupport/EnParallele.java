package io.argos.testsupport;

import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

import org.awaitility.Awaitility;

/**
 * Travail lancé en parallèle du test (arc42 §8.11), sur un fil neuf qui hérite du chargeur de classes du test : il lit la
 * configuration de l'application de test démarrée. Un fil du pool commun de la JVM ne le garantit pas : Quarkus ne pose
 * ce chargeur que sur les fils présents à son démarrage, et celui qui remplace un fil resté inactif a le chargeur système
 * ({@code TestsSansPoolCommunTest}).
 */
public final class EnParallele {

    private EnParallele() {
    }

    /** Lance {@code travail} en parallèle du test. */
    public static <T> CompletableFuture<T> lancer(Supplier<T> travail) {
        return CompletableFuture.supplyAsync(travail, EnParallele::demarrerUnFil);
    }

    private static void demarrerUnFil(Runnable tache) {
        Thread fil = new Thread(tache, "travail-parallele");
        fil.setDaemon(true);
        fil.start();
    }

    /**
     * Attend {@code condition}, que {@code travail} doit rendre vraie. L'échec du travail met fin à l'attente et remonte
     * avec sa cause : sans cela, il se lirait comme une condition jamais remplie.
     */
    public static void attendre(CompletableFuture<?> travail, Duration attenteMax, BooleanSupplier condition) {
        Awaitility.await().atMost(attenteMax).until(() -> {
            if (travail.isCompletedExceptionally()) {
                travail.join();
            }
            return condition.getAsBoolean();
        });
    }
}
