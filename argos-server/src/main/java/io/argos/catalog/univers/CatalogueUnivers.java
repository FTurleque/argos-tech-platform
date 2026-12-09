package io.argos.catalog.univers;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.quarkus.runtime.Startup;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.jboss.logging.Logger;

import io.argos.catalog.LectureCatalogue;
import io.argos.catalog.sujet.FicheInvalideException;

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
public class CatalogueUnivers {

    static final String DOSSIER = "catalog/univers/";

    private static final Logger LOG = Logger.getLogger(CatalogueUnivers.class);

    private final List<FicheUnivers> declarees;
    private final Set<String> retires;

    @Inject
    public CatalogueUnivers(ObjectMapper mapper,
            @ConfigProperty(name = "argos.catalogue.univers.fiches") Optional<List<String>> fiches,
            @ConfigProperty(name = "argos.catalogue.univers.retires") Optional<Set<String>> retires) {
        this.declarees = List.copyOf(valides(lire(mapper.copy().enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES),
                fiches.orElse(List.of()))));
        this.retires = Set.copyOf(retires.orElse(Set.of()));
        LOG.infof("Catalogue des univers : %d univers publié(s)", publies().size());
    }

    /** Univers publiés, dans l'ordre de déclaration. */
    public List<FicheUnivers> publies() {
        return declarees.stream().filter(fiche -> !retires.contains(fiche.identifiant())).toList();
    }

    /** Univers publié de cet identifiant ; vide pour un univers inconnu ou retiré. */
    public Optional<FicheUnivers> trouver(String identifiant) {
        return publies().stream().filter(fiche -> fiche.identifiant().equals(identifiant)).findFirst();
    }

    private static List<FicheUnivers> valides(List<FicheUnivers> fiches) {
        List<String> erreurs = ValidateurUnivers.erreurs(fiches);
        if (!erreurs.isEmpty()) {
            throw new FicheInvalideException("univers", erreurs, null);
        }
        return fiches;
    }

    private static List<FicheUnivers> lire(ObjectMapper mapper, List<String> identifiants) {
        List<FicheUnivers> fiches = new ArrayList<>();
        for (String identifiant : identifiants) {
            String ressource = DOSSIER + identifiant + ".json";
            try {
                FicheUnivers fiche = LectureCatalogue.ressource(mapper, ressource, FicheUnivers.class);
                if (!identifiant.equals(fiche.identifiant())) {
                    throw new FicheInvalideException("univers", List.of(ressource + " : champ « identifiant » : "
                            + fiche.identifiant() + " diffère du nom du fichier"), null);
                }
                fiches.add(fiche);
            } catch (FileNotFoundException absente) {
                throw new FicheInvalideException("univers", List.of(ressource + " : ressource absente"), null);
            } catch (IOException erreur) {
                throw new FicheInvalideException("univers", List.of(ressource + " : lecture impossible : "
                        + erreur.getMessage()), erreur);
            }
        }
        return fiches;
    }
}
