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
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

/**
 * Lecture bornée des réponses HTTP (ARCH-0053, AUD-PER-11, EXP-30) : octets, lignes et copie s'arrêtent au dépassement de
 * la taille ; les octets à l'échéance totale, les lignes et la copie quand la source se tait aussi longtemps que le délai.
 */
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
        LectureBornee.lignes(new ByteArrayInputStream(texte), texte.length, ECHEANCE_LARGE, lignes::add);
        assertEquals(List.of("a,1", "b,2", "c,3"), lignes);
        assertThrows(ReponseTropVolumineuse.class,
                () -> LectureBornee.lignes(new ByteArrayInputStream(texte), texte.length - 1L, ECHEANCE_LARGE, ligne -> { }));
    }

    @Test
    void laCopieVersUnFichierEstBornee() throws IOException {
        Path cible = dossier.resolve("archive.zip");
        assertEquals(10, LectureBornee.copier(new ByteArrayInputStream(DIX_OCTETS), cible, 10, ECHEANCE_LARGE, () -> { }));
        assertArrayEquals(DIX_OCTETS, Files.readAllBytes(cible));
        assertThrows(ReponseTropVolumineuse.class,
                () -> LectureBornee.copier(new ByteArrayInputStream(DIX_OCTETS), dossier.resolve("autre.zip"), 5, ECHEANCE_LARGE,
                        () -> { }));
    }

    /** Flux qui livre un morceau par lecture, après l'attente donnée. */
    private static final class FluxParMorceaux extends InputStream {

        private final List<byte[]> morceaux;
        private final Duration attente;
        private int suivant;
        private volatile boolean closed;

        FluxParMorceaux(List<String> morceaux, Duration attente) {
            this.morceaux = morceaux.stream().map(morceau -> morceau.getBytes(StandardCharsets.UTF_8)).toList();
            this.attente = attente;
        }

        @Override
        public int read() {
            throw new UnsupportedOperationException("lecture par tampon seulement");
        }

        @Override
        public int read(byte[] tampon, int debut, int longueur) throws IOException {
            if (closed) {
                throw new IOException("flux fermé");
            }
            if (suivant == morceaux.size()) {
                return -1;
            }
            patienter(attente);
            byte[] morceau = morceaux.get(suivant);
            suivant++;
            System.arraycopy(morceau, 0, tampon, debut, morceau.length);
            return morceau.length;
        }

        @Override
        public void close() {
            closed = true;
        }
    }

    private static void patienter(Duration duree) {
        try {
            new CountDownLatch(1).await(duree.toMillis(), TimeUnit.MILLISECONDS);
        } catch (InterruptedException interrompu) {
            Thread.currentThread().interrupt();
        }
    }

    /** EXP-30-S4 : un flux lu ligne à ligne dont la source se tait est abandonné et fermé. */
    @Test
    @Timeout(20)
    void exp30S4DesLignesFigeesSontAbandonneesEtLeFluxFerme() {
        FluxFige flux = new FluxFige();

        LectureTropLongue refus = assertThrows(LectureTropLongue.class,
                () -> LectureBornee.lignes(flux, 1_000, ECHEANCE_COURTE, ligne -> { }));

        assertTrue(refus.getMessage().contains(ECHEANCE_COURTE.toMillis() + " ms"), refus.getMessage());
        assertTrue(flux.closed, "le flux est fermé");
    }

    /** EXP-30-S4 : une copie dont la source se tait est abandonnée et le flux fermé. */
    @Test
    @Timeout(20)
    void exp30S4UneCopieFigeeEstAbandonneeEtLeFluxFerme() {
        FluxFige flux = new FluxFige();

        assertThrows(LectureTropLongue.class,
                () -> LectureBornee.copier(flux, dossier.resolve("figee.zip"), 1_000, ECHEANCE_COURTE, () -> { }));

        assertTrue(flux.closed, "le flux est fermé");
    }

    /** EXP-30-S3 : une copie plus longue que le délai aboutit tant que des octets arrivent. */
    @Test
    void exp30S3UneCopieQuiAvanceDepasseLeDelaiSansEtreCoupee() throws IOException {
        Duration delai = Duration.ofSeconds(1);
        FluxParMorceaux flux = new FluxParMorceaux(Collections.nCopies(30, "x"), Duration.ofMillis(50));
        Path cible = dossier.resolve("longue.zip");
        long debut = System.nanoTime();

        assertEquals(30, LectureBornee.copier(flux, cible, 1_000, delai, () -> { }));

        assertTrue(Duration.ofNanos(System.nanoTime() - debut).compareTo(delai) > 0, "la copie dure plus que le délai");
        assertEquals("x".repeat(30), Files.readString(cible));
    }

    /** Une lecture terminée, réussie, refusée ou abandonnée par son consommateur, ne laisse aucune garde programmée. */
    @Test
    void uneLectureTermineeNeLaisseAucuneGarde() throws IOException {
        int avant = LectureBornee.gardesProgrammees();
        InputStream interrompu = new ByteArrayInputStream("un\ndeux".getBytes(StandardCharsets.UTF_8));

        LectureBornee.octets(new ByteArrayInputStream(DIX_OCTETS), 10, ECHEANCE_LARGE);
        LectureBornee.copier(new ByteArrayInputStream(DIX_OCTETS), dossier.resolve("gardes.zip"), 10, ECHEANCE_LARGE, () -> { });
        assertThrows(ReponseTropVolumineuse.class,
                () -> LectureBornee.lignes(new ByteArrayInputStream(DIX_OCTETS), 5, ECHEANCE_LARGE, ligne -> { }));
        assertThrows(IllegalStateException.class, () -> LectureBornee.lignes(interrompu, 100, ECHEANCE_LARGE, ligne -> {
            throw new IllegalStateException("consommateur en erreur");
        }));

        assertEquals(avant, LectureBornee.gardesProgrammees());
    }

    /** EXP-30-S5 : le temps passé par le consommateur ne compte pas, seule l'attente de la source compte. */
    @Test
    void exp30S5UnConsommateurPlusLentQueLeDelaiNInterromptPasLaLecture() throws IOException {
        FluxParMorceaux flux = new FluxParMorceaux(List.of("un\n", "deux\n", "trois\n"), Duration.ZERO);
        List<String> lues = new ArrayList<>();

        LectureBornee.lignes(flux, 1_000, ECHEANCE_COURTE, ligne -> {
            patienter(ECHEANCE_COURTE.multipliedBy(3));
            lues.add(ligne);
        });

        assertEquals(List.of("un", "deux", "trois"), lues);
    }
}
