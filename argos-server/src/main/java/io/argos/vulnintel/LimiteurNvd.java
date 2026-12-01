package io.argos.vulnintel;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Optional;

/**
 * Débit vers NVD borné par requête (COL-16) : au plus {@code capacite} requêtes par fenêtre glissante de 30 secondes,
 * limite publiée par NVD ({@value #SANS_CLE} sans clé d'API, {@value #AVEC_CLE} avec). Les réservations sont tenues en
 * mémoire, propres à l'instance ; l'heure vient de l'horloge injectée et aucune demande n'attend.
 */
final class LimiteurNvd {

    static final Duration FENETRE = Duration.ofSeconds(30);
    static final int SANS_CLE = 5;
    static final int AVEC_CLE = 50;

    private final Clock horloge;
    private final int capacite;
    private final Deque<Instant> reservations = new ArrayDeque<>();

    LimiteurNvd(Clock horloge, int capacite) {
        this.horloge = horloge;
        this.capacite = capacite;
    }

    /** Réserve une requête ; vide si elle est accordée, sinon l'instant à partir duquel une requête le sera. */
    synchronized Optional<Instant> reserver() {
        Instant maintenant = horloge.instant();
        // Sortent de la fenêtre les réservations anciennes, et celles qu'un recul de l'horloge place dans le futur.
        reservations.removeIf(reservee -> !reservee.plus(FENETRE).isAfter(maintenant) || reservee.isAfter(maintenant));
        if (reservations.size() < capacite) {
            reservations.addLast(maintenant);
            return Optional.empty();
        }
        return Optional.of(reservations.getFirst().plus(FENETRE));
    }
}
