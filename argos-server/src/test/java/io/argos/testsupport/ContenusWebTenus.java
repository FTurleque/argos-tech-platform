package io.argos.testsupport;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import io.argos.signal.analyse.ContenusEnMemoire;

/**
 * Jetons de contenu web (WEB-12) tenus par des travaux lancés en parallèle du test, jusqu'à la fermeture
 * ({@code try (ContenusWebTenus tenus = ContenusWebTenus.tenir(contenus, 3))}) : la borne des contenus en mémoire est
 * atteinte sans récupération réelle.
 */
public final class ContenusWebTenus implements AutoCloseable {

    private static final long SECONDES_DE_FIN = 15;

    private final CountDownLatch rendre = new CountDownLatch(1);
    private final List<CompletableFuture<Boolean>> travaux = new ArrayList<>();

    private ContenusWebTenus() {
    }

    /** Tient {@code nombre} jetons, chacun par un travail qui attend la fermeture ; rend la main une fois tous tenus. */
    public static ContenusWebTenus tenir(ContenusEnMemoire contenus, int nombre) throws InterruptedException {
        ContenusWebTenus tenus = new ContenusWebTenus();
        CountDownLatch pris = new CountDownLatch(nombre);
        for (int rang = 0; rang < nombre; rang++) {
            tenus.travaux.add(EnParallele.lancer(() -> contenus.tenir("contenu tenu par le test", () -> {
                pris.countDown();
                return tenus.attendreLaFermeture();
            })));
        }
        assertTrue(pris.await(SECONDES_DE_FIN, TimeUnit.SECONDS), nombre + " jetons de contenu tenus");
        return tenus;
    }

    private boolean attendreLaFermeture() {
        try {
            return rendre.await(SECONDES_DE_FIN, TimeUnit.SECONDS);
        } catch (InterruptedException interruption) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    /** Rend les jetons et attend la fin des travaux qui les tenaient. */
    @Override
    public void close() throws ExecutionException, InterruptedException, TimeoutException {
        rendre.countDown();
        for (CompletableFuture<Boolean> travail : travaux) {
            assertTrue(travail.get(SECONDES_DE_FIN, TimeUnit.SECONDS), "jeton rendu à la fermeture");
        }
    }
}
