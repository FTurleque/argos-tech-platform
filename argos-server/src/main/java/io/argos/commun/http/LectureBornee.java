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
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

import org.jboss.logging.Logger;

/**
 * Lecture d'un corps de réponse sous une taille maximale (ARCH-0053, AUD-PER-11) : la lecture s'arrête dès que la
 * taille est dépassée et lève {@link ReponseTropVolumineuse}. Trois formes : octets en mémoire, lignes en flux,
 * copie vers un fichier.
 *
 * <p>Une réponse du réseau se lit aussi sous un délai (EXP-30), car celui d'une requête {@code java.net.http} ne couvre
 * que l'attente des en-têtes : un serveur qui s'interrompt après eux bloquerait la lecture sans fin. Les octets en
 * mémoire ont une durée totale ; les lignes et la copie s'arrêtent quand la source n'envoie rien pendant le délai, un
 * long téléchargement qui avance aboutit. Un dépassement ferme le flux et lève {@link LectureTropLongue}.
 */
public final class LectureBornee {

    private static final Logger LOG = Logger.getLogger(LectureBornee.class);

    private static final int TAMPON = 64 * 1024;
    /** Un seul fil, démon, ferme les flux dont l'échéance est atteinte ; il ne lit ni n'écrit rien d'autre. */
    private static final ScheduledThreadPoolExecutor MINUTERIE = minuterie();

    private LectureBornee() {
    }

    /** Une garde annulée quitte aussitôt la file : elle ne retient pas le flux d'une lecture terminée jusqu'à son échéance. */
    private static ScheduledThreadPoolExecutor minuterie() {
        ScheduledThreadPoolExecutor executeur = new ScheduledThreadPoolExecutor(1, tache -> {
            Thread fil = new Thread(tache, "lecture-bornee-echeance");
            fil.setDaemon(true);
            return fil;
        });
        executeur.setRemoveOnCancelPolicy(true);
        return executeur;
    }

    /** Gardes programmées ; une lecture terminée, réussie ou non, n'en laisse aucune. */
    static int gardesProgrammees() {
        return MINUTERIE.getQueue().size();
    }

    /**
     * Contenu local entier en mémoire (entrée d'une archive sur disque), au plus {@code tailleMax} octets, sans échéance ;
     * une réponse du réseau passe par {@link #octets(InputStream, long, Duration)} ({@code LectureSousEcheanceTest}).
     */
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
     * Corps lu ligne à ligne en UTF-8, sans le garder en mémoire ; au plus {@code tailleMax} octets en tout, et au plus
     * {@code delai} sans octet reçu. Le temps passé par {@code consommateur} ne compte pas. Renvoie le nombre de lignes
     * lues.
     */
    public static long lignes(InputStream flux, long tailleMax, Duration delai, Consumer<String> consommateur) throws IOException {
        long nombre = 0;
        try (BufferedReader lecteur = new BufferedReader(new InputStreamReader(
                new FluxBorne(new FluxSurveille(flux, delai), tailleMax), StandardCharsets.UTF_8))) {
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
     * Copie le corps dans {@code cible} (remplacé), au plus {@code tailleMax} octets et au plus {@code delai} sans octet
     * reçu, en appelant {@code progression} après chaque tampon écrit ; renvoie la taille copiée. Après un refus,
     * {@code cible} est partiel : l'appelant le supprime.
     */
    public static long copier(InputStream flux, Path cible, long tailleMax, Duration delai, Runnable progression) throws IOException {
        try (InputStream borne = new FluxBorne(new FluxSurveille(flux, delai), tailleMax);
                OutputStream sortie = Files.newOutputStream(cible)) {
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

    /**
     * Flux abandonné quand une lecture attend la source aussi longtemps que le délai. Le lecteur note le début de chaque
     * attente et l'efface au retour ; une seule garde périodique la contrôle, sans tâche programmée par tampon lu. Les deux
     * fils ne changent l'attente que par comparaison d'identité : une lecture qui aboutit et une garde qui expire ne
     * peuvent pas réussir ensemble.
     */
    private static final class FluxSurveille extends FilterInputStream {

        /** Contrôles par délai : un silence est constaté au plus un dixième de délai après son échéance. */
        private static final int CONTROLES_PAR_DELAI = 10;

        /** Attente de la source, commencée à l'instant {@code debutNanos} de {@link System#nanoTime()}. */
        private record Attente(long debutNanos) {
        }

        /** Lecture d'un octet ou d'un tampon. */
        @FunctionalInterface
        private interface Lecture {
            int lire() throws IOException;
        }

        private static final Attente AUCUNE = new Attente(0);
        private static final Attente EXPIREE = new Attente(0);

        private final Duration delai;
        private final AtomicReference<Attente> attente = new AtomicReference<>(AUCUNE);
        private final ScheduledFuture<?> garde;

        FluxSurveille(InputStream flux, Duration delai) {
            super(flux);
            this.delai = delai;
            long periode = Math.max(1, delai.toMillis() / CONTROLES_PAR_DELAI);
            this.garde = MINUTERIE.scheduleWithFixedDelay(this::controler, periode, periode, TimeUnit.MILLISECONDS);
        }

        private void controler() {
            Attente enCours = attente.get();
            boolean attend = enCours != AUCUNE && enCours != EXPIREE;
            if (attend && System.nanoTime() - enCours.debutNanos() >= delai.toNanos()
                    && attente.compareAndSet(enCours, EXPIREE)) {
                garde.cancel(false);
                fermer(in);
            }
        }

        @Override
        public int read() throws IOException {
            return surveiller(super::read);
        }

        @Override
        public int read(byte[] tampon, int debut, int longueur) throws IOException {
            return surveiller(() -> super.read(tampon, debut, longueur));
        }

        private int surveiller(Lecture lecture) throws IOException {
            Attente courante = new Attente(System.nanoTime());
            attente.compareAndSet(AUCUNE, courante);
            int lus;
            try {
                lus = lecture.lire();
            } catch (IOException interrompue) {
                if (!attente.compareAndSet(courante, AUCUNE)) {
                    throw LectureTropLongue.sansOctetRecu(delai);
                }
                throw interrompue;
            }
            if (!attente.compareAndSet(courante, AUCUNE)) {
                throw LectureTropLongue.sansOctetRecu(delai);
            }
            return lus;
        }

        @Override
        public void close() throws IOException {
            garde.cancel(false);
            super.close();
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
