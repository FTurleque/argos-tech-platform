package io.argos.api.veille;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import io.argos.api.veille.VeilleProfilsResource.ElementVue;
import io.argos.api.veille.VeilleProfilsResource.RubriqueComptee;
import io.argos.api.veille.VeilleProfilsResource.RubriqueVue;
import io.argos.catalog.profil.ManifesteProfil;
import io.argos.catalog.profil.Rubrique;
import io.argos.commun.securite.Caller;
import io.argos.impact.AvisImpactants;

/**
 * Décomptes de toute la veille (PRF-10), quelle que soit la page : nombre d'éléments de l'union et, par rubrique des
 * profils actifs, nombre de ceux qui en relèvent.
 */
@ApplicationScoped
class DecompteVeille {

    @Inject
    AvisImpactants avisImpactants;

    /**
     * Ce que la composition a lu : l'union triée, les premiers avis impactants et les avis que les abonnements
     * retiennent.
     */
    record Lus(List<ElementVue> tries, List<AvisImpactants.Avis> premiers, Set<UUID> abonnes) {
    }

    /** Total de la veille et sommaire. */
    record Decompte(long total, List<RubriqueComptee> sommaire) {
    }

    /**
     * Décomptes de l'union. Les avis impactants sont comptés par la base quand les profils en retiennent : leur filtre
     * est le même pour tous, retenus ou bloqués ensemble, et ils portent les mêmes rubriques. Celles d'un avis que seul
     * un abonnement retient sont vides.
     */
    Decompte decompter(List<ManifesteProfil> actifs, Lus lus, Caller caller) {
        Set<UUID> impactants = lus.premiers().stream().map(AvisImpactants.Avis::signalId).collect(Collectors.toSet());
        long horsImpacts = lus.tries().stream()
                .filter(element -> !CompositionVeille.estAvis(element) || lus.abonnes().contains(element.id()))
                .count();
        Map<RubriqueVue, Long> parRubrique = new HashMap<>();
        lus.tries().stream().filter(element -> !CompositionVeille.estAvis(element))
                .forEach(element -> compter(parRubrique, element.rubriques(), 1));
        Optional<ElementVue> impactantRetenu = lus.tries().stream()
                .filter(element -> CompositionVeille.estAvis(element) && impactants.contains(element.id()))
                .findFirst();
        if (impactantRetenu.isEmpty()) {
            return new Decompte(horsImpacts, sommaire(actifs, parRubrique));
        }
        AvisImpactants.Nombres nombres = avisImpactants.compter(caller.accountId(), caller.espacesMembre(),
                lus.abonnes());
        compter(parRubrique, impactantRetenu.get().rubriques(), nombres.tous());
        return new Decompte(horsImpacts + nombres.horsExclus(), sommaire(actifs, parRubrique));
    }

    private static void compter(Map<RubriqueVue, Long> parRubrique, List<RubriqueVue> rubriques, long nombre) {
        rubriques.forEach(rubrique -> parRubrique.merge(rubrique, nombre, Long::sum));
    }

    /** Chaque rubrique des profils actifs, dans l'ordre des profils puis de chaque manifeste, vides comprises. */
    private static List<RubriqueComptee> sommaire(List<ManifesteProfil> actifs, Map<RubriqueVue, Long> parRubrique) {
        List<RubriqueComptee> sommaire = new ArrayList<>();
        for (ManifesteProfil profil : actifs) {
            for (Rubrique rubrique : profil.rubriques()) {
                RubriqueVue vue = new RubriqueVue(profil.identifiant(), rubrique.identifiant(), rubrique.libelle());
                sommaire.add(new RubriqueComptee(vue.profil(), vue.identifiant(), vue.libelle(),
                        parRubrique.getOrDefault(vue, 0L)));
            }
        }
        return sommaire;
    }
}
