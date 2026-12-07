package io.argos.ingestion.web;

import static org.awaitility.Awaitility.await;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.BindException;
import java.net.ConnectException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.NoRouteToHostException;
import java.net.URI;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Stream;
import java.util.zip.GZIPOutputStream;

import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SNIHostName;
import javax.net.ssl.SNIMatcher;
import javax.net.ssl.SNIServerName;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLHandshakeException;
import javax.net.ssl.SSLParameters;
import javax.net.ssl.StandardConstants;
import javax.net.ssl.TrustManagerFactory;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import com.sun.net.httpserver.HttpsConfigurator;
import com.sun.net.httpserver.HttpsParameters;
import com.sun.net.httpserver.HttpsServer;

import io.argos.ingestion.web.RecuperationRefusee.Motif;
import io.netty.handler.codec.http.TooLongHttpHeaderException;
import io.vertx.core.Vertx;
import io.vertx.core.net.TrustOptions;

/**
 * Transport épinglé de production (WEB-07, tâches 2.3 et 2.4 de {@code epingler-adresse-veille-web}) sur des
 * serveurs HTTP et HTTPS locaux, sans requête vers Internet : la connexion vise l'adresse IP contrôlée même si le
 * nom se résout ensuite ailleurs (rebinding DNS, avec et sans redirection), aucune résolution n'est faite par le
 * transport, les adresses suivantes ne sont essayées qu'après un échec de connexion, les bornes de délai et de
 * taille tiennent, et le certificat est vérifié pour le nom d'hôte d'origine, porté par SNI et l'en-tête Host.
 *
 * <p>Deux adresses de la boucle locale servent de « bonne » et de « mauvaise » destination : 127.0.0.1 et
 * 127.0.0.2, sur un même port. Leurs couples {@code hôte:port} sont exemptés du refus des adresses locales, qui
 * n'est pas l'objet de ces tests (il est couvert par {@code GardeAdressesTest} et {@code RecuperateurWebTest}).
 */
class TransportEpingleTest {

    private static final String BONNE_ADRESSE = "127.0.0.1";
    private static final String MAUVAISE_ADRESSE = "127.0.0.2";
    private static final String FLUX = "<feed xmlns=\"http://www.w3.org/2005/Atom\"><title>Argos</title></feed>";
    private static final Duration DELAI = Duration.ofSeconds(2);
    private static final long TAILLE_MAX = 1000;
    /** Borne cumulée des en-têtes de réponse, en octets : le défaut de la configuration. */
    private static final int EN_TETES_MAX = 32_768;
    private static final int POLITIQUE_OCTETS = 7739;
    private static final int TEMOINS_OCTETS = 800;
    private static final int REDIRECTIONS_MAX = 5;
    /** Graine fixe : les données « aléatoires » des tests sont les mêmes à chaque exécution. */
    private static final long OCTETS_ALEATOIRES_GRAINE = 20_261_207L;
    /** Octets laissés sous la taille maximale par le contenu incompressible dont le gzip la dépasse. */
    private static final int GARDE_SOUS_LA_BORNE = 10;
    private static final RecuperateurWeb.Bornes BORNES =
            new RecuperateurWeb.Bornes(DELAI, REDIRECTIONS_MAX, TAILLE_MAX, EN_TETES_MAX);
    private static final int ESSAIS_PORT = 20;
    private static final long ATTENTE_SERVEUR_MUET_SECONDES = 30;
    private static final long ARRET_VERTX_SECONDES = 10;
    private static final String MOT_DE_PASSE_MAGASIN = "magasin-de-test";
    private static final String NOM_CERTIFIE = "flux.exemple.test";
    private static final String AUTRE_NOM_CERTIFIE = "autre.exemple.test";
    private static final int STATUT_OK = 200;
    private static final int STATUT_REDIRECTION = 302;
    private static final Duration DELAI_COURT = Duration.ofMillis(300);
    /** Délai que les tests n'atteignent pas : l'appelant abandonne bien avant. */
    private static final Duration DELAI_LARGE = Duration.ofSeconds(20);
    /** Délai partagé entre deux adresses : la moitié laisse à la seconde le temps d'une négociation TLS. */
    private static final Duration DELAI_DEUX_ADRESSES = Duration.ofSeconds(4);
    private static final Duration ATTENTE_APRES_NEGOCIATION = Duration.ofSeconds(1);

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

    /** Serveur local qui enregistre l'en-tête Host de chaque requête reçue. */
    private static final class ServeurLocal implements AutoCloseable {
        final HttpServer serveur;
        final ExecutorService executeur = Executors.newCachedThreadPool();
        final List<String> hotesRecus = new CopyOnWriteArrayList<>();
        final CountDownLatch liberation = new CountDownLatch(1);

        ServeurLocal(HttpServer serveur, Map<String, HttpHandler> chemins) {
            this.serveur = serveur;
            chemins.forEach((chemin, traitement) -> serveur.createContext(chemin, echange -> {
                hotesRecus.add(echange.getRequestHeaders().getFirst("Host"));
                traitement.handle(echange);
            }));
            serveur.setExecutor(executeur);
            serveur.start();
        }

        int port() {
            return serveur.getAddress().getPort();
        }

        /** Attend la fermeture du serveur (traitement d'un serveur qui ne répond pas). */
        void attendre() {
            try {
                liberation.await(ATTENTE_SERVEUR_MUET_SECONDES, TimeUnit.SECONDS);
            } catch (InterruptedException interruption) {
                Thread.currentThread().interrupt();
            }
        }

        @Override
        public void close() {
            liberation.countDown();
            serveur.stop(0);
            executeur.shutdownNow();
        }
    }

    private static ServeurLocal http(String adresse, int port, Map<String, HttpHandler> chemins) throws IOException {
        return new ServeurLocal(HttpServer.create(ecoute(adresse, port), 0), chemins);
    }

    /** Deux serveurs HTTP sur le même port, l'un sur la bonne adresse, l'autre sur la mauvaise. */
    private static ServeurLocal[] paire(Map<String, HttpHandler> chemins) throws IOException {
        return TransportEpingleTest.<IOException>surLeMemePort(port -> http(BONNE_ADRESSE, port, chemins),
                port -> http(MAUVAISE_ADRESSE, port, chemins));
    }

    /** Ouvre un serveur local sur un port donné, zéro pour un port libre. */
    @FunctionalInterface
    private interface Ouverture<E extends Exception> {
        ServeurLocal ouvrir(int port) throws IOException, E;
    }

    /** Ouvre le premier serveur sur un port libre, puis le second sur ce même port ; réessaie si le port est pris. */
    private static <E extends Exception> ServeurLocal[] surLeMemePort(Ouverture<E> premier, Ouverture<E> second)
            throws IOException, E {
        for (int essai = 0; essai < ESSAIS_PORT; essai++) {
            ServeurLocal ouvert = premier.ouvrir(0);
            try {
                return new ServeurLocal[] { ouvert, second.ouvrir(ouvert.port()) };
            } catch (BindException portPris) {
                ouvert.close();
            }
        }
        throw new IllegalStateException("aucun port libre à la fois sur " + BONNE_ADRESSE + " et " + MAUVAISE_ADRESSE);
    }

    private static HttpHandler contenu(String corps) {
        return echange -> repondre(echange, STATUT_OK, corps.getBytes(StandardCharsets.UTF_8));
    }

    private static void repondre(HttpExchange echange, int statut, byte[] corps) throws IOException {
        echange.getResponseHeaders().set("Content-Type", "application/atom+xml");
        echange.sendResponseHeaders(statut, corps.length);
        try (OutputStream sortie = echange.getResponseBody()) {
            sortie.write(corps);
        }
    }

    private static RecuperateurWeb recuperateur(GardeAdresses.Resolveur resolveur, List<String> exceptions,
            Optional<TrustOptions> confiance) {
        GardeAdresses garde = new GardeAdresses(resolveur, exceptions);
        return new RecuperateurWeb(garde, new TransportEpingle(vertx, BORNES, confiance), BORNES, minuterie);
    }

    /** WEB-07-S1 : le nom se résout vers la bonne adresse au contrôle, puis vers la mauvaise ; seule la bonne est jointe. */
    @Test
    void rebindingSansEffetSurLaConnexion() throws IOException {
        ServeurLocal[] serveurs = paire(Map.of("/", contenu(FLUX)));
        try (ServeurLocal bon = serveurs[0]; ServeurLocal mauvais = serveurs[1]) {
            String hote = "rebind.exemple.test";
            ResolveurChangeant resolveur = ResolveurChangeant.successives(
                    Map.of(hote, List.of(BONNE_ADRESSE, MAUVAISE_ADRESSE)));
            RecuperateurWeb.Contenu contenu = recuperateur(resolveur, List.of(hote + ":" + bon.port()), Optional.empty())
                    .recuperer("http://" + hote + ":" + bon.port() + "/flux");
            assertArrayEquals(FLUX.getBytes(StandardCharsets.UTF_8), contenu.octets());
            assertEquals(List.of(hote + ":" + bon.port()), bon.hotesRecus, "Host d'origine porté par la requête");
            assertTrue(mauvais.hotesRecus.isEmpty(), "aucune requête reçue à " + MAUVAISE_ADRESSE);
            assertEquals(1, resolveur.appels(hote));
        }
    }

    /** WEB-07-S2 : après une redirection, la connexion vise l'adresse contrôlée du second hôte. */
    @Test
    void rebindingApresRedirectionSansEffet() throws IOException {
        String premier = "flux.exemple.test";
        String second = "second.exemple.test";
        int[] port = new int[1];
        HttpHandler redirection = echange -> {
            echange.getResponseHeaders().set("Location", "http://" + second + ":" + port[0] + "/flux");
            echange.sendResponseHeaders(STATUT_REDIRECTION, -1);
            echange.close();
        };
        ServeurLocal[] serveurs = paire(Map.of("/", redirection, "/flux", contenu(FLUX)));
        try (ServeurLocal bon = serveurs[0]; ServeurLocal mauvais = serveurs[1]) {
            port[0] = bon.port();
            ResolveurChangeant resolveur = ResolveurChangeant.successives(Map.of(
                    premier, List.of(BONNE_ADRESSE), second, List.of(BONNE_ADRESSE, MAUVAISE_ADRESSE)));
            RecuperateurWeb.Contenu contenu = recuperateur(resolveur,
                    List.of(premier + ":" + bon.port(), second + ":" + bon.port()), Optional.empty())
                    .recuperer("http://" + premier + ":" + bon.port() + "/");
            assertEquals(URI.create("http://" + second + ":" + bon.port() + "/flux"), contenu.adresseFinale());
            assertEquals(List.of(premier + ":" + bon.port(), second + ":" + bon.port()), bon.hotesRecus);
            assertTrue(mauvais.hotesRecus.isEmpty(), "aucune requête reçue à " + MAUVAISE_ADRESSE);
            assertEquals(1, resolveur.appels(second));
        }
    }

    /** I-2 : un nom qui n'existe pas dans le DNS est joint à l'adresse contrôlée, sans résolution par le transport. */
    @Test
    void aucuneResolutionParLeTransport() throws IOException, InterruptedException {
        try (ServeurLocal serveur = http(BONNE_ADRESSE, 0, Map.of("/", contenu(FLUX)))) {
            String introuvable = "nom-sans-dns.invalid";
            DestinationControlee destination = new DestinationControlee(
                    URI.create("http://" + introuvable + ":" + serveur.port() + "/flux?page=1"),
                    List.of(InetAddress.getByName(BONNE_ADRESSE)));
            try (TransportEpingle transport = new TransportEpingle(vertx, BORNES, Optional.empty())) {
                RecuperateurWeb.Reponse reponse = transport.envoyer(destination, DELAI);
                assertEquals(STATUT_OK, reponse.statut());
                assertArrayEquals(FLUX.getBytes(StandardCharsets.UTF_8), reponse.corps().readAllBytes());
            }
            assertEquals(List.of(introuvable + ":" + serveur.port()), serveur.hotesRecus);
        }
    }

    /** Décision D3 : la première adresse refuse la connexion, la suivante de la même résolution est essayée. */
    @Test
    void premiereAdresseInjoignableSuivanteEssayee() throws IOException, InterruptedException {
        try (ServeurLocal serveur = http(MAUVAISE_ADRESSE, 0, Map.of("/", contenu(FLUX)))) {
            DestinationControlee destination = new DestinationControlee(
                    URI.create("http://double.exemple.test:" + serveur.port() + "/"),
                    List.of(InetAddress.getByName(BONNE_ADRESSE), InetAddress.getByName(MAUVAISE_ADRESSE)));
            try (TransportEpingle transport = new TransportEpingle(vertx, BORNES, Optional.empty())) {
                assertEquals(STATUT_OK, transport.envoyer(destination, Duration.ofSeconds(10)).statut());
            }
            assertEquals(1, serveur.hotesRecus.size());
        }
    }

    @Test
    void serveurSansReponseInterrompuAuDelai() throws IOException {
        ServeurLocal[] attente = new ServeurLocal[1];
        try (ServeurLocal serveur = http(BONNE_ADRESSE, 0, Map.of("/", echange -> attente[0].attendre()))) {
            attente[0] = serveur;
            RecuperationRefusee refus = assertThrows(RecuperationRefusee.class, () -> recuperateurLocal(serveur)
                    .recuperer("http://lent.exemple.test:" + serveur.port() + "/"));
            assertEquals(Motif.DELAI_DEPASSE, refus.motif());
        }
    }

    @Test
    void corpsMuetApresLesEnTetesInterrompuAuDelai() throws IOException {
        ServeurLocal[] attente = new ServeurLocal[1];
        HttpHandler muet = echange -> {
            echange.sendResponseHeaders(STATUT_OK, 0);
            OutputStream sortie = echange.getResponseBody();
            sortie.write("<feed>".getBytes(StandardCharsets.UTF_8));
            sortie.flush();
            attente[0].attendre();
        };
        try (ServeurLocal serveur = http(BONNE_ADRESSE, 0, Map.of("/", muet))) {
            attente[0] = serveur;
            RecuperationRefusee refus = assertThrows(RecuperationRefusee.class, () -> recuperateurLocal(serveur)
                    .recuperer("http://muet.exemple.test:" + serveur.port() + "/"));
            assertEquals(Motif.DELAI_DEPASSE, refus.motif());
        }
    }

    @Test
    void contenuTropVolumineuxRefuse() throws IOException {
        try (ServeurLocal serveur = http(BONNE_ADRESSE, 0, Map.of("/", contenu("x".repeat(5000))))) {
            RecuperationRefusee refus = assertThrows(RecuperationRefusee.class, () -> recuperateurLocal(serveur)
                    .recuperer("http://gros.exemple.test:" + serveur.port() + "/"));
            assertEquals(Motif.CONTENU_TROP_VOLUMINEUX, refus.motif());
        }
    }

    /** WEB-01-S1 : un flux valide servi en gzip est lu ; la requête annonce le seul codage qu'Argos décode. */
    @Test
    void fluxServiEnGzipDecompresse() throws IOException {
        List<String> codagesAnnonces = new CopyOnWriteArrayList<>();
        HttpHandler gzip = contenuEnGzip(FLUX);
        HttpHandler observe = echange -> {
            codagesAnnonces.add(echange.getRequestHeaders().getFirst("Accept-Encoding"));
            gzip.handle(echange);
        };
        try (ServeurLocal serveur = http(BONNE_ADRESSE, 0, Map.of("/", observe))) {
            RecuperateurWeb.Contenu contenu = recuperateurLocal(serveur)
                    .recuperer("http://gzip.exemple.test:" + serveur.port() + "/");
            assertEquals("Argos", new LecteurFlux().lire(contenu.octets()).titre());
            assertArrayEquals(FLUX.getBytes(StandardCharsets.UTF_8), contenu.octets());
            assertEquals(List.of("gzip"), codagesAnnonces);
        }
    }

    /** WEB-03 : la taille maximale porte sur le contenu décompressé, pas sur les octets reçus. */
    @Test
    void contenuDecompresseTropVolumineuxRefuse() throws IOException {
        try (ServeurLocal serveur = http(BONNE_ADRESSE, 0, Map.of("/", contenuEnGzip("x".repeat(5000))))) {
            RecuperationRefusee refus = assertThrows(RecuperationRefusee.class, () -> recuperateurLocal(serveur)
                    .recuperer("http://gzip.exemple.test:" + serveur.port() + "/"));
            assertEquals(Motif.CONTENU_TROP_VOLUMINEUX, refus.motif());
        }
    }

    /**
     * WEB-10-S1 : un gzip de données aléatoires dont la forme compressée dépasse la taille maximale est refusé
     * « contenu trop volumineux », et non comme une erreur réseau.
     */
    @Test
    void gzipCompresseTropVolumineuxRefuse() throws IOException {
        byte[] compresse = enGzip(donneesAleatoires((int) TAILLE_MAX * 20));
        assertTrue(compresse.length > TAILLE_MAX, "le gzip aléatoire dépasse la borne une fois compressé");
        try (ServeurLocal serveur = http(BONNE_ADRESSE, 0, Map.of("/", annonceGzip(compresse)))) {
            RecuperationRefusee refus = assertThrows(RecuperationRefusee.class, () -> recuperateurLocal(serveur)
                    .recuperer("http://gzip.exemple.test:" + serveur.port() + "/"));
            assertEquals(Motif.CONTENU_TROP_VOLUMINEUX, refus.motif());
        }
    }

    /** WEB-10-S1 : un contenu non compressé dont la taille dépasse la borne reste refusé « contenu trop volumineux ». */
    @Test
    void contenuTransmisTropVolumineuxRefuse() throws IOException {
        try (ServeurLocal serveur = http(BONNE_ADRESSE, 0, Map.of("/", contenu("x".repeat((int) TAILLE_MAX * 3))))) {
            RecuperationRefusee refus = assertThrows(RecuperationRefusee.class, () -> recuperateurLocal(serveur)
                    .recuperer("http://gros.exemple.test:" + serveur.port() + "/"));
            assertEquals(Motif.CONTENU_TROP_VOLUMINEUX, refus.motif());
        }
    }

    /** WEB-10-S1 : le transport marque la réponse coupée à la taille maximale et rend les octets reçus. */
    @Test
    void transportMarqueUnCorpsCoupe() throws IOException, InterruptedException {
        byte[] compresse = enGzip(donneesAleatoires((int) TAILLE_MAX * 20));
        try (ServeurLocal serveur = http(BONNE_ADRESSE, 0, Map.of("/", annonceGzip(compresse)));
                TransportEpingle transport = new TransportEpingle(vertx, BORNES, Optional.empty())) {
            DestinationControlee destination = new DestinationControlee(
                    URI.create("http://gzip.exemple.test:" + serveur.port() + "/"),
                    List.of(InetAddress.getByName(BONNE_ADRESSE)));
            RecuperateurWeb.Reponse reponse = transport.envoyer(destination, DELAI);
            assertTrue(reponse.tronquee());
            assertEquals(TAILLE_MAX + 1, reponse.corps().readAllBytes().length);
        }
    }

    /** WEB-10-S2 : un corps qui tient dans la borne n'est pas marqué coupé. */
    @Test
    void transportNeMarquePasUnCorpsComplet() throws IOException, InterruptedException {
        byte[] compresse = enGzip(FLUX);
        try (ServeurLocal serveur = http(BONNE_ADRESSE, 0, Map.of("/", annonceGzip(compresse)));
                TransportEpingle transport = new TransportEpingle(vertx, BORNES, Optional.empty())) {
            DestinationControlee destination = new DestinationControlee(
                    URI.create("http://gzip.exemple.test:" + serveur.port() + "/"),
                    List.of(InetAddress.getByName(BONNE_ADRESSE)));
            assertFalse(transport.envoyer(destination, DELAI).tronquee());
        }
    }

    /**
     * WEB-10-S3 : une connexion coupée avant la fin d'un gzip qui tient dans la borne reste une erreur réseau, pas un
     * contenu trop volumineux.
     */
    @Test
    void gzipCoupeParLeReseauSousLaBorneEstUneErreurReseau() throws IOException {
        byte[] compresse = enGzip(donneesAleatoires(TEMOINS_OCTETS));
        assertTrue(compresse.length < TAILLE_MAX, "le gzip tient dans la borne");
        HttpHandler coupe = echange -> {
            echange.getResponseHeaders().set("Content-Encoding", "gzip");
            echange.getResponseHeaders().set("Content-Type", "application/atom+xml");
            echange.sendResponseHeaders(STATUT_OK, compresse.length);
            echange.getResponseBody().write(compresse, 0, compresse.length / 2);
            echange.getResponseBody().flush();
            echange.close();
        };
        try (ServeurLocal serveur = http(BONNE_ADRESSE, 0, Map.of("/", coupe))) {
            RecuperationRefusee refus = assertThrows(RecuperationRefusee.class, () -> recuperateurLocal(serveur)
                    .recuperer("http://gzip.exemple.test:" + serveur.port() + "/"));
            assertEquals(Motif.ERREUR_RESEAU, refus.motif());
        }
    }

    /**
     * WEB-10-S1 : le cas relevé par l'audit : un contenu incompressible de moins de la taille maximale dont l'en-tête et
     * les blocs gzip portent la forme compressée au-delà. Coupé par le transport avant sa fin, le flux gzip n'a pas de
     * fin : il ne doit pas être traduit en erreur réseau.
     */
    @Test
    void gzipIncompressibleDontLaFormeCompresseeDepasseLaBorneRefuse() throws IOException {
        byte[] compresse = enGzip(donneesAleatoires((int) TAILLE_MAX - GARDE_SOUS_LA_BORNE));
        assertTrue(compresse.length > TAILLE_MAX, "la forme compressée dépasse la borne : " + compresse.length);
        try (ServeurLocal serveur = http(BONNE_ADRESSE, 0, Map.of("/", annonceGzip(compresse)))) {
            RecuperationRefusee refus = assertThrows(RecuperationRefusee.class, () -> recuperateurLocal(serveur)
                    .recuperer("http://gzip.exemple.test:" + serveur.port() + "/"));
            assertEquals(Motif.CONTENU_TROP_VOLUMINEUX, refus.motif());
        }
    }

    private static byte[] donneesAleatoires(int octets) {
        byte[] hasard = new byte[octets];
        new java.util.Random(OCTETS_ALEATOIRES_GRAINE).nextBytes(hasard);
        return hasard;
    }

    /** Réponse annoncée gzip dont le corps ne l'est pas : refus typé, sans attendre l'échéance. */
    @Test
    void gzipIllisibleRefuse() throws IOException {
        byte[] nonCompresse = FLUX.getBytes(StandardCharsets.UTF_8);
        try (ServeurLocal serveur = http(BONNE_ADRESSE, 0, Map.of("/", annonceGzip(nonCompresse)))) {
            RecuperationRefusee refus = assertThrows(RecuperationRefusee.class, () -> recuperateurLocal(serveur)
                    .recuperer("http://gzip.exemple.test:" + serveur.port() + "/"));
            assertEquals(Motif.REPONSE_HTTP, refus.motif());
        }
    }

    /** Le transport rend le corps tel que reçu : rien n'est décompressé sur la boucle d'événements. */
    @Test
    void transportRendLeCorpsTelQueRecu() throws IOException, InterruptedException {
        byte[] compresse = enGzip(FLUX);
        try (ServeurLocal serveur = http(BONNE_ADRESSE, 0, Map.of("/", annonceGzip(compresse)));
                TransportEpingle transport = new TransportEpingle(vertx, BORNES, Optional.empty())) {
            DestinationControlee destination = new DestinationControlee(
                    URI.create("http://gzip.exemple.test:" + serveur.port() + "/"),
                    List.of(InetAddress.getByName(BONNE_ADRESSE)));
            RecuperateurWeb.Reponse reponse = transport.envoyer(destination, DELAI);
            assertEquals("gzip", reponse.codage());
            assertArrayEquals(compresse, reponse.corps().readAllBytes());
        }
    }

    /** Un codage qui n'est pas annoncé n'est pas lu comme s'il était en clair. */
    @Test
    void codageNonPrisEnChargeRefuse() throws IOException {
        HttpHandler brotli = echange -> {
            echange.getResponseHeaders().set("Content-Encoding", "br");
            repondre(echange, STATUT_OK, FLUX.getBytes(StandardCharsets.UTF_8));
        };
        try (ServeurLocal serveur = http(BONNE_ADRESSE, 0, Map.of("/", brotli))) {
            RecuperationRefusee refus = assertThrows(RecuperationRefusee.class, () -> recuperateurLocal(serveur)
                    .recuperer("http://gzip.exemple.test:" + serveur.port() + "/"));
            assertEquals(Motif.REPONSE_HTTP, refus.motif());
        }
    }

    /**
     * WEB-03 : des en-têtes de la taille de ceux de mistral.ai (environ 8,5 Kio, dont une politique de sécurité du
     * contenu de 7 739 octets) dépassent le défaut de Vert.x, 8 192 octets, et sont lus.
     */
    @Test
    void enTetesVolumineuxLus() throws IOException {
        try (ServeurLocal serveur = http(BONNE_ADRESSE, 0, Map.of("/", avecEnTetes(POLITIQUE_OCTETS, TEMOINS_OCTETS)))) {
            RecuperateurWeb.Contenu contenu = recuperateurLocal(serveur)
                    .recuperer("http://entetes.exemple.test:" + serveur.port() + "/");
            assertArrayEquals(FLUX.getBytes(StandardCharsets.UTF_8), contenu.octets());
        }
    }

    /** WEB-03 : au-delà de la borne des en-têtes, la réponse est refusée, et le journal en garde la cause. */
    @Test
    void enTetesAuDelaDeLaBorneRefuses() throws IOException {
        try (ServeurLocal serveur = http(BONNE_ADRESSE, 0, Map.of("/", avecEnTetes(EN_TETES_MAX, TEMOINS_OCTETS)))) {
            RecuperationRefusee refus = assertThrows(RecuperationRefusee.class, () -> recuperateurLocal(serveur)
                    .recuperer("http://entetes.exemple.test:" + serveur.port() + "/"));
            assertEquals(Motif.ERREUR_RESEAU, refus.motif());
            assertInstanceOf(TooLongHttpHeaderException.class, refus.getCause().getCause());
        }
    }

    /** Flux servi avec deux en-têtes dont les valeurs ont les tailles données, en octets. */
    private static HttpHandler avecEnTetes(int politique, int temoins) {
        return echange -> {
            echange.getResponseHeaders().set("Content-Security-Policy", "a".repeat(politique));
            echange.getResponseHeaders().set("Set-Cookie", "b".repeat(temoins));
            repondre(echange, STATUT_OK, FLUX.getBytes(StandardCharsets.UTF_8));
        };
    }

    /** Réponse gzip quelle que soit la requête, comme un cache qui sert sa variante compressée à tous. */
    private static HttpHandler contenuEnGzip(String corps) throws IOException {
        return annonceGzip(enGzip(corps));
    }

    private static byte[] enGzip(String corps) throws IOException {
        return enGzip(corps.getBytes(StandardCharsets.UTF_8));
    }

    private static byte[] enGzip(byte[] corps) throws IOException {
        ByteArrayOutputStream compresse = new ByteArrayOutputStream();
        try (GZIPOutputStream sortie = new GZIPOutputStream(compresse)) {
            sortie.write(corps);
        }
        return compresse.toByteArray();
    }

    private static HttpHandler annonceGzip(byte[] corps) {
        return echange -> {
            echange.getResponseHeaders().set("Content-Encoding", "gzip");
            repondre(echange, STATUT_OK, corps);
        };
    }

    /** Récupérateur dont tout nom se résout vers la bonne adresse, exempté pour le port du serveur. */
    private static RecuperateurWeb recuperateurLocal(ServeurLocal serveur) {
        GardeAdresses.Resolveur resolveur = hote -> new InetAddress[] { InetAddress.getByName(BONNE_ADRESSE) };
        List<String> exceptions = Stream.of("lent", "muet", "gros", "gzip", "entetes")
                .map(nom -> nom + ".exemple.test:" + serveur.port()).toList();
        return recuperateur(resolveur, exceptions, Optional.empty());
    }

    /** WEB-07-S4 : certificat valide pour le nom d'hôte accepté (SNI et Host d'origine), certificat d'un autre nom refusé. */
    @Test
    void certificatVerifiePourLeNomDHote(@TempDir Path dossier) throws IOException, GeneralSecurityException,
            InterruptedException {
        KeyStore magasinFlux = magasin(dossier, NOM_CERTIFIE);
        KeyStore magasinAutre = magasin(dossier, AUTRE_NOM_CERTIFIE);
        Optional<TrustOptions> certificatsDeTest = confiance(magasinFlux, magasinAutre);
        GardeAdresses.Resolveur resolveur = hote -> new InetAddress[] { InetAddress.getByName(BONNE_ADRESSE) };

        List<String> nomsSni = new CopyOnWriteArrayList<>();
        try (ServeurLocal conforme = https(magasinFlux, nomsSni)) {
            String adresse = "https://" + NOM_CERTIFIE + ":" + conforme.port() + "/flux";
            RecuperateurWeb.Contenu contenu = recuperateur(resolveur, List.of(NOM_CERTIFIE + ":" + conforme.port()),
                    certificatsDeTest).recuperer(adresse);
            assertArrayEquals(FLUX.getBytes(StandardCharsets.UTF_8), contenu.octets());
            assertEquals(List.of(NOM_CERTIFIE), nomsSni, "indication SNI du nom d'hôte d'origine");
            assertEquals(List.of(NOM_CERTIFIE + ":" + conforme.port()), conforme.hotesRecus);
        }
        try (ServeurLocal autreNom = https(magasinAutre, new CopyOnWriteArrayList<>())) {
            String adresse = "https://" + NOM_CERTIFIE + ":" + autreNom.port() + "/flux";
            RecuperationRefusee refus = assertThrows(RecuperationRefusee.class, () -> recuperateur(resolveur,
                    List.of(NOM_CERTIFIE + ":" + autreNom.port()), certificatsDeTest).recuperer(adresse));
            assertEquals(Motif.ERREUR_RESEAU, refus.motif());
            assertTrue(autreNom.hotesRecus.isEmpty(), "aucune requête HTTP après l'échec de la vérification");
        }
    }

    /** Destination HTTPS du nom certifié, résolue vers les adresses données, dans cet ordre. */
    private static DestinationControlee destinationHttps(int port, String... adresses) throws IOException {
        List<InetAddress> resolues = new ArrayList<>();
        for (String adresse : adresses) {
            resolues.add(InetAddress.getByName(adresse));
        }
        return new DestinationControlee(URI.create("https://" + NOM_CERTIFIE + ":" + port + "/flux"), resolues);
    }

    /** Confiance accordée aux certificats autosignés des magasins de test (alias égal au nom certifié). */
    private static Optional<TrustOptions> confiance(KeyStore... magasins) throws IOException, GeneralSecurityException {
        KeyStore confiance = KeyStore.getInstance("PKCS12");
        confiance.load(null, null);
        for (KeyStore magasin : magasins) {
            String alias = magasin.aliases().nextElement();
            confiance.setCertificateEntry(alias, magasin.getCertificate(alias));
        }
        TrustManagerFactory fabrique = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        fabrique.init(confiance);
        return Optional.of(TrustOptions.wrap(fabrique));
    }

    /**
     * Décision D3 : la connexion à la première adresse ne s'établit pas dans la part de délai qui lui est accordée
     * (négociation TLS retenue), la suivante de la même résolution est essayée.
     */
    @Test
    void adresseTropLenteAConnecterSuivanteEssayee(@TempDir Path dossier) throws IOException, GeneralSecurityException,
            InterruptedException {
        KeyStore magasinFlux = magasin(dossier, NOM_CERTIFIE);
        List<String> nomsSniLent = new CopyOnWriteArrayList<>();
        CountDownLatch retenue = new CountDownLatch(1);
        ServeurLocal[] serveurs = TransportEpingleTest.<GeneralSecurityException>surLeMemePort(
                port -> https(ecoute(BONNE_ADRESSE, port), magasinFlux, nomsSniLent, Optional.of(retenue)),
                port -> https(ecoute(MAUVAISE_ADRESSE, port), magasinFlux, new CopyOnWriteArrayList<>(),
                        Optional.empty()));
        try (ServeurLocal lent = serveurs[0];
                ServeurLocal rapide = serveurs[1];
                TransportEpingle transport = new TransportEpingle(vertx, BORNES, confiance(magasinFlux))) {
            DestinationControlee destination = destinationHttps(lent.port(), BONNE_ADRESSE, MAUVAISE_ADRESSE);
            assertEquals(STATUT_OK, transport.envoyer(destination, DELAI_DEUX_ADRESSES).statut());
            assertEquals(List.of(NOM_CERTIFIE), nomsSniLent, "la première adresse a été tentée");
            retenue.countDown();
            aucuneRequeteRecue(lent);
            assertEquals(1, rapide.hotesRecus.size());
        }
    }

    /** Aucune adresse n'est connectée dans le délai de la récupération : dépassement de délai, pas erreur réseau. */
    @Test
    void connexionsTropLentesClasseesEnDelaiDepasse(@TempDir Path dossier) throws IOException,
            GeneralSecurityException, InterruptedException {
        KeyStore magasinFlux = magasin(dossier, NOM_CERTIFIE);
        List<String> nomsSniPremier = new CopyOnWriteArrayList<>();
        List<String> nomsSniSecond = new CopyOnWriteArrayList<>();
        CountDownLatch retenue = new CountDownLatch(1);
        ServeurLocal[] serveurs = TransportEpingleTest.<GeneralSecurityException>surLeMemePort(
                port -> https(ecoute(BONNE_ADRESSE, port), magasinFlux, nomsSniPremier, Optional.of(retenue)),
                port -> https(ecoute(MAUVAISE_ADRESSE, port), magasinFlux, nomsSniSecond, Optional.of(retenue)));
        try (ServeurLocal premier = serveurs[0];
                ServeurLocal second = serveurs[1];
                TransportEpingle transport = new TransportEpingle(vertx, BORNES, confiance(magasinFlux))) {
            DestinationControlee destination = destinationHttps(premier.port(), BONNE_ADRESSE, MAUVAISE_ADRESSE);
            assertThrows(HttpTimeoutException.class, () -> transport.envoyer(destination, DELAI));
            await("les deux adresses tentées").until(() -> !nomsSniPremier.isEmpty() && !nomsSniSecond.isEmpty());
            retenue.countDown();
        }
    }

    /**
     * Connexion qui s'établit après l'échéance (négociation TLS plus longue que le délai) : le transport lève le
     * dépassement de délai et aucune requête n'est envoyée sur cette connexion.
     */
    @Test
    void requeteOuverteApresLEcheanceJamaisEnvoyee(@TempDir Path dossier) throws IOException, GeneralSecurityException,
            InterruptedException {
        KeyStore magasinFlux = magasin(dossier, NOM_CERTIFIE);
        List<String> nomsSni = new CopyOnWriteArrayList<>();
        CountDownLatch retenue = new CountDownLatch(1);
        try (ServeurLocal lent = https(magasinFlux, nomsSni, Optional.of(retenue));
                TransportEpingle transport = new TransportEpingle(vertx, BORNES, confiance(magasinFlux))) {
            DestinationControlee destination = destinationHttps(lent.port(), BONNE_ADRESSE);
            assertThrows(HttpTimeoutException.class, () -> transport.envoyer(destination, DELAI_COURT));
            retenue.countDown();
            aucuneRequeteRecue(lent);
            assertEquals(List.of(NOM_CERTIFIE), nomsSni, "la négociation TLS a bien eu lieu");
        }
    }

    /**
     * Appelant interrompu pendant la négociation TLS, bien avant la fin du délai : la requête que Vert.x ouvre ensuite
     * est coupée avant tout envoi.
     */
    @Test
    void requeteOuverteApresLAbandonDeLAppelantJamaisEnvoyee(@TempDir Path dossier) throws IOException,
            GeneralSecurityException, InterruptedException {
        KeyStore magasinFlux = magasin(dossier, NOM_CERTIFIE);
        List<String> nomsSni = new CopyOnWriteArrayList<>();
        CountDownLatch retenue = new CountDownLatch(1);
        try (ServeurLocal lent = https(magasinFlux, nomsSni, Optional.of(retenue));
                TransportEpingle transport = new TransportEpingle(vertx, BORNES, confiance(magasinFlux))) {
            DestinationControlee destination = destinationHttps(lent.port(), BONNE_ADRESSE);
            AtomicReference<Exception> issue = new AtomicReference<>();
            Thread appelant = new Thread(() -> {
                try {
                    transport.envoyer(destination, DELAI_LARGE);
                } catch (IOException | InterruptedException erreur) {
                    issue.set(erreur);
                }
            });
            appelant.start();
            await("négociation TLS commencée").until(() -> !nomsSni.isEmpty());
            appelant.interrupt();
            await("appelant revenu").until(() -> !appelant.isAlive());
            assertInstanceOf(InterruptedException.class, issue.get());
            retenue.countDown();
            aucuneRequeteRecue(lent);
        }
    }

    /** Constate qu'aucune requête n'arrive au serveur dans l'attente qui suit la libération de sa négociation TLS. */
    private static void aucuneRequeteRecue(ServeurLocal serveur) {
        await("aucune requête HTTP reçue").during(ATTENTE_APRES_NEGOCIATION)
                .atMost(ATTENTE_APRES_NEGOCIATION.multipliedBy(5)).until(serveur.hotesRecus::isEmpty);
    }

    /**
     * Le minuteur de connexion de Vert.x peut expirer juste avant l'échéance, alors qu'il reste moins d'un délai de
     * planification : la dernière connexion ayant épuisé son délai, c'est un dépassement de délai. Un refus TCP avec du
     * temps restant garde son erreur.
     */
    @Test
    void dernierDelaiDeConnexionEpuiseClasseEnDelaiDepasse() {
        ConnectException refus = new ConnectException("refusée");
        TimeoutException expiration = new TimeoutException("délai accordé à la connexion épuisé");
        IOException epuise = TransportEpingle.aucuneConnexion(NOM_CERTIFIE, List.of(refus, expiration), 1);
        assertInstanceOf(HttpTimeoutException.class, epuise);
        assertArrayEquals(new Throwable[] { refus, expiration }, epuise.getSuppressed());
        assertSame(refus, TransportEpingle.aucuneConnexion(NOM_CERTIFIE, List.of(refus), 1));
        assertInstanceOf(HttpTimeoutException.class, TransportEpingle.aucuneConnexion(NOM_CERTIFIE, List.of(refus), 0));
        assertInstanceOf(HttpTimeoutException.class, TransportEpingle.aucuneConnexion(NOM_CERTIFIE, List.of(), 1));
    }

    @Test
    void echecsDeConnexionDistinguesDesErreursTls() {
        assertTrue(TransportEpingle.echecDeConnexion(new ConnectException("refusée")));
        assertTrue(TransportEpingle.echecDeConnexion(new NoRouteToHostException("sans route")));
        assertTrue(TransportEpingle.echecDeConnexion(new TimeoutException("délai accordé à la connexion épuisé")));
        assertFalse(TransportEpingle.echecDeConnexion(new SSLHandshakeException("certificat d'un autre nom")));
        assertFalse(TransportEpingle.echecDeConnexion(new IOException("corps interrompu")));
    }

    /**
     * Sélecteur SNI du serveur de test : enregistre chaque nom reçu, puis, s'il a une retenue, bloque la négociation TLS
     * jusqu'à sa libération par le test.
     */
    private static final class SniEnregistre extends SNIMatcher {
        private final List<String> nomsSni;
        private final Optional<CountDownLatch> retenue;

        SniEnregistre(List<String> nomsSni, Optional<CountDownLatch> retenue) {
            super(StandardConstants.SNI_HOST_NAME);
            this.nomsSni = nomsSni;
            this.retenue = retenue;
        }

        @Override
        public boolean matches(SNIServerName nom) {
            nomsSni.add(((SNIHostName) nom).getAsciiName());
            retenue.ifPresent(SniEnregistre::attendre);
            return true;
        }

        private static void attendre(CountDownLatch verrou) {
            try {
                verrou.await(ATTENTE_SERVEUR_MUET_SECONDES, TimeUnit.SECONDS);
            } catch (InterruptedException interruption) {
                Thread.currentThread().interrupt();
            }
        }
    }

    /** Serveur HTTPS local qui présente le certificat du magasin et enregistre les noms SNI reçus. */
    private static ServeurLocal https(KeyStore magasin, List<String> nomsSni) throws IOException, GeneralSecurityException {
        return https(magasin, nomsSni, Optional.empty());
    }

    /** Serveur HTTPS local dont la négociation TLS attend, s'il y a une retenue, que le test la libère. */
    private static ServeurLocal https(KeyStore magasin, List<String> nomsSni, Optional<CountDownLatch> retenue)
            throws IOException, GeneralSecurityException {
        return https(ecoute(BONNE_ADRESSE, 0), magasin, nomsSni, retenue);
    }

    private static InetSocketAddress ecoute(String adresse, int port) throws IOException {
        return new InetSocketAddress(InetAddress.getByName(adresse), port);
    }

    private static ServeurLocal https(InetSocketAddress ecoute, KeyStore magasin, List<String> nomsSni,
            Optional<CountDownLatch> retenue) throws IOException, GeneralSecurityException {
        KeyManagerFactory cles = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
        cles.init(magasin, MOT_DE_PASSE_MAGASIN.toCharArray());
        SSLContext contexte = SSLContext.getInstance("TLS");
        contexte.init(cles.getKeyManagers(), null, null);
        HttpsServer serveur = HttpsServer.create(ecoute, 0);
        serveur.setHttpsConfigurator(new HttpsConfigurator(contexte) {
            @Override
            public void configure(HttpsParameters parametres) {
                SSLParameters ssl = getSSLContext().getDefaultSSLParameters();
                ssl.setSNIMatchers(List.of(new SniEnregistre(nomsSni, retenue)));
                parametres.setSSLParameters(ssl);
            }
        });
        return new ServeurLocal(serveur, Map.of("/", contenu(FLUX)));
    }

    /** Magasin PKCS12 d'une paire de clés EC et d'un certificat autosigné pour {@code nom}, produit par keytool. */
    private static KeyStore magasin(Path dossier, String nom) throws IOException, GeneralSecurityException,
            InterruptedException {
        Path fichier = dossier.resolve(nom + ".p12");
        boolean windows = System.getProperty("os.name").toLowerCase(Locale.ROOT).contains("win");
        Path keytool = Path.of(System.getProperty("java.home"), "bin", windows ? "keytool.exe" : "keytool");
        Process generation = new ProcessBuilder(keytool.toString(), "-genkeypair", "-alias", nom, "-keyalg", "EC",
                "-groupname", "secp256r1", "-dname", "CN=" + nom, "-ext", "SAN=dns:" + nom, "-validity", "2",
                "-storetype", "PKCS12", "-keystore", fichier.toString(), "-storepass", MOT_DE_PASSE_MAGASIN,
                "-keypass", MOT_DE_PASSE_MAGASIN)
                .redirectErrorStream(true).start();
        String sortie = new String(generation.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        if (generation.waitFor() != 0) {
            throw new IllegalStateException("keytool en échec pour " + nom + " : " + sortie);
        }
        KeyStore magasin = KeyStore.getInstance("PKCS12");
        try (InputStream entree = Files.newInputStream(fichier)) {
            magasin.load(entree, MOT_DE_PASSE_MAGASIN.toCharArray());
        }
        return magasin;
    }
}
