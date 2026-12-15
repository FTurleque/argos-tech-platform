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
import java.util.concurrent.atomic.AtomicBoolean;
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
import io.argos.signal.analyse.ContenusEnMemoire;
import io.argos.signal.analyse.ContenusEnMemoireOccupes;
import io.argos.signal.analyse.DemandesParCompte;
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
 * <p>Une collecte tient un jeton de contenu ({@link ContenusEnMemoire}, WEB-12) de la récupération à la fin de la
 * lecture : elle récupère le contenu hors de toute place d'analyse et de tout verrou, occupe une place d'analyse
 * ({@link PlacesAnalyse}, R-19) pour la seule lecture du contenu reçu, rend le jeton, puis enregistre sous le verrou de
 * collecte de la source ({@link StockActualites#verrouiller}) : un serveur lent ne tient qu'une récupération et un
 * jeton. La source est réservée dès le début de la collecte, pour qu'une seconde collecte ne s'y ajoute pas ; le jeton
 * se prend ensuite, sans attente : sans jeton libre, la source n'est ni reportée ni récupérée. Une collecte qui trouve
 * le verrou tenu à l'enregistrement (une autre instance) abandonne son contenu. L'instantané d'une page est relu sous
 * ce verrou. La source est reportée d'une fréquence avant sa récupération, pour qu'un contenu qui arrête le
 * processus ne soit pas repris au redémarrage ; le résultat de la collecte fixe ensuite son échéance. Sans place
 * d'analyse libre après la récupération, la collecte planifiée remet la source échue, son état inchangé ; sans jeton
 * libre, elle laisse la source échue et le passage s'arrête, les sources restantes étant reprises au passage suivant.
 *
 * <p>Une collecte à la demande d'un compte est admise par {@link DemandesParCompte} : au plus une par compte.
 *
 * <p>Une source existante encore à ranger reçoit, à sa première collecte réussie, le thème de la règle automatique, qui lit
 * la catégorie de son flux (WEB-11, {@link RangementAutomatique}).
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

    @Inject
    ContenusEnMemoire contenus;

    @Inject
    DemandesParCompte demandes;

    @Inject
    RangementAutomatique rangement;

    /** Sources dont une collecte de ce processus est en cours, de sa récupération à son enregistrement. */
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
            collecterSourcesEchues(horloge.instant()).relancerErreurImprevue();
        }
    }

    /**
     * Collecte les sources dont l'échéance est passée, dans la limite du nombre de sources et de la
     * durée d'un passage qui commence à {@code debut}. Une source en cours de collecte ailleurs, ou qui
     * n'est plus échue une fois son verrou pris, est laissée de côté. Le bilan porte les erreurs
     * imprévues retenues, une source fautive n'empêchant pas la collecte des suivantes. Sans jeton de contenu libre
     * (WEB-12), le passage s'arrête : la source refusée et les suivantes restent échues. L'horloge n'est relue que pour
     * borner la durée du passage, qui s'écoule pendant la boucle.
     */
    public BilanPassage<Rapport> collecterSourcesEchues(Instant debut) {
        Instant fin = debut.plus(dureeMaxPassage);
        List<Rapport> rapports = new ArrayList<>();
        ErreursImprevues imprevues = new ErreursImprevues();
        AtomicBoolean sansContenuLibre = new AtomicBoolean();
        for (UUID id : stock.echues(sourcesParPassage)) {
            if (!horloge.instant().isBefore(fin)) {
                LOG.infof("passage de collecte web arrêté après %s : sources restantes reprises au passage suivant",
                        dureeMaxPassage);
                break;
            }
            collecterOuReporter(id, imprevues, sansContenuLibre).ifPresent(rapports::add);
            if (sansContenuLibre.get()) {
                LOG.infof("passage de collecte web arrêté faute de contenu web libre à la source %s :"
                        + " sources restantes reprises au passage suivant", id);
                break;
            }
        }
        rangement.journaliserLesCollectes();
        return new BilanPassage<>(rapports, imprevues.retenues());
    }

    /**
     * Frontière d'erreur d'une source (arc42 §8.5), hors transaction propre : la source n'ouvre ni ne valide elle-même
     * de transaction. Une panne d'accès aux données est journalisée avec sa cause, une erreur imprévue l'est aussi et
     * retenue ; dans les deux cas la source passe {@code EN_ERREUR} et sa collecte est reportée comme après un échec.
     */
    private Optional<Rapport> collecterOuReporter(UUID id, ErreursImprevues imprevues, AtomicBoolean sansContenuLibre) {
        return imprevues.isolerHorsTransactionAvecRepli(LOG, "collecte de la source web " + id,
                () -> collecterSiEchueOuLaisser(id, sansContenuLibre), erreur -> Optional.of(reporterApresEchec(id)));
    }

    /**
     * Collecte la source si elle est échue ; sans jeton de contenu libre, ou sans place d'analyse libre après sa
     * récupération, elle reste échue, sans échec. Un refus faute de jeton est signalé par {@code sansContenuLibre}.
     */
    private Optional<Rapport> collecterSiEchueOuLaisser(UUID id, AtomicBoolean sansContenuLibre) {
        try {
            return collecterSiEchue(id);
        } catch (ContenusEnMemoireOccupes occupes) {
            sansContenuLibre.set(true);
            return Optional.empty();
        } catch (AnalysesOccupees occupees) {
            LOG.infof("collecte de la source web %s laissée échue : %s", id, occupees.getMessage());
            return Optional.empty();
        }
    }

    private Optional<Rapport> collecterSiEchue(UUID id) {
        return reserver(id, () -> collecterSiEchueEtLibre(id)).flatMap(Function.identity());
    }

    /**
     * Exécute {@code collecte} sous la réservation de la source. Rend vide, sans attendre, si une collecte de la source
     * est en cours.
     */
    private <T> Optional<T> reserver(UUID id, Supplier<T> collecte) {
        if (!reservees.add(id)) {
            return Optional.empty();
        }
        try {
            // Le verrou voit aussi la collecte qui ne réserve pas : la première collecte d'une source, une autre instance.
            return enCoursDeCollecte(id) ? Optional.empty() : Optional.of(collecte.get());
        } finally {
            reservees.remove(id);
        }
    }

    private Optional<Rapport> collecterSiEchueEtLibre(UUID id) {
        if (!stock.echue(id)) {
            return Optional.empty();
        }
        // L'échéance se contrôle avant la récupération : la réservation et la borne par compte valent pour un processus.
        try {
            return stock.source(id).map(this::collecterSource);
        } catch (RegleViolee | Introuvable abandon) {
            // Verrou tenu ailleurs ou source supprimée pendant la récupération : rien à enregistrer, la source est laissée.
            LOG.debugf(abandon, "collecte de la source web %s abandonnée avant son enregistrement", id);
            return Optional.empty();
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
     * Collecte une source à la demande d'un compte, qui n'a pas d'autre demande de veille web en cours.
     *
     * @throws RegleViolee {@code ANALYSE_EN_COURS} si le compte a déjà une demande en cours ; {@code COLLECTE_EN_COURS}
     *         si une autre collecte de la source est en cours
     * @throws AnalysesOccupees sans jeton de contenu libre ({@link ContenusEnMemoireOccupes}, la source inchangée), ou
     *         si aucune place d'analyse ne se libère à temps après la récupération
     * @throws Introuvable si la source a été supprimée avant la collecte
     */
    public Rapport collecter(UUID sourceId, UUID compteId) {
        return demandes.admettre(compteId, () -> collecter(sourceId));
    }

    /**
     * Collecte une source à la demande ; un échec la fait passer {@code EN_ERREUR} avec son motif.
     *
     * @throws RegleViolee {@code COLLECTE_EN_COURS} si une autre collecte de la source est en cours
     * @throws AnalysesOccupees sans jeton de contenu libre ({@link ContenusEnMemoireOccupes}, la source inchangée), ou
     *         si aucune place d'analyse ne se libère à temps après la récupération
     * @throws Introuvable si la source a été supprimée avant la collecte
     */
    public Rapport collecter(UUID sourceId) {
        return reserver(sourceId, () -> collecterReservee(sourceId)).orElseThrow(CollecteWeb::collecteEnCours);
    }

    private Rapport collecterReservee(UUID sourceId) {
        return collecterSource(stock.source(sourceId).orElseThrow(() -> new Introuvable("Source introuvable.")));
    }

    private static RegleViolee collecteEnCours() {
        return new RegleViolee("COLLECTE_EN_COURS", "Une collecte de cette source est déjà en cours.");
    }

    /**
     * Sous un jeton de contenu, reporte la source, récupère son contenu hors place et le lit sous une place d'analyse ;
     * puis, le jeton rendu, enregistre la lecture sous le verrou de la source. Sans jeton libre, la source n'est pas
     * modifiée ; sans place d'analyse libre, elle retrouve la prochaine collecte qu'elle avait avant le report.
     */
    private Rapport collecterSource(StockActualites.SourceACollecter source) {
        UUID sourceId = source.id();
        return consignerEchecs(sourceId, "collecte", () -> {
            Instant prochaineCollecte = stock.prochaineCollecte(sourceId)
                    .orElseThrow(() -> new Introuvable("Source introuvable."));
            Lecture lecture = contenus.tenir("collecte de la source web " + sourceId,
                    () -> reporterRecupererEtLire(source, prochaineCollecte));
            return enregistrerSousVerrou(sourceId, lecture);
        });
    }

    private Lecture reporterRecupererEtLire(StockActualites.SourceACollecter source, Instant prochaineCollecte) {
        Instant reportee = stock.reporter(source.id(), frequence);
        RecuperateurWeb.Contenu contenu = recuperateur.recuperer(URI.create(source.adresse()));
        return lireOuRetablir(source, contenu, prochaineCollecte, reportee);
    }

    private Lecture lireOuRetablir(StockActualites.SourceACollecter source, RecuperateurWeb.Contenu contenu,
            Instant prochaineCollecte, Instant reportee) {
        try {
            return lireSousPlace(source.type(), contenu);
        } catch (AnalysesOccupees occupees) {
            stock.retablir(source.id(), prochaineCollecte, reportee);
            throw occupees;
        }
    }

    /** Enregistre un contenu lu ; l'instantané d'une page est relu sous le verrou de la source. */
    private Rapport enregistrerSousVerrou(UUID sourceId, Lecture lecture) {
        try (StockActualites.Verrou verrouPose = stock.verrouiller(sourceId).orElseThrow(CollecteWeb::collecteEnCours)) {
            StockActualites.SourceACollecter source = stock.source(sourceId)
                    .orElseThrow(() -> new Introuvable("Source introuvable."));
            return integrerAvecSucces(sourceId, source, lecture);
        }
    }

    /** Enregistre la lecture, range la source si elle est encore à ranger, puis marque sa collecte réussie. */
    private Rapport integrerAvecSucces(UUID sourceId, StockActualites.SourceACollecter source, Lecture lecture) {
        int nouvelles = enregistrer(source, lecture);
        rangement.completer(sourceId, source.adresse(), lecture.categorie());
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

    /**
     * Contenu lu : titre, catégorie déclarée par un flux (contenu externe non fiable, nul sans catégorie), éléments d'un
     * flux (au plus {@code elementsMax}) ou instantané d'une page.
     */
    record Lecture(String titre, String categorie, List<LecteurFlux.ElementFlux> elements, LecteurPage.Instantane instantane) {
    }

    /**
     * Lit un contenu reçu sous une place d'analyse (R-19) : la place ne couvre que cette lecture. Un flux illisible ou
     * trop long, ou une page, lève {@link RecuperationRefusee}.
     *
     * @throws AnalysesOccupees si aucune place d'analyse ne se libère à temps
     */
    Lecture lireSousPlace(String type, RecuperateurWeb.Contenu contenu) {
        return places.occuper(() -> lire(type, contenu));
    }

    private Lecture lire(String type, RecuperateurWeb.Contenu contenu) {
        if (SourceWeb.FLUX.equals(type)) {
            LecteurFlux.Flux flux = lecteurFlux.lire(contenu.octets());
            List<LecteurFlux.ElementFlux> elements = flux.elements();
            return new Lecture(flux.titre(), flux.categorie(),
                    elements.size() > elementsMax ? elements.subList(0, elementsMax) : elements, null);
        }
        LecteurPage.Instantane instantane = lecteurPage.lire(contenu.octets(), contenu.typeContenu(),
                contenu.adresseFinale().toString());
        return new Lecture(instantane.titre(), null, List.of(), instantane);
    }

    /** Enregistre une lecture ; renvoie le nombre de nouvelles actualités. */
    private int enregistrer(StockActualites.SourceACollecter source, Lecture lecture) {
        if (SourceWeb.FLUX.equals(source.type())) {
            return stock.integrerFlux(source, lecture.elements());
        }
        return stock.integrerPage(source, lecture.instantane()) ? 1 : 0;
    }

    /**
     * Première collecte d'une source tout juste créée, avec le contenu déjà lu pour la valider ; l'appelant tient le
     * verrou de collecte de la source. Un échec laisse la source {@code EN_ERREUR} avec son motif, reprise par le
     * planificateur après l'attente d'un échec.
     */
    Rapport premiereCollecte(UUID sourceId, Lecture lecture) {
        return consignerEchecs(sourceId, "première collecte", () -> {
            stock.reporter(sourceId, frequence);
            return integrerAvecSucces(sourceId, stock.source(sourceId).orElseThrow(), lecture);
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
