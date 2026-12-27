package io.argos.testsupport;

import java.time.Duration;
import java.util.concurrent.CountDownLatch;

import org.awaitility.Awaitility;

import io.argos.execution.ExecuteurBorne;

/**
 * Fil d'un {@link ExecuteurBorne} à un seul fil, retenu par un verrou jusqu'à {@link #close()} : la file se remplit alors
 * sans qu'aucune place ne se libère. {@link #retenir} ne rend la main qu'une fois le fil arrivé sur le verrou.
 */
public final class FilRetenu implements AutoCloseable {

    private final CountDownLatch atteint = new CountDownLatch(1);
    private final CountDownLatch liberation = new CountDownLatch(1);

    private FilRetenu() {
    }

    /** Occupe le fil de l'exécuteur et attend qu'il soit arrivé sur le verrou. */
    public static FilRetenu retenir(ExecuteurBorne executeur, Duration attenteMax) {
        FilRetenu retenu = new FilRetenu();
        if (!executeur.lancer(retenu::attendreLaLiberation)) {
            throw new IllegalStateException("travail de retenue refusé par l'exécuteur");
        }
        Awaitility.await().atMost(attenteMax).until(() -> retenu.atteint.getCount() == 0);
        return retenu;
    }

    private void attendreLaLiberation() {
        atteint.countDown();
        try {
            liberation.await();
        } catch (InterruptedException interruption) {
            Thread.currentThread().interrupt();
        }
    }

    /** Libère le fil : la file se vide. */
    @Override
    public void close() {
        liberation.countDown();
    }
}
