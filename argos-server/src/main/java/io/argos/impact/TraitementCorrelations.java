package io.argos.impact;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

import jakarta.annotation.PostConstruct;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.jboss.logging.Logger;

import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.quarkus.narayana.jta.QuarkusTransactionException;
import io.quarkus.scheduler.Scheduled;

import io.argos.commun.ErreurBase;
import io.argos.observabilite.ErreursImprevues;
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
 * tentative et le reporte avec un délai doublé, de {@code delai-initial} à {@code delai-max}, puis l'abandonne à la
 * {@code tentatives-max}-ième, jusqu'à sa prochaine modification. Une erreur imprévue est en outre relancée en fin de
 * passage. Un signal dont le report ne peut pas être enregistré reste échu.
 *
 * <p>Jauge {@code argos_correlation_file{etat}} : profondeur de la file ({@code echus}, {@code reportes}), relevée en
 * fin de passage.
 */
@ApplicationScoped
public class TraitementCorrelations {

    private static final Logger LOG = Logger.getLogger(TraitementCorrelations.class);

    /** Exposant au-delà duquel le délai ne double plus (évite le débordement ; le délai maximal borne déjà). */
    private static final int EXPOSANT_MAX = 20;

    private static final String JAUGE_FILE = "argos.correlation.file";

    /**
     * Bilan d'un passage : signaux corrélés, reportés après une tentative, abandonnés, et ceux dont l'erreur n'a pas pu
     * être enregistrée ; {@link #relancerErreurImprevue()} relance les erreurs imprévues.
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

    @PostConstruct
    void enregistrerJauges() {
        jauge(echus, "echus");
        jauge(reportes, "reportes");
    }

    private void jauge(AtomicLong valeur, String etat) {
        Gauge.builder(JAUGE_FILE, valeur, AtomicLong::get).description("Signaux de la file de corrélation par état")
                .tag("etat", etat).register(registre);
    }

    @TacheObservee
    @Scheduled(identity = "impact-correlation", every = "{argos.correlation.cadence}",
            concurrentExecution = Scheduled.ConcurrentExecution.SKIP)
    void planifie() {
        correlerSignauxEchus(horloge.instant()).relancerErreurImprevue();
    }

    /** Corrèle les signaux échus à {@code maintenant} (méthode testable). */
    public Bilan correlerSignauxEchus(Instant maintenant) {
        List<FileCorrelation.Attente> lot = file.echus(maintenant, Math.max(tailleLot, 1));
        ErreursImprevues imprevues = new ErreursImprevues();
        Bilan bilan = lot.isEmpty() ? new Bilan(0, 0, 0, 0, List.of()) : correler(lot, maintenant, imprevues);
        releverJauges(maintenant);
        return bilan;
    }

    /** Corrèle le lot en une transaction ; s'il échoue, reprend chaque signal isolément. */
    private Bilan correler(List<FileCorrelation.Attente> lot, Instant maintenant, ErreursImprevues imprevues) {
        try {
            moteur.correlerSignaux(lot.stream().map(FileCorrelation.Attente::signalId).toList());
            file.terminer(lot);
            return new Bilan(lot.size(), 0, 0, 0, List.of());
        } catch (ErreurBase | QuarkusTransactionException panne) {
            LOG.warnf(panne, "corrélation d'un lot de %d signaux en échec : reprise signal par signal", lot.size());
        } catch (RuntimeException imprevue) {
            LOG.errorf(imprevue, "corrélation d'un lot de %d signaux interrompue : reprise signal par signal", lot.size());
            imprevues.retenir(imprevue);
        }
        return isoler(lot, maintenant, imprevues);
    }

    private Bilan isoler(List<FileCorrelation.Attente> lot, Instant maintenant, ErreursImprevues imprevues) {
        int correles = 0;
        int reportesDuPassage = 0;
        int abandonnes = 0;
        int enErreur = 0;
        for (FileCorrelation.Attente attente : lot) {
            switch (correlerSeul(attente, maintenant, imprevues)) {
                case CORRELE -> correles++;
                case REPORTE -> reportesDuPassage++;
                case ABANDONNE -> abandonnes++;
                case EN_ERREUR -> enErreur++;
            }
        }
        return new Bilan(correles, reportesDuPassage, abandonnes, enErreur, imprevues.retenues());
    }

    private Issue correlerSeul(FileCorrelation.Attente attente, Instant maintenant, ErreursImprevues imprevues) {
        try {
            moteur.correlate(attente.signalId(), Optional.empty());
            file.terminer(List.of(attente));
            return Issue.CORRELE;
        } catch (ErreurBase | QuarkusTransactionException panne) {
            LOG.errorf(panne, "corrélation du signal %s en échec", attente.signalId());
            return reporterErreur(attente, maintenant, panne);
        } catch (RuntimeException imprevue) {
            LOG.errorf(imprevue, "corrélation du signal %s interrompue par une erreur imprévue", attente.signalId());
            imprevues.retenir(imprevue);
            return reporterErreur(attente, maintenant, imprevue);
        }
    }

    /** Compte la tentative d'un signal en erreur ; s'il ne peut pas l'être, le signal reste échu. */
    private Issue reporterErreur(FileCorrelation.Attente attente, Instant maintenant, RuntimeException erreur) {
        int tentatives = attente.tentatives() + 1;
        // PostgreSQL refuse le caractère nul dans un texte : il ne doit pas empêcher d'enregistrer le motif.
        String motif = (erreur.getClass().getSimpleName() + " : " + erreur.getMessage()).replace("\0", "");
        try {
            if (tentatives >= tentativesMax) {
                file.terminer(List.of(attente));
                LOG.warnf("corrélation du signal %s abandonnée après %d tentatives (%s)", attente.signalId(), tentatives, motif);
                return Issue.ABANDONNE;
            }
            file.reporter(attente.signalId(), tentatives, maintenant.plus(delai(tentatives)), motif);
            return Issue.REPORTE;
        } catch (ErreurBase | QuarkusTransactionException panne) {
            LOG.errorf(panne, "report du signal %s impossible : il reste à corréler", attente.signalId());
            return Issue.EN_ERREUR;
        }
    }

    /** Délai avant la tentative suivante : initial × 2^(tentatives-1), borné par le délai maximal. */
    private Duration delai(int tentatives) {
        long facteur = 1L << Math.min(tentatives - 1, EXPOSANT_MAX);
        Duration calcule = delaiInitial.multipliedBy(facteur);
        return calcule.compareTo(delaiMax) > 0 ? delaiMax : calcule;
    }

    private void releverJauges(Instant maintenant) {
        try {
            FileCorrelation.Profondeur profondeur = file.profondeur(maintenant);
            echus.set(profondeur.echus());
            reportes.set(profondeur.reportes());
        } catch (ErreurBase | QuarkusTransactionException panne) {
            LOG.warnf(panne, "profondeur de la file de corrélation illisible");
        }
    }
}
