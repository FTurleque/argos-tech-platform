package io.argos.vulnintel;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

import javax.sql.DataSource;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.enterprise.event.TransactionPhase;
import jakarta.enterprise.inject.Instance;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

import org.jboss.logging.Logger;

import io.quarkus.narayana.jta.QuarkusTransactionException;

import io.argos.commun.Conversions;
import io.argos.commun.ErreurBase;
import io.argos.commun.Jdbc;
import io.argos.signal.SignalChanged;
import io.argos.signal.SignalQueries;

/**
 * Enrichit les signaux par les sources secondaires à partir de leurs identifiants CVE (COL-04, ARCH-0053).
 *
 * <p>L'enregistrement d'un signal à CVE le place dans la file d'enrichissement ({@link FileEnrichissement}) : la
 * synchronisation n'attend aucune source secondaire (COL-04-S4). La tâche {@link TraitementEnrichissements} appelle
 * {@link #enrich(UUID, Instant)} hors de toute transaction ; un signal dont une source n'a pas répondu reste en file et
 * est repris (COL-04-S3), et {@link #retryMissing(Instant, int)} replace en file les signaux à CVE restés sans enrichissement.
 * Les données sont rattachées au signal existant ; aucune source secondaire ne crée de signal (COL-04-S2).
 *
 * <p>Une source à débit borné ({@link SourceADebitBorne}) peut différer une requête (COL-16). Les CVE qui ont obtenu
 * sa réponse pour la demande en cours sont tenues en mémoire jusqu'à {@link #oublier(UUID)} : un signal qui en porte
 * plus qu'une fenêtre n'en admet progresse d'un passage à l'autre. Après un redémarrage, elles sont réinterrogées.
 */
@ApplicationScoped
public class Enricher {

    private static final Logger LOG = Logger.getLogger(Enricher.class);
    private static final Pattern CVE = Pattern.compile("CVE-\\d{4}-\\d{4,}");

    /** Donnée d'enrichissement rattachée à un signal. */
    public record EnrichmentView(String source, String reference, String data, Instant fetchedAt) {
    }

    /** Sources indisponibles et, si une source à débit borné a différé une requête, l'instant à partir duquel réessayer. */
    public record Resultat(List<String> indisponibles, Optional<Instant> differeJusqua) {
    }

    /** Requête à une source à débit borné. */
    private record Requete(String source, String cve) {
    }

    /** Requêtes qui ont obtenu une réponse depuis la demande {@code demandeLe}. */
    private record Servies(Instant demandeLe, Set<Requete> requetes) {
    }

    private final Map<UUID, Servies> servies = new ConcurrentHashMap<>();

    @Inject
    Clock horloge;

    @Inject
    Instance<EnrichmentSource> sources;

    @Inject
    SignalQueries signals;

    @Inject
    FileEnrichissement file;

    @Inject
    StockEnrichissements stock;

    @Inject
    DataSource dataSource;

    /** Place le signal créé ou modifié dans la file, après la validation de son enregistrement. */
    void onSignalChanged(@Observes(during = TransactionPhase.AFTER_SUCCESS) SignalChanged event) {
        mettreEnFile(event.signalId(), horloge.instant());
    }

    /** Place le signal en file, échu à {@code maintenant} ; un échec est journalisé et le rattrapage reprend le signal. */
    void mettreEnFile(UUID signalId, Instant maintenant) {
        try {
            file.demander(signalId, maintenant);
        } catch (ErreurBase | QuarkusTransactionException erreur) {
            LOG.errorf(erreur, "mise en file de l'enrichissement du signal %s en échec ; le rattrapage la reprendra",
                    signalId);
        }
    }

    /**
     * Interroge chaque source pour chaque CVE du signal et enregistre leurs données, chacune dans sa transaction.
     * Aucune transaction n'est ouverte pendant un appel à une source.
     */
    public Resultat enrich(UUID signalId, Instant demandeLe) {
        Set<Requete> dejaServies = servies.compute(signalId, (signal, connues) ->
                connues != null && connues.demandeLe().equals(demandeLe) ? connues : new Servies(demandeLe, new HashSet<>()))
                .requetes();
        Set<String> indisponibles = new LinkedHashSet<>();
        Optional<Instant> differeJusqua = Optional.empty();
        for (String cve : signals.cveAliases(signalId)) {
            if (!CVE.matcher(cve).matches()) {
                continue;
            }
            for (EnrichmentSource source : sources) {
                Requete requete = new Requete(source.id(), cve);
                if (dejaServies.contains(requete)) {
                    continue;
                }
                Optional<Instant> refus = reserver(source);
                if (refus.isPresent()) {
                    differeJusqua = refus;
                } else if (interroger(signalId, source, cve, indisponibles) && source instanceof SourceADebitBorne) {
                    dejaServies.add(requete);
                }
            }
        }
        return new Resultat(List.copyOf(indisponibles), differeJusqua);
    }

    /** Le signal quitte la file : les réponses tenues pour sa demande sont abandonnées. */
    public void oublier(UUID signalId) {
        servies.remove(signalId);
    }

    /** Réserve la requête d'une source à débit borné ; vide si elle est accordée ou si le débit n'est pas borné. */
    private static Optional<Instant> reserver(EnrichmentSource source) {
        return source instanceof SourceADebitBorne bornee ? bornee.reserver() : Optional.empty();
    }

    /** Vrai si la source a répondu et que ses données sont enregistrées ; sinon elle rejoint {@code indisponibles}. */
    private boolean interroger(UUID signalId, EnrichmentSource source, String cve, Set<String> indisponibles) {
        try {
            for (EnrichmentSource.Finding finding : source.lookup(cve)) {
                stock.enregistrer(signalId, source.id(), finding);
            }
            return true;
        } catch (EnrichmentUnavailableException error) {
            indisponibles.add(source.id());
            LOG.infof(error, "source %s indisponible pour %s : %s", source.id(), cve, error.getMessage());
            return false;
        }
    }

    /** Replace en file, échus à {@code maintenant}, au plus {@code limit} signaux à CVE sans aucun enrichissement ; renvoie leur nombre. */
    public int retryMissing(Instant maintenant, int limit) {
        return file.rattraper(maintenant, limit);
    }

    @Transactional
    public List<EnrichmentView> forSignal(UUID signalId) {
        String sql = "SELECT source, reference, data::text, fetched_at FROM enrichment WHERE signal_id = ? ORDER BY source, reference";
        return Jdbc.surConnexion(dataSource, "lecture des enrichissements impossible", connexion -> Jdbc.lister(connexion, sql,
                Jdbc.parametres(signalId), resultat -> new EnrichmentView(resultat.getString(1), resultat.getString(2),
                        resultat.getString(3), Conversions.instant(resultat, 4))));
    }

    /**
     * Enrichissements des signaux désignés, lus en une seule requête (PERF-08) : même contenu et même ordre que
     * {@link #forSignal(UUID)} pour chaque signal ; un signal sans enrichissement est absent du résultat.
     */
    @Transactional
    public Map<UUID, List<EnrichmentView>> forSignals(Collection<UUID> signalIds) {
        Map<UUID, List<EnrichmentView>> parSignal = new LinkedHashMap<>();
        if (signalIds.isEmpty()) {
            return parSignal;
        }
        String sql = "SELECT signal_id, source, reference, data::text, fetched_at FROM enrichment WHERE signal_id = ANY (?)"
                + " ORDER BY signal_id, source, reference";
        Jdbc.surConnexion(dataSource, "lecture des enrichissements impossible", connexion -> Jdbc.lister(connexion, sql,
                Jdbc.parametres(new Jdbc.Tableau("uuid", new LinkedHashSet<>(signalIds))), resultat -> Map.entry(
                        resultat.getObject(1, UUID.class), new EnrichmentView(resultat.getString(2), resultat.getString(3),
                                resultat.getString(4), Conversions.instant(resultat, 5)))))
                .forEach(ligne -> parSignal.computeIfAbsent(ligne.getKey(), cle -> new ArrayList<>()).add(ligne.getValue()));
        return parSignal;
    }

    /** Vrai si le catalogue CISA KEV signale l'exploitation avérée (COL-04-S1). */
    public boolean exploited(UUID signalId) {
        return forSignal(signalId).stream().anyMatch(view -> "KEV".equals(view.source()));
    }
}
