package io.argos.ingestion.web;

import java.io.IOException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;

import org.jboss.logging.Logger;

import io.argos.commun.Conversions;
import io.vertx.core.http.HttpClientRequest;
import io.vertx.core.http.HttpConnection;

/**
 * Défenses du transport de la veille web contre ce qu'un serveur distant écrit (WEB-03, risque R-12, arc42 §8.3) :
 * nombre de réponses informatives borné par requête, et messages d'erreur tronqués avant le journal.
 */
final class DefensesReponse {

    private static final Logger LOG = Logger.getLogger(DefensesReponse.class);

    /** Nombre maximal de réponses informatives ({@code 100}, {@code 103}) précédant la réponse d'une requête. */
    static final int REPONSES_INFORMATIVES_MAX = 5;

    /** Longueur maximale, en caractères, d'un message d'erreur né des octets du serveur distant, au journal. */
    static final int MESSAGE_JOURNALISE_MAX = 200;

    private DefensesReponse() {
    }

    /**
     * Abandonne la requête à la réponse informative de trop : la réponse attendue échoue par une
     * {@link IOException} et la connexion est coupée.
     */
    static void limiterReponsesInformatives(HttpClientRequest requete, CompletableFuture<?> resultat) {
        AtomicInteger recues = new AtomicInteger();
        Runnable compter = () -> {
            if (recues.incrementAndGet() > REPONSES_INFORMATIVES_MAX) {
                resultat.completeExceptionally(
                        new IOException("plus de " + REPONSES_INFORMATIVES_MAX + " réponses informatives (1xx)"));
                requete.reset();
            }
        };
        requete.continueHandler(sansValeur -> compter.run());
        requete.earlyHintsHandler(indications -> compter.run());
    }

    /**
     * Prend en charge les erreurs d'une connexion : sans traitement, Vert.x les écrit lui-même au niveau ERROR avec
     * leur message entier. La requête en cours reçoit la même erreur, que la récupération journalise comme un refus.
     */
    static void journaliserErreurs(HttpConnection connexion) {
        connexion.exceptionHandler(erreur -> LOG.debugf(causeBornee(erreur), "veille web : erreur de connexion avec %s",
                connexion.remoteAddress()));
    }

    /**
     * La cause elle-même si tous les messages de sa chaîne tiennent dans {@link #MESSAGE_JOURNALISE_MAX} ; sinon sa
     * copie aux messages tronqués, qui garde le nom de chaque classe d'origine et sa pile.
     */
    static Throwable causeBornee(Throwable origine) {
        if (!messageTropLong(origine)) {
            return origine;
        }
        CauseTronquee copie = new CauseTronquee(origine);
        if (origine.getCause() != null) {
            copie.initCause(causeBornee(origine.getCause()));
        }
        return copie;
    }

    private static boolean messageTropLong(Throwable origine) {
        for (Throwable cause = origine; cause != null; cause = cause.getCause()) {
            if (cause.getMessage() != null && cause.getMessage().length() > MESSAGE_JOURNALISE_MAX) {
                return true;
            }
        }
        return false;
    }

    /** Remplaçant journalisable d'une erreur dont un message dépasse la longueur journalisée. */
    private static final class CauseTronquee extends Exception {
        private static final long serialVersionUID = 1L;

        CauseTronquee(Throwable origine) {
            super(origine.getClass().getName() + " : "
                    + Conversions.couper(origine.getMessage(), MESSAGE_JOURNALISE_MAX));
            setStackTrace(origine.getStackTrace());
        }
    }
}
