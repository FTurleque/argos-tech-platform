package io.argos.testsupport;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.BiFunction;
import java.util.function.Supplier;

import io.argos.signal.analyse.ContenusEnMemoire;

/**
 * Places de contenu web (WEB-12, WEB-13) tenues par des travaux lancés en parallèle du test, jusqu'à la fermeture
 * ({@code try (ContenusWebTenus tenus = ContenusWebTenus.tenir(contenus, 2))}) : la borne des contenus en mémoire est
 * atteinte sans récupération réelle.
 */
public final class ContenusWebTenus implements AutoCloseable {

    private static final long SECONDES_DE_FIN = 15;

    private final CountDownLatch rendre = new CountDownLatch(1);
    private final List<CompletableFuture<Boolean>> travaux = new ArrayList<>();

    private ContenusWebTenus() {
    }

    /** Tient {@code nombre} places ouvertes aux demandes, chacune par un travail qui attend la fermeture. */
    public static ContenusWebTenus tenir(ContenusEnMemoire contenus, int nombre) throws InterruptedException {
        return lancer(contenus::tenir, nombre);
    }

    /** Tient la place réservée à la collecte planifiée. */
    public static ContenusWebTenus tenirPlaceReservee(ContenusEnMemoire contenus) throws InterruptedException {
        return lancer(contenus::tenirPourLaCollectePlanifiee, 1);
    }

    /** Rend la main une fois les {@code nombre} places toutes tenues. */
    private static ContenusWebTenus lancer(BiFunction<String, Supplier<Boolean>, Boolean> prise, int nombre)
            throws InterruptedException {
        ContenusWebTenus tenus = new ContenusWebTenus();
        CountDownLatch pris = new CountDownLatch(nombre);
        for (int rang = 0; rang < nombre; rang++) {
            tenus.travaux.add(EnParallele.lancer(() -> prise.apply("contenu tenu par le test", () -> {
                pris.countDown();
                return tenus.attendreLaFermeture();
            })));
        }
        assertTrue(pris.await(SECONDES_DE_FIN, TimeUnit.SECONDS), nombre + " places de contenu tenues");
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

    /** Rend les places et attend la fin des travaux qui les tenaient. */
    @Override
    public void close() throws ExecutionException, InterruptedException, TimeoutException {
        rendre.countDown();
        for (CompletableFuture<Boolean> travail : travaux) {
            assertTrue(travail.get(SECONDES_DE_FIN, TimeUnit.SECONDS), "place rendue à la fermeture");
        }
    }
}
