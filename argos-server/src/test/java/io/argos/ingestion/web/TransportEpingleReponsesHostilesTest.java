package io.argos.ingestion.web;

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
    private static final String REPONSE_ANTICIPEE = "HTTP/1.1 103 Early Hints\r\n\r\n";
    private static final int REPONSES_ANTICIPEES = 1000;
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

    /** Longueur cumulée des messages d'un refus et de toutes ses causes, tels que le journal les écrit. */
    private static int longueurJournalisee(Throwable erreur) {
        int longueur = 0;
        for (Throwable cause = erreur; cause != null; cause = cause.getCause()) {
            longueur += String.valueOf(cause.getMessage()).length();
        }
        return longueur;
    }

    /** WEB-03 : la valeur d'en-tête choisie par le serveur distant n'est pas recopiée en entier dans le journal. */
    @Test
    void valeurDEnTeteDistanteNonRecopieeDansLeRefus() throws IOException {
        String valeur = "z".repeat(VALEUR_DISTANTE_OCTETS);
        try (ServeurBrut serveur = new ServeurBrut("HTTP/1.1 200 OK\r\nContent-Length: " + valeur + "\r\n\r\n")) {
            RecuperationRefusee refus = assertThrows(RecuperationRefusee.class, () -> recuperer(serveur));
            assertEquals(Motif.ERREUR_RESEAU, refus.motif());
            assertTrue(longueurJournalisee(refus) < VALEUR_DISTANTE_OCTETS / 10,
                    () -> "longueur des messages du refus et de ses causes : " + longueurJournalisee(refus));
        }
    }

    /** WEB-03 : le client HTTP n'écrit pas non plus la valeur dans le journal du serveur. */
    @Test
    void valeurDEnTeteDistanteAbsenteDuJournalDuClientHttp() throws IOException {
        String valeur = "z".repeat(VALEUR_DISTANTE_OCTETS);
        try (JournalCapture journal = JournalCapture.demarrer();
                ServeurBrut serveur = new ServeurBrut("HTTP/1.1 200 OK\r\nContent-Length: " + valeur + "\r\n\r\n")) {
            assertThrows(RecuperationRefusee.class, () -> recuperer(serveur));
            assertFalse(journal.contient("z".repeat(VALEUR_DISTANTE_OCTETS / 10)), "valeur distante au journal");
        }
    }

    /** WEB-03 : un serveur qui enchaîne les réponses 1xx est refusé. */
    @Test
    void reponsesAnticipeesSansFinRefusees() throws IOException {
        String reponse = REPONSE_ANTICIPEE.repeat(REPONSES_ANTICIPEES) + REPONSE_FINALE;
        try (ServeurBrut serveur = new ServeurBrut(reponse)) {
            RecuperationRefusee refus = assertThrows(RecuperationRefusee.class, () -> recuperer(serveur));
            assertEquals(Motif.ERREUR_RESEAU, refus.motif());
        }
    }
}
