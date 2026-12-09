package io.argos.catalog.media;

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
 * Catalogue des médias spécialisés lus par flux (ENT-08, décision DE-3, ADR-0045).
 *
 * <p>Chaque identifiant listé dans {@code argos.catalogue.medias.fiches} correspond à la fiche
 * {@code catalog/medias/<identifiant>.json}. Toutes les fiches sont validées au démarrage par {@link ValidateurMedias} :
 * une fiche invalide, par exemple sans flux, empêche le serveur de démarrer. Un média listé dans
 * {@code argos.catalogue.medias.retires} n'est plus publié. Sans fiche déclarée, le catalogue est vide : les médias à
 * retenir sont une décision de l'exploitant, que ce code ne devine pas.
 *
 * <p>Ne connaît ni les abonnements ni les entités suivies.
 */
@ApplicationScoped
@Startup
public class CatalogueMedias {

    static final String DOSSIER = "catalog/medias/";

    private static final Logger LOG = Logger.getLogger(CatalogueMedias.class);

    private final List<FicheMedia> declarees;
    private final Set<String> retires;

    @Inject
    public CatalogueMedias(ObjectMapper mapper,
            @ConfigProperty(name = "argos.catalogue.medias.fiches") Optional<List<String>> fiches,
            @ConfigProperty(name = "argos.catalogue.medias.retires") Optional<Set<String>> retires) {
        this.declarees = List.copyOf(valides(lire(mapper.copy().enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES),
                fiches.orElse(List.of()))));
        this.retires = Set.copyOf(retires.orElse(Set.of()));
        LOG.infof("Catalogue des médias : %d média(s) publié(s)", publies().size());
    }

    /** Médias publiés, dans l'ordre de déclaration. */
    public List<FicheMedia> publies() {
        return declarees.stream().filter(fiche -> !retires.contains(fiche.identifiant())).toList();
    }

    /** Média publié de cet identifiant ; vide pour un média inconnu ou retiré. */
    public Optional<FicheMedia> trouver(String identifiant) {
        return publies().stream().filter(fiche -> fiche.identifiant().equals(identifiant)).findFirst();
    }

    /**
     * Vrai si le média déclaré de cet identifiant est de la famille musique, qu'il soit publié ou retiré : la famille décrit
     * le média, et les articles déjà collectés d'un média retiré restent sous « Musique » (F-Q60). Faux pour un média inconnu.
     */
    public boolean musical(String identifiant) {
        return declarees.stream()
                .anyMatch(fiche -> fiche.identifiant().equals(identifiant) && fiche.famille() == FamilleMedia.MUSIQUE);
    }

    private static List<FicheMedia> valides(List<FicheMedia> fiches) {
        List<String> erreurs = ValidateurMedias.erreurs(fiches);
        if (!erreurs.isEmpty()) {
            throw new FicheInvalideException("médias", erreurs, null);
        }
        return fiches;
    }

    private static List<FicheMedia> lire(ObjectMapper mapper, List<String> identifiants) {
        List<FicheMedia> fiches = new ArrayList<>();
        for (String identifiant : identifiants) {
            String ressource = DOSSIER + identifiant + ".json";
            try {
                FicheMedia fiche = LectureCatalogue.ressource(mapper, ressource, FicheMedia.class);
                if (!identifiant.equals(fiche.identifiant())) {
                    throw new FicheInvalideException("médias", List.of(ressource + " : champ « identifiant » : "
                            + fiche.identifiant() + " diffère du nom du fichier"), null);
                }
                fiches.add(fiche);
            } catch (FileNotFoundException absente) {
                throw new FicheInvalideException("médias", List.of(ressource + " : ressource absente"), null);
            } catch (IOException erreur) {
                throw new FicheInvalideException("médias", List.of(ressource + " : lecture impossible : "
                        + erreur.getMessage()), erreur);
            }
        }
        return fiches;
    }
}
