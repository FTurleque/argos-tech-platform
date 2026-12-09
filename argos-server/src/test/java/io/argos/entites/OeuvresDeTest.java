package io.argos.entites;

import java.util.List;
import java.util.Map;

import jakarta.enterprise.context.ApplicationScoped;

/**
 * Référentiel d'œuvres des tests : quelques œuvres fixes par entité. Il tient lieu du connecteur TMDB (crédits d'une
 * personne, films d'une saga), qui n'existe pas encore.
 */
@ApplicationScoped
public class OeuvresDeTest implements ReferentielOeuvres {

    private static final Map<String, List<String>> OEUVRES = Map.of(
            "tmdb-personne:101", List.of("Alien", "Aliens", "Avatar"),
            "tmdb-personne:202", List.of("Ghostbusters"),
            "tmdb-personne:303", List.of("Captain America"),
            "tmdb-collection:8091", List.of("Aliens", "Alien 3"));

    @Override
    public List<String> oeuvres(IdentifiantEntite entite) {
        return OEUVRES.getOrDefault(entite.texte(), List.of());
    }
}
