package io.argos.ingestion;

import java.time.Duration;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.inject.Inject;

import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.jboss.logging.Logger;

import io.quarkus.runtime.StartupEvent;

/**
 * Au démarrage, reclasse {@code RETRYABLE} les synchronisations {@code RUNNING} expirées ;
 * elles reprennent depuis le curseur persisté au lancement suivant (arc42 §6.4, COL-05-S2, QS-07).
 * La durée d'expiration est un paramètre d'exploitation ({@code argos.ingestion.running-expiry}). Le démarrage est
 * refusé si l'intervalle des marques de vie ({@code argos.ingestion.heartbeat-interval}) n'est pas plus court qu'elle :
 * un traitement en cours expirerait entre deux marques (COL-14).
 */
@ApplicationScoped
public class SyncRecovery {

    private static final Logger LOG = Logger.getLogger(SyncRecovery.class);

    @Inject
    SyncStore store;

    @ConfigProperty(name = "argos.ingestion.running-expiry", defaultValue = "PT30M")
    Duration runningExpiry;

    @ConfigProperty(name = "argos.ingestion.heartbeat-interval", defaultValue = "PT5M")
    Duration intervalleRafraichissement;

    void onStart(@Observes StartupEvent event) {
        if (intervalleRafraichissement.compareTo(runningExpiry) >= 0) {
            throw new IllegalStateException("argos.ingestion.heartbeat-interval (" + intervalleRafraichissement
                    + ") doit être plus court que argos.ingestion.running-expiry (" + runningExpiry + ")");
        }
        recover();
    }

    public int recover() {
        int recovered = store.recoverExpired(runningExpiry);
        if (recovered > 0) {
            LOG.infof("%d synchronisation(s) interrompue(s) reclassée(s) RETRYABLE", recovered);
        }
        return recovered;
    }
}
