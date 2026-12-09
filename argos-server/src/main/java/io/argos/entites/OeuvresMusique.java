package io.argos.entites;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import io.argos.commun.Jdbc;

/**
 * Œuvres d'un artiste ou d'un label, telles que la collecte planifiée les a observées chez MusicBrainz : les titres de ses
 * groupes de parutions et des groupes auxquels il participe. Ces titres servent d'indices de rattachement d'un article à
 * l'entité (ENT-09) ; une entité qui ne vient pas de MusicBrainz n'en a pas ici.
 *
 * <p>La lecture est locale, sans appel à MusicBrainz : le rattachement la demande pour chaque entité candidate à chaque
 * passage de collecte des médias.
 */
@ApplicationScoped
class OeuvresMusique implements ReferentielOeuvres {

    @Inject
    Jdbc jdbc;

    @Override
    public List<String> oeuvres(IdentifiantEntite entite) {
        return oeuvresDe(List.of(entite)).getOrDefault(entite, List.of());
    }

    /** Titres des œuvres de chaque artiste ou label de la liste, lus en une requête. */
    @Override
    public Map<IdentifiantEntite, List<String>> oeuvresDe(Collection<IdentifiantEntite> entites) {
        List<String> musicales = entites.stream().filter(entite -> entite.source().musicale())
                .map(IdentifiantEntite::texte).toList();
        Map<String, List<String>> lus = new LinkedHashMap<>();
        if (!musicales.isEmpty()) {
            jdbc.lister("""
                    SELECT DISTINCT entite, titre FROM entite_evenement
                    WHERE entite = ANY (?) AND type_evenement IN ('PARUTION', 'PARTICIPATION') AND titre <> ''
                    ORDER BY entite, titre
                    """, Jdbc.parametres(new Jdbc.Tableau("text", musicales)),
                    ligne -> lus.computeIfAbsent(ligne.getString(1), cle -> new java.util.ArrayList<>()).add(ligne.getString(2)));
        }
        Map<IdentifiantEntite, List<String>> oeuvres = new LinkedHashMap<>();
        for (IdentifiantEntite entite : entites) {
            oeuvres.put(entite, lus.getOrDefault(entite.texte(), List.of()));
        }
        return oeuvres;
    }
}
