package io.argos.api.veille;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import io.argos.catalog.profil.CatalogueProfils;
import io.argos.catalog.profil.ManifesteProfil;
import io.argos.commun.DonneeInvalide;
import io.argos.workspace.subscription.SubscriptionRequest;
import io.argos.workspace.subscription.SubscriptionService;

/**
 * Part de la veille que l'appelant demande (PRF-02, ADR-0051) : un de ses profils actifs, ou, sans profil demandé, leur
 * union. Il ne fait que restreindre une lecture déjà soumise aux droits et à la RLS (PRF-05).
 *
 * @param actifs profils actifs de l'appelant, dans l'ordre du catalogue
 * @param profil profil demandé, l'un des actifs ; vide pour l'union
 */
record PerimetreVeille(List<ManifesteProfil> actifs, Optional<String> profil) {

    private static final String PORTEE_PERSONNELLE = "PERSONAL";

    /**
     * Périmètre d'une lecture.
     *
     * @param demande       paramètre {@code profil} de la lecture ; absent ou blanc : l'union des profils actifs
     * @param profilsActifs profils actifs de l'appelant
     * @throws DonneeInvalide si le profil demandé est inactif ou inconnu (PRF-02-S6)
     */
    static PerimetreVeille demande(String demande, List<String> profilsActifs, CatalogueProfils catalogue) {
        List<ManifesteProfil> actifs = catalogue.publies().stream()
                .filter(manifeste -> profilsActifs.contains(manifeste.identifiant())).toList();
        Optional<String> profil = Optional.ofNullable(demande).map(String::strip).filter(texte -> !texte.isEmpty());
        if (profil.isPresent() && actifs.stream().noneMatch(manifeste -> profil.get().equals(manifeste.identifiant()))) {
            throw new DonneeInvalide("DONNEE_INVALIDE", "Le paramètre « profil » doit désigner l'un de vos profils actifs.",
                    "profil");
        }
        return new PerimetreVeille(actifs, profil);
    }

    /** Vrai si la lecture porte sur ce profil : celui demandé, ou tout profil actif sans profil demandé. */
    boolean affiche(String identifiant) {
        return profil.map(demande -> demande.equals(identifiant))
                .orElseGet(() -> actifs.stream().anyMatch(manifeste -> manifeste.identifiant().equals(identifiant)));
    }

    /** Manifestes des profils sur lesquels porte la lecture. */
    List<ManifesteProfil> affiches() {
        return actifs.stream().filter(manifeste -> affiche(manifeste.identifiant())).toList();
    }

    /** Manifestes des profils actifs que la lecture laisse de côté : leurs garde-fous s'appliquent toujours (PRF-06). */
    List<ManifesteProfil> masques() {
        return actifs.stream().filter(manifeste -> !affiche(manifeste.identifiant())).toList();
    }

    /** Vrai si un suivi personnel rattaché à ce profil est lu : tous le sont sans profil demandé. */
    boolean retient(String profilDuSuivi) {
        return profil.isEmpty() || profil.get().equals(profilDuSuivi);
    }

    /** Abonnements lus : le socle {@code TEAM}, commun à tous les profils, et les personnels du profil demandé. */
    List<SubscriptionService.Subscription> retenir(List<SubscriptionService.Subscription> abonnements) {
        return abonnements.stream()
                .filter(abonnement -> !PORTEE_PERSONNELLE.equals(abonnement.scope()) || retient(abonnement.profil())).toList();
    }

    /** Sujets que désignent les abonnements lus. */
    Set<String> sujets(List<SubscriptionService.Subscription> abonnements) {
        return retenir(abonnements).stream().flatMap(abonnement -> abonnement.filters().stream())
                .filter(filtre -> SubscriptionRequest.Filter.SUJET.equals(filtre.type()))
                .map(SubscriptionRequest.Filter::value).collect(Collectors.toUnmodifiableSet());
    }
}
