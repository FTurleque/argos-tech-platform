package io.argos.entites;

import java.time.Clock;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.IntFunction;
import java.util.function.Supplier;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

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
import io.argos.observabilite.ErreursImprevues;
import io.argos.observabilite.TacheObservee;
import io.quarkus.scheduler.Scheduled;

/**
 * Collecte planifiée des artistes et des labels suivis auprès de MusicBrainz (ENT-13 à ENT-17, ADR-0045). Chaque entité
 * qu'au moins un abonnement désigne est collectée une seule fois pour toute l'instance, quel que soit le nombre de comptes qui
 * la suivent ({@code argos_entites_a_collecter}, ENT-17) : un artiste donne ses groupes de parutions, ses éditions et ses
 * crédits, un label ses éditions et celles de ses sous-labels pendant la période de leur relation datée. L'entité lue le moins
 * récemment passe la première, une entité jamais lue avant toutes les autres.
 *
 * <p>Toutes les requêtes de l'instance passent par la file du client, à une requête par seconde ({@link ClientMusicBrainz}).
 * Un passage s'arrête sans rien perdre quand MusicBrainz limite le débit ou refuse la requête, ou sans contact configuré : le
 * reste est collecté au passage suivant. Toute autre erreur laisse l'entité telle qu'elle était et le passage continue.
 * Aucune transaction n'est ouverte autour d'un appel réseau : l'entité est lue en entier, puis écrite en une transaction
 * ({@link StockMusique}).
 *
 * <p>Bornes par entité : {@code pages-max} pages de cent éléments par parcours, {@value #CREDITS_MAX} éditions créditées et
 * {@value #SOUS_LABELS_MAX} sous-labels (question F-Q48).
 */
@ApplicationScoped
public class CollecteMusique {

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
     * @param interruption motif de l'arrêt du passage ({@code CONTACT_ABSENT}, {@code REFUSEE}, {@code LIMITEE}) ;
     *                     {@code null} si le passage est allé au bout
     */
    public record Rapport(int entites, int echecs, String interruption) {
    }

    /** Passage en cours : compteurs et motif d'arrêt. */
    private static final class Passage {
        private int entites;
        private int echecs;
        private String interruption;

        boolean interrompu() {
            return interruption != null;
        }

        Rapport rapport() {
            return new Rapport(entites, echecs, interruption);
        }
    }

    @Inject
    Jdbc jdbc;

    @Inject
    ClientMusicBrainz client;

    @Inject
    ParametresMusicBrainz parametres;

    @Inject
    StockMusique stock;

    /** Horloge commune du serveur (producteur {@code io.argos.horloge}), remplaçable par les tests. */
    @Inject
    Clock horloge;

    @TacheObservee
    @Scheduled(identity = "entites-collecte-musique", every = "{argos.entites.musicbrainz.cadence}",
            concurrentExecution = Scheduled.ConcurrentExecution.SKIP)
    void planifier() {
        BilanPassage<Rapport> bilan = collecterAvecBilan();
        Rapport rapport = bilan.resultats().get(0);
        LOG.infof("collecte des parutions : %d entités, %d échecs, interruption %s", rapport.entites(), rapport.echecs(),
                rapport.interruption());
        bilan.relancerErreurImprevue();
    }

    /**
     * Collecte les artistes et les labels que désigne au moins un abonnement actif, une fois chacun. Une erreur imprévue sur
     * une entité est journalisée et comptée en échec, les entités suivantes sont collectées, puis l'erreur est relancée en fin
     * de passage (arc42 §8.5, règle 2).
     */
    Rapport collecter() {
        BilanPassage<Rapport> bilan = collecterAvecBilan();
        bilan.relancerErreurImprevue();
        return bilan.resultats().get(0);
    }

    /** Collecte comme {@link #collecter()}, sans relancer les erreurs imprévues : elles sont dans le bilan. */
    BilanPassage<Rapport> collecterAvecBilan() {
        if (!client.configure()) {
            return new BilanPassage<>(List.of(new Rapport(0, 0, ErreurMusicBrainz.Motif.CONTACT_ABSENT.name())), List.of());
        }
        Passage passage = new Passage();
        ErreursImprevues imprevues = new ErreursImprevues();
        for (IdentifiantEntite suivie : suivies()) {
            if (passage.interrompu()) {
                break;
            }
            if (!imprevues.isolerHorsTransaction(LOG, "collecte de " + suivie.texte(), () -> collecter(suivie, passage))) {
                passage.echecs++;
            }
        }
        return new BilanPassage<>(List.of(passage.rapport()), imprevues.retenues());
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
            passage.entites++;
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
