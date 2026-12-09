package io.argos.entites;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import io.argos.catalog.univers.CatalogueUnivers;
import io.argos.catalog.univers.FicheUnivers;

/**
 * Œuvres des entités, telles que la collecte planifiée les a observées chez TMDB (liens {@code entite_lien}) et que les
 * fiches d'univers les listent : les titres des œuvres liées à une personne, une collection ou une société, et pour un
 * univers les libellés de ses membres et les titres de leurs œuvres. Ces titres servent d'indices de rattachement d'un
 * article (ENT-09).
 *
 * <p>Source des œuvres en production : la lecture est locale, sans appel à TMDB, car le rattachement la demande pour chaque
 * entité candidate à chaque passage de collecte des médias.
 */
@ApplicationScoped
class OeuvresCollectees implements ReferentielOeuvres {

    @Inject
    LiensEntites liens;

    @Inject
    CatalogueUnivers catalogue;

    @Override
    public List<String> oeuvres(IdentifiantEntite entite) {
        if (entite.source() == SourceEntite.UNIVERS) {
            return oeuvresDUnivers(entite);
        }
        return liens.titres(entite);
    }

    /** Œuvres de chaque entité, lues en une requête pour toutes les entités et tous les membres d'univers. */
    @Override
    public Map<IdentifiantEntite, List<String>> oeuvresDe(Collection<IdentifiantEntite> entites) {
        Set<IdentifiantEntite> parents = new LinkedHashSet<>();
        for (IdentifiantEntite entite : entites) {
            if (entite.source() == SourceEntite.UNIVERS) {
                membres(entite).forEach(membre -> IdentifiantEntite.analyser(membre.entite()).ifPresent(parents::add));
            } else {
                parents.add(entite);
            }
        }
        Map<IdentifiantEntite, List<String>> lus = liens.titresPar(parents);
        Map<IdentifiantEntite, List<String>> oeuvres = new LinkedHashMap<>();
        for (IdentifiantEntite entite : entites) {
            List<String> titres = new ArrayList<>();
            if (entite.source() == SourceEntite.UNIVERS) {
                for (FicheUnivers.Membre membre : membres(entite)) {
                    titres.add(membre.libelle());
                    IdentifiantEntite.analyser(membre.entite())
                            .ifPresent(identifiant -> titres.addAll(lus.getOrDefault(identifiant, List.of())));
                }
            } else {
                titres.addAll(lus.getOrDefault(entite, List.of()));
            }
            oeuvres.put(entite, titres);
        }
        return oeuvres;
    }

    private List<FicheUnivers.Membre> membres(IdentifiantEntite univers) {
        return catalogue.trouver(univers.valeur()).stream().flatMap(fiche -> fiche.membres().stream()).toList();
    }

    private List<String> oeuvresDUnivers(IdentifiantEntite univers) {
        List<String> titres = new ArrayList<>();
        for (FicheUnivers.Membre membre : catalogue.trouver(univers.valeur()).stream()
                .flatMap(fiche -> fiche.membres().stream()).toList()) {
            titres.add(membre.libelle());
            IdentifiantEntite.analyser(membre.entite()).ifPresent(identifiant -> titres.addAll(liens.titres(identifiant)));
        }
        return titres;
    }
}
