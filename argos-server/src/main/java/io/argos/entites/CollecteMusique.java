package io.argos.entites;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.IntFunction;
import java.util.function.Supplier;

import jakarta.annotation.PostConstruct;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.jboss.logging.Logger;

import io.argos.commun.Jdbc;
import io.argos.ingestion.musicbrainz.ClientMusicBrainz;
import io.argos.ingestion.musicbrainz.DonneesMusicBrainz.Credit;
import io.argos.ingestion.musicbrainz.DonneesMusicBrainz.Edition;
import io.argos.ingestion.musicbrainz.DonneesMusicBrainz.Genre;
import io.argos.ingestion.musicbrainz.DonneesMusicBrainz.Groupe;
import io.argos.ingestion.musicbrainz.DonneesMusicBrainz.Identite;
import io.argos.ingestion.musicbrainz.DonneesMusicBrainz.SousLabel;
import io.argos.ingestion.musicbrainz.DonneesMusicBrainz.Tranche;
import io.argos.ingestion.musicbrainz.ErreurMusicBrainz;
import io.argos.ingestion.musicbrainz.ParametresMusicBrainz;
import io.argos.observabilite.BilanPassage;
import io.argos.observabilite.TacheObservee;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.quarkus.scheduler.Scheduled;

/**
 * Collecte planifiée des artistes et des labels suivis auprès de MusicBrainz (ENT-13 à ENT-17, ENT-26, ADR-0045). Chaque entité
 * qu'au moins un abonnement désigne est collectée une seule fois pour toute l'instance, quel que soit le nombre de comptes qui
 * la suivent ({@code argos_entites_a_collecter}, ENT-26) : un artiste donne ses groupes de parutions, ses éditions et ses
 * crédits, un label ses éditions et celles de ses sous-labels pendant la période de leur relation datée. L'entité lue le moins
 * récemment passe la première, une entité jamais lue avant toutes les autres.
 *
 * <p>Toutes les requêtes de l'instance passent par la file du client, à une requête par seconde ({@link ClientMusicBrainz}).
 * Un passage s'arrête sans rien perdre quand MusicBrainz limite le débit ou refuse la requête, sans contact configuré, ou
 * quand {@code duree-max-passage} est écoulée depuis son début (ENT-20) : il ne commence plus d'entité, celle en cours va au
 * bout, et le reste est collecté au passage suivant, avant les entités déjà lues. La jauge
 * {@code argos_musicbrainz_collecte_restantes} donne le nombre d'entités que le dernier passage n'a pas commencées. Toute
 * autre erreur laisse l'entité telle qu'elle était et le passage continue.
 * Aucune transaction n'est ouverte autour d'un appel réseau : l'entité est lue en entier, puis écrite en une transaction
 * ({@link StockMusique}).
 *
 * <p>Bornes par entité : {@code pages-max} pages de cent éléments par parcours, {@value #CREDITS_MAX} éditions créditées et
 * {@value #SOUS_LABELS_MAX} sous-labels (question F-Q48).
 */
@ApplicationScoped
public class CollecteMusique extends CollecteParPassage<CollecteMusique.Rapport> {

    /** Éditions créditées dont le groupe de parutions est cherché au plus pour un même artiste. */
    static final int CREDITS_MAX = 50;

    /** Sous-labels dont les éditions sont lues au plus pour un même label. */
    static final int SOUS_LABELS_MAX = 5;

    private static final Logger LOG = Logger.getLogger(CollecteMusique.class);

    /**
     * Résultat d'un passage.
     *
     * @param entites      artistes et labels lus et écrits
     * @param echecs       entités que MusicBrainz n'a pas pu donner
     * @param interruption motif de l'arrêt du passage ({@code CONTACT_ABSENT}, {@code REFUSEE}, {@code LIMITEE},
     *                     {@code DUREE_MAX_PASSAGE}) ; {@code null} si le passage est allé au bout
     * @param restantes    artistes et labels suivis que le passage n'a pas commencés, 0 s'il est allé au bout
     */
    public record Rapport(int entites, int echecs, String interruption, int restantes) {
    }

    /** Passage en cours : artistes et labels collectés, échecs et motif d'arrêt. */
    private static final class Passage extends PassageCollecte {

        Rapport rapport() {
            return new Rapport(collectes, echecs, interruption, restantes);
        }
    }

    @Inject
    ClientMusicBrainz client;

    @Inject
    ParametresMusicBrainz parametres;

    @Inject
    StockMusique stock;

    @Inject
    MeterRegistry registre;

    /** Durée au-delà de laquelle un passage ne commence plus d'entité (ENT-20). */
    @ConfigProperty(name = "argos.entites.musicbrainz.duree-max-passage")
    Duration dureeMaxPassage;

    /** Jauge du retard de collecte : artistes et labels suivis que le dernier passage n'a pas commencés. */
    private final AtomicInteger restantes = new AtomicInteger();

    @PostConstruct
    void enregistrerJauge() {
        Gauge.builder("argos.musicbrainz.collecte.restantes", restantes, AtomicInteger::get)
                .description("Artistes et labels suivis que le dernier passage de collecte MusicBrainz n'a pas commencés")
                .register(registre);
    }

    @TacheObservee
    @Scheduled(identity = "entites-collecte-musique", every = "{argos.entites.musicbrainz.cadence}",
            concurrentExecution = Scheduled.ConcurrentExecution.SKIP)
    void planifier() {
        passagePlanifie();
    }

    @Override
    void journaliser(Rapport rapport) {
        LOG.infof("collecte des parutions : %d entités, %d échecs, interruption %s, %d entités restantes", rapport.entites(),
                rapport.echecs(), rapport.interruption(), rapport.restantes());
    }

    @Override
    BilanPassage<Rapport> collecterAvecBilan() {
        if (!client.configure()) {
            return new BilanPassage<>(List.of(new Rapport(0, 0, ErreurMusicBrainz.Motif.CONTACT_ABSENT.name(), 0)), List.of());
        }
        Passage passage = new Passage();
        Instant echeance = horloge.instant().plus(dureeMaxPassage);
        List<RuntimeException> imprevues = passage.parcourir(LOG, suivies(), suivie -> collecter(suivie, passage),
                () -> !horloge.instant().isBefore(echeance));
        restantes.set(passage.restantes);
        return new BilanPassage<>(List.of(passage.rapport()), imprevues);
    }

    /** Artistes et labels suivis, jamais lus d'abord, puis le moins récemment lu. */
    private List<IdentifiantEntite> suivies() {
        return jdbc.lister("""
                SELECT e.identifiant FROM entite e
                WHERE e.source IN ('mb-artiste', 'mb-label') AND e.identifiant IN (SELECT * FROM argos_entites_a_collecter())
                ORDER BY e.parutions_collectees_le NULLS FIRST, e.identifiant
                """, Jdbc.sansParametre(), ligne -> IdentifiantEntite.analyser(ligne.getString(1))).stream()
                .flatMap(Optional::stream).toList();
    }

    private void collecter(IdentifiantEntite entite, Passage passage) {
        Genre genre = entite.source() == SourceEntite.MB_ARTISTE ? Genre.ARTISTE : Genre.LABEL;
        try {
            Identite identite = client.identite(genre, entite.valeur());
            List<StockMusique.Ligne> lignes = genre == Genre.ARTISTE ? lignesDeLArtiste(identite.mbid())
                    : lignesDuLabel(identite.mbid());
            stock.enregistrer(entite, identite, lignes, horloge.instant());
            passage.collectes++;
        } catch (ErreurMusicBrainz erreur) {
            signaler(entite, erreur, passage);
        }
    }

    /** Un débit limité ou une requête refusée arrêtent le passage ; toute autre erreur ne compte que pour l'entité. */
    private static void signaler(IdentifiantEntite entite, ErreurMusicBrainz erreur, Passage passage) {
        ErreurMusicBrainz.Motif motif = erreur.motif();
        boolean arret = motif == ErreurMusicBrainz.Motif.LIMITEE || motif == ErreurMusicBrainz.Motif.REFUSEE
                || motif == ErreurMusicBrainz.Motif.CONTACT_ABSENT;
        if (arret) {
            passage.interruption = motif.name();
        } else {
            passage.echecs++;
        }
        LOG.infof("collecte de %s : %s%s", entite.texte(), motif, erreur.reessayerApres() == null ? ""
                : " (MusicBrainz demande d'attendre " + erreur.reessayerApres().toSeconds() + " s)");
    }

    private List<StockMusique.Ligne> lignesDeLArtiste(String artiste) {
        List<Groupe> groupes = parcourir(decalage -> client.groupes(artiste, decalage));
        List<Edition> editions = parcourir(decalage -> client.editionsDe(Genre.ARTISTE, artiste, decalage));
        return LignesMusique.artiste(artiste, groupes, LignesMusique.sansDoublon(editions),
                facultatif("crédits", List.of(), () -> credits(artiste)));
    }

    private List<StockMusique.Ligne> lignesDuLabel(String label) {
        List<Edition> editions = new ArrayList<>(parcourir(decalage -> client.editionsDe(Genre.LABEL, label, decalage)));
        List<SousLabel> sousLabels = facultatif("sous-labels", List.of(), () -> client.sousLabels(label));
        if (sousLabels.size() > SOUS_LABELS_MAX) {
            LOG.warnf("collecte du label : %d sous-labels, les %d premiers sont lus", sousLabels.size(), SOUS_LABELS_MAX);
        }
        for (SousLabel sousLabel : sousLabels.stream().limit(SOUS_LABELS_MAX).toList()) {
            parcourir(decalage -> client.editionsDe(Genre.LABEL, sousLabel.mbid(), decalage)).stream()
                    .filter(edition -> DatesMusique.dansLaPeriode(edition.date(), sousLabel.debut(), sousLabel.fin()))
                    .forEach(editions::add);
        }
        return LignesMusique.label(LignesMusique.sansDoublon(editions));
    }

    /**
     * Crédits de l'artiste avec le groupe de parutions de chaque édition créditée, au plus {@value #CREDITS_MAX} éditions. Une
     * édition que MusicBrainz ne connaît plus est ignorée.
     */
    private List<LignesMusique.Credite> credits(String artiste) {
        List<Credit> credits = client.credits(artiste);
        Map<String, Optional<Groupe>> groupes = new LinkedHashMap<>();
        for (Credit credit : credits) {
            if (!groupes.containsKey(credit.edition()) && groupes.size() < CREDITS_MAX) {
                groupes.put(credit.edition(), groupeDeLEdition(credit.edition()));
            }
        }
        List<LignesMusique.Credite> credites = new ArrayList<>();
        for (Credit credit : credits) {
            groupes.getOrDefault(credit.edition(), Optional.empty())
                    .ifPresent(groupe -> credites.add(new LignesMusique.Credite(credit.role(), groupe)));
        }
        return credites;
    }

    /**
     * Lit une partie accessoire de la collecte : une réponse illisible ou trop volumineuse la laisse vide au lieu de priver
     * l'entité de ses parutions ; les autres erreurs (débit, refus, délai) interrompent la collecte de l'entité.
     */
    private static <T> T facultatif(String partie, T vide, Supplier<T> lecture) {
        try {
            return lecture.get();
        } catch (ErreurMusicBrainz erreur) {
            if (erreur.motif() != ErreurMusicBrainz.Motif.REPONSE_INVALIDE
                    && erreur.motif() != ErreurMusicBrainz.Motif.REPONSE_TROP_VOLUMINEUSE) {
                throw erreur;
            }
            LOG.warnf("collecte de MusicBrainz : %s ignorés (%s)", partie, erreur.motif());
            return vide;
        }
    }

    private Optional<Groupe> groupeDeLEdition(String edition) {
        try {
            return client.groupeDeLEdition(edition);
        } catch (ErreurMusicBrainz erreur) {
            if (erreur.motif() == ErreurMusicBrainz.Motif.INTROUVABLE) {
                return Optional.empty();
            }
            throw erreur;
        }
    }

    /** Lit les pages d'un parcours, jusqu'à la dernière ou à {@code pages-max} pages. */
    private <T> List<T> parcourir(IntFunction<Tranche<T>> page) {
        List<T> elements = new ArrayList<>();
        int decalage = 0;
        int total = 0;
        for (int numero = 1; numero <= parametres.pagesMax(); numero++) {
            Tranche<T> tranche = page.apply(decalage);
            elements.addAll(tranche.elements());
            decalage += ClientMusicBrainz.TAILLE_PAGE;
            total = tranche.total();
            if (decalage >= total) {
                return elements;
            }
        }
        LOG.warnf("collecte de MusicBrainz : parcours borné à %d pages, %d éléments lus sur %d", parametres.pagesMax(),
                elements.size(), total);
        return elements;
    }
}
