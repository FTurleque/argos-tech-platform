package io.argos.execution;

import java.util.List;
import java.util.concurrent.CompletionException;
import java.util.concurrent.CompletionStage;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Event;
import jakarta.enterprise.event.NotificationOptions;
import jakarta.inject.Inject;

import org.jboss.logging.Logger;

import io.argos.observabilite.EchecsAsynchrones;
import io.argos.observabilite.ErreursImprevues;

/**
 * Publication d'un événement à ses observateurs {@code @ObservesAsync} (ARCH-0053, arc42 §8, « Événements entre
 * modules ») : les observateurs s'exécutent sur {@link ExecuteurEvenements}, avec la corrélation des journaux de
 * l'émetteur, et l'émetteur n'attend pas leur fin. Une erreur sortie d'un observateur n'a plus d'appelant à qui
 * remonter : elle est journalisée au niveau erreur avec sa pile et ses causes, une seule fois (EXP-28 : une pile déjà
 * écrite par la frontière de l'observateur ne l'est pas de nouveau), et l'échec de l'événement est compté une fois
 * ({@code argos_evenements_asynchrones_echecs_total}).
 */
@ApplicationScoped
public class PublicationAsynchrone {

    private static final Logger LOG = Logger.getLogger(PublicationAsynchrone.class);

    @Inject
    ExecuteurEvenements executeur;

    @Inject
    EchecsAsynchrones echecs;

    /** Publie l'événement sans attendre ses observateurs ; l'étape rendue se termine avec eux. */
    public <T> CompletionStage<T> publier(Event<T> evenement, T charge) {
        String nom = charge.getClass().getSimpleName();
        return evenement.fireAsync(charge, NotificationOptions.ofExecutor(executeur::lancerOuExecuter))
                .whenComplete((notifie, erreur) -> {
                    if (erreur != null) {
                        erreursDesObservateurs(erreur).forEach(erreurObservateur -> ErreursImprevues.journaliser(LOG,
                                erreurObservateur, "observateur asynchrone de l'événement %s en échec", nom));
                        echecs.compterEvenement(nom);
                    }
                });
    }

    /**
     * Erreurs levées par les observateurs : le conteneur CDI les enveloppe dans une {@link CompletionException}, qui
     * porte l'erreur d'un seul observateur en cause, et celles de plusieurs en erreurs supprimées sans cause. La cause
     * prime quand elle existe.
     */
    static List<Throwable> erreursDesObservateurs(Throwable erreur) {
        if (!(erreur instanceof CompletionException)) {
            return List.of(erreur);
        }
        if (erreur.getCause() != null) {
            return List.of(erreur.getCause());
        }
        List<Throwable> supprimees = List.of(erreur.getSuppressed());
        return supprimees.isEmpty() ? List.of(erreur) : supprimees;
    }
}
