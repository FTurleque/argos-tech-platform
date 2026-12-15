package io.argos.entites;

import java.net.URI;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.jboss.logging.Logger;

import io.argos.catalog.TexteComparable;
import io.argos.catalog.media.CatalogueMedias;
import io.argos.catalog.media.FicheMedia;
import io.argos.commun.Conversions;
import io.argos.ingestion.web.LecteurFlux;
import io.argos.ingestion.web.LecteurPage;
import io.argos.ingestion.web.RecuperateurWeb;
import io.argos.ingestion.web.RecuperationRefusee;
import io.argos.observabilite.BilanPassage;
import io.argos.observabilite.ErreursImprevues;
import io.argos.observabilite.TacheObservee;
import io.argos.signal.analyse.AnalysesOccupees;
import io.argos.signal.analyse.ContenusEnMemoire;
import io.argos.signal.analyse.PlacesAnalyse;
import io.quarkus.scheduler.Scheduled;

/**
 * Collecte des entités suivies (ENT-08, ADR-0045) : lit le flux RSS ou Atom de chaque média publié, et garde chaque
 * article que la règle du média retient et que l'exploitant n'a pas signalé hors sujet (ENT-09-S4), avec un extrait de
 * {@value #EXTRAIT_MAX} caractères au plus, son lien et le nom du média qui le rapporte. Un média n'est lu que par son
 * flux : aucune page du site n'est parcourue.
 *
 * <p>La récupération du flux passe par le collecteur web ({@link RecuperateurWeb}) : adresse contrôlée avant toute
 * requête, redirections vérifiées une à une, délai et taille bornés. Le contenu est réduit à du texte brut par
 * {@link LecteurFlux} (WEB-04), dans une place d'analyse commune à la veille web ({@link PlacesAnalyse}, R-19). La
 * récupération et la lecture tiennent un jeton de contenu commun à la veille web ({@link ContenusEnMemoire}, WEB-12),
 * pris sans attente avant la requête : sans jeton libre, ou sans place libre à temps, le média est reporté à la
 * collecte suivante. Aucune transaction n'est ouverte autour d'un appel
 * réseau ; chaque écriture d'article est idempotente, une collecte rejouée n'écrit rien.
 *
 * <p>Les médias se lisent l'un après l'autre : un média refusé ou en erreur laisse ses articles déjà collectés et
 * n'empêche pas les suivants.
 */
@ApplicationScoped
public class CollecteEntites {

    /** Longueur maximale de l'extrait d'un article (ENT-08-S3). */
    static final int EXTRAIT_MAX = 300;

    /** Erreur enregistrée pour une collecte interrompue : aucun détail interne n'est rendu. */
    static final String ERREUR_INTERNE = "ERREUR_INTERNE : la collecte a été interrompue.";

    /** Même condition que la contrainte {@code media_article_lien_ck} : schéma sans casse, puis un caractère non blanc. */
    private static final Pattern LIEN = Pattern.compile("(?is)https?://\\S.*");

    private static final Logger LOG = Logger.getLogger(CollecteEntites.class);

    /**
     * Résultat de la collecte d'un média.
     *
     * @param media     identifiant de la fiche du média
     * @param nouveaux  articles nouveaux pour ce média
     * @param rattaches articles rattachés à une entité suivie par cette collecte
     * @param erreur    motif générique du refus ou de l'échec ; {@code null} si la collecte a abouti
     */
    public record RapportMedia(String media, int nouveaux, int rattaches, String erreur) {
    }

    @Inject
    CatalogueMedias catalogue;

    @Inject
    RecuperateurWeb recuperateur;

    @Inject
    LecteurFlux lecteurFlux;

    @Inject
    PlacesAnalyse places;

    @Inject
    ContenusEnMemoire contenus;

    @Inject
    StockArticlesMedias stock;

    @Inject
    RattachementArticles rattachement;

    @Inject
    SignalementsEntites signalements;

    /** Horloge commune du serveur (producteur {@code io.argos.horloge}), remplaçable par les tests. */
    @Inject
    Clock horloge;

    /** Éléments d'un flux lus au plus, les premiers du flux : la borne de la collecte web (R-19). */
    @ConfigProperty(name = "argos.veille-web.elements-max", defaultValue = "100")
    int elementsMax;

    @TacheObservee
    @Scheduled(identity = "entites-collecte-medias", every = "{argos.entites.medias.cadence}",
            concurrentExecution = Scheduled.ConcurrentExecution.SKIP)
    void planifier() {
        collecterMedias(catalogue.publies()).relancerErreurImprevue();
    }

    /**
     * Collecte les médias donnés, l'un après l'autre. Le bilan porte le rapport de chaque média et les erreurs imprévues
     * retenues ; un média en erreur imprévue est compté en échec, les suivants sont collectés (arc42 §8.5, règle 2).
     */
    public BilanPassage<RapportMedia> collecterMedias(List<FicheMedia> medias) {
        List<RapportMedia> rapports = new ArrayList<>();
        ErreursImprevues imprevues = new ErreursImprevues();
        for (FicheMedia media : medias) {
            rapports.add(imprevues.isolerHorsTransactionAvecRepli(LOG, "collecte du média " + media.identifiant(),
                    () -> collecterMedia(media),
                    erreur -> new RapportMedia(media.identifiant(), 0, 0, ERREUR_INTERNE)));
        }
        return new BilanPassage<>(rapports, imprevues.retenues());
    }

    /**
     * Collecte le flux d'un média. Un refus de récupération ou de lecture est journalisé avec sa cause ; le rapport porte
     * alors le motif générique du refus, sans hôte ni adresse.
     */
    public RapportMedia collecterMedia(FicheMedia media) {
        try {
            LecteurFlux.Flux flux = contenus.tenir("collecte du média " + media.identifiant(), () -> recupererEtLire(media));
            return integrer(media, flux);
        } catch (AnalysesOccupees occupees) {
            LOG.infof("collecte du média %s reportée : %s", media.identifiant(), occupees.getMessage());
            return new RapportMedia(media.identifiant(), 0, 0, occupees.motifPublic());
        } catch (RecuperationRefusee refus) {
            LOG.warnf(refus, "collecte du média %s refusée : %s (%s)", media.identifiant(), refus.motif(), refus.getMessage());
            return new RapportMedia(media.identifiant(), 0, 0, refus.motifPublic());
        }
    }

    private LecteurFlux.Flux recupererEtLire(FicheMedia media) {
        RecuperateurWeb.Contenu contenu = recuperateur.recuperer(URI.create(media.flux()));
        return places.occuper(() -> lecteurFlux.lire(contenu.octets()));
    }

    /**
     * Garde les premiers éléments du flux que la règle du média retient, puis rattache chacun, nouveau ou déjà gardé, aux
     * entités suivies : une entité suivie après la collecte reçoit ainsi les articles encore présents dans le flux.
     */
    private RapportMedia integrer(FicheMedia media, LecteurFlux.Flux flux) {
        List<IndicesRattachement.CandidatEntite> candidats = rattachement.candidats();
        Set<String> signales = signalements.titresSignales(media.identifiant()).stream()
                .map(TexteComparable::normaliser).collect(Collectors.toSet());
        int nouveaux = 0;
        int rattaches = 0;
        List<LecteurFlux.ElementFlux> lus = flux.elements();
        for (LecteurFlux.ElementFlux element : lus.subList(0, Math.min(lus.size(), elementsMax))) {
            if (!media.retient(element.titre()) || signales.contains(TexteComparable.normaliser(element.titre()))) {
                continue;
            }
            StockArticlesMedias.ArticleCollecte article = article(media, element);
            StockArticlesMedias.Enregistre enregistre = stock.enregistrer(media.identifiant(), article, horloge.instant());
            nouveaux += enregistre.nouveau() ? 1 : 0;
            rattaches += rattachement.rattacher(enregistre.id(), article.titre(), article.extrait(), candidats);
        }
        return new RapportMedia(media.identifiant(), nouveaux, rattaches, null);
    }

    private static StockArticlesMedias.ArticleCollecte article(FicheMedia media, LecteurFlux.ElementFlux element) {
        return new StockArticlesMedias.ArticleCollecte(cle(element), element.titre(),
                Conversions.couper(element.texte(), EXTRAIT_MAX), lienGardable(element.lien()), element.publieLe(), media.libelle());
    }

    /** Le lien tel que la table l'accepte (adresse http ou https suivie d'un caractère visible) ; sinon aucun lien. */
    private static String lienGardable(String lien) {
        return lien != null && LIEN.matcher(lien).matches() ? lien : null;
    }

    /** Empreinte de ce qui désigne l'élément : son identifiant, à défaut son lien, à défaut son titre et son texte. */
    static String cle(LecteurFlux.ElementFlux element) {
        String reference;
        if (element.identifiant() != null) {
            reference = "id:" + element.identifiant();
        } else if (element.lien() != null) {
            reference = "lien:" + element.lien();
        } else {
            reference = "contenu:" + element.titre() + "\n" + element.texte();
        }
        return LecteurPage.empreinte(reference);
    }
}
