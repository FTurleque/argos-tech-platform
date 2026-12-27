package io.argos.testsupport;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;

import jakarta.enterprise.context.ApplicationScoped;

import io.argos.projectintel.SyntheseIa;
import io.argos.projectintel.VueActivite;

/**
 * Synthèse IA de l'activité simulée (aucun fournisseur réel n'est appelé) : fidèle aux indicateurs,
 * chiffre inventé, indisponible, plafond de coût atteint, refus ou réponse trop lente ; enregistre les indicateurs reçus.
 * Une réponse trop lente ne dort pas : elle attend un signal qui ne vient qu'au changement de mode, et l'annulation à
 * l'expiration du délai l'interrompt.
 */
@ApplicationScoped
public class SimulatedSyntheseIa implements SyntheseIa {

    /** Comportement simulé. */
    public enum Mode { FIDELE, CHIFFRE_INVENTE, UNAVAILABLE, BUDGET_EXHAUSTED, REFUSED, SLOW }

    private volatile Mode mode = Mode.FIDELE;
    private volatile CountDownLatch reponseLente = new CountDownLatch(1);
    private final List<VueActivite> recues = Collections.synchronizedList(new ArrayList<>());

    public void configure(Mode mode) {
        this.mode = mode;
        recues.clear();
        reponseLente.countDown();
        reponseLente = new CountDownLatch(1);
    }

    public List<VueActivite> recues() {
        synchronized (recues) {
            return List.copyOf(recues);
        }
    }

    @Override
    public boolean budgetDisponible() {
        return mode != Mode.BUDGET_EXHAUSTED;
    }

    @Override
    public String synthetiser(VueActivite vue) {
        recues.add(vue);
        VueActivite.Compteurs compteurs = vue.compteurs();
        return switch (mode) {
            case UNAVAILABLE -> throw new IllegalStateException("fournisseur d'IA simulé indisponible");
            case REFUSED -> "";
            case SLOW -> {
                try {
                    reponseLente.await();
                } catch (InterruptedException interruption) {
                    Thread.currentThread().interrupt();
                }
                yield "Synthèse trop tardive.";
            }
            case CHIFFRE_INVENTE -> "Le projet avance bien : environ 93 % du travail semble terminé.";
            default -> "Sur " + vue.periode().jours() + " jours, " + compteurs.ticketsOuverts() + " tickets ouverts et "
                    + compteurs.ticketsFermes() + " fermés ; " + compteurs.fusionsFusionnees() + " demandes de fusion fusionnées."
                    + vue.jalons().stream().filter(jalon -> jalon.avancement() != null).findFirst()
                            .map(jalon -> " Jalon « " + jalon.titre() + " » : " + jalon.avancement().libelle() + ".").orElse("");
        };
    }
}
