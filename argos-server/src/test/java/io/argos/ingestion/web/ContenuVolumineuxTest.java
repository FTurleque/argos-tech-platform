package io.argos.ingestion.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;

import io.argos.ingestion.web.RecuperationRefusee.Motif;
import io.argos.testsupport.DonneesIncompressibles;
import io.vertx.core.Vertx;

/**
 * Contenu transmis plus volumineux que la taille maximale (WEB-10, AUD-QUA-41), par le transport de production sur un
 * serveur HTTP local : un corps coupé à la taille maximale est refusé « contenu trop volumineux », qu'il soit compressé
 * ou non, et une coupure réseau sous la borne reste une erreur réseau.
 */
class ContenuVolumineuxTest {

    private static final String BONNE_ADRESSE = "127.0.0.1";
    private static final String FLUX = "<feed xmlns=\"http://www.w3.org/2005/Atom\"><title>Argos</title></feed>";
    private static final Duration DELAI = Duration.ofSeconds(2);
    private static final long TAILLE_MAX = 1000;
    private static final int EN_TETES_MAX = 32_768;
    private static final int REDIRECTIONS_MAX = 5;
    private static final int TEMOINS_OCTETS = 800;
    private static final int STATUT_OK = 200;
    private static final long ARRET_VERTX_SECONDES = 10;
    /** Octets laissés sous la taille maximale par le contenu incompressible dont le gzip la dépasse. */
    private static final int GARDE_SOUS_LA_BORNE = 10;
    private static final RecuperateurWeb.Bornes BORNES =
            new RecuperateurWeb.Bornes(DELAI, REDIRECTIONS_MAX, TAILLE_MAX, EN_TETES_MAX);

    private static Vertx vertx;
    private static MinuterieCoupure minuterie;

    @BeforeAll
    static void demarrerVertx() {
        vertx = Vertx.vertx();
        minuterie = new MinuterieCoupure();
        minuterie.fils = 1;
        minuterie.demarrer();
    }

    @AfterAll
    static void arreterVertx() throws InterruptedException, ExecutionException, TimeoutException {
        minuterie.arreter();
        vertx.close().toCompletionStage().toCompletableFuture().get(ARRET_VERTX_SECONDES, TimeUnit.SECONDS);
    }

    /** Serveur HTTP local qui sert le même gestionnaire de requête quel que soit le chemin. */
    private static HttpServer serveur(HttpHandler gestionnaireDeRequete) throws IOException {
        HttpServer serveur = HttpServer.create(new InetSocketAddress(InetAddress.getByName(BONNE_ADRESSE), 0), 0);
        serveur.createContext("/", gestionnaireDeRequete);
        serveur.start();
        return serveur;
    }

    private static String adresse(HttpServer serveur) {
        return "http://gzip.exemple.test:" + serveur.getAddress().getPort() + "/";
    }

    private static RecuperateurWeb recuperateurLocal(HttpServer serveur) {
        GardeAdresses garde = new GardeAdresses(hote -> new InetAddress[] { InetAddress.getByName(BONNE_ADRESSE) },
                List.of("gzip.exemple.test:" + serveur.getAddress().getPort()));
        return new RecuperateurWeb(garde, new TransportEpingle(vertx, BORNES, Optional.empty()), BORNES, minuterie);
    }

    private static void repondre(HttpExchange echange, byte[] corps) throws IOException {
        echange.getResponseHeaders().set("Content-Type", "application/atom+xml");
        echange.sendResponseHeaders(STATUT_OK, corps.length);
        try (OutputStream sortie = echange.getResponseBody()) {
            sortie.write(corps);
        }
    }

    private static HttpHandler annonceGzip(byte[] corps) {
        return echange -> {
            echange.getResponseHeaders().set("Content-Encoding", "gzip");
            repondre(echange, corps);
        };
    }

    private static RecuperationRefusee refusDe(HttpServer serveur) {
        return assertThrows(RecuperationRefusee.class, () -> recuperateurLocal(serveur).recuperer(adresse(serveur)));
    }

    private static DestinationControlee destination(HttpServer serveur) throws IOException {
        return new DestinationControlee(URI.create(adresse(serveur)), List.of(InetAddress.getByName(BONNE_ADRESSE)));
    }

    /**
     * WEB-10-S1 : un gzip de données aléatoires dont la forme compressée dépasse la taille maximale est refusé
     * « contenu trop volumineux », et non comme une erreur réseau.
     */
    @Test
    void gzipCompresseTropVolumineuxRefuse() throws IOException {
        byte[] compresse = DonneesIncompressibles.enGzip(DonneesIncompressibles.octets((int) TAILLE_MAX * 20));
        assertTrue(compresse.length > TAILLE_MAX, "le gzip aléatoire dépasse la borne une fois compressé");
        HttpServer serveur = serveur(annonceGzip(compresse));
        try {
            assertEquals(Motif.CONTENU_TROP_VOLUMINEUX, refusDe(serveur).motif());
        } finally {
            serveur.stop(0);
        }
    }

    /** WEB-10-S4, WEB-10-S5 : par le transport de production, la borne exacte est rendue entière, un octet de plus refusé. */
    @Test
    void web10S4EtS5BorneExacteParLeTransportDeProduction() throws IOException {
        HttpServer exact = serveur(echange -> repondre(echange, new byte[(int) TAILLE_MAX]));
        HttpServer excessif = serveur(echange -> repondre(echange, new byte[(int) TAILLE_MAX + 1]));
        try {
            assertEquals(TAILLE_MAX, recuperateurLocal(exact).recuperer(adresse(exact)).octets().length);
            assertEquals(Motif.CONTENU_TROP_VOLUMINEUX, refusDe(excessif).motif());
        } finally {
            exact.stop(0);
            excessif.stop(0);
        }
    }

    /** WEB-10-S1 : un contenu non compressé dont la taille dépasse la borne reste refusé « contenu trop volumineux ». */
    @Test
    void contenuTransmisTropVolumineuxRefuse() throws IOException {
        byte[] gros = "x".repeat((int) TAILLE_MAX * 3).getBytes(StandardCharsets.UTF_8);
        HttpServer serveur = serveur(echange -> repondre(echange, gros));
        try {
            assertEquals(Motif.CONTENU_TROP_VOLUMINEUX, refusDe(serveur).motif());
        } finally {
            serveur.stop(0);
        }
    }

    /** WEB-10-S1 : le transport marque la réponse coupée à la taille maximale et rend les octets reçus. */
    @Test
    void transportMarqueUnCorpsCoupe() throws IOException, InterruptedException {
        byte[] compresse = DonneesIncompressibles.enGzip(DonneesIncompressibles.octets((int) TAILLE_MAX * 20));
        HttpServer serveur = serveur(annonceGzip(compresse));
        try (TransportEpingle transport = new TransportEpingle(vertx, BORNES, Optional.empty())) {
            RecuperateurWeb.Reponse reponse = transport.envoyer(destination(serveur), DELAI);
            assertTrue(reponse.tronquee());
            assertEquals(TAILLE_MAX + 1, reponse.corps().readAllBytes().length);
        } finally {
            serveur.stop(0);
        }
    }

    /** WEB-10-S2 : un corps qui tient dans la borne n'est pas marqué coupé. */
    @Test
    void transportNeMarquePasUnCorpsComplet() throws IOException, InterruptedException {
        HttpServer serveur = serveur(annonceGzip(DonneesIncompressibles.enGzip(FLUX.getBytes(StandardCharsets.UTF_8))));
        try (TransportEpingle transport = new TransportEpingle(vertx, BORNES, Optional.empty())) {
            assertFalse(transport.envoyer(destination(serveur), DELAI).tronquee());
        } finally {
            serveur.stop(0);
        }
    }

    /**
     * WEB-10-S3 : une connexion coupée avant la fin d'un gzip qui tient dans la borne reste une erreur réseau, pas un
     * contenu trop volumineux.
     */
    @Test
    void gzipCoupeParLeReseauSousLaBorneEstUneErreurReseau() throws IOException {
        byte[] compresse = DonneesIncompressibles.enGzip(DonneesIncompressibles.octets(TEMOINS_OCTETS));
        assertTrue(compresse.length < TAILLE_MAX, "le gzip tient dans la borne");
        HttpHandler coupe = echange -> {
            echange.getResponseHeaders().set("Content-Encoding", "gzip");
            echange.getResponseHeaders().set("Content-Type", "application/atom+xml");
            echange.sendResponseHeaders(STATUT_OK, compresse.length);
            echange.getResponseBody().write(compresse, 0, compresse.length / 2);
            echange.getResponseBody().flush();
            echange.close();
        };
        HttpServer serveur = serveur(coupe);
        try {
            assertEquals(Motif.ERREUR_RESEAU, refusDe(serveur).motif());
        } finally {
            serveur.stop(0);
        }
    }

    /**
     * WEB-10-S1 : le cas relevé par l'audit : un contenu incompressible de moins de la taille maximale dont l'en-tête et
     * les blocs gzip portent la forme compressée au-delà. Coupé par le transport avant sa fin, le flux gzip n'a pas de
     * fin : il ne doit pas être traduit en erreur réseau.
     */
    @Test
    void gzipIncompressibleDontLaFormeCompresseeDepasseLaBorneRefuse() throws IOException {
        byte[] compresse = DonneesIncompressibles.enGzip(DonneesIncompressibles.octets((int) TAILLE_MAX - GARDE_SOUS_LA_BORNE));
        assertTrue(compresse.length > TAILLE_MAX, "la forme compressée dépasse la borne : " + compresse.length);
        HttpServer serveur = serveur(annonceGzip(compresse));
        try {
            assertEquals(Motif.CONTENU_TROP_VOLUMINEUX, refusDe(serveur).motif());
        } finally {
            serveur.stop(0);
        }
    }
}
