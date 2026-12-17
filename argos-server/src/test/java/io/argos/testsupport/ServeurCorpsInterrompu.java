package io.argos.testsupport;

import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Serveur HTTP local qui rend un statut 200 et un début de corps, puis s'arrête sans fermer la connexion : la réponse
 * annonce plus d'octets qu'elle n'en envoie. Il reproduit un service qui se fige après ses en-têtes, ce que le délai
 * d'une requête {@code java.net.http} ne détecte pas. Les connexions sont lâchées à la fermeture du serveur.
 */
public final class ServeurCorpsInterrompu implements AutoCloseable {

    private static final int OCTETS_ANNONCES = 4096;

    private final ServerSocket ecoute;
    private final String debutDeCorps;
    private final CountDownLatch fin = new CountDownLatch(1);
    private final AtomicInteger demandes = new AtomicInteger();

    private ServeurCorpsInterrompu(ServerSocket ecoute, String debutDeCorps) {
        this.ecoute = ecoute;
        this.debutDeCorps = debutDeCorps;
    }

    /** Serveur sur la boucle locale ; {@code debutDeCorps} est la partie du corps réellement envoyée. */
    public static ServeurCorpsInterrompu demarrer(String debutDeCorps) {
        try {
            ServerSocket ecoute = new ServerSocket(0, 5, InetAddress.getLoopbackAddress());
            ServeurCorpsInterrompu serveur = new ServeurCorpsInterrompu(ecoute, debutDeCorps);
            Thread fil = new Thread(serveur::accepter, "serveur-corps-interrompu");
            fil.setDaemon(true);
            fil.start();
            return serveur;
        } catch (IOException impossible) {
            throw new IllegalStateException("serveur de test impossible à démarrer", impossible);
        }
    }

    /** Adresse de base, sans barre finale. */
    public String base() {
        return "http://127.0.0.1:" + ecoute.getLocalPort();
    }

    /** Nombre de connexions reçues. */
    public int demandes() {
        return demandes.get();
    }

    private void accepter() {
        try {
            while (!ecoute.isClosed()) {
                Socket connexion = ecoute.accept();
                demandes.incrementAndGet();
                Thread fil = new Thread(() -> servir(connexion), "serveur-corps-interrompu-connexion");
                fil.setDaemon(true);
                fil.start();
            }
        } catch (IOException echec) {
            // La fermeture du serveur interrompt l'attente d'une connexion ; tout autre échec arrête ce fil avec sa trace.
            if (!ecoute.isClosed()) {
                throw new UncheckedIOException("le serveur de test n'accepte plus de connexion", echec);
            }
        }
    }

    private void servir(Socket connexion) {
        try (Socket socket = connexion) {
            socket.getInputStream().read(new byte[8192]);
            OutputStream sortie = socket.getOutputStream();
            sortie.write(("HTTP/1.1 200 OK\r\nContent-Type: application/json\r\nContent-Length: " + OCTETS_ANNONCES + "\r\n\r\n"
                    + debutDeCorps).getBytes(StandardCharsets.UTF_8));
            sortie.flush();
            fin.await();
        } catch (IOException | InterruptedException abandon) {
            Thread.currentThread().interrupt();
        }
    }

    @Override
    public void close() {
        fin.countDown();
        try {
            ecoute.close();
        } catch (IOException echec) {
            throw new UncheckedIOException("serveur de test non fermé", echec);
        }
    }
}
