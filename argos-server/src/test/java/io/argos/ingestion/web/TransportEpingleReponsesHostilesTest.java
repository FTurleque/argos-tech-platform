package io.argos.ingestion.web;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.logging.Level;

import org.jboss.logging.Logger;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import io.argos.ingestion.web.RecuperationRefusee.Motif;
import io.argos.testsupport.JournalCapture;
import io.vertx.core.Vertx;

/**
 * Transport épinglé face à un serveur qui écrit des réponses qu'un serveur HTTP ordinaire ne produit pas (WEB-03,
 * risque R-12) : les octets sont écrits tels quels sur une connexion TCP de la boucle locale.
 */
class TransportEpingleReponsesHostilesTest {

    private static final Logger LOG = Logger.getLogger(TransportEpingleReponsesHostilesTest.class);

    private static final String BOUCLE_LOCALE = "127.0.0.1";
    private static final String HOTE = "hostile.exemple.test";
    private static final String REPONSE_FINALE = "HTTP/1.1 200 OK\r\nContent-Length: 2\r\nConnection: close\r\n\r\nok";
    private static final String INDICATIONS_ANTICIPEES = "HTTP/1.1 103 Early Hints\r\nLink: </style.css>\r\n\r\n";
    private static final String POURSUITE = "HTTP/1.1 100 Continue\r\n\r\n";
    private static final int REPONSES_SANS_FIN = 1000;
    /** Décision du porteur du 2026-12-03 : 5 réponses 1xx au plus. */
    private static final int INFORMATIVES_MAX = 5;
    private static final int VALEUR_DISTANTE_OCTETS = 30_000;
    private static final long TAILLE_MAX = 1000;
    private static final int EN_TETES_MAX = 32_768;
    private static final long ARRET_VERTX_SECONDES = 10;
    private static final RecuperateurWeb.Bornes BORNES =
            new RecuperateurWeb.Bornes(Duration.ofSeconds(5), 5, TAILLE_MAX, EN_TETES_MAX);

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

    /** Serveur TCP qui répond à une unique requête par les octets donnés, puis ferme la connexion. */
    private static final class ServeurBrut implements AutoCloseable {
        private final ServerSocket ecoute;
        private final Thread fil;

        ServeurBrut(String reponse) throws IOException {
            ecoute = new ServerSocket(0, 1, InetAddress.getByName(BOUCLE_LOCALE));
            fil = new Thread(() -> servir(reponse), "serveur-brut");
            fil.setDaemon(true);
            fil.start();
        }

        int port() {
            return ecoute.getLocalPort();
        }

        private void servir(String reponse) {
            try (Socket client = ecoute.accept()) {
                BufferedReader requete = new BufferedReader(
                        new InputStreamReader(client.getInputStream(), StandardCharsets.ISO_8859_1));
                String ligne = requete.readLine();
                while (ligne != null && !ligne.isEmpty()) {
                    ligne = requete.readLine();
                }
                OutputStream sortie = client.getOutputStream();
                sortie.write(reponse.getBytes(StandardCharsets.ISO_8859_1));
                sortie.flush();
                client.shutdownOutput();
                client.getInputStream().readAllBytes();
            } catch (IOException connexionCoupee) {
                LOG.debugf(connexionCoupee, "connexion coupée : attendu quand le client refuse la réponse");
            }
        }

        @Override
        public void close() throws IOException {
            ecoute.close();
        }
    }

    private static RecuperateurWeb.Contenu recuperer(ServeurBrut serveur) {
        GardeAdresses garde = new GardeAdresses(hote -> new InetAddress[] { InetAddress.getByName(BOUCLE_LOCALE) },
                List.of(HOTE + ":" + serveur.port()));
        try (TransportEpingle transport = new TransportEpingle(vertx, BORNES, Optional.empty())) {
            return new RecuperateurWeb(garde, transport, BORNES, minuterie)
                    .recuperer("http://" + HOTE + ":" + serveur.port() + "/");
        }
    }

    private static String contentLengthIllisible() {
        return "HTTP/1.1 200 OK\r\nContent-Length: " + "z".repeat(VALEUR_DISTANTE_OCTETS) + "\r\n\r\n";
    }

    /** WEB-03 : la valeur choisie par le serveur distant est tronquée dans le refus, qui garde la nature de l'erreur. */
    @Test
    void valeurDEnTeteDistanteTronqueeDansLeRefus() throws IOException {
        try (ServeurBrut serveur = new ServeurBrut(contentLengthIllisible())) {
            RecuperationRefusee refus = assertThrows(RecuperationRefusee.class, () -> recuperer(serveur));
            assertEquals(Motif.ERREUR_RESEAU, refus.motif());
            ChaineDesCauses.assertRepriseBornee(refus);
            List<String> messages = ChaineDesCauses.messages(refus);
            assertTrue(messages.get(messages.size() - 1)
                    .startsWith("java.lang.IllegalArgumentException : Content-Length value is not a number: zzz"),
                    messages::toString);
        }
    }

    /**
     * WEB-03 : le client HTTP n'écrit pas non plus les octets distants au journal du serveur, que l'erreur porte sur les
     * en-têtes ou sur les en-têtes de fin, lus après le début de la réponse.
     */
    @Test
    void valeurDEnTeteDistanteAbsenteDuJournalDuClientHttp() throws IOException {
        String nomInvalide = "z".repeat(VALEUR_DISTANTE_OCTETS) + "\u0001: a\r\n\r\n";
        List<String> reponses = List.of(
                contentLengthIllisible(),
                "HTTP/1.1 200 OK\r\n" + nomInvalide,
                "HTTP/1.1 200 OK\r\nTransfer-Encoding: chunked\r\n\r\n0\r\n" + nomInvalide);
        for (String reponse : reponses) {
            try (JournalCapture journal = JournalCapture.demarrer(); ServeurBrut serveur = new ServeurBrut(reponse)) {
                assertThrows(RecuperationRefusee.class, () -> recuperer(serveur));
                assertFalse(journal.contient("z".repeat(ChaineDesCauses.REPRIS_MAX + 1)), "valeur distante au journal");
                assertTrue(journal.contient(Level.WARNING, "veille web : erreur de connexion"), journal::texte);
            }
        }
    }

    /** WEB-03 : cinq réponses 1xx précèdent la réponse sans l'empêcher d'être lue. */
    @Test
    void reponsesInformativesSousLaBorneAcceptees() throws IOException {
        for (String informative : List.of(INDICATIONS_ANTICIPEES, POURSUITE)) {
            try (ServeurBrut serveur = new ServeurBrut(informative.repeat(INFORMATIVES_MAX) + REPONSE_FINALE)) {
                assertArrayEquals("ok".getBytes(StandardCharsets.UTF_8), recuperer(serveur).octets());
            }
        }
    }

    /** Seules {@code 100} et {@code 103} précèdent une réponse : tout autre 1xx est la réponse, refusée. */
    @Test
    void autreReponseInformativeTenuePourLaReponse() throws IOException {
        try (ServeurBrut serveur = new ServeurBrut("HTTP/1.1 102 Processing\r\n\r\n" + REPONSE_FINALE)) {
            RecuperationRefusee refus = assertThrows(RecuperationRefusee.class, () -> recuperer(serveur));
            assertEquals(Motif.REPONSE_HTTP, refus.motif());
        }
    }

    /** WEB-03 : la sixième réponse 1xx, 103 et 100 comptées ensemble, est refusée, comme une suite sans fin. */
    @Test
    void reponsesInformativesAuDelaDeLaBorneRefusees() throws IOException {
        List<String> prefixes = List.of(
                INDICATIONS_ANTICIPEES.repeat(INFORMATIVES_MAX + 1),
                POURSUITE.repeat(INFORMATIVES_MAX + 1),
                (INDICATIONS_ANTICIPEES + POURSUITE).repeat(INFORMATIVES_MAX / 2 + 1),
                INDICATIONS_ANTICIPEES.repeat(REPONSES_SANS_FIN));
        for (String prefixe : prefixes) {
            try (ServeurBrut serveur = new ServeurBrut(prefixe + REPONSE_FINALE)) {
                RecuperationRefusee refus = assertThrows(RecuperationRefusee.class, () -> recuperer(serveur));
                assertEquals(Motif.ERREUR_RESEAU, refus.motif());
            }
        }
    }
}
