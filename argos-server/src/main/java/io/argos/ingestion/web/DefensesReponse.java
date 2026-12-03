package io.argos.ingestion.web;

import java.io.IOException;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;

import org.jboss.logging.Logger;

import io.argos.commun.Conversions;
import io.vertx.core.http.HttpClientRequest;
import io.vertx.core.http.HttpConnection;

/**
 * Défenses du transport de la veille web contre ce qu'un serveur distant écrit (WEB-03, risque R-12, arc42 §8.3) :
 * nombre de réponses informatives borné par requête, et reprises du serveur tronquées avant le journal.
 */
final class DefensesReponse {

    private static final Logger LOG = Logger.getLogger(DefensesReponse.class);

    /** Nombre maximal de réponses informatives ({@code 100}, {@code 103}) précédant la réponse d'une requête. */
    static final int REPONSES_INFORMATIVES_MAX = 5;

    /** Longueur maximale, en caractères, de ce qu'un message au journal reprend du serveur distant. */
    static final int MESSAGE_JOURNALISE_MAX = 200;

    /** Nombre de maillons d'une chaîne de causes examinés et recopiés : elle peut se refermer sur elle-même. */
    private static final int CAUSES_MAX = 8;

    private DefensesReponse() {
    }

    /**
     * Abandonne la requête à la réponse informative de trop : la réponse attendue échoue par une
     * {@link IOException} et la connexion est coupée.
     */
    static void limiterReponsesInformatives(HttpClientRequest requete, CompletableFuture<?> resultat) {
        AtomicInteger recues = new AtomicInteger();
        Runnable compter = () -> {
            // La suite d'une même lecture réseau est décodée après la coupure : seule la réponse de trop agit.
            if (recues.incrementAndGet() == REPONSES_INFORMATIVES_MAX + 1) {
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
     * leur message entier. Une requête en cours reçoit la même erreur, que la récupération journalise comme un refus ;
     * cette ligne est la seule trace d'une erreur survenue sans requête en cours.
     */
    static void journaliserErreurs(HttpConnection connexion) {
        connexion.exceptionHandler(erreur -> LOG.warnf(causeBornee(erreur), "veille web : erreur de connexion avec %s",
                connexion.remoteAddress()));
    }

    /**
     * La cause elle-même si tous les messages de sa chaîne tiennent dans {@link #MESSAGE_JOURNALISE_MAX} ; sinon sa
     * copie aux messages tronqués, qui garde le nom de chaque classe d'origine et sa pile.
     */
    static Throwable causeBornee(Throwable origine) {
        List<Throwable> chaine = Stream.iterate(origine, Objects::nonNull, Throwable::getCause).limit(CAUSES_MAX).toList();
        if (chaine.stream().noneMatch(DefensesReponse::messageTropLong)) {
            return origine;
        }
        Throwable copie = null;
        for (int rang = chaine.size() - 1; rang >= 0; rang--) {
            Throwable maillon = new CauseTronquee(chaine.get(rang));
            if (copie != null) {
                maillon.initCause(copie);
            }
            copie = maillon;
        }
        return copie;
    }

    private static boolean messageTropLong(Throwable cause) {
        return cause.getMessage() != null && cause.getMessage().length() > MESSAGE_JOURNALISE_MAX;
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
