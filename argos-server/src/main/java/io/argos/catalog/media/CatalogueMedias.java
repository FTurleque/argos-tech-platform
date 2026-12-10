package io.argos.catalog.media;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.quarkus.runtime.Startup;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.jboss.logging.Logger;

import io.argos.catalog.sujet.FichesPubliees;
import io.argos.catalog.sujet.LectureFiches;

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

    private static final LectureFiches<FicheMedia> LECTURE = new LectureFiches<>("médias", DOSSIER, FicheMedia.class,
            FicheMedia::identifiant);

    private static final Logger LOG = Logger.getLogger(CatalogueMedias.class);

    private final FichesPubliees<FicheMedia> publiees;

    @Inject
    public CatalogueMedias(ObjectMapper mapper,
            @ConfigProperty(name = "argos.catalogue.medias.fiches") Optional<List<String>> fiches,
            @ConfigProperty(name = "argos.catalogue.medias.retires") Optional<Set<String>> retires) {
        this.publiees = FichesPubliees.validees(LECTURE, mapper, fiches.orElse(List.of()), retires.orElse(Set.of()),
                ValidateurMedias::erreurs);
        LOG.infof("Catalogue des médias : %d média(s) publié(s)", publies().size());
    }

    /** Médias publiés, dans l'ordre de déclaration. */
    public List<FicheMedia> publies() {
        return publiees.publies();
    }

    /** Média publié de cet identifiant ; vide pour un média inconnu ou retiré. */
    public Optional<FicheMedia> trouver(String identifiant) {
        return publiees.trouver(identifiant);
    }

    /**
     * Vrai si le média déclaré de cet identifiant est de la famille musique, qu'il soit publié ou retiré : la famille décrit
     * le média, et les articles déjà collectés d'un média retiré restent sous « Musique » (F-Q60). Faux pour un média inconnu.
     */
    public boolean musical(String identifiant) {
        return publiees.declaree(identifiant).filter(fiche -> fiche.famille() == FamilleMedia.MUSIQUE).isPresent();
    }
}
