package io.argos.entites;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import jakarta.enterprise.context.ApplicationScoped;

import io.argos.catalog.TexteComparable;

/**
 * Recherche externe des tests : des candidats fixes, dont deux homonymes (ENT-01-S1), ou une source qui ne répond pas
 * (ENT-02-S2). Elle tient lieu de TMDB dans les tests qui ne simulent pas son API ({@code SourceTmdbTest} la simule).
 */
@ApplicationScoped
public class RechercheExterneDeTest implements RechercheExterne {

    private static final List<CandidatExterne> CANDIDATS = List.of(
            new CandidatExterne(identifiant("tmdb-personne:101"), "Sigourney Weaver", "interprétation — Alien"),
            new CandidatExterne(identifiant("tmdb-personne:202"), "Sigourney Weaver", "interprétation — Une autre œuvre"),
            new CandidatExterne(identifiant("tmdb-film:348"), "Alien", "film de 1979"),
            new CandidatExterne(identifiant("tmdb-serie:1399"), "Game of Thrones", "série de 2011"));

    /** Texte qui rend tous les candidats, pour essayer la pagination ; aucune fiche d'univers ne le contient. */
    public static final String TOUT = "zztout";

    private final AtomicBoolean indisponible = new AtomicBoolean();
    private final AtomicBoolean plantee = new AtomicBoolean();

    private static IdentifiantEntite identifiant(String texte) {
        return IdentifiantEntite.analyser(texte).orElseThrow();
    }

    @Override
    public List<CandidatExterne> chercher(String texte, TypeEntite type) throws RechercheExterneIndisponibleException {
        if (plantee.get()) {
            throw new IllegalStateException("source de test qui échoue de façon imprévue");
        }
        if (indisponible.get()) {
            throw new RechercheExterneIndisponibleException("source de test qui ne répond pas");
        }
        return CANDIDATS.stream().filter(candidat -> type == null || candidat.identifiant().source().type() == type)
                .filter(candidat -> TOUT.equals(texte)
                        || TexteComparable.normaliser(candidat.nom()).contains(TexteComparable.normaliser(texte)))
                .toList();
    }

    /** Fait répondre ou non la source. */
    public void indisponible(boolean valeur) {
        indisponible.set(valeur);
    }

    /** Fait lever à la source une erreur imprévue (réponse illisible, par exemple). */
    public void planter(boolean valeur) {
        plantee.set(valeur);
    }

    public void remettreAZero() {
        indisponible.set(false);
        plantee.set(false);
    }
}
