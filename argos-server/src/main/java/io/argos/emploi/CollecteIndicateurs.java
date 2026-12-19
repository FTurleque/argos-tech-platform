package io.argos.emploi;

import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Optional;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.jboss.logging.Logger;

import io.argos.commun.Jdbc;
import io.argos.ingestion.francetravail.ClientMarcheTravail;
import io.argos.ingestion.francetravail.DonneesMarcheTravail;
import io.argos.ingestion.francetravail.ErreurMarcheTravail;
import io.argos.ingestion.francetravail.IndicateurMarche;
import io.argos.observabilite.BilanPassage;
import io.argos.observabilite.ErreursImprevues;
import io.argos.observabilite.TacheObservee;
import io.quarkus.scheduler.Scheduled;

/**
 * Collecte planifiée des indicateurs du marché du travail (EMP-04, ARCH-0046) : chaque couple métier-territoire qu'au moins un
 * abonnement personnel actif désigne est collecté une seule fois pour toute l'instance, quel que soit le nombre de comptes qui
 * le suivent ({@code argos_barometres_a_collecter}, EMP-04-S1) ; les sept indicateurs sont demandés un à un et chaque
 * publication est écrite par {@link StockPublications}, période après période (EMP-04-S2, S3). La fonction de la base ne rend
 * que des couples : la collecte ne sait pas qui suit quoi (EMP-09).
 *
 * <p>Un passage s'arrête sans rien perdre quand l'API refuse l'accès, limite le débit ou n'est pas configurée : le reste est
 * collecté au passage suivant. Toute autre erreur laisse le couple tel qu'il était et le passage continue. Le débit local de
 * {@link ClientMarcheTravail} refuse un appel sans attendre : le passage attend alors {@value #ATTENTE_DEBIT_SECONDES} seconde,
 * le temps de rendre des jetons, puis reprend, au plus {@value #ATTENTES_MAX} fois de suite. Aucune transaction n'est ouverte
 * autour d'un appel réseau : chaque écriture est idempotente. Le journal ne porte que des totaux, jamais un métier ni un
 * territoire (EMP-09-S2).
 */
@ApplicationScoped
public class CollecteIndicateurs {

    /** Attente avant de reprendre après un débit local atteint, en secondes : une seconde rend tous les jetons. */
    static final long ATTENTE_DEBIT_SECONDES = 1;

    /** Attentes de débit consécutives au-delà desquelles le passage s'arrête. */
    static final int ATTENTES_MAX = 3;

    private static final Logger LOG = Logger.getLogger(CollecteIndicateurs.class);
    private static final String UNITE = "collecte des indicateurs d'un baromètre";

    /** Couples désignés par un abonnement, ceux dont la dernière lecture est la plus ancienne (jamais lus d'abord) en tête. */
    private static final String A_COLLECTER = """
            SELECT c.code_rome || ':' || c.territoire
            FROM argos_barometres_a_collecter() c
            LEFT JOIN (SELECT code_rome, territoire, max(collecte_le) AS derniere FROM emploi_publication GROUP BY 1, 2) lue
                   ON lue.code_rome = c.code_rome AND lue.territoire = c.territoire
            ORDER BY lue.derniere NULLS FIRST, c.code_rome, c.territoire
            LIMIT ?
            """;

    /**
     * Résultat d'un passage.
     *
     * @param couples      couples métier-territoire pris en charge
     * @param nouvelles    publications écrites pour la première fois
     * @param corrigees    publications dont France Travail a corrigé la valeur
     * @param echecs       appels ou couples que l'API n'a pas pu donner, dont les réponses non vides sans aucune ligne lisible
     * @param ecartees     lignes de réponse écartées parce qu'illisibles
     * @param interruption motif de l'arrêt du passage ({@code NON_CONFIGUREE}, {@code JETON_REFUSE}, {@code REFUSEE},
     *                     {@code LIMITEE}, {@code DEBIT_LOCAL}) ; {@code null} si le passage est allé au bout
     */
    public record Rapport(int couples, int nouvelles, int corrigees, int echecs, int ecartees, String interruption) {
    }

    /** Passage en cours : compteurs et motif d'arrêt. */
    private static final class Passage {
        private int couples;
        private int nouvelles;
        private int corrigees;
        private int echecs;
        private int ecartees;
        private String interruption;

        boolean interrompu() {
            return interruption != null;
        }

        Rapport rapport() {
            return new Rapport(couples, nouvelles, corrigees, echecs, ecartees, interruption);
        }
    }

    @Inject
    Jdbc jdbc;

    @Inject
    ClientMarcheTravail client;

    @Inject
    StockPublications stock;

    /** Horloge commune du serveur (producteur {@code io.argos.horloge}), remplaçable par les tests. */
    @Inject
    Clock horloge;

    /** Nombre de couples pris en charge au plus par passage ; les suivants sont pris en tête du passage suivant (question G-Q71). */
    @ConfigProperty(name = "argos.emploi.collecte.couples-max", defaultValue = "1000")
    int couplesMax;

    Attente attente = Attente.reelle();

    @TacheObservee
    @Scheduled(identity = "emploi-collecte-indicateurs", every = "{argos.emploi.collecte.cadence}",
            concurrentExecution = Scheduled.ConcurrentExecution.SKIP)
    void planifier() {
        BilanPassage<Rapport> bilan = collecterAvecBilan();
        Rapport rapport = bilan.resultats().get(0);
        LOG.infof("collecte des indicateurs de l'emploi : %d couples, %d publications nouvelles, %d corrigées, %d échecs,"
                + " %d lignes écartées, interruption %s", rapport.couples(), rapport.nouvelles(), rapport.corrigees(),
                rapport.echecs(), rapport.ecartees(), rapport.interruption());
        bilan.relancerErreurImprevue();
    }

    /**
     * Collecte les couples que désigne au moins un abonnement actif, une fois chacun. Une erreur imprévue sur un couple est
     * journalisée et comptée en échec, les couples suivants sont collectés, puis l'erreur est relancée en fin de passage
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
            return new BilanPassage<>(List.of(new Rapport(0, 0, 0, 0, 0, ErreurMarcheTravail.Motif.NON_CONFIGUREE.name())), List.of());
        }
        Passage passage = new Passage();
        ErreursImprevues imprevues = new ErreursImprevues();
        for (IdentifiantBarometre couple : aCollecter()) {
            if (passage.interrompu()) {
                break;
            }
            passage.couples++;
            if (!imprevues.isolerHorsTransaction(LOG, UNITE, () -> collecter(couple, passage))) {
                passage.echecs++;
            }
        }
        return new BilanPassage<>(List.of(passage.rapport()), imprevues.retenues());
    }

    private List<IdentifiantBarometre> aCollecter() {
        return jdbc.lister(A_COLLECTER, Jdbc.parametres(couplesMax), ligne -> IdentifiantBarometre.analyser(ligne.getString(1)))
                .stream().flatMap(Optional::stream).toList();
    }

    private void collecter(IdentifiantBarometre couple, Passage passage) {
        for (IndicateurMarche indicateur : IndicateurMarche.values()) {
            if (passage.interrompu()) {
                return;
            }
            try {
                DonneesMarcheTravail.Reponse reponse = appeler(indicateur, couple);
                reponse.publications().forEach(publication -> enregistrer(couple, publication, passage));
                passage.ecartees += reponse.ecartees();
                if (reponse.publications().isEmpty() && reponse.ecartees() > 0) {
                    passage.echecs++;
                }
            } catch (ErreurMarcheTravail erreur) {
                signaler(erreur, passage);
            }
        }
    }

    /** Appelle l'API ; un débit local atteint fait attendre puis reprendre, au plus {@value #ATTENTES_MAX} fois de suite. */
    private DonneesMarcheTravail.Reponse appeler(IndicateurMarche indicateur, IdentifiantBarometre couple) {
        for (int attentes = 0;; attentes++) {
            try {
                return client.publications(indicateur, couple.codeRome(), couple.territoire());
            } catch (ErreurMarcheTravail erreur) {
                if (erreur.motif() != ErreurMarcheTravail.Motif.DEBIT_LOCAL || attentes >= ATTENTES_MAX) {
                    throw erreur;
                }
                attente.dormir(Duration.ofSeconds(ATTENTE_DEBIT_SECONDES));
            }
        }
    }

    private void enregistrer(IdentifiantBarometre couple, DonneesMarcheTravail.Publication publication, Passage passage) {
        switch (stock.enregistrer(couple.codeRome(), couple.territoire(), publication, horloge.instant())) {
            case CREEE -> passage.nouvelles++;
            case CORRIGEE -> passage.corrigees++;
            case INCHANGEE -> { }
        }
    }

    /** Un accès refusé ou un débit atteint arrêtent le passage ; toute autre erreur ne compte que pour l'appel. */
    private static void signaler(ErreurMarcheTravail erreur, Passage passage) {
        ErreurMarcheTravail.Motif motif = erreur.motif();
        boolean arret = motif == ErreurMarcheTravail.Motif.REFUSEE || motif == ErreurMarcheTravail.Motif.JETON_REFUSE
                || motif == ErreurMarcheTravail.Motif.LIMITEE || motif == ErreurMarcheTravail.Motif.DEBIT_LOCAL
                || motif == ErreurMarcheTravail.Motif.NON_CONFIGUREE;
        if (arret) {
            passage.interruption = motif.name();
        } else {
            passage.echecs++;
        }
        LOG.infof("collecte des indicateurs de l'emploi : %s%s", motif, erreur.reessayerApres() == null ? ""
                : " (l'API demande d'attendre " + erreur.reessayerApres().toSeconds() + " s)");
    }
}
