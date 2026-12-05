package io.argos.signal.web;

import java.net.URI;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.function.Supplier;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.jboss.logging.Logger;

import io.argos.commun.ErreurBase;
import io.argos.commun.Introuvable;
import io.argos.ingestion.web.LecteurFlux;
import io.argos.ingestion.web.LecteurPage;
import io.argos.ingestion.web.RecuperateurWeb;
import io.argos.ingestion.web.RecuperationRefusee;
import io.argos.observabilite.BilanPassage;
import io.argos.observabilite.ErreursImprevues;
import io.argos.observabilite.TacheObservee;
import io.argos.commun.RegleViolee;
import io.argos.signal.analyse.AnalysesOccupees;
import io.argos.signal.analyse.PlacesAnalyse;
import io.quarkus.scheduler.Scheduled;

/**
 * Collecte des sources de veille web (WEB-01-S1, WEB-02-S1, WEB-03-S2) : récupération bornée et
 * vérifiée à chaque redirection, lecture du flux ou de la page, enregistrement dédupliqué. Le
 * planificateur collecte toutes les {@code argos.veille-web.cadence} les sources échues ; chaque
 * source est collectée toutes les {@code argos.veille-web.frequence} (une heure par défaut, Q-2),
 * avec des tentatives espacées après un échec.
 *
 * <p>Un passage du planificateur traite au plus {@code argos.veille-web.sources-par-passage}
 * sources, une à une, et n'en commence plus après {@code argos.veille-web.duree-max-passage} ; les
 * sources restantes, toujours échues, sont reprises au passage suivant.
 *
 * <p>La collecte d'une source se fait sous son verrou de collecte ({@link StockActualites#verrouiller}) :
 * une collecte à la demande et le planificateur ne traitent jamais la même source en même temps, et
 * l'instantané d'une page est relu sous ce verrou.
 *
 * <p>Une collecte occupe une place d'analyse ({@link PlacesAnalyse}, R-19), prise avant le verrou de la source ; la
 * source est réservée dès l'attente de la place, pour qu'une seconde collecte ne s'y ajoute pas. La
 * source est reportée d'une fréquence avant sa récupération, pour qu'un contenu qui arrête le processus ne soit pas
 * repris au redémarrage ; le résultat de la collecte fixe ensuite son échéance. Sans place, la collecte planifiée
 * laisse la source échue et son état inchangé.
 *
 * <p>La récupération se fait hors transaction ; seules les écritures sont transactionnelles. Le
 * motif enregistré pour un échec est le motif générique du refus ; le détail (hôte, adresse,
 * statut) n'est écrit que dans le journal applicatif.
 */
@ApplicationScoped
public class CollecteWeb {

    private static final Logger LOG = Logger.getLogger(CollecteWeb.class);

    private static final String ETAT_EN_ERREUR = "EN_ERREUR";

    /** Motif enregistré pour une collecte interrompue : aucun message interne n'est montré à l'utilisateur. */
    private static final String MOTIF_ERREUR_INTERNE = "ERREUR_INTERNE : la collecte a été interrompue.";

    /** Résultat de la collecte d'une source. */
    public record Rapport(UUID sourceId, String etat, int nouvelles, String erreur) {
    }

    @Inject
    RecuperateurWeb recuperateur;

    @Inject
    LecteurFlux lecteurFlux;

    @Inject
    LecteurPage lecteurPage;

    @Inject
    StockActualites stock;

    @Inject
    PlacesAnalyse places;

    /** Sources dont une collecte de ce processus attend sa place d'analyse ou l'occupe. */
    private final Set<UUID> reservees = ConcurrentHashMap.newKeySet();

    @ConfigProperty(name = "argos.veille-web.frequence", defaultValue = "PT1H")
    Duration frequence;

    @ConfigProperty(name = "argos.veille-web.planification-active", defaultValue = "true")
    boolean planificationActive;

    @ConfigProperty(name = "argos.veille-web.sources-par-passage", defaultValue = "200")
    int sourcesParPassage;

    @ConfigProperty(name = "argos.veille-web.duree-max-passage", defaultValue = "PT4M")
    Duration dureeMaxPassage;

    @ConfigProperty(name = "argos.veille-web.elements-max", defaultValue = "100")
    int elementsMax;

    /** Horloge commune du serveur (producteur {@code io.argos.horloge}), remplaçable par les tests. */
    @Inject
    Clock horloge;

    @TacheObservee
    @Scheduled(identity = "collecte-veille-web", every = "{argos.veille-web.cadence}",
            concurrentExecution = Scheduled.ConcurrentExecution.SKIP)
    void planifier() {
        if (planificationActive) {
            collecterSourcesEchues().relancerErreurImprevue();
        }
    }

    /**
     * Collecte les sources dont l'échéance est passée, dans la limite du nombre de sources et de la
     * durée d'un passage. Une source en cours de collecte ailleurs, ou qui n'est plus échue une fois
     * son verrou pris, est laissée de côté. Le bilan porte les erreurs imprévues retenues, une source
     * fautive n'empêchant pas la collecte des suivantes.
     */
    public BilanPassage<Rapport> collecterSourcesEchues() {
        Instant fin = horloge.instant().plus(dureeMaxPassage);
        List<Rapport> rapports = new ArrayList<>();
        ErreursImprevues imprevues = new ErreursImprevues();
        for (UUID id : stock.echues(sourcesParPassage)) {
            if (!horloge.instant().isBefore(fin)) {
                LOG.infof("passage de collecte web arrêté après %s : sources restantes reprises au passage suivant",
                        dureeMaxPassage);
                break;
            }
            collecterOuReporter(id, imprevues).ifPresent(rapports::add);
        }
        return new BilanPassage<>(rapports, imprevues.retenues());
    }

    /**
     * Frontière d'erreur d'une source (arc42 §8.5), hors transaction propre : la source n'ouvre ni ne valide elle-même
     * de transaction. Une panne d'accès aux données est journalisée avec sa cause, une erreur imprévue l'est aussi et
     * retenue ; dans les deux cas la source passe {@code EN_ERREUR} et sa collecte est reportée comme après un échec.
     */
    private Optional<Rapport> collecterOuReporter(UUID id, ErreursImprevues imprevues) {
        return imprevues.isolerHorsTransactionAvecRepli(LOG, "collecte de la source web " + id,
                () -> collecterSiEchueOuRemettre(id), erreur -> Optional.of(reporterApresEchec(id)));
    }

    /** Collecte la source si elle est échue ; sans place d'analyse libre, elle est remise, sans échec. */
    private Optional<Rapport> collecterSiEchueOuRemettre(UUID id) {
        try {
            return collecterSiEchue(id);
        } catch (AnalysesOccupees occupees) {
            LOG.infof(occupees, "collecte de la source web %s remise : aucune place d'analyse libre", id);
            return Optional.empty();
        }
    }

    private Optional<Rapport> collecterSiEchue(UUID id) {
        return dansUnePlace(id, () -> collecterSiEchueEtLibre(id)).flatMap(Function.identity());
    }

    /**
     * Exécute {@code collecte} dans une place d'analyse. Rend vide, sans attendre de place, si une collecte de la source
     * est en cours ou attend déjà la sienne.
     */
    private <T> Optional<T> dansUnePlace(UUID id, Supplier<T> collecte) {
        if (!reservees.add(id)) {
            return Optional.empty();
        }
        try {
            // Le verrou voit aussi la collecte qui ne réserve pas : la première collecte d'une source, une autre instance.
            return enCoursDeCollecte(id) ? Optional.empty() : Optional.of(places.occuper(collecte));
        } finally {
            reservees.remove(id);
        }
    }

    private Optional<Rapport> collecterSiEchueEtLibre(UUID id) {
        Optional<StockActualites.Verrou> verrou = stock.verrouiller(id);
        if (verrou.isEmpty()) {
            return Optional.empty();
        }
        try (StockActualites.Verrou verrouPose = verrou.get()) {
            return stock.echue(id) ? stock.source(id).map(this::collecterSousVerrou) : Optional.empty();
        }
    }

    /** Vrai si le verrou de la source est tenu ; sinon il est pris puis aussitôt rendu. */
    private boolean enCoursDeCollecte(UUID id) {
        Optional<StockActualites.Verrou> verrou = stock.verrouiller(id);
        verrou.ifPresent(StockActualites.Verrou::close);
        return verrou.isEmpty();
    }

    /** Reporte la source en échec ; si le report échoue sur une panne, celle-ci est journalisée à son tour. */
    private Rapport reporterApresEchec(UUID sourceId) {
        try {
            return echecInterne(sourceId);
        } catch (ErreurBase panne) {
            LOG.errorf(panne, "report de la source web %s impossible", sourceId);
            return new Rapport(sourceId, ETAT_EN_ERREUR, 0, MOTIF_ERREUR_INTERNE);
        }
    }

    /**
     * Collecte une source à la demande ; un échec la fait passer {@code EN_ERREUR} avec son motif.
     *
     * @throws RegleViolee {@code COLLECTE_EN_COURS} si une autre collecte de la source est en cours ou attend sa place
     * @throws AnalysesOccupees si aucune place d'analyse ne se libère à temps
     * @throws Introuvable si la source a été supprimée avant la collecte
     */
    public Rapport collecter(UUID sourceId) {
        return dansUnePlace(sourceId, () -> collecterSousSonVerrou(sourceId)).orElseThrow(CollecteWeb::collecteEnCours);
    }

    private Rapport collecterSousSonVerrou(UUID sourceId) {
        try (StockActualites.Verrou verrouPose = stock.verrouiller(sourceId).orElseThrow(CollecteWeb::collecteEnCours)) {
            StockActualites.SourceACollecter source = stock.source(sourceId)
                    .orElseThrow(() -> new Introuvable("Source introuvable."));
            return collecterSousVerrou(source);
        }
    }

    private static RegleViolee collecteEnCours() {
        return new RegleViolee("COLLECTE_EN_COURS", "Une collecte de cette source est déjà en cours.");
    }

    private Rapport collecterSousVerrou(StockActualites.SourceACollecter source) {
        UUID sourceId = source.id();
        return consignerEchecs(sourceId, "collecte", () -> {
            stock.reporter(sourceId, frequence);
            return integrerAvecSucces(sourceId, source, recuperateur.recuperer(URI.create(source.adresse())));
        });
    }

    /** Intègre le contenu et marque la collecte de la source réussie. */
    private Rapport integrerAvecSucces(UUID sourceId, StockActualites.SourceACollecter source, RecuperateurWeb.Contenu contenu) {
        int nouvelles = integrer(source, contenu);
        stock.succes(sourceId, frequence);
        return new Rapport(sourceId, "ACTIVE", nouvelles, null);
    }

    /**
     * Exécute une collecte ; un refus de récupération (WARN) ou une panne d'accès aux données (ERROR) est journalisé
     * avec sa cause, puis la source passe {@code EN_ERREUR}.
     */
    private Rapport consignerEchecs(UUID sourceId, String collecte, Supplier<Rapport> collecteAExecuter) {
        try {
            return collecteAExecuter.get();
        } catch (RecuperationRefusee refus) {
            LOG.warnf(refus, "%s de la source web %s refusée : %s (%s)", collecte, sourceId, refus.motif(), refus.getMessage());
            return echec(sourceId, refus);
        } catch (ErreurBase erreur) {
            LOG.errorf(erreur, "%s de la source web %s interrompue par une panne d'accès aux données", collecte, sourceId);
            return echecInterne(sourceId);
        }
    }

    /** Enregistre un contenu déjà récupéré. */
    int integrer(StockActualites.SourceACollecter source, RecuperateurWeb.Contenu contenu) {
        if (SourceWeb.FLUX.equals(source.type())) {
            List<LecteurFlux.ElementFlux> elements = lecteurFlux.lire(contenu.octets()).elements();
            return stock.integrerFlux(source, elements.size() > elementsMax ? elements.subList(0, elementsMax) : elements);
        }
        LecteurPage.Instantane instantane = lecteurPage.lire(contenu.octets(), contenu.typeContenu(),
                contenu.adresseFinale().toString());
        return stock.integrerPage(source, instantane) ? 1 : 0;
    }

    /**
     * Première collecte d'une source tout juste créée, avec le contenu lu pour la valider ; l'appelant
     * tient une place d'analyse et le verrou de collecte de la source. Un échec laisse la source {@code EN_ERREUR} avec son
     * motif, reprise par le planificateur après l'attente d'un échec.
     */
    Rapport premiereCollecte(UUID sourceId, RecuperateurWeb.Contenu contenu) {
        return consignerEchecs(sourceId, "première collecte", () -> {
            stock.reporter(sourceId, frequence);
            return integrerAvecSucces(sourceId, stock.source(sourceId).orElseThrow(), contenu);
        });
    }

    /** Refus de récupération ou de lecture, déjà journalisé : la source passe {@code EN_ERREUR} avec le motif générique du refus. */
    private Rapport echec(UUID sourceId, RecuperationRefusee refus) {
        String motif = refus.motifPublic();
        stock.echec(sourceId, motif, frequence);
        return new Rapport(sourceId, ETAT_EN_ERREUR, 0, motif);
    }

    /** Collecte interrompue, déjà journalisée : la source passe {@code EN_ERREUR} avec le motif générique. */
    private Rapport echecInterne(UUID sourceId) {
        stock.echec(sourceId, MOTIF_ERREUR_INTERNE, frequence);
        return new Rapport(sourceId, ETAT_EN_ERREUR, 0, MOTIF_ERREUR_INTERNE);
    }
}
