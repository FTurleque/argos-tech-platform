package io.argos.entites;

import java.util.Map;
import java.util.Optional;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import io.argos.catalog.univers.CatalogueUnivers;

/** Résolution d'un univers suivi ({@code univers:<identifiant>}) par sa fiche du catalogue : nom et alias de la fiche. */
@ApplicationScoped
class ResolutionUnivers implements ResolutionEntites {

    @Inject
    CatalogueUnivers catalogue;

    @Override
    public Optional<FicheEntite> resoudre(IdentifiantEntite identifiant) {
        if (identifiant.source() != SourceEntite.UNIVERS) {
            return Optional.empty();
        }
        return catalogue.trouver(identifiant.valeur()).map(univers -> new FicheEntite(univers.libelle(), univers.alias(),
                Map.of()));
    }
}
