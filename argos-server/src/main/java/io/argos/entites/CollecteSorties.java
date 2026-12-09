package io.argos.entites;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import org.jboss.logging.Logger;

import io.argos.catalog.univers.CatalogueUnivers;
import io.argos.commun.Jdbc;
import io.argos.ingestion.tmdb.ClientTmdb;
import io.argos.ingestion.tmdb.DonneesTmdb;
import io.argos.ingestion.tmdb.ErreurTmdb;
import io.argos.ingestion.tmdb.TypeTmdb;
import io.argos.observabilite.BilanPassage;
import io.argos.observabilite.ErreursImprevues;
import io.argos.observabilite.TacheObservee;
import io.quarkus.scheduler.Scheduled;

/**
 * Collecte planifiée des entités suivies auprès de TMDB (ENT-05, ENT-06, ENT-07, ENT-10, ADR-0045). Chaque entité qu'au moins
 * un abonnement désigne est collectée une seule fois pour toute l'instance, quel que soit le nombre de comptes qui la
 * suivent ({@code argos_entites_a_collecter}, ENT-10-S1) : une œuvre donne ses sorties par pays et type, ses offres de
 * visionnage et ses bandes-annonces ; une personne ses crédits par fonction, puis les œuvres créditées ; une collection ou
 * une société ses œuvres ; un univers les membres de sa fiche. Une œuvre atteinte par plusieurs chemins n'est lue qu'une fois
 * par passage, et au plus {@value #OEUVRES_MAX} œuvres sont lues par entité.
 *
 * <p>Un passage s'arrête sans rien perdre quand TMDB refuse la clé ou limite le débit : le reste est collecté au passage
 * suivant. Toute autre erreur laisse l'œuvre telle qu'elle était et le passage continue. Sans clé d'API, rien n'est fait.
 * Aucune transaction n'est ouverte autour d'un appel réseau : chaque écriture est idempotente ({@link StockOeuvres}).
 */
@ApplicationScoped
public class CollecteSorties {

    /** Œuvres lues au plus pour une même entité suivie. */
    static final int OEUVRES_MAX = 100;

    /** Liens écrits au plus pour une même entité suivie. */
    static final int LIENS_MAX = 500;

    /** Fonctions des liens d'une personne, de la plus rare à la plus courante : le plafond garde l'équipe avant les rôles. */
    private static final List<String> PRIORITE_FONCTIONS = List.of(FonctionPersonne.REALISATION.name(),
            FonctionPersonne.SCENARIO.name(), FonctionPersonne.COMPOSITION.name(), FonctionPersonne.DOUBLAGE.name(),
            FonctionPersonne.INTERPRETATION.name(), "");

    private static final Logger LOG = Logger.getLogger(CollecteSorties.class);

    /**
     * Résultat d'un passage.
     *
     * @param oeuvres      œuvres lues et écrites
     * @param echecs       œuvres ou entités que TMDB n'a pas pu donner
     * @param interruption motif de l'arrêt du passage ({@code CLE_ABSENTE}, {@code REFUSEE}, {@code LIMITEE},
     *                     {@code DEBIT_LOCAL}) ; {@code null} si le passage est allé au bout
     */
    public record Rapport(int oeuvres, int echecs, String interruption) {
    }

    /** Passage en cours : œuvres déjà lues, compteurs et motif d'arrêt. */
    private static final class Passage {
        private final Set<IdentifiantEntite> lues = new LinkedHashSet<>();
        private int oeuvres;
        private int echecs;
        private String interruption;

        boolean interrompu() {
            return interruption != null;
        }

        Rapport rapport() {
            return new Rapport(oeuvres, echecs, interruption);
        }
    }

    @Inject
    Jdbc jdbc;

    @Inject
    ClientTmdb client;

    @Inject
    StockOeuvres stock;

    @Inject
    RegistreEntites registre;

    @Inject
    CatalogueUnivers univers;

    /** Horloge commune du serveur (producteur {@code io.argos.horloge}), remplaçable par les tests. */
    @Inject
    Clock horloge;

    @TacheObservee
    @Scheduled(identity = "entites-collecte-sorties", every = "{argos.entites.tmdb.cadence}",
            concurrentExecution = Scheduled.ConcurrentExecution.SKIP)
    void planifier() {
        BilanPassage<Rapport> bilan = collecterAvecBilan();
        Rapport rapport = bilan.resultats().get(0);
        LOG.infof("collecte des sorties : %d œuvres, %d échecs, interruption %s", rapport.oeuvres(), rapport.echecs(),
                rapport.interruption());
        bilan.relancerErreurImprevue();
    }

    /**
     * Collecte les entités que désigne au moins un abonnement actif, une fois chacune. Une erreur imprévue sur une entité est
     * journalisée et comptée en échec, les entités suivantes sont collectées, puis l'erreur est relancée en fin de passage
     * (arc42 §8.5, règle 2).
     */
    Rapport collecter() {
        BilanPassage<Rapport> bilan = collecterAvecBilan();
        bilan.relancerErreurImprevue();
        return bilan.resultats().get(0);
    }

    /** Collecte comme {@link #collecter()}, sans relancer les erreurs imprévues : elles sont dans le bilan. */
    BilanPassage<Rapport> collecterAvecBilan() {
        if (!client.configure()) {
            return new BilanPassage<>(List.of(new Rapport(0, 0, ErreurTmdb.Motif.CLE_ABSENTE.name())), List.of());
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

    private List<IdentifiantEntite> suivies() {
        return jdbc.lister("SELECT * FROM argos_entites_a_collecter()", Jdbc.sansParametre(),
                ligne -> IdentifiantEntite.analyser(ligne.getString(1))).stream().flatMap(Optional::stream).toList();
    }

    private void collecter(IdentifiantEntite entite, Passage passage) {
        if (passage.interrompu()) {
            return;
        }
        try {
            switch (entite.source()) {
                case TMDB_FILM, TMDB_SERIE -> collecterOeuvre(entite, passage);
                case TMDB_PERSONNE -> collecterPersonne(entite, passage);
                case TMDB_COLLECTION, TMDB_SOCIETE -> collecterRegroupement(entite, passage);
                case UNIVERS -> collecterUnivers(entite, passage);
                case TMDB_FOURNISSEUR, MEDIA, MB_ARTISTE, MB_LABEL -> { }
            }
        } catch (ErreurTmdb erreur) {
            signaler(entite, erreur, passage);
        }
    }

    /** Une clé refusée ou un débit atteint arrêtent le passage ; toute autre erreur ne compte que pour l'entité. */
    private static void signaler(IdentifiantEntite entite, ErreurTmdb erreur, Passage passage) {
        ErreurTmdb.Motif motif = erreur.motif();
        boolean arret = motif == ErreurTmdb.Motif.REFUSEE || motif == ErreurTmdb.Motif.LIMITEE
                || motif == ErreurTmdb.Motif.DEBIT_LOCAL || motif == ErreurTmdb.Motif.CLE_ABSENTE;
        if (arret) {
            passage.interruption = motif.name();
        } else {
            passage.echecs++;
        }
        LOG.infof("collecte de %s : %s%s", entite.texte(), motif,
                erreur.reessayerApres() == null ? "" : " (TMDB demande d'attendre " + erreur.reessayerApres().toSeconds() + " s)");
    }

    private void collecterOeuvre(IdentifiantEntite entite, Passage passage) {
        if (passage.interrompu() || !passage.lues.add(entite)) {
            return;
        }
        TypeTmdb type = entite.source() == SourceEntite.TMDB_SERIE ? TypeTmdb.SERIE : TypeTmdb.FILM;
        try {
            DonneesTmdb.Oeuvre oeuvre = client.oeuvre(type, Long.parseLong(entite.valeur()));
            stock.enregistrer(entite, oeuvre, maintenant());
            passage.oeuvres++;
        } catch (ErreurTmdb erreur) {
            signaler(entite, erreur, passage);
        }
    }

    private void collecterPersonne(IdentifiantEntite personne, Passage passage) {
        List<StockOeuvres.LienOeuvre> liens = new ArrayList<>();
        for (DonneesTmdb.Credit credit : client.credits(Long.parseLong(personne.valeur()))) {
            oeuvre(credit.type(), credit.id()).ifPresent(oeuvre -> liens.add(new StockOeuvres.LienOeuvre(oeuvre, credit.titre(),
                    FonctionPersonne.valueOf(credit.fonction().name()).name())));
        }
        enregistrerLiens(personne, liens, passage);
    }

    private void collecterRegroupement(IdentifiantEntite regroupement, Passage passage) {
        TypeTmdb type = regroupement.source() == SourceEntite.TMDB_COLLECTION ? TypeTmdb.COLLECTION : TypeTmdb.SOCIETE;
        List<StockOeuvres.LienOeuvre> liens = new ArrayList<>();
        for (DonneesTmdb.OeuvreLiee liee : client.oeuvresLiees(type, Long.parseLong(regroupement.valeur()))) {
            oeuvre(liee.type(), liee.id()).ifPresent(oeuvre -> liens.add(new StockOeuvres.LienOeuvre(oeuvre, liee.titre(), "")));
        }
        enregistrerLiens(regroupement, liens, passage);
    }

    /** Écrit les liens du parent, puis lit chacune des œuvres liées, dans la limite de {@value #OEUVRES_MAX}. */
    private void enregistrerLiens(IdentifiantEntite parent, List<StockOeuvres.LienOeuvre> liens, Passage passage) {
        if (registre.resoudre(parent).isEmpty()) {
            passage.echecs++;
            return;
        }
        List<StockOeuvres.LienOeuvre> retenus = liens.stream()
                .sorted(Comparator.comparingInt(lien -> PRIORITE_FONCTIONS.indexOf(lien.fonction()))).limit(LIENS_MAX).toList();
        if (liens.size() > LIENS_MAX) {
            LOG.warnf("collecte de %s : %d liens, les %d premiers sont gardés (l'équipe avant les rôles)", parent.texte(),
                    liens.size(), LIENS_MAX);
        }
        stock.enregistrerLiens(parent, retenus, maintenant());
        retenus.stream().map(StockOeuvres.LienOeuvre::oeuvre).distinct().limit(OEUVRES_MAX)
                .forEach(oeuvre -> collecterOeuvre(oeuvre, passage));
    }

    private void collecterUnivers(IdentifiantEntite entite, Passage passage) {
        univers.trouver(entite.valeur()).stream().flatMap(fiche -> fiche.membres().stream())
                .flatMap(membre -> IdentifiantEntite.analyser(membre.entite()).stream())
                .forEach(membre -> collecter(membre, passage));
    }

    private static Optional<IdentifiantEntite> oeuvre(TypeTmdb type, long id) {
        SourceEntite source = type == TypeTmdb.SERIE ? SourceEntite.TMDB_SERIE : SourceEntite.TMDB_FILM;
        return IdentifiantEntite.analyser(source.code() + ":" + id);
    }

    private Instant maintenant() {
        return horloge.instant();
    }
}
