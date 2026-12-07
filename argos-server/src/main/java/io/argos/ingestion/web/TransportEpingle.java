package io.argos.ingestion.web;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.SocketException;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicReference;

import org.jboss.logging.Logger;

import io.netty.buffer.ByteBufInputStream;
import io.vertx.core.AsyncResult;
import io.vertx.core.Vertx;
import io.vertx.core.buffer.Buffer;
import io.vertx.core.http.HttpClient;
import io.vertx.core.http.HttpClientOptions;
import io.vertx.core.http.HttpClientRequest;
import io.vertx.core.http.HttpClientResponse;
import io.vertx.core.http.HttpHeaders;
import io.vertx.core.http.HttpMethod;
import io.vertx.core.http.RequestOptions;
import io.vertx.core.net.SocketAddress;
import io.vertx.core.net.TrustOptions;

/**
 * Transport de production de la veille web (WEB-07, décision D1 du changement {@code epingler-adresse-veille-web}) :
 * client HTTP de Vert.x, déjà fourni par Quarkus, qui ouvre la connexion TCP vers une adresse IP de la
 * {@link DestinationControlee} et ne fait aucune résolution DNS. Le nom d'hôte d'origine porte l'en-tête
 * {@code Host}, l'indication SNI et la vérification du certificat (identification HTTPS du point de terminaison).
 *
 * <p>Les réponses informatives et les messages d'erreur nés des octets du serveur sont bornés par
 * {@link DefensesReponse}.
 *
 * <p>Les adresses IP sont essayées dans l'ordre de la résolution contrôlée, la suivante seulement quand la connexion
 * à la précédente n'est pas établie (connexion refusée, hôte sans route, ou part du délai accordée à l'adresse
 * épuisée), dans le délai global de la récupération (décision D3), mesuré sur l'horloge monotone de la JVM. Une réponse
 * dont les en-têtes cumulés dépassent {@link RecuperateurWeb.Bornes#enTetesMax()} est une erreur d'entrée-sortie. Le
 * corps est lu en entier dans ce délai, au plus jusqu'à {@code tailleMax + 1} octets, puis la connexion est coupée : la
 * récupération constate le dépassement. Le corps est rendu tel que reçu, avec son codage ({@link DecodageContenu}).
 * À l'échéance, que la connexion soit établie ou non, la requête est abandonnée, y compris si elle s'ouvre après, et le
 * transport lève {@link HttpTimeoutException}.
 */
final class TransportEpingle implements RecuperateurWeb.Transport, AutoCloseable {

    private static final Logger LOG = Logger.getLogger(TransportEpingle.class);

    static final String TYPES_ACCEPTES =
            "application/rss+xml, application/atom+xml, application/xml, text/xml, text/html;q=0.9, */*;q=0.5";

    /** Délai minimal de connexion accordé à une adresse, en millisecondes. */
    private static final long CONNEXION_MIN_MS = 1;

    private final HttpClient client;
    private final long tailleMax;

    /**
     * @param vertx instance Vert.x qui porte le client
     * @param bornes tailles maximales du contenu et des en-têtes d'une réponse
     * @param confiance certificats de confiance ; à défaut, ceux de la JVM
     */
    TransportEpingle(Vertx vertx, RecuperateurWeb.Bornes bornes, Optional<TrustOptions> confiance) {
        HttpClientOptions options = new HttpClientOptions()
                .setMaxHeaderSize(bornes.enTetesMax())
                .setKeepAlive(false)
                .setVerifyHost(true)
                .setForceSni(true)
                // Netty ne décompresse rien : il le ferait sur la boucle d'événements, hors de la taille maximale et de
                // l'échéance. DecodageContenu s'en charge à la lecture, sur le fil appelant.
                .setTryUseCompression(false);
        confiance.ifPresent(options::setTrustOptions);
        this.client = vertx.httpClientBuilder().with(options)
                .withConnectHandler(DefensesReponse::journaliserErreurs)
                .build();
        this.tailleMax = bornes.tailleMax();
    }

    @Override
    public RecuperateurWeb.Reponse envoyer(DestinationControlee destination, Duration delai)
            throws IOException, InterruptedException {
        long echeance = System.nanoTime() + delai.toNanos();
        List<InetAddress> adresses = destination.adresses();
        List<Exception> echecs = new ArrayList<>();
        for (int rang = 0; rang < adresses.size(); rang++) {
            long resteMs = resteMillis(echeance);
            if (resteMs <= 0) {
                break;
            }
            long connexionMs = Math.max(CONNEXION_MIN_MS, resteMs / (adresses.size() - rang));
            try {
                return envoyerA(destination, adresses.get(rang), connexionMs, echeance);
            } catch (EchecConnexion echec) {
                LOG.debugf(echec.getCause(), "veille web : connexion impossible à %s pour %s",
                        adresses.get(rang).getHostAddress(), destination.hote());
                echecs.add(echec.echec());
            }
        }
        throw aucuneConnexion(destination.hote(), echecs, resteMillis(echeance));
    }

    /**
     * Erreur à lever quand aucune adresse n'est connectée. C'est un dépassement de délai, auquel tous les échecs sont
     * joints, s'il ne reste pas de temps ou si la dernière connexion tentée a épuisé le délai accordé (tout le reste
     * de la récupération, dont le minuteur de Vert.x peut expirer juste avant l'échéance) ; sinon, l'échec TCP de la
     * dernière adresse, auquel les précédents sont joints.
     */
    static IOException aucuneConnexion(String hote, List<Exception> echecs, long resteMs) {
        if (resteMs > 0 && !echecs.isEmpty()
                && echecs.get(echecs.size() - 1) instanceof SocketException derniere) {
            echecs.subList(0, echecs.size() - 1).forEach(derniere::addSuppressed);
            return derniere;
        }
        HttpTimeoutException expiration = new HttpTimeoutException("délai dépassé pour " + hote);
        echecs.forEach(expiration::addSuppressed);
        return expiration;
    }

    /** Millisecondes restant avant l'échéance, lue sur l'horloge monotone de la JVM ({@code System.nanoTime()}). */
    private static long resteMillis(long echeance) {
        return TimeUnit.NANOSECONDS.toMillis(echeance - System.nanoTime());
    }

    /**
     * Vrai pour une connexion non établie : l'adresse suivante peut alors être essayée. C'est un échec TCP (connexion
     * refusée, hôte sans route, délai de connexion du système, tous des {@link SocketException}) ou l'épuisement du
     * délai accordé à la connexion ({@code RequestOptions.setConnectTimeout}), que Vert.x signale par une
     * {@link TimeoutException} et mesure jusqu'à la fin de la négociation TLS. Une erreur de cette négociation, dont un
     * certificat non conforme au nom d'hôte, n'en est pas une.
     */
    static boolean echecDeConnexion(Throwable cause) {
        return cause instanceof SocketException || cause instanceof TimeoutException;
    }

    /** Échec de connexion à une adresse, distingué des autres erreurs pour l'essai de l'adresse suivante. */
    private static final class EchecConnexion extends IOException {
        private static final long serialVersionUID = 1L;

        EchecConnexion(Exception cause) {
            super(cause.getMessage(), cause);
        }

        Exception echec() {
            return (Exception) getCause();
        }
    }

    private RecuperateurWeb.Reponse envoyerA(DestinationControlee destination, InetAddress adresse, long connexionMs,
            long echeance) throws IOException, InterruptedException {
        LOG.debugf("veille web : connexion à %s pour %s", adresse.getHostAddress(), destination.hote());
        AtomicReference<HttpClientRequest> requete = new AtomicReference<>();
        CompletableFuture<RecuperateurWeb.Reponse> resultat = new CompletableFuture<>();
        client.request(options(destination, adresse, connexionMs))
                .onComplete(ouverture -> envoyerSiAttendue(ouverture, requete, resultat));
        return attendre(destination, echeance, requete, resultat);
    }

    /** Requête GET vers l'adresse IP, avec le nom d'hôte d'origine pour Host, SNI et la vérification du certificat. */
    private static RequestOptions options(DestinationControlee destination, InetAddress adresse, long connexionMs) {
        return new RequestOptions()
                .setMethod(HttpMethod.GET)
                .setServer(SocketAddress.inetSocketAddress(new InetSocketAddress(adresse, destination.port())))
                .setHost(destination.hote())
                .setPort(destination.port())
                .setSsl(destination.chiffree())
                .setURI(destination.cheminEtRequete())
                .setConnectTimeout(connexionMs)
                .putHeader(HttpHeaders.USER_AGENT, RecuperateurWeb.AGENT)
                .putHeader(HttpHeaders.ACCEPT, TYPES_ACCEPTES)
                .putHeader(HttpHeaders.ACCEPT_ENCODING, DecodageContenu.CODAGE_ACCEPTE);
    }

    /** Rappel d'ouverture : envoie la requête ouverte, sauf si l'appelant a déjà abandonné la réponse. */
    private void envoyerSiAttendue(AsyncResult<HttpClientRequest> ouverture, AtomicReference<HttpClientRequest> requete,
            CompletableFuture<RecuperateurWeb.Reponse> resultat) {
        if (ouverture.failed()) {
            Throwable cause = ouverture.cause();
            resultat.completeExceptionally(echecDeConnexion(cause) ? new EchecConnexion((Exception) cause) : cause);
            return;
        }
        HttpClientRequest ouverte = ouverture.result();
        // Requête publiée avant le contrôle : si l'appelant abandonne entre les deux, l'un ou l'autre la coupe.
        requete.set(ouverte);
        if (resultat.isDone()) {
            // Ouverte après l'échéance ou l'interruption de l'appelant : abandonnée avant tout envoi.
            ouverte.reset();
            return;
        }
        DefensesReponse.limiterReponsesInformatives(ouverte, resultat);
        ouverte.send().onComplete(envoi -> {
            if (envoi.failed()) {
                resultat.completeExceptionally(envoi.cause());
            } else {
                lireCorps(envoi.result(), ouverte, resultat);
            }
        });
    }

    /** Attend la réponse jusqu'à l'échéance ; l'abandonne sur dépassement ou interruption. */
    private static RecuperateurWeb.Reponse attendre(DestinationControlee destination, long echeance,
            AtomicReference<HttpClientRequest> requete, CompletableFuture<RecuperateurWeb.Reponse> resultat)
            throws IOException, InterruptedException {
        try {
            long resteMs = Math.max(CONNEXION_MIN_MS, resteMillis(echeance));
            return resultat.get(resteMs, TimeUnit.MILLISECONDS);
        } catch (TimeoutException expiration) {
            abandonner(resultat, requete);
            HttpTimeoutException delaiDepasse = new HttpTimeoutException("délai dépassé pour " + destination.hote());
            delaiDepasse.initCause(expiration);
            throw delaiDepasse;
        } catch (InterruptedException interruption) {
            abandonner(resultat, requete);
            throw interruption;
        } catch (ExecutionException echec) {
            throw erreurDeRequete(destination.hote(), echec.getCause());
        }
    }

    /**
     * Erreur d'entrée-sortie d'une requête en échec. Un échec de connexion est rendu tel quel, pour l'essai de l'adresse
     * suivante ; toute autre cause peut porter des octets du serveur distant et passe par
     * {@link DefensesReponse#causeBornee}.
     */
    private static IOException erreurDeRequete(String hote, Throwable cause) {
        if (cause instanceof EchecConnexion echecConnexion) {
            return echecConnexion;
        }
        Throwable bornee = DefensesReponse.causeBornee(cause);
        if (bornee instanceof IOException entreeSortie) {
            return entreeSortie;
        }
        return new IOException("échec de la requête vers " + hote + " : " + bornee.getMessage(), bornee);
    }

    /**
     * Accumule le corps jusqu'à {@code tailleMax + 1} octets, puis rend la réponse. Le corps est rendu en flux sur le
     * tampon reçu, sans copie ; la réponse est marquée tronquée quand le corps dépasse la taille maximale.
     */
    private void lireCorps(HttpClientResponse reponse, HttpClientRequest requete,
            CompletableFuture<RecuperateurWeb.Reponse> resultat) {
        long plafond = Math.min(Integer.MAX_VALUE, tailleMax + 1);
        Buffer corps = Buffer.buffer();
        Runnable terminer = () -> resultat.complete(new RecuperateurWeb.Reponse(reponse.statusCode(),
                Optional.ofNullable(reponse.getHeader(HttpHeaders.LOCATION)),
                Optional.ofNullable(reponse.getHeader(HttpHeaders.CONTENT_TYPE)),
                String.join(", ", reponse.headers().getAll(HttpHeaders.CONTENT_ENCODING)),
                new ByteBufInputStream(corps.getByteBuf()), corps.length() > tailleMax));
        reponse.exceptionHandler(resultat::completeExceptionally);
        reponse.handler(morceau -> {
            if (resultat.isDone()) {
                return;
            }
            int place = (int) (plafond - corps.length());
            if (morceau.length() < place) {
                corps.appendBuffer(morceau);
                return;
            }
            corps.appendBuffer(morceau, 0, place);
            terminer.run();
            requete.reset();
        });
        reponse.endHandler(fin -> terminer.run());
    }

    /**
     * Marque la réponse attendue comme abandonnée, puis coupe la requête si elle est déjà ouverte ; ouverte plus tard,
     * elle est coupée par le rappel d'ouverture, qui voit l'abandon.
     */
    private static void abandonner(CompletableFuture<RecuperateurWeb.Reponse> resultat,
            AtomicReference<HttpClientRequest> requete) {
        resultat.cancel(false);
        HttpClientRequest enCours = requete.get();
        if (enCours != null) {
            enCours.reset();
        }
    }

    @Override
    public void close() {
        client.close();
    }
}
