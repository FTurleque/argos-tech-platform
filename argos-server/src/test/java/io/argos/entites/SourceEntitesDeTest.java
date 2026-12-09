package io.argos.entites;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

import jakarta.enterprise.context.ApplicationScoped;

/**
 * Source d'entités des tests : quelques fiches fixes, dont deux homonymes (ENT-01-S1), et le nombre d'appels reçus. Elle
 * tient lieu du connecteur TMDB, qui n'existe pas encore.
 */
@ApplicationScoped
public class SourceEntitesDeTest implements ResolutionEntites {

    private static final Map<String, FicheEntite> FICHES = Map.of(
            "tmdb-personne:101", new FicheEntite("Sigourney Weaver", List.of("Susan Weaver"), Map.of("imdb", "nm0000244")),
            "tmdb-personne:202", new FicheEntite("Sigourney Weaver", List.of(), Map.of()),
            "tmdb-film:348", new FicheEntite("Alien", List.of("Alien, le huitième passager"), Map.of("imdb", "tt0078748")),
            "tmdb-serie:1399", new FicheEntite("Game of Thrones", List.of(), Map.of()),
            "tmdb-collection:8091", new FicheEntite("Alien (saga)", List.of(), Map.of()));

    private final AtomicInteger appels = new AtomicInteger();

    @Override
    public Optional<FicheEntite> resoudre(IdentifiantEntite identifiant) {
        appels.incrementAndGet();
        return Optional.ofNullable(FICHES.get(identifiant.texte()));
    }

    /** Nombre de résolutions demandées depuis le dernier {@link #remettreAZero()}. */
    public int appels() {
        return appels.get();
    }

    public void remettreAZero() {
        appels.set(0);
    }
}
