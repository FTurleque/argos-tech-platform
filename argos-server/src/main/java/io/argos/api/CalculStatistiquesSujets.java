package io.argos.api;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import org.jboss.logging.Logger;

import io.argos.catalog.sujet.CatalogueSujets;
import io.argos.catalog.sujet.FicheSujet;
import io.argos.catalog.sujet.StatistiquesSujets;
import io.argos.commun.ErreurBase;
import io.argos.observabilite.ErreursImprevues;
import io.argos.observabilite.TacheObservee;
import io.argos.releaseradar.CalendrierSorties;
import io.argos.signal.SignalQueries;
import io.quarkus.scheduler.Scheduled;

/**
 * Recalcul quotidien des indicateurs des sujets (SUJ-06, décision D4, tâche 5.2) : pour chaque sujet publié, le nombre
 * d'éléments que retiendrait un abonnement à ce sujet sur les {@value CalendrierSorties#HORIZON_COURT_JOURS} derniers
 * jours, signaux publics (déplie la fiche courante, règle de sélection comprise, au plus 100 par recherche) et échéances
 * de ses produits du calendrier, puis remplacement des statistiques par {@link StatistiquesSujets#recalculer}, qui compte
 * elle-même les comptes et applique le seuil.
 *
 * <p>Un échec d'accès aux données du passage est journalisé avec sa cause et laisse les valeurs précédentes avec leur
 * date : le passage suivant réessaie. Les sujets sont des unités indépendantes (frontière d'erreur, arc42 §8.5) : un sujet
 * dont le calcul échoue est journalisé et garde son nombre d'éléments précédent, ou reste absent s'il n'en a pas ; les
 * autres sont écrits, puis la première erreur imprévue est relancée en fin de passage. Le journal ne porte que le nombre
 * de sujets et la durée, aucun compte.
 */
@ApplicationScoped
public class CalculStatistiquesSujets {

    private static final Logger LOG = Logger.getLogger(CalculStatistiquesSujets.class);

    @Inject
    CatalogueSujets sujets;

    @Inject
    SignauxAbonnements signauxAbonnements;

    @Inject
    CalendrierSorties calendrier;

    @Inject
    StatistiquesSujets statistiques;

    @Inject
    Clock horloge;

    @TacheObservee
    @Scheduled(identity = "argos-statistiques-sujets", cron = "{argos.sujets.statistiques.cron}",
            timeZone = "{argos.alerting.fuseau}", concurrentExecution = Scheduled.ConcurrentExecution.SKIP)
    void planifiee() {
        try {
            long debut = System.nanoTime();
            int traites = calculer(horloge.instant());
            LOG.infof("statistiques des sujets recalculées : %d sujet(s) en %d ms", traites,
                    (System.nanoTime() - debut) / 1_000_000L);
        } catch (ErreurBase erreur) {
            LOG.errorf(erreur, "recalcul des statistiques des sujets en échec : valeurs précédentes conservées");
        }
    }

    /**
     * Recalcule les statistiques de tous les sujets publiés à l'instant donné.
     *
     * @return nombre de sujets écrits
     */
    int calculer(Instant maintenant) {
        List<FicheSujet> publies = sujets.publies();
        if (publies.isEmpty()) {
            // Un catalogue vide viendrait d'un chargement défaillant : les valeurs précédentes sont gardées.
            return 0;
        }
        LocalDate aujourdhui = LocalDate.ofInstant(maintenant, horloge.getZone());
        ErreursImprevues imprevues = new ErreursImprevues();
        Map<String, Integer> elements = new LinkedHashMap<>();
        for (FicheSujet fiche : publies) {
            // Frontière d'erreur d'un sujet (arc42 §8.5) : sans nombre, le sujet reprend sa valeur précédente.
            Integer nombre = imprevues.isolerHorsTransaction(LOG, "statistiques du sujet " + fiche.identifiant(),
                    () -> elementsDesTrenteJours(fiche, maintenant, aujourdhui), null);
            elements.put(fiche.identifiant(), nombre);
        }
        int ecrits = recalculer(reporterLesEchecs(elements), maintenant);
        imprevues.relancer();
        return ecrits;
    }

    /**
     * Remplace les sujets sans nombre par leur nombre précédent. La fonction de recalcul retire les sujets absents de sa
     * liste : un sujet en échec qui a une valeur enregistrée la garde en y figurant ; sans valeur, il n'y figure pas.
     */
    private Map<String, Integer> reporterLesEchecs(Map<String, Integer> elements) {
        if (!elements.containsValue(null)) {
            return elements;
        }
        Map<String, Integer> precedents = statistiques.elementsEnregistres();
        Map<String, Integer> retenus = new LinkedHashMap<>();
        elements.forEach((sujet, nombre) -> {
            Integer retenu = nombre != null ? nombre : precedents.get(sujet);
            if (retenu != null) {
                retenus.put(sujet, retenu);
            }
        });
        return retenus;
    }

    /** Écrit les statistiques ; sans aucun sujet à écrire, la table est laissée telle quelle (la fonction refuse une liste vide). */
    private int recalculer(Map<String, Integer> elements, Instant maintenant) {
        return elements.isEmpty() ? 0 : statistiques.recalculer(elements, maintenant);
    }

    /**
     * Signaux datés des 30 derniers jours et échéances des 30 derniers jours que retient la fiche. Un signal est daté de sa
     * publication, à défaut de sa modification, comme dans « Ma veille » ([QUESTION] Q-17 de {@code suivre-des-sujets}).
     * Les signaux viennent de la lecture bornée de {@link SignauxAbonnements} (au plus {@value SignauxAbonnements#PAR_ABONNEMENT} par
     * recherche, les plus récemment modifiés) : au-delà, le nombre est sous-estimé ([QUESTION] Q-9 de
     * {@code suivre-des-sujets}).
     */
    private int elementsDesTrenteJours(FicheSujet fiche, Instant maintenant, LocalDate aujourdhui) {
        LocalDate depuis = aujourdhui.minusDays(CalendrierSorties.HORIZON_COURT_JOURS);
        Instant limite = depuis.atStartOfDay(horloge.getZone()).toInstant();
        long signaux = signauxAbonnements.signauxDuSujet(fiche, SignalQueries.Resume.OMIS).stream()
                .map(signal -> signal.publishedAt() != null ? signal.publishedAt() : signal.modifiedAt())
                .filter(date -> date != null && !date.isBefore(limite) && !date.isAfter(maintenant)).count();
        int echeances = fiche.criteres().produitsCalendrier().isEmpty() ? 0
                : calendrier.echeancesProduits(fiche.criteres().produitsCalendrier(), depuis, aujourdhui).size();
        return Math.toIntExact(signaux) + echeances;
    }
}
