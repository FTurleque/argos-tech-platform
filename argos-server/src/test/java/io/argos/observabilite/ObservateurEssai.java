package io.argos.observabilite;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.ObservesAsync;

/** Observateur asynchrone des tests de journalisation (EXP-28) : exécute l'action portée par l'événement. */
@ApplicationScoped
public class ObservateurEssai {

    /** Événement d'essai : son action est celle de l'observateur. */
    public record EvenementEssai(Runnable action) {
    }

    void observer(@ObservesAsync EvenementEssai evenement) {
        evenement.action().run();
    }
}
