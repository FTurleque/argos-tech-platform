package io.argos.signal;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.UnaryOperator;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import org.jboss.logging.Logger;

import io.argos.commun.Jdbc;
import io.argos.observabilite.BilanPassage;
import io.argos.observabilite.ErreursImprevues;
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
 *
 * <p>Frontière d'erreur (arc42 §8.5) : un résumé dont l'analyse échoue est journalisé avec sa cause et laissé sans
 * texte réduit ; les lots suivent l'ordre des identifiants à partir du dernier lu, si bien que les autres signaux sont
 * repris, puis le point d'entrée planifié relance l'erreur retenue par le bilan du passage.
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
        BilanPassage<UUID> bilan = reprendre();
        if (!bilan.resultats().isEmpty()) {
            LOG.infof("reprise des textes réduits : %d signal(s) repris", bilan.resultats().size());
        }
        bilan.relancerErreurImprevue();
    }

    /**
     * Calcule et enregistre le texte réduit de chaque signal qui n'en a pas. Le bilan porte les signaux repris et les
     * erreurs imprévues d'analyse retenues.
     */
    public BilanPassage<UUID> reprendre() {
        ErreursImprevues imprevues = new ErreursImprevues();
        List<UUID> repris = new ArrayList<>();
        UUID dernier = new UUID(0L, 0L);
        List<Resume> lot;
        do {
            lot = jdbc.lister("""
                    SELECT id, summary FROM signal
                    WHERE summary_reduit IS NULL AND summary IS NOT NULL AND id > ?
                    ORDER BY id LIMIT ?
                    """, Jdbc.parametres(dernier, LOT),
                    resultat -> new Resume(resultat.getObject(1, UUID.class), resultat.getString(2)));
            if (!lot.isEmpty()) {
                dernier = lot.get(lot.size() - 1).id();
                repris.addAll(enregistrer(lot, imprevues));
            }
        } while (lot.size() == LOT);
        return new BilanPassage<>(repris, imprevues.retenues());
    }

    /** Enregistre le texte réduit des signaux du lot dont l'analyse aboutit ; renvoie les signaux repris. */
    private List<UUID> enregistrer(List<Resume> lot, ErreursImprevues imprevues) {
        List<UUID> ids = new ArrayList<>(lot.size());
        List<String> textes = new ArrayList<>(lot.size());
        for (Resume resume : lot) {
            String texte = imprevues.isolerHorsTransaction(LOG, "texte réduit du signal " + resume.id(),
                    () -> reduction.apply(resume.texte()), null);
            if (texte != null) {
                ids.add(resume.id());
                textes.add(texte);
            }
        }
        if (ids.isEmpty()) {
            return List.of();
        }
        return jdbc.lister("""
                UPDATE signal s SET summary_reduit = repris.texte
                FROM unnest(?, ?) AS repris(id, texte)
                WHERE s.id = repris.id AND s.summary_reduit IS NULL
                RETURNING s.id
                """, Jdbc.parametres(new Jdbc.Tableau("uuid", ids), new Jdbc.Tableau("text", textes)),
                resultat -> resultat.getObject(1, UUID.class));
    }
}
