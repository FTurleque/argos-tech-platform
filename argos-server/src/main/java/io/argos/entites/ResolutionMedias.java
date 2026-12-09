package io.argos.entites;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import io.argos.catalog.media.CatalogueMedias;

/** Résolution d'un média suivi ({@code media:<identifiant>}) par sa fiche du catalogue : son nom est son libellé. */
@ApplicationScoped
class ResolutionMedias implements ResolutionEntites {

    @Inject
    CatalogueMedias catalogue;

    @Override
    public Optional<FicheEntite> resoudre(IdentifiantEntite identifiant) {
        if (identifiant.source() != SourceEntite.MEDIA) {
            return Optional.empty();
        }
        return catalogue.trouver(identifiant.valeur()).map(media -> new FicheEntite(media.libelle(), List.of(), Map.of()));
    }
}
