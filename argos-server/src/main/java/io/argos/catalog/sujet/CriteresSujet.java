package io.argos.catalog.sujet;

import java.util.List;

import io.argos.catalog.LectureCatalogue;

/**
 * Critères qu'un sujet déplie à la restitution (SUJ-01, ABO-10).
 *
 * <p>Les technologies, paquets et sources désignent des signaux publics ({@code SignalQueries.Criteria}) ;
 * les produits du calendrier désignent des produits endoflife.date (échéances de sortie et de fin de support).
 *
 * @param technologies      technologies, au sens du filtre {@code TECHNOLOGY} d'un abonnement
 * @param paquets           paquets, en PURL sans version, au sens du filtre {@code PACKAGE}
 * @param sources           identifiants de sources de signaux, au sens du filtre {@code SOURCE}
 * @param produitsCalendrier identifiants de produits endoflife.date
 */
public record CriteresSujet(List<String> technologies, List<String> paquets, List<String> sources,
        List<String> produitsCalendrier) {

    public CriteresSujet {
        technologies = LectureCatalogue.copie(technologies);
        paquets = LectureCatalogue.copie(paquets);
        sources = LectureCatalogue.copie(sources);
        produitsCalendrier = LectureCatalogue.copie(produitsCalendrier);
    }
}
