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
import io.argos.regintel.FichesReglementaires;

/**
 * Décomptes de toute la veille (PRF-10), quelle que soit la page : nombre d'éléments de l'union et, par rubrique des
 * profils actifs, nombre de ceux qui en relèvent. Les avis impactants et les fiches validées sont comptés par la base ;
 * les avis des abonnements {@code PERSONAL}, bornés par abonnement, et les échéances des produits des sujets suivis,
 * bornées par la fenêtre de restitution, sont comptés dans l'union lue.
 */
@ApplicationScoped
class DecompteVeille {

    @Inject
    AvisImpactants avisImpactants;

    @Inject
    FichesReglementaires fiches;

    /**
     * Ce que la composition a lu : l'union triée, les premiers avis impactants, les premières fiches validées et les avis
     * que les abonnements retiennent.
     */
    record Lus(List<ElementVue> tries, List<AvisImpactants.Avis> premiers,
            List<FichesReglementaires.FicheDatee> premieresFiches, Set<UUID> abonnes) {
    }

    /** Total de la veille et sommaire. */
    record Decompte(long total, List<RubriqueComptee> sommaire) {
    }

    /**
     * Décomptes de l'union (INV-1). Chaque source comptée par la base l'est quand les profils en retiennent un élément lu :
     * le filtre d'une source est le même pour tous ses éléments, retenus ou bloqués ensemble, qui portent les mêmes
     * rubriques. Les rubriques d'un avis que seul un abonnement retient sont vides.
     */
    Decompte decompter(List<ManifesteProfil> actifs, Lus lus, Caller caller) {
        Map<RubriqueVue, Long> parRubrique = new HashMap<>();
        long abonnes = lus.tries().stream()
                .filter(element -> CompositionVeille.estAvis(element) && lus.abonnes().contains(element.id()))
                .count();
        Set<UUID> impactants = lus.premiers().stream().map(AvisImpactants.Avis::signalId).collect(Collectors.toSet());
        long avis = premierRetenu(lus.tries(), true, impactants).map(retenu -> {
            AvisImpactants.Nombres nombres = avisImpactants.compter(caller.accountId(), caller.espacesMembre(),
                    lus.abonnes());
            compter(parRubrique, retenu.rubriques(), nombres.tous());
            return nombres.horsExclus();
        }).orElse(0L);
        Set<UUID> fichesLues = lus.premieresFiches().stream().map(FichesReglementaires.FicheDatee::id)
                .collect(Collectors.toSet());
        long textes = premierRetenu(lus.tries(), false, fichesLues).map(retenu -> {
            long nombre = fiches.compter(caller.accountId(), caller.espacesMembre());
            compter(parRubrique, retenu.rubriques(), nombre);
            return nombre;
        }).orElse(0L);
        List<ElementVue> echeances = lus.tries().stream().filter(CompositionVeille::estEcheance).toList();
        echeances.forEach(echeance -> compter(parRubrique, echeance.rubriques(), 1));
        return new Decompte(abonnes + avis + textes + echeances.size(), sommaire(actifs, parRubrique));
    }

    /** Premier élément retenu par l'union parmi ceux lus d'une source, avis ou fiches. */
    private static Optional<ElementVue> premierRetenu(List<ElementVue> tries, boolean avis, Set<UUID> lusDeLaSource) {
        return tries.stream()
                .filter(element -> CompositionVeille.estAvis(element) == avis && lusDeLaSource.contains(element.id()))
                .findFirst();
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
