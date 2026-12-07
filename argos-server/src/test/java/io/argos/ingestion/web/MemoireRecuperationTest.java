package io.argos.ingestion.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.lang.management.ManagementFactory;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Supplier;
import java.util.zip.GZIPOutputStream;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import com.sun.management.ThreadMXBean;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import io.vertx.core.Vertx;

/**
 * Mémoire d'une récupération puis d'une analyse de contenu web de 8 Mio (AUD-PER-42, R-19), par le transport de
 * production. Les octets reçus restent dans le tampon du transport, rendu en flux sans copie ; le récupérateur ne
 * fait ensuite qu'une copie du contenu : un tableau de la taille du contenu pour un corps non compressé, un tableau
 * qui grandit par doublement jusqu'à cette taille pour un corps compressé.
 *
 * <p>Le fil appelant exécute le récupérateur : les octets qu'il alloue pendant la récupération sont les copies du
 * contenu faites en dehors du transport. Les octets alloués par tous les fils du processus (transport, serveur
 * simulé) et ceux de l'analyse sont écrits à titre de mesure dans {@code target/mesure-memoire-recuperation.json}.
 */
class MemoireRecuperationTest {

    private static final String BONNE_ADRESSE = "127.0.0.1";
    private static final long TAILLE_8_MIO = 8L * 1024 * 1024;
    private static final Duration DELAI = Duration.ofSeconds(30);
    private static final RecuperateurWeb.Bornes BORNES = new RecuperateurWeb.Bornes(DELAI, 5, TAILLE_8_MIO, 32_768);
    private static final int ELEMENTS = 8000;
    private static final long ARRET_SECONDES = 10;
    private static final int STATUT_OK = 200;
    private static final Path SORTIE = Path.of("target", "mesure-memoire-recuperation.json");

    /** Un corps non compressé est copié une fois, à la lecture du tableau de dimension exacte. */
    private static final double COPIES_MAX_NON_COMPRESSE = 1.1;
    /**
     * Un corps compressé grandit par doublement (tableaux successifs de deux fois son contenu au plus) puis est copié à
     * la taille exacte.
     */
    private static final double COPIES_MAX_COMPRESSE = 3.5;

    private static Vertx vertx;
    private static MinuterieCoupure minuterie;
    private static final StringBuilder MESURES = new StringBuilder();

    @BeforeAll
    static void demarrer() {
        vertx = Vertx.vertx();
        minuterie = new MinuterieCoupure();
        minuterie.fils = 1;
        minuterie.demarrer();
    }

    @AfterAll
    static void arreter() throws InterruptedException, ExecutionException, TimeoutException, IOException {
        minuterie.arreter();
        vertx.close().toCompletionStage().toCompletableFuture().get(ARRET_SECONDES, TimeUnit.SECONDS);
        Files.createDirectories(SORTIE.getParent());
        Files.writeString(SORTIE, "{\n" + MESURES + "\n}\n", StandardCharsets.UTF_8);
    }

    /** Flux Atom valide dont la taille est celle de la borne, à {@code ELEMENTS} éléments au plus. */
    private static byte[] fluxDe8Mio() {
        StringBuilder flux = new StringBuilder("<feed xmlns=\"http://www.w3.org/2005/Atom\"><title>Mesure</title>");
        int tailleElement = (int) (TAILLE_8_MIO / ELEMENTS) - 120;
        String texte = "mot ".repeat(Math.max(1, tailleElement / 4));
        for (int numero = 0; numero < ELEMENTS; numero++) {
            flux.append("<entry><id>urn:").append(numero).append("</id><title>t").append(numero)
                    .append("</title><content type=\"text\">").append(texte).append("</content></entry>");
        }
        flux.append("</feed>");
        byte[] octets = flux.toString().getBytes(StandardCharsets.UTF_8);
        assertTrue(octets.length <= TAILLE_8_MIO, "le flux tient dans la borne : " + octets.length);
        assertTrue(octets.length > TAILLE_8_MIO - TAILLE_8_MIO / 8, "le flux fait environ 8 Mio : " + octets.length);
        return octets;
    }

    private static byte[] enGzip(byte[] octets) throws IOException {
        ByteArrayOutputStream compresse = new ByteArrayOutputStream();
        try (GZIPOutputStream sortie = new GZIPOutputStream(compresse)) {
            sortie.write(octets);
        }
        return compresse.toByteArray();
    }

    private static void repondre(HttpExchange echange, byte[] corps, boolean gzip) throws IOException {
        echange.getResponseHeaders().set("Content-Type", "application/atom+xml");
        if (gzip) {
            echange.getResponseHeaders().set("Content-Encoding", "gzip");
        }
        echange.sendResponseHeaders(STATUT_OK, corps.length);
        try (OutputStream sortie = echange.getResponseBody()) {
            sortie.write(corps);
        }
    }

    /** Octets alloués par le fil courant. */
    private static long octetsAllouesParLeFilCourant() {
        return ((ThreadMXBean) ManagementFactory.getThreadMXBean()).getThreadAllocatedBytes(Thread.currentThread().getId());
    }

    /** Octets alloués par tous les fils vivants du processus. */
    private static long octetsAllouesParLeProcessus() {
        ThreadMXBean fils = (ThreadMXBean) ManagementFactory.getThreadMXBean();
        long total = 0;
        for (long octets : fils.getThreadAllocatedBytes(fils.getAllThreadIds())) {
            total += Math.max(octets, 0);
        }
        return total;
    }

    /** Octets alloués par le fil appelant et par tout le processus pendant un travail exécuté dans le fil appelant. */
    private record Allocation(long filAppelant, long processus) {
    }

    private static <T> Allocation octetsAlloues(Supplier<T> travail, List<T> resultat) {
        System.gc();
        long processusAvant = octetsAllouesParLeProcessus();
        long filAvant = octetsAllouesParLeFilCourant();
        resultat.add(travail.get());
        long filApres = octetsAllouesParLeFilCourant();
        return new Allocation(filApres - filAvant, octetsAllouesParLeProcessus() - processusAvant);
    }

    private record Mesure(Allocation recuperation, Allocation analyse, int octetsContenu) {
    }

    private static Mesure mesurer(String nom, byte[] corps, boolean gzip) throws IOException {
        HttpServer serveur = HttpServer.create(new InetSocketAddress(InetAddress.getByName(BONNE_ADRESSE), 0), 0);
        serveur.createContext("/", echange -> repondre(echange, corps, gzip));
        serveur.start();
        try {
            GardeAdresses garde = new GardeAdresses(hote -> new InetAddress[] { InetAddress.getByName(BONNE_ADRESSE) },
                    List.of("mesure.exemple.test:" + serveur.getAddress().getPort()));
            try (TransportEpingle transport = new TransportEpingle(vertx, BORNES, Optional.empty())) {
                RecuperateurWeb recuperateur = new RecuperateurWeb(garde, transport, BORNES, minuterie);
                String adresse = "http://mesure.exemple.test:" + serveur.getAddress().getPort() + "/";
                // Un premier passage amorce les classes et les tampons ; seul le second est mesuré.
                recuperateur.recuperer(adresse);
                List<RecuperateurWeb.Contenu> recu = new java.util.ArrayList<>();
                Allocation recuperation = octetsAlloues(() -> recuperateur.recuperer(adresse), recu);
                byte[] contenu = recu.get(0).octets();
                List<LecteurFlux.Flux> fluxLus = new java.util.ArrayList<>();
                Allocation analyse = octetsAlloues(() -> new LecteurFlux().lire(contenu), fluxLus);
                assertEquals(ELEMENTS, fluxLus.get(0).elements().size());
                Mesure mesure = new Mesure(recuperation, analyse, contenu.length);
                MESURES.append(MESURES.length() == 0 ? "" : ",\n").append(String.format(Locale.ROOT,
                        "  \"%s\": {\"octetsContenu\": %d, \"octetsTransmis\": %d,"
                                + " \"recuperation\": {\"filAppelant\": %d, \"processus\": %d},"
                                + " \"analyse\": {\"filAppelant\": %d, \"processus\": %d}}", nom, contenu.length,
                        corps.length, recuperation.filAppelant(), recuperation.processus(), analyse.filAppelant(),
                        analyse.processus()));
                return mesure;
            }
        } finally {
            serveur.stop(0);
        }
    }

    @Test
    void recuperationDUnFluxNonCompresseDe8MioNeCopieLeContenuQuUneFois() throws IOException {
        byte[] flux = fluxDe8Mio();

        Mesure mesure = mesurer("flux-8-mio-non-compresse", flux, false);

        assertEquals(flux.length, mesure.octetsContenu());
        assertTrue(mesure.recuperation().filAppelant() <= COPIES_MAX_NON_COMPRESSE * flux.length,
                "octets alloués par le fil appelant : " + mesure.recuperation().filAppelant() + " pour " + flux.length);
    }

    @Test
    void recuperationDUnFluxCompresseDe8MioNeDecompresseLeContenuQuUneFois() throws IOException {
        byte[] flux = fluxDe8Mio();

        Mesure mesure = mesurer("flux-8-mio-gzip", enGzip(flux), true);

        assertEquals(flux.length, mesure.octetsContenu());
        assertTrue(mesure.recuperation().filAppelant() <= COPIES_MAX_COMPRESSE * flux.length,
                "octets alloués par le fil appelant : " + mesure.recuperation().filAppelant() + " pour " + flux.length);
    }
}
