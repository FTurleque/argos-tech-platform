package io.argos.commun.http;

import java.io.BufferedReader;
import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

import org.jboss.logging.Logger;

/**
 * Lecture d'un corps de réponse sous une taille maximale (ARCH-0053, AUD-PER-11) : la lecture s'arrête dès que la
 * taille est dépassée et lève {@link ReponseTropVolumineuse}. Trois formes : octets en mémoire, lignes en flux,
 * copie vers un fichier. Les octets en mémoire se lisent aussi sous une échéance : le délai d'une requête
 * {@code java.net.http} ne couvre que l'attente des en-têtes, un serveur qui s'interrompt après eux bloquerait la
 * lecture sans fin.
 */
public final class LectureBornee {

    private static final Logger LOG = Logger.getLogger(LectureBornee.class);

    private static final int TAMPON = 64 * 1024;
    /** Un seul fil, démon, ferme les flux dont l'échéance est atteinte ; il ne lit ni n'écrit rien d'autre. */
    private static final ScheduledExecutorService MINUTERIE = Executors.newSingleThreadScheduledExecutor(tache -> {
        Thread fil = new Thread(tache, "lecture-bornee-echeance");
        fil.setDaemon(true);
        return fil;
    });

    private LectureBornee() {
    }

    /** Corps entier en mémoire, au plus {@code tailleMax} octets. */
    public static byte[] octets(InputStream flux, long tailleMax) throws IOException {
        byte[] corps = flux.readNBytes((int) Math.min(Integer.MAX_VALUE - 8L, tailleMax + 1));
        if (corps.length > tailleMax) {
            throw new ReponseTropVolumineuse(tailleMax);
        }
        return corps;
    }

    /**
     * Corps entier en mémoire, au plus {@code tailleMax} octets et en au plus {@code echeance} : à l'échéance, le flux
     * est fermé, ce qui interrompt la lecture bloquée, et {@link LectureTropLongue} est levée. Une échéance nulle ou
     * négative est déjà dépassée.
     */
    public static byte[] octets(InputStream flux, long tailleMax, Duration echeance) throws IOException {
        if (echeance.isNegative() || echeance.isZero()) {
            fermer(flux);
            throw new LectureTropLongue(echeance);
        }
        AtomicBoolean depassee = new AtomicBoolean();
        ScheduledFuture<?> garde = MINUTERIE.schedule(() -> {
            depassee.set(true);
            fermer(flux);
        }, echeance.toMillis(), TimeUnit.MILLISECONDS);
        try {
            byte[] corps = octets(flux, tailleMax);
            if (depassee.get()) {
                throw new LectureTropLongue(echeance);
            }
            return corps;
        } catch (IOException interrompue) {
            if (depassee.get() && !(interrompue instanceof ReponseTropVolumineuse)) {
                throw new LectureTropLongue(echeance);
            }
            throw interrompue;
        } finally {
            garde.cancel(false);
        }
    }

    private static void fermer(InputStream flux) {
        try {
            flux.close();
        } catch (IOException erreur) {
            // Le flux est abandonné : l'appelant reçoit déjà le refus, la cause de fermeture reste au journal de mise au point.
            LOG.debug("flux abandonné non fermé", erreur);
        }
    }

    /**
     * Corps lu ligne à ligne en UTF-8, sans le garder en mémoire ; au plus {@code tailleMax} octets en tout. Renvoie le
     * nombre de lignes lues.
     */
    public static long lignes(InputStream flux, long tailleMax, Consumer<String> consommateur) throws IOException {
        long nombre = 0;
        try (BufferedReader lecteur = new BufferedReader(new InputStreamReader(new FluxBorne(flux, tailleMax),
                StandardCharsets.UTF_8))) {
            String ligne = lecteur.readLine();
            while (ligne != null) {
                consommateur.accept(ligne);
                nombre++;
                ligne = lecteur.readLine();
            }
        }
        return nombre;
    }

    /**
     * Copie le corps dans {@code cible} (remplacé), au plus {@code tailleMax} octets, en appelant {@code progression}
     * après chaque tampon écrit ; renvoie la taille copiée.
     */
    public static long copier(InputStream flux, Path cible, long tailleMax, Runnable progression) throws IOException {
        try (InputStream borne = new FluxBorne(flux, tailleMax); OutputStream sortie = Files.newOutputStream(cible)) {
            byte[] tampon = new byte[TAMPON];
            long copies = 0;
            for (int lus = borne.read(tampon); lus >= 0; lus = borne.read(tampon)) {
                sortie.write(tampon, 0, lus);
                copies += lus;
                progression.run();
            }
            return copies;
        }
    }

    /** Flux qui lève {@link ReponseTropVolumineuse} au premier octet au-delà de la taille maximale. */
    private static final class FluxBorne extends FilterInputStream {

        private final long tailleMax;
        private long lus;

        FluxBorne(InputStream flux, long tailleMax) {
            super(flux);
            this.tailleMax = tailleMax;
        }

        @Override
        public int read() throws IOException {
            int octet = super.read();
            if (octet >= 0) {
                compter(1);
            }
            return octet;
        }

        @Override
        public int read(byte[] tampon, int debut, int longueur) throws IOException {
            int nombre = super.read(tampon, debut, Math.min(longueur, TAMPON));
            if (nombre > 0) {
                compter(nombre);
            }
            return nombre;
        }

        private void compter(int nombre) throws ReponseTropVolumineuse {
            lus += nombre;
            if (lus > tailleMax) {
                throw new ReponseTropVolumineuse(tailleMax);
            }
        }
    }
}
