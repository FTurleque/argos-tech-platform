package io.argos.vulnintel;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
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
 * Traitement planifié de la file d'enrichissement (COL-04, COL-15 à COL-17, ADR-0039, ADR-0031).
 *
 * <p>À chaque échéance ({@code argos.enrichissement.cadence}), au plus {@code argos.enrichissement.lot} signaux échus,
 * dernière demande d'abord, sont enrichis hors de toute transaction. Un signal dont toutes les sources ont répondu
 * quitte la file. Une source indisponible ou une erreur compte une tentative : le signal est reporté avec un délai
 * doublé à chaque tentative, de {@code delai-initial} à {@code delai-max}, puis marqué abandonné à la
 * {@code tentatives-max}-ième, jusqu'à la prochaine modification de l'avis. Un signal dont une requête à NVD est
 * différée par la limite de débit est reporté à la fin de la fenêtre, sans tentative.
 *
 * <p>Le rattrapage ({@code argos.enrichissement.rattrapage.cadence}) place en file les signaux à CVE sans aucun
 * enrichissement et sans ligne dans la file.
 *
 * <p>Frontière d'erreur (arc42 §8.5) : la panne d'accès aux données d'un signal est journalisée et compte une
 * tentative ; une erreur imprévue est journalisée, compte une tentative, les signaux suivants sont traités, puis le
 * passage la relance. Un signal dont le report ne peut pas être enregistré reste échu.
 *
 * <p>Jauge {@code argos_enrichissement_file{etat}} : profondeur de la file ({@code echus}, {@code reportes},
 * {@code abandonnes}), relevée en fin de passage.
 */
@ApplicationScoped
public class TraitementEnrichissements {

    private static final Logger LOG = Logger.getLogger(TraitementEnrichissements.class);

    /** Exposant au-delà duquel le délai ne double plus (évite le débordement ; le délai maximal borne déjà). */
    private static final int EXPOSANT_MAX = 20;

    private static final String JAUGE_FILE = "argos.enrichissement.file";

    /**
     * Bilan d'un passage : signaux enrichis, reportés après une tentative, différés par la limite de débit, abandonnés, et
     * ceux dont l'erreur n'a pas pu être enregistrée ; {@link #relancerErreurImprevue()} relance les erreurs imprévues.
     */
    public record Bilan(int enrichis, int reportes, int differes, int abandonnes, int enErreur,
            List<RuntimeException> erreursImprevues) {

        /** Relance la première erreur imprévue du passage ; sans effet s'il n'y en a pas. */
        public void relancerErreurImprevue() {
            ErreursImprevues.relancer(erreursImprevues);
        }
    }

    /** Issue de l'enrichissement d'un signal. */
    private enum Issue { ENRICHI, REPORTE, DIFFERE, ABANDONNE, EN_ERREUR }

    @Inject
    Clock horloge;

    @Inject
    Enricher enricher;

    @Inject
    FileEnrichissement file;

    @Inject
    MeterRegistry registre;

    @ConfigProperty(name = "argos.enrichissement.lot", defaultValue = "5")
    int lot;

    @ConfigProperty(name = "argos.enrichissement.tentatives-max", defaultValue = "8")
    int tentativesMax;

    @ConfigProperty(name = "argos.enrichissement.delai-initial", defaultValue = "PT5M")
    Duration delaiInitial;

    @ConfigProperty(name = "argos.enrichissement.delai-max", defaultValue = "PT6H")
    Duration delaiMax;

    @ConfigProperty(name = "argos.enrichissement.rattrapage.lot", defaultValue = "500")
    int lotRattrapage;

    private final AtomicLong echus = new AtomicLong();
    private final AtomicLong reportes = new AtomicLong();
    private final AtomicLong abandonnes = new AtomicLong();

    @PostConstruct
    void enregistrerJauges() {
        jauge(echus, "echus");
        jauge(reportes, "reportes");
        jauge(abandonnes, "abandonnes");
    }

    private void jauge(AtomicLong valeur, String etat) {
        Gauge.builder(JAUGE_FILE, valeur, AtomicLong::get).description("Signaux de la file d'enrichissement par état")
                .tag("etat", etat).register(registre);
    }

    @TacheObservee
    @Scheduled(identity = "vulnintel-enrichissement", every = "{argos.enrichissement.cadence}",
            concurrentExecution = Scheduled.ConcurrentExecution.SKIP)
    void planifie() {
        enrichirSignauxEchus(horloge.instant()).relancerErreurImprevue();
    }

    @TacheObservee
    @Scheduled(identity = "vulnintel-rattrapage", every = "{argos.enrichissement.rattrapage.cadence}",
            concurrentExecution = Scheduled.ConcurrentExecution.SKIP)
    void rattrapagePlanifie() {
        int replaces = enricher.retryMissing(lotRattrapage);
        if (replaces > 0) {
            LOG.infof("%d signal(aux) sans enrichissement replacé(s) en file", replaces);
        }
    }

    /** Enrichit les signaux échus à {@code maintenant} (méthode testable). */
    public Bilan enrichirSignauxEchus(Instant maintenant) {
        int enrichis = 0;
        int reportesDuPassage = 0;
        int differes = 0;
        int abandonnesDuPassage = 0;
        int enErreur = 0;
        ErreursImprevues imprevues = new ErreursImprevues();
        for (FileEnrichissement.Attente attente : file.echus(maintenant, lot)) {
            switch (enrichir(attente, maintenant, imprevues)) {
                case ENRICHI -> enrichis++;
                case REPORTE -> reportesDuPassage++;
                case DIFFERE -> differes++;
                case ABANDONNE -> abandonnesDuPassage++;
                case EN_ERREUR -> enErreur++;
            }
        }
        releverJauges(maintenant);
        return new Bilan(enrichis, reportesDuPassage, differes, abandonnesDuPassage, enErreur, imprevues.retenues());
    }

    private Issue enrichir(FileEnrichissement.Attente attente, Instant maintenant, ErreursImprevues imprevues) {
        try {
            Enricher.Resultat resultat = enricher.enrich(attente.signalId(), attente.demandeLe());
            if (!resultat.indisponibles().isEmpty()) {
                return reporter(attente, maintenant, "sources indisponibles : " + String.join(", ", resultat.indisponibles()));
            }
            if (resultat.differeJusqua().isPresent()) {
                file.differer(attente.signalId(), resultat.differeJusqua().get());
                return Issue.DIFFERE;
            }
            file.terminer(attente);
            enricher.oublier(attente.signalId());
            return Issue.ENRICHI;
        } catch (ErreurBase | QuarkusTransactionException panne) {
            LOG.errorf(panne, "enrichissement du signal %s en échec", attente.signalId());
            return reporterErreur(attente, maintenant, panne);
        } catch (RuntimeException imprevue) {
            LOG.errorf(imprevue, "enrichissement du signal %s interrompu par une erreur imprévue", attente.signalId());
            imprevues.retenir(imprevue);
            return reporterErreur(attente, maintenant, imprevue);
        }
    }

    /** Compte la tentative d'un signal en erreur ; s'il ne peut pas l'être, le signal reste échu. */
    private Issue reporterErreur(FileEnrichissement.Attente attente, Instant maintenant, RuntimeException erreur) {
        try {
            // PostgreSQL refuse le caractère nul dans un texte : il ne doit pas empêcher d'enregistrer le motif.
            String motif = (erreur.getClass().getSimpleName() + " : " + erreur.getMessage()).replace("\0", "");
            return reporter(attente, maintenant, motif);
        } catch (ErreurBase | QuarkusTransactionException panne) {
            LOG.errorf(panne, "report du signal %s impossible : il reste échu", attente.signalId());
            return Issue.EN_ERREUR;
        }
    }

    private Issue reporter(FileEnrichissement.Attente attente, Instant maintenant, String motif) {
        int tentatives = attente.tentatives() + 1;
        if (tentatives >= tentativesMax) {
            file.abandonner(attente, tentatives, maintenant, motif);
            enricher.oublier(attente.signalId());
            LOG.warnf("enrichissement du signal %s abandonné après %d tentatives (%s)", attente.signalId(), tentatives, motif);
            return Issue.ABANDONNE;
        }
        file.reporter(attente.signalId(), tentatives, maintenant.plus(delai(tentatives)), motif);
        return Issue.REPORTE;
    }

    /** Délai avant la tentative suivante : initial × 2^(tentatives-1), borné par le délai maximal. */
    Duration delai(int tentatives) {
        long facteur = 1L << Math.min(tentatives - 1, EXPOSANT_MAX);
        Duration calcule = delaiInitial.multipliedBy(facteur);
        return calcule.compareTo(delaiMax) > 0 ? delaiMax : calcule;
    }

    private void releverJauges(Instant maintenant) {
        try {
            FileEnrichissement.Profondeur profondeur = file.profondeur(maintenant);
            echus.set(profondeur.echus());
            reportes.set(profondeur.reportes());
            abandonnes.set(profondeur.abandonnes());
        } catch (ErreurBase | QuarkusTransactionException panne) {
            LOG.warnf(panne, "profondeur de la file d'enrichissement illisible");
        }
    }
}
