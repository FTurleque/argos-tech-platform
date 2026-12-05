package io.argos.signal;

import java.util.List;
import java.util.UUID;
import java.util.function.UnaryOperator;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import org.jboss.logging.Logger;

import io.argos.commun.Jdbc;
import io.argos.observabilite.TacheObservee;
import io.quarkus.scheduler.Scheduled;

/**
 * Reprise du texte réduit des signaux enregistrés sans lui (migration V37, PRF-07-S4) : toutes les
 * {@code argos.signal.reprise-textes.cadence} (une heure par défaut, {@code off} la désactive), les signaux dont le
 * résumé n'a pas de texte réduit le reçoivent, par lots de {@value #LOT}, jusqu'à épuisement. Une fois tous les signaux
 * repris, un passage ne lit que l'index partiel {@code signal_texte_a_reduire}, vide.
 *
 * <p>Chaque lot est lu puis écrit par deux instructions autonomes, sans transaction JTA : aucun verrou n'est tenu
 * pendant l'analyse des textes. Un signal dont le résumé change entre la lecture et l'écriture reçoit son texte réduit
 * de {@link SignalRecorder}, dans la même transaction que le résumé : l'écriture du lot ne remplace que les textes
 * réduits encore absents. Le planificateur est désactivé dans le profil de test.
 */
@ApplicationScoped
public class RepriseTextesAvis {

    private static final Logger LOG = Logger.getLogger(RepriseTextesAvis.class);

    /** Nombre de signaux repris par lot. */
    static final int LOT = 500;

    /** Signal à reprendre et son résumé. */
    private record Resume(UUID id, String texte) {
    }

    @Inject
    Jdbc jdbc;

    /** Analyse qui réduit le résumé d'un signal ; un test la remplace pour éprouver la frontière d'erreur. */
    UnaryOperator<String> reduction = TexteSource::reduire;

    @TacheObservee
    @Scheduled(identity = "signal-reprise-textes", every = "{argos.signal.reprise-textes.cadence}",
            concurrentExecution = Scheduled.ConcurrentExecution.SKIP)
    void planifier() {
        long repris = reprendre();
        if (repris > 0) {
            LOG.infof("reprise des textes réduits : %d signal(s) repris", repris);
        }
    }

    /** Calcule et enregistre le texte réduit de chaque signal qui n'en a pas ; renvoie le nombre de signaux repris. */
    public long reprendre() {
        long repris = 0;
        List<Resume> lot;
        do {
            lot = jdbc.lister("""
                    SELECT id, summary FROM signal WHERE summary_reduit IS NULL AND summary IS NOT NULL ORDER BY id LIMIT ?
                    """, Jdbc.parametres(LOT), resultat -> new Resume(resultat.getObject(1, UUID.class), resultat.getString(2)));
            if (!lot.isEmpty()) {
                repris += jdbc.modifier("""
                        UPDATE signal s SET summary_reduit = repris.texte
                        FROM unnest(?, ?) AS repris(id, texte)
                        WHERE s.id = repris.id AND s.summary_reduit IS NULL
                        """, Jdbc.parametres(new Jdbc.Tableau("uuid", lot.stream().map(Resume::id).toList()),
                        new Jdbc.Tableau("text", lot.stream().map(resume -> reduction.apply(resume.texte())).toList())));
            }
        } while (lot.size() == LOT);
        return repris;
    }
}
