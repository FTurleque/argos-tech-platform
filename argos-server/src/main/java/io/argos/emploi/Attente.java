package io.argos.emploi;

import java.time.Duration;
import java.util.concurrent.locks.LockSupport;

/** Attente d'un passage planifié avant de reprendre ses appels : remplacée par les tests, qui n'attendent pas. */
@FunctionalInterface
interface Attente {

    /** Suspend le fil courant pour la durée donnée. */
    void dormir(Duration duree);

    /** Attente réelle du fil courant. */
    static Attente reelle() {
        return duree -> LockSupport.parkNanos(duree.toNanos());
    }
}
