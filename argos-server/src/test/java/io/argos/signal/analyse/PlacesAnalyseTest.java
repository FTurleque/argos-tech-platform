package io.argos.signal.analyse;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** R-19 : places d'analyse des contenus web. */
class PlacesAnalyseTest {

    private static final Duration ATTENTE_BREVE = Duration.ofMillis(50);
    private static final int SECONDES_DE_FIN = 5;

    private final ExecutorService fils = Executors.newCachedThreadPool();

    @AfterEach
    void arreter() {
        fils.shutdownNow();
    }

    private static PlacesAnalyse places(int simultanees, Duration attente) {
        PlacesAnalyse places = new PlacesAnalyse();
        places.simultaneesMax = simultanees;
        places.attenteMax = attente;
        places.initialiser();
        return places;
    }

    /** Avec N analyses bloquées, la suivante n'est pas commencée ; une place rendue la laisse passer. */
    @ParameterizedTest
    @ValueSource(ints = {1, 2})
    void analyseEnTropNonCommenceeTantQuAucunePlaceNEstRendue(int simultanees) throws Exception {
        PlacesAnalyse places = places(simultanees, ATTENTE_BREVE);
        CountDownLatch occupees = new CountDownLatch(simultanees);
        CountDownLatch liberer = new CountDownLatch(1);
        List<CompletableFuture<Boolean>> bloquees = new ArrayList<>();
        for (int rang = 0; rang < simultanees; rang++) {
            bloquees.add(CompletableFuture.supplyAsync(() -> places.occuper(() -> {
                occupees.countDown();
                return attendre(liberer);
            }), fils));
        }
        assertTrue(occupees.await(SECONDES_DE_FIN, TimeUnit.SECONDS), "places prises");
        AtomicBoolean commencee = new AtomicBoolean();

        AnalysesOccupees refus = assertThrows(AnalysesOccupees.class, () -> places.occuper(() -> commencee.getAndSet(true)));

        assertFalse(commencee.get());
        assertEquals(1, refus.reessayerApresSecondes(), "une seconde au moins");
        assertTrue(refus.motifPublic().startsWith(AnalysesOccupees.CODE + " : "));
        liberer.countDown();
        for (CompletableFuture<Boolean> bloquee : bloquees) {
            assertTrue(bloquee.get(SECONDES_DE_FIN, TimeUnit.SECONDS));
        }
        assertFalse(places.occuper(() -> commencee.getAndSet(true)));
        assertTrue(commencee.get());
    }

    @Test
    void placeRendueApresUnTravailEnEchec() {
        PlacesAnalyse places = places(1, ATTENTE_BREVE);

        assertThrows(IllegalArgumentException.class, () -> places.occuper(() -> {
            throw new IllegalArgumentException("échec simulé");
        }));

        assertEquals("suivant", places.occuper(() -> "suivant"));
    }

    /** Une attente interrompue ne commence pas le travail et garde l'indicateur d'interruption. */
    @Test
    void attenteInterrompueRefusee() {
        PlacesAnalyse places = places(1, Duration.ofSeconds(SECONDES_DE_FIN));
        AtomicBoolean commencee = new AtomicBoolean();
        Thread.currentThread().interrupt();

        assertThrows(AnalysesOccupees.class, () -> places.occuper(() -> commencee.getAndSet(true)));

        assertTrue(Thread.interrupted());
        assertFalse(commencee.get());
    }

    private static boolean attendre(CountDownLatch signal) {
        try {
            return signal.await(SECONDES_DE_FIN, TimeUnit.SECONDS);
        } catch (InterruptedException interruption) {
            Thread.currentThread().interrupt();
            return false;
        }
    }
}
