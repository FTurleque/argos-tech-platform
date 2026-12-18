package io.argos.architecture.exemples;

import java.util.UUID;

import io.argos.workspace.subscription.SubscriptionService;

/**
 * Appel d'un changement d'état d'abonnement depuis une classe étrangère à l'API, contre lequel
 * {@code SubscriptionIsolationTest} vérifie que sa règle le refuse. Jamais exécuté.
 */
public final class AppelantDEtatDUnAbonnement {

    private AppelantDEtatDUnAbonnement() {
    }

    public static void suspendre(SubscriptionService service, UUID abonnement, UUID compte) {
        service.suspend(abonnement, compte);
    }
}
