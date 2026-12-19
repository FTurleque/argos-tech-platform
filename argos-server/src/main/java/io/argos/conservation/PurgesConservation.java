package io.argos.conservation;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.enterprise.inject.Any;
import jakarta.enterprise.inject.Instance;
import jakarta.inject.Inject;

import org.eclipse.microprofile.config.Config;
import org.jboss.logging.Logger;

import io.argos.observabilite.ErreursImprevues;
import io.argos.observabilite.TacheObservee;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.quarkus.runtime.StartupEvent;
import io.quarkus.scheduler.Scheduled;

/**
 * Purge quotidienne des données journalisées (DATA-0056, EXP-17) : applique chaque {@link RegleConservation}
 * déclarée, dans l'ordre de leurs noms, avec la durée réglée par {@code argos.conservation.<nom>}.
 *
 * <p>Chaque règle est une unité isolée (arc42 §8.5, DATA-0056) : un échec d'accès à la base comme une erreur imprévue
 * est journalisé au niveau erreur avec sa cause et compté ({@code argos_purges_echecs_total}, étiquette {@code regle}),
 * puis la règle suivante s'exécute. La première erreur imprévue est relancée au planificateur en fin d'exécution, les
 * suivantes en erreurs supprimées. Au démarrage, chaque règle doit avoir un nom unique et une durée positive.
 */
@ApplicationScoped
public class PurgesConservation {

    static final String METRIQUE_LIGNES = "argos.purges.lignes";
    static final String METRIQUE_ECHECS = "argos.purges.echecs";
    private static final String ETIQUETTE_REGLE = "regle";

    private static final Logger LOG = Logger.getLogger(PurgesConservation.class);

    /** Issue d'une règle : limite appliquée, lignes supprimées, réussite. */
    public record Bilan(String regle, Instant limite, long supprimees, boolean reussie) {
    }

    /** Issue d'une exécution : bilan de chaque règle, erreurs imprévues retenues dans l'ordre des règles. */
    public record Execution(List<Bilan> bilans, List<RuntimeException> erreursImprevues) {

        /** Relance la première erreur imprévue de l'exécution, les suivantes en erreurs supprimées ; sans effet sinon. */
        public void relancerErreurImprevue() {
            ErreursImprevues.relancer(erreursImprevues);
        }
    }

    @Inject
    @Any
    Instance<RegleConservation> regles;

    @Inject
    Clock horloge;

    @Inject
    Config configuration;

    @Inject
    MeterRegistry registre;

    void verifierAuDemarrage(@Observes StartupEvent demarrage) {
        Set<String> noms = new HashSet<>();
        for (RegleConservation regle : regles) {
            if (!noms.add(regle.nom())) {
                throw new IllegalStateException("règle de conservation déclarée deux fois : " + regle.nom());
            }
            conservation(regle);
        }
    }

    @TacheObservee
    @Scheduled(identity = "argos-purge-conservation", cron = "{argos.conservation.cron}",
            timeZone = "{argos.alerting.fuseau}", concurrentExecution = Scheduled.ConcurrentExecution.SKIP)
    void planifiee() {
        executer(horloge.instant()).relancerErreurImprevue();
    }

    /**
     * Applique toutes les règles à l'instant {@code maintenant} et rend le bilan de chacune. L'appelant n'ouvre pas de
     * transaction : chaque lot de suppression est validé à part.
     */
    public Execution executer(Instant maintenant) {
        List<RegleConservation> declarees = new ArrayList<>();
        regles.forEach(declarees::add);
        return executer(maintenant, declarees);
    }

    /** Applique les règles données, dans l'ordre de leurs noms. */
    Execution executer(Instant maintenant, List<RegleConservation> declarees) {
        List<RegleConservation> ordonnees = new ArrayList<>(declarees);
        ordonnees.sort(Comparator.comparing(RegleConservation::nom));
        ErreursImprevues imprevues = new ErreursImprevues();
        List<Bilan> bilans = new ArrayList<>();
        for (RegleConservation regle : ordonnees) {
            bilans.add(appliquer(regle, maintenant.minus(conservation(regle)), imprevues));
        }
        return new Execution(List.copyOf(bilans), imprevues.retenues());
    }

    /**
     * Frontière d'erreur de la tâche planifiée, unité « règle » : l'échec d'accès à la base ({@code ErreurBase}) ou
     * l'erreur imprévue est journalisé avec sa cause et compté, sans empêcher les règles suivantes ; l'erreur imprévue
     * est retenue dans {@code imprevues}.
     */
    private Bilan appliquer(RegleConservation regle, Instant limite, ErreursImprevues imprevues) {
        String unite = "conservation " + regle.nom() + " : purge";
        Bilan bilan = imprevues.isolerHorsTransaction(LOG, unite, () -> purger(regle, limite),
                new Bilan(regle.nom(), limite, 0, false));
        if (!bilan.reussie()) {
            compteur(METRIQUE_ECHECS, "Règles de conservation en échec", regle.nom()).increment();
        }
        return bilan;
    }

    private Bilan purger(RegleConservation regle, Instant limite) {
        long supprimees = regle.purger(limite);
        compteur(METRIQUE_LIGNES, "Lignes supprimées par la purge de conservation", regle.nom()).increment(supprimees);
        LOG.infof("conservation %s : %d ligne(s) antérieure(s) au %s supprimée(s)", regle.nom(), supprimees, limite);
        return new Bilan(regle.nom(), limite, supprimees, true);
    }

    /** Durée réglée pour la règle ; absente, nulle ou négative : erreur de configuration. */
    Duration conservation(RegleConservation regle) {
        String propriete = RegleConservation.PREFIXE_PROPRIETE + regle.nom();
        Optional<Duration> duree = configuration.getOptionalValue(propriete, Duration.class);
        if (duree.isEmpty() || duree.get().isNegative() || duree.get().isZero()) {
            throw new IllegalStateException("durée de conservation absente ou non positive : " + propriete);
        }
        return duree.get();
    }

    private Counter compteur(String nom, String description, String regle) {
        return Counter.builder(nom).description(description).tag(ETIQUETTE_REGLE, regle).register(registre);
    }
}
