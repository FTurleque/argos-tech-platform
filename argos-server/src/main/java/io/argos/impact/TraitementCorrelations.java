package io.argos.impact;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

import jakarta.annotation.PostConstruct;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.jboss.logging.Logger;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.quarkus.narayana.jta.QuarkusTransactionException;
import io.quarkus.scheduler.Scheduled;

import io.argos.commun.ErreurBase;
import io.argos.execution.DelaiCroissant;
import io.argos.execution.SignalEnAttente;
import io.argos.observabilite.ErreursImprevues;
import io.argos.observabilite.JaugesParEtat;
import io.argos.observabilite.TacheObservee;

/**
 * Corrélation différée des signaux enregistrés ou modifiés (COR-14, ADR-0039, ADR-0031) : la synchronisation n'attend
 * pas la corrélation.
 *
 * <p>À chaque échéance ({@code argos.correlation.cadence}), au plus {@code argos.correlation.taille-lot} signaux échus
 * de la file ({@link FileCorrelation}) sont corrélés en une transaction (COR-13), puis retirés. Une corrélation rejouée
 * ne crée aucun impact en double (COR-07) : un signal reste en file tant qu'il n'est pas retiré, redémarrage compris.
 *
 * <p>Frontière d'erreur (arc42 §8.5) : un lot en échec est repris signal par signal ; l'erreur d'un signal compte une
 * tentative et le reporte avec un délai doublé, de {@code delai-initial} à {@code delai-max}, puis le marque
 * « corrélation abandonnée » à la {@code tentatives-max}-ième (COR-16) : il reste en file, hors des passages, jusqu'à sa
 * prochaine modification, et l'abandon est journalisé au niveau erreur et compté. Un signal demandé de nouveau pendant
 * le passage n'est ni reporté ni abandonné : il reste échu. Une erreur imprévue est en outre relancée en fin de passage.
 * Un signal dont le report ne peut pas être enregistré reste échu.
 *
 * <p>Métriques : jauge {@code argos_correlation_file{etat}}, profondeur de la file ({@code echus}, {@code reportes},
 * {@code abandonnes}) relevée en fin de passage ; compteur {@code argos_correlation_abandons_total}.
 */
@ApplicationScoped
public class TraitementCorrelations {

    private static final Logger LOG = Logger.getLogger(TraitementCorrelations.class);

    private static final String JAUGE_FILE = "argos.correlation.file";

    private static final String COMPTEUR_ABANDONS = "argos.correlation.abandons";

    /**
     * Bilan d'un passage : signaux corrélés, reportés après une tentative (ou laissés échus, demandés de nouveau pendant
     * le passage), abandonnés, et ceux dont l'erreur n'a pas pu être enregistrée ; {@link #relancerErreurImprevue()}
     * relance les erreurs imprévues.
     */
    public record Bilan(int correles, int reportes, int abandonnes, int enErreur, List<RuntimeException> erreursImprevues) {

        /** Relance la première erreur imprévue du passage ; sans effet s'il n'y en a pas. */
        public void relancerErreurImprevue() {
            ErreursImprevues.relancer(erreursImprevues);
        }
    }

    /** Issue de la corrélation d'un signal repris isolément. */
    private enum Issue { CORRELE, REPORTE, ABANDONNE, EN_ERREUR }

    @Inject
    Clock horloge;

    @Inject
    CorrelationEngine moteur;

    @Inject
    FileCorrelation file;

    @Inject
    MeterRegistry registre;

    @ConfigProperty(name = "argos.correlation.taille-lot")
    int tailleLot;

    @ConfigProperty(name = "argos.correlation.tentatives-max", defaultValue = "8")
    int tentativesMax;

    @ConfigProperty(name = "argos.correlation.delai-initial", defaultValue = "PT5M")
    Duration delaiInitial;

    @ConfigProperty(name = "argos.correlation.delai-max", defaultValue = "PT6H")
    Duration delaiMax;

    private final AtomicLong echus = new AtomicLong();
    private final AtomicLong reportes = new AtomicLong();
    private final AtomicLong abandonnes = new AtomicLong();

    private Counter abandons;

    @PostConstruct
    void enregistrerMetriques() {
        JaugesParEtat.enregistrer(registre, JAUGE_FILE, "Signaux de la file de corrélation par état",
                Map.of("echus", echus, "reportes", reportes, "abandonnes", abandonnes));
        abandons = Counter.builder(COMPTEUR_ABANDONS).description("Signaux dont la corrélation a épuisé ses tentatives")
                .register(registre);
    }

    @TacheObservee
    @Scheduled(identity = "impact-correlation", every = "{argos.correlation.cadence}",
            concurrentExecution = Scheduled.ConcurrentExecution.SKIP)
    void planifie() {
        correlerSignauxEchus(horloge.instant()).relancerErreurImprevue();
    }

    /** Corrèle les signaux échus à {@code maintenant} (méthode testable). */
    public Bilan correlerSignauxEchus(Instant maintenant) {
        List<SignalEnAttente> lot = file.echus(maintenant, Math.max(tailleLot, 1));
        ErreursImprevues imprevues = new ErreursImprevues();
        Bilan bilan = lot.isEmpty() ? new Bilan(0, 0, 0, 0, List.of()) : correler(lot, maintenant, imprevues);
        releverJauges(maintenant);
        return bilan;
    }

    /** Corrèle le lot en une transaction ; s'il échoue, reprend chaque signal isolément. */
    private Bilan correler(List<SignalEnAttente> lot, Instant maintenant, ErreursImprevues imprevues) {
        String designation = "corrélation d'un lot de " + lot.size() + " signaux (à reprendre un par un)";
        return imprevues.isolerAvantReprise(LOG, designation, () -> {
            moteur.correlerSignaux(lot.stream().map(SignalEnAttente::signalId).toList());
            file.terminer(lot);
            return new Bilan(lot.size(), 0, 0, 0, List.of());
        }, () -> isoler(lot, maintenant, imprevues));
    }

    private Bilan isoler(List<SignalEnAttente> lot, Instant maintenant, ErreursImprevues imprevues) {
        int correles = 0;
        int reportesDuPassage = 0;
        int abandonnes = 0;
        int enErreur = 0;
        for (SignalEnAttente attente : lot) {
            switch (correlerSeul(attente, maintenant, imprevues)) {
                case CORRELE -> correles++;
                case REPORTE -> reportesDuPassage++;
                case ABANDONNE -> abandonnes++;
                case EN_ERREUR -> enErreur++;
            }
        }
        return new Bilan(correles, reportesDuPassage, abandonnes, enErreur, imprevues.retenues());
    }

    private Issue correlerSeul(SignalEnAttente attente, Instant maintenant, ErreursImprevues imprevues) {
        return imprevues.isolerAvecRepli(LOG, "corrélation du signal " + attente.signalId(), () -> {
            moteur.correlate(attente.signalId(), Optional.empty());
            file.terminer(List.of(attente));
            return Issue.CORRELE;
        }, erreur -> reporterErreur(attente, maintenant, erreur));
    }

    /** Compte la tentative d'un signal en erreur ; s'il ne peut pas l'être, le signal reste échu. */
    private Issue reporterErreur(SignalEnAttente attente, Instant maintenant, RuntimeException erreur) {
        int tentatives = attente.tentatives() + 1;
        // PostgreSQL refuse le caractère nul dans un texte : il ne doit pas empêcher d'enregistrer le motif.
        String motif = (erreur.getClass().getSimpleName() + " : " + erreur.getMessage()).replace("\0", "");
        try {
            if (tentatives >= tentativesMax) {
                return abandonner(attente, tentatives, maintenant, motif);
            }
            Duration delai = new DelaiCroissant(delaiInitial, delaiMax).apres(tentatives);
            file.reporter(attente, tentatives, maintenant.plus(delai), motif);
            return Issue.REPORTE;
        } catch (ErreurBase | QuarkusTransactionException panne) {
            LOG.errorf(panne, "report du signal %s impossible : il reste à corréler", attente.signalId());
            return Issue.EN_ERREUR;
        }
    }

    /** Marque le signal abandonné, sauf s'il a été demandé de nouveau pendant le passage : il reste alors échu. */
    private Issue abandonner(SignalEnAttente attente, int tentatives, Instant maintenant, String motif) {
        if (!file.abandonner(attente, tentatives, maintenant, motif)) {
            return Issue.REPORTE;
        }
        abandons.increment();
        LOG.errorf("corrélation du signal %s abandonnée après %d tentatives (%s) : reprise à sa prochaine modification",
                attente.signalId(), tentatives, motif);
        return Issue.ABANDONNE;
    }

    private void releverJauges(Instant maintenant) {
        try {
            FileCorrelation.Profondeur profondeur = file.profondeur(maintenant);
            echus.set(profondeur.echus());
            reportes.set(profondeur.reportes());
            abandonnes.set(profondeur.abandonnes());
        } catch (ErreurBase | QuarkusTransactionException panne) {
            LOG.warnf(panne, "profondeur de la file de corrélation illisible");
        }
    }
}
