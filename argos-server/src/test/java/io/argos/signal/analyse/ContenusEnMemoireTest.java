package io.argos.signal.analyse;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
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
import java.util.function.Supplier;
import java.util.stream.Stream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import io.argos.ingestion.web.RecuperationRefusee;

/** WEB-12 (INV-1, INV-3, INV-5) : jetons des contenus web tenus en mémoire. */
class ContenusEnMemoireTest {

    private static final int CONTENUS_MAX = 3;
    private static final Duration ATTENTE_DE_PLACE = Duration.ofSeconds(20);
    private static final int SECONDES_DE_FIN = 5;
    /** Un refus sans attente se rend bien avant l'attente d'une place. */
    private static final Duration REFUS_IMMEDIAT = Duration.ofSeconds(2);

    private final ExecutorService fils = Executors.newCachedThreadPool();

    @AfterEach
    void arreter() {
        fils.shutdownNow();
    }

    private static ContenusEnMemoire contenus(int contenusMax, int analysesMax) {
        ContenusEnMemoire contenus = new ContenusEnMemoire();
        contenus.contenusMax = contenusMax;
        contenus.analysesMax = analysesMax;
        contenus.attenteMax = ATTENTE_DE_PLACE;
        contenus.initialiser();
        return contenus;
    }

    /** INV-1 : trois contenus tenus, le quatrième n'est pas commencé et son refus est immédiat. */
    @Test
    void quatriemeContenuRefuseAussitotSansEtreCommence() throws Exception {
        ContenusEnMemoire contenus = contenus(CONTENUS_MAX, 1);
        CountDownLatch tenus = new CountDownLatch(CONTENUS_MAX);
        CountDownLatch rendre = new CountDownLatch(1);
        List<CompletableFuture<Boolean>> travaux = new ArrayList<>();
        for (int rang = 0; rang < CONTENUS_MAX; rang++) {
            travaux.add(CompletableFuture.supplyAsync(() -> contenus.tenir("contenu tenu", () -> {
                tenus.countDown();
                return attendre(rendre);
            }), fils));
        }
        assertTrue(tenus.await(SECONDES_DE_FIN, TimeUnit.SECONDS), "trois contenus tenus");
        AtomicBoolean commence = new AtomicBoolean();

        long debut = System.nanoTime();
        AnalysesOccupees refus = assertThrows(AnalysesOccupees.class,
                () -> contenus.tenir("quatrième contenu", () -> commence.getAndSet(true)));
        Duration duree = Duration.ofNanos(System.nanoTime() - debut);

        assertFalse(commence.get(), "travail non commencé");
        assertTrue(duree.compareTo(REFUS_IMMEDIAT) < 0, "refus sans attente : " + duree);
        assertEquals(ATTENTE_DE_PLACE.toSeconds(), refus.reessayerApresSecondes(), "délai de l'attente d'une place");
        assertTrue(refus.motifPublic().startsWith(AnalysesOccupees.CODE + " : "), refus.motifPublic());
        rendre.countDown();
        for (CompletableFuture<Boolean> travail : travaux) {
            assertTrue(travail.get(SECONDES_DE_FIN, TimeUnit.SECONDS));
        }
        assertTrue(contenus.tenir("contenu suivant", () -> !commence.getAndSet(true)));
    }

    static Stream<Arguments> issuesEnEchec() {
        Supplier<RuntimeException> refusDeRecuperation = () -> new RecuperationRefusee(
                RecuperationRefusee.Motif.CONTENU_TROP_VOLUMINEUX, "contenu simulé trop volumineux");
        Supplier<RuntimeException> sansPlace = () -> new AnalysesOccupees(ATTENTE_DE_PLACE);
        Supplier<RuntimeException> imprevue = () -> new IllegalArgumentException("erreur imprévue simulée");
        return Stream.of(Arguments.of(refusDeRecuperation), Arguments.of(sansPlace), Arguments.of(imprevue));
    }

    /** INV-3 : un contenu en échec rend son jeton ; l'erreur remonte telle quelle. */
    @ParameterizedTest
    @MethodSource("issuesEnEchec")
    void jetonRenduApresUnEchec(Supplier<RuntimeException> erreur) {
        ContenusEnMemoire contenus = contenus(1, 1);
        RuntimeException attendue = erreur.get();

        RuntimeException levee = assertThrows(RuntimeException.class, () -> contenus.tenir("contenu en échec", () -> {
            throw attendue;
        }));

        assertSame(attendue, levee, "erreur remontée telle quelle");
        assertEquals("suivant", contenus.tenir("contenu suivant", () -> "suivant"));
    }

    /** INV-3 : un contenu lu rend son jeton. */
    @Test
    void jetonRenduApresUnSucces() {
        ContenusEnMemoire contenus = contenus(1, 1);

        assertEquals("lu", contenus.tenir("contenu lu", () -> "lu"));

        assertEquals("suivant", contenus.tenir("contenu suivant", () -> "suivant"));
    }

    /** INV-5 : la borne des contenus ne descend pas sous le nombre de places d'analyse. */
    @Test
    void demarrageRefuseSiLaBorneEstInferieureAuxPlacesDAnalyse() {
        IllegalArgumentException refus = assertThrows(IllegalArgumentException.class, () -> contenus(1, 2));

        assertTrue(refus.getMessage().contains("argos.veille-web.contenus-en-memoire-max"), refus.getMessage());
        assertEquals("borne égale", contenus(2, 2).tenir("contenu", () -> "borne égale"));
    }

    @Test
    void demarrageRefuseSansAucunJeton() {
        IllegalArgumentException refus = assertThrows(IllegalArgumentException.class, () -> contenus(0, 0));

        assertTrue(refus.getMessage().contains("est inférieur à 1"), refus.getMessage());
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
