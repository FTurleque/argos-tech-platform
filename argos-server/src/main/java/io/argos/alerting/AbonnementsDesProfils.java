package io.argos.alerting;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import io.argos.workspace.preference.PreferencesService;
import io.argos.workspace.preference.PreferencesUtilisateur;
import io.argos.workspace.preference.ProfilsApplicables;
import io.argos.workspace.subscription.SubscriptionService;
import io.argos.workspace.subscription.SubscriptionService.Subscription;

/**
 * Abonnements actifs des destinataires, séparés selon l'état de leur profil de veille (ALR-11, ARCH-0060) : un abonnement
 * {@code PERSONAL} rattaché à un profil inactif ne produit aucun message ; un abonnement {@code TEAM} n'a pas de profil et
 * s'applique toujours. Deux requêtes, quel que soit le nombre de comptes (ALR-10). Les profils n'accordent aucun droit
 * (PRF-05).
 */
@ApplicationScoped
public class AbonnementsDesProfils {

    /** Abonnements actifs d'un compte : ceux qui s'appliquent, et ceux que l'inactivité de leur profil masque. */
    record Repartition(List<Subscription> appliques, List<Subscription> masques) {

        private static final Repartition VIDE = new Repartition(List.of(), List.of());

        private static Repartition selon(List<Subscription> abonnements, List<String> profilsActifs) {
            Map<Boolean, List<Subscription>> parEtat = abonnements.stream().collect(Collectors.partitioningBy(
                    abonnement -> abonnement.profil() == null || profilsActifs.contains(abonnement.profil())));
            return new Repartition(parEtat.get(true), parEtat.get(false));
        }
    }

    @Inject
    SubscriptionService abonnements;

    @Inject
    PreferencesService preferences;

    @Inject
    ProfilsApplicables profils;

    /**
     * Répartition des abonnements actifs de chaque compte, dans la transaction de l'appelant.
     *
     * @param espacesParCompte espaces dont chaque compte est membre
     */
    Map<UUID, Repartition> repartir(Map<UUID, Set<UUID>> espacesParCompte) {
        Map<UUID, List<Subscription>> actifs = abonnements.activesDesComptes(espacesParCompte);
        Map<UUID, PreferencesUtilisateur> enregistrees = preferences.lireTous(espacesParCompte.keySet());
        return espacesParCompte.keySet().stream().collect(Collectors.toMap(Function.identity(),
                compte -> actifs.containsKey(compte)
                        ? Repartition.selon(actifs.get(compte), profils.profilsApplicables(enregistrees.get(compte)))
                        : Repartition.VIDE));
    }
}
