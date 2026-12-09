package io.argos.entites;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import io.argos.commun.Jdbc;

/**
 * Liens observés entre entités (table {@code entite_lien}) : les œuvres d'une collection ou d'une société, les œuvres
 * créditées à une personne avec leur fonction (ENT-07). Les liens se lisent sous le rôle technique : ils ne portent aucune
 * donnée de compte.
 */
@ApplicationScoped
class LiensEntites {

    /** Nombre maximal de liens lus par appel : borne le dépliage d'un suivi. */
    static final int LIMITE = 1000;

    /** Entités liées aux parents, pour les fonctions données. Paramètres : parents, fonctions, borne. */
    static final String SQL_ENFANTS = """
            SELECT DISTINCT enfant FROM entite_lien WHERE parent = ANY (?) AND fonction = ANY (?)
            ORDER BY enfant LIMIT ?
            """;

    @Inject
    Jdbc jdbc;

    /**
     * Entités liées aux parents donnés, pour l'une des fonctions données ({@code ""} pour un lien sans fonction), triées
     * par identifiant.
     */
    List<IdentifiantEntite> enfants(Collection<IdentifiantEntite> parents, Collection<String> fonctions) {
        if (parents.isEmpty() || fonctions.isEmpty()) {
            return List.of();
        }
        return jdbc.lister(SQL_ENFANTS, Jdbc.parametres(new Jdbc.Tableau("text", parents.stream().map(IdentifiantEntite::texte).toList()),
                new Jdbc.Tableau("text", List.copyOf(fonctions)), LIMITE),
                ligne -> identifiant(ligne.getString(1)));
    }

    private static IdentifiantEntite identifiant(String texte) {
        return IdentifiantEntite.analyser(texte)
                .orElseThrow(() -> new IllegalStateException("identifiant d'entité illisible en base : " + texte));
    }

    /**
     * Titres des entités liées à chacun des parents, en une requête : sans doublon, triés, au plus {@value #LIMITE} par
     * parent. Un parent sans lien est absent du résultat.
     */
    Map<IdentifiantEntite, List<String>> titresPar(Collection<IdentifiantEntite> parents) {
        Map<IdentifiantEntite, Set<String>> titres = new LinkedHashMap<>();
        if (parents.isEmpty()) {
            return Map.of();
        }
        jdbc.lister("""
                SELECT l.parent, n.nom FROM entite_lien l JOIN entite n ON n.identifiant = l.enfant
                WHERE l.parent = ANY (?) GROUP BY l.parent, n.nom ORDER BY l.parent, n.nom
                """, Jdbc.parametres(new Jdbc.Tableau("text", parents.stream().map(IdentifiantEntite::texte).distinct().toList())),
                ligne -> {
                    Set<String> ceux = titres.computeIfAbsent(identifiant(ligne.getString(1)), parent -> new LinkedHashSet<>());
                    if (ceux.size() < LIMITE) {
                        ceux.add(ligne.getString(2));
                    }
                    return ligne.getString(2);
                });
        Map<IdentifiantEntite, List<String>> listes = new LinkedHashMap<>();
        titres.forEach((parent, noms) -> listes.put(parent, List.copyOf(noms)));
        return listes;
    }

    /** Titres des entités liées au parent, sans doublon, triés : les œuvres qui servent d'indices de rattachement. */
    List<String> titres(IdentifiantEntite parent) {
        return titresPar(List.of(parent)).getOrDefault(parent, List.of());
    }
}
