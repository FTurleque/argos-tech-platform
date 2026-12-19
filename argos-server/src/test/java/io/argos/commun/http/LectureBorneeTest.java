package io.argos.commun.http;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicBoolean;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Lecture bornée des réponses HTTP (ARCH-0053, AUD-PER-11) : octets, lignes et copie s'arrêtent au dépassement. */
class LectureBorneeTest {

    private static final byte[] DIX_OCTETS = "0123456789".getBytes(StandardCharsets.UTF_8);

    private static final Duration ECHEANCE_COURTE = Duration.ofMillis(200);
    private static final Duration ECHEANCE_LARGE = Duration.ofSeconds(30);

    @TempDir
    Path dossier;

    /** Flux qui livre quelques octets puis bloque jusqu'à sa fermeture, comme un serveur figé après ses en-têtes. */
    private static final class FluxFige extends InputStream {

        private final CountDownLatch ferme = new CountDownLatch(1);
        private final AtomicBoolean debutLivre = new AtomicBoolean();
        private volatile boolean closed;

        @Override
        public int read() throws IOException {
            if (debutLivre.compareAndSet(false, true)) {
                return '{';
            }
            try {
                ferme.await();
            } catch (InterruptedException interrompu) {
                Thread.currentThread().interrupt();
            }
            throw new IOException("flux fermé");
        }

        @Override
        public void close() {
            closed = true;
            ferme.countDown();
        }
    }

    @Test
    void lesOctetsSousLaLimiteSontRendus() throws IOException {
        assertArrayEquals(DIX_OCTETS, LectureBornee.octets(new ByteArrayInputStream(DIX_OCTETS), 10));
    }

    @Test
    void lesOctetsAuDelaDeLaLimiteSontRefuses() {
        ReponseTropVolumineuse refus = assertThrows(ReponseTropVolumineuse.class,
                () -> LectureBornee.octets(new ByteArrayInputStream(DIX_OCTETS), 9));
        assertEquals(9, refus.tailleMax());
    }

    @Test
    void lesOctetsLusAvantLEcheanceSontRendus() throws IOException {
        assertArrayEquals(DIX_OCTETS, LectureBornee.octets(new ByteArrayInputStream(DIX_OCTETS), 10, ECHEANCE_LARGE));
    }

    @Test
    void uneLectureFigeeEstInterrompueALEcheanceEtLeFluxFerme() {
        FluxFige flux = new FluxFige();
        long debut = System.nanoTime();

        LectureTropLongue refus = assertThrows(LectureTropLongue.class, () -> LectureBornee.octets(flux, 10, ECHEANCE_COURTE));

        assertTrue(refus.getMessage().contains(ECHEANCE_COURTE.toMillis() + " ms"));
        assertTrue(flux.closed, "le flux est fermé à l'échéance");
        assertTrue(Duration.ofNanos(System.nanoTime() - debut).compareTo(Duration.ofSeconds(10)) < 0, "la lecture ne reste pas bloquée");
    }

    @Test
    void uneEcheanceNulleOuNegativeEstDejaDepassee() {
        for (Duration echeance : List.of(Duration.ZERO, Duration.ofMillis(-5))) {
            FluxFige flux = new FluxFige();
            assertThrows(LectureTropLongue.class, () -> LectureBornee.octets(flux, 10, echeance));
            assertTrue(flux.closed);
        }
    }

    @Test
    void laTailleMaximaleResteRefuseeSousEcheance() {
        assertThrows(ReponseTropVolumineuse.class,
                () -> LectureBornee.octets(new ByteArrayInputStream(DIX_OCTETS), 9, ECHEANCE_LARGE));
    }

    @Test
    void lesLignesSontLuesEnFluxEtBornees() throws IOException {
        byte[] texte = "a,1\nb,2\r\nc,3".getBytes(StandardCharsets.UTF_8);
        List<String> lignes = new ArrayList<>();
        LectureBornee.lignes(new ByteArrayInputStream(texte), texte.length, lignes::add);
        assertEquals(List.of("a,1", "b,2", "c,3"), lignes);
        assertThrows(ReponseTropVolumineuse.class,
                () -> LectureBornee.lignes(new ByteArrayInputStream(texte), texte.length - 1L, ligne -> { }));
    }

    @Test
    void laCopieVersUnFichierEstBornee() throws IOException {
        Path cible = dossier.resolve("archive.zip");
        assertEquals(10, LectureBornee.copier(new ByteArrayInputStream(DIX_OCTETS), cible, 10, () -> { }));
        assertArrayEquals(DIX_OCTETS, Files.readAllBytes(cible));
        assertThrows(ReponseTropVolumineuse.class,
                () -> LectureBornee.copier(new ByteArrayInputStream(DIX_OCTETS), dossier.resolve("autre.zip"), 5, () -> { }));
    }
}
