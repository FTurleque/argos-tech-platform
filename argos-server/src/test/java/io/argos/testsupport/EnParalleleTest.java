package io.argos.testsupport;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.net.URL;
import java.net.URLClassLoader;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;

/**
 * Un travail parallèle lit la configuration de l'application de test démarrée, que Quarkus retrouve par le chargeur de
 * classes du fil : ce chargeur est celui du test, quels que soient l'âge et le nombre des fils de la JVM.
 */
class EnParalleleTest {

    private static final int SECONDES_DE_FIN = 15;
    private static final Duration ATTENTE_MAX = Duration.ofSeconds(SECONDES_DE_FIN);

    @Test
    void leTravailAUnFilAuChargeurDeClassesDuTest() throws Exception {
        Thread filDuTest = Thread.currentThread();
        ClassLoader initial = filDuTest.getContextClassLoader();
        try (URLClassLoader chargeurDeLApplication = new URLClassLoader(new URL[0], initial)) {
            filDuTest.setContextClassLoader(chargeurDeLApplication);

            ClassLoader vuParLeTravail = EnParallele.lancer(() -> Thread.currentThread().getContextClassLoader())
                    .get(SECONDES_DE_FIN, TimeUnit.SECONDS);

            assertSame(chargeurDeLApplication, vuParLeTravail);
        } finally {
            filDuTest.setContextClassLoader(initial);
        }
    }

    @Test
    void lEchecDuTravailRemonteAvecSaCauseAuLieuDUnDelaiDepasse() {
        IllegalStateException cause = new IllegalStateException("configuration absente");
        CompletableFuture<Object> travail = EnParallele.lancer(() -> {
            throw cause;
        });

        CompletionException echec = assertThrows(CompletionException.class,
                () -> EnParallele.attendre(travail, ATTENTE_MAX, () -> false));

        assertSame(cause, echec.getCause());
    }

    @Test
    void lAttenteFinitQuandLaConditionEstRemplie() {
        CompletableFuture<String> travail = EnParallele.lancer(() -> "fini");

        EnParallele.attendre(travail, ATTENTE_MAX, travail::isDone);

        assertEquals("fini", travail.join());
    }
}
