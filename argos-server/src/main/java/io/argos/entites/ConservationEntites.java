package io.argos.entites;

import java.time.Clock;
import java.time.Instant;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import io.argos.conservation.RegleParEtapes;

/**
 * Règle de conservation des entités ({@code argos.conservation.entites-non-suivies}, DATA-0056, ENT-01) : une entité qu'aucun
 * abonnement ne désigne depuis la durée est supprimée, avec ses événements, leur historique, ses rattachements d'articles
 * et ses signalements (suppression en cascade, V43).
 *
 * <p>Le délai court depuis le dernier passage qui a vu l'entité suivie : la règle date d'abord les entités qu'un abonnement,
 * actif ou suspendu, désigne ({@link RegistreEntites#rafraichirSuivies}), puis supprime par lots celles que la fonction
 * {@code argos_entites_non_suivies} rend, qui revérifie qu'aucun abonnement ne les désigne. Les abonnements sont sous RLS : seule
 * la fonction les lit. La durée de 90 jours est une décision provisoire, en attente du porteur (question Q-5 de la tranche C).
 */
@ApplicationScoped
public class ConservationEntites extends RegleParEtapes {

    /** Un lot d'entités non suivies ; paramètres : limite, taille du lot. */
    static final String SUPPRESSION = "DELETE FROM entite WHERE identifiant IN"
            + " (SELECT n.identifiant FROM argos_entites_non_suivies(?, ?) AS n(identifiant))";

    @Inject
    RegistreEntites registre;

    @Inject
    Clock horloge;

    public ConservationEntites() {
        super("entites-non-suivies", SUPPRESSION);
    }

    @Override
    public long purger(Instant limite) {
        registre.rafraichirSuivies(horloge.instant());
        return super.purger(limite);
    }
}
