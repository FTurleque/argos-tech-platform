package io.argos.catalog.univers;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.quarkus.runtime.Startup;
import org.eclipse.microprofile.config.inject.ConfigProperty;

import io.argos.catalog.CatalogueDeFiches;
import io.argos.catalog.LectureFiches;

/**
 * Catalogue des univers suivables, listes éditoriales d'œuvres, collections, séries et sociétés TMDB (ENT-04, décision
 * DE-2, ADR-0045).
 *
 * <p>Chaque identifiant listé dans {@code argos.catalogue.univers.fiches} correspond à la fiche
 * {@code catalog/univers/<identifiant>.json}. Toutes les fiches sont validées au démarrage par {@link ValidateurUnivers} :
 * une fiche invalide, par exemple sans membre, empêche le serveur de démarrer. Un univers listé dans
 * {@code argos.catalogue.univers.retires} n'est plus publié.
 *
 * <p>Ne connaît ni les abonnements ni TMDB : les entités qu'une fiche désigne sont résolues par le module d'entités.
 */
@ApplicationScoped
@Startup
public class CatalogueUnivers extends CatalogueDeFiches<FicheUnivers> {

    static final String DOSSIER = "catalog/univers/";

    private static final LectureFiches<FicheUnivers> LECTURE = new LectureFiches<>("univers", DOSSIER, FicheUnivers.class,
            FicheUnivers::identifiant);

    @Inject
    public CatalogueUnivers(ObjectMapper mapper,
            @ConfigProperty(name = "argos.catalogue.univers.fiches") Optional<List<String>> fiches,
            @ConfigProperty(name = "argos.catalogue.univers.retires") Optional<Set<String>> retires) {
        super(LECTURE, mapper, new Declaration(fiches.orElse(List.of()), retires.orElse(Set.of())),
                ValidateurUnivers::erreurs,
                fiche -> Stream.concat(Stream.of(fiche.libelle(), fiche.identifiant()), fiche.alias().stream()));
    }
}
