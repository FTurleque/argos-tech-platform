package io.argos.entites;

import java.time.Clock;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Any;
import jakarta.enterprise.inject.Instance;
import jakarta.inject.Inject;

import org.jboss.logging.Logger;

import io.argos.catalog.TexteComparable;
import io.argos.commun.Conversions;
import io.argos.commun.Jdbc;

/**
 * Rattachement d'un article collecté aux entités suivies (ENT-09, ADR-0045) : l'article se rattache à une entité quand son
 * titre ou son extrait cite au moins {@value IndicesRattachement#INDICES_MINIMUM} indices ({@link IndicesRattachement}) ;
 * les indices retenus sont gardés comme motif. Un nom seul ne suffit pas.
 *
 * <p>Les candidats sont les entités qui ont une copie locale, hors médias dont les articles relèvent d'un dépliage
 * propre. Le rattachement est idempotent : un article ne se rattache qu'une fois à une entité, et un rattachement déjà
 * écrit n'est pas modifié.
 */
@ApplicationScoped
class RattachementArticles {

    /** Entités candidates lues au plus, bornant la comparaison faite pour chaque article d'un passage. */
    static final int CANDIDATS_MAX = 10_000;

    private static final Logger LOG = Logger.getLogger(RattachementArticles.class);

    @Inject
    Jdbc jdbc;

    @Inject
    Clock horloge;

    @Inject
    @Any
    Instance<ReferentielOeuvres> referentiels;

    /** Entités candidates avec leurs œuvres, lues une fois pour tout un passage de collecte. */
    List<IndicesRattachement.CandidatEntite> candidats() {
        List<IndicesRattachement.CandidatEntite> lues = jdbc.lister("""
                SELECT identifiant, nom, alias FROM entite
                WHERE source <> 'media'
                ORDER BY identifiant = ANY (ARRAY(SELECT * FROM argos_entites_a_collecter())) DESC, identifiant LIMIT ?
                """, Jdbc.parametres(CANDIDATS_MAX), ligne -> {
                    String texte = ligne.getString(1);
                    IdentifiantEntite identifiant = IdentifiantEntite.analyser(texte).orElseThrow(
                            () -> new IllegalStateException("identifiant d'entité illisible en base : " + texte));
                    return new IndicesRattachement.CandidatEntite(identifiant, ligne.getString(2),
                            List.of((String[]) ligne.getArray(3).getArray()), List.of());
                });
        if (lues.size() >= CANDIDATS_MAX) {
            LOG.warnf("rattachement des articles : %d entités candidates au plus, les entités suivies d'abord, "
                    + "les suivantes ne sont pas rattachées", CANDIDATS_MAX);
        }
        Map<IdentifiantEntite, List<String>> oeuvres = oeuvres(lues.stream()
                .map(IndicesRattachement.CandidatEntite::identifiant).toList());
        return lues.stream().map(candidat -> new IndicesRattachement.CandidatEntite(candidat.identifiant(), candidat.nom(),
                candidat.alias(), oeuvres.getOrDefault(candidat.identifiant(), List.of()))).toList();
    }

    /**
     * Rattache l'article à chaque candidat qui compte assez d'indices.
     *
     * @return nombre de rattachements écrits par cet appel
     */
    int rattacher(UUID article, String titre, String extrait, List<IndicesRattachement.CandidatEntite> candidats) {
        String texte = TexteComparable.normaliser(titre + "\n" + extrait);
        int ecrits = 0;
        for (IndicesRattachement.CandidatEntite candidat : candidats) {
            List<String> indices = IndicesRattachement.indicesDansTexteNormalise(candidat, texte);
            if (indices.size() >= IndicesRattachement.INDICES_MINIMUM) {
                ecrits += ecrire(article, candidat.identifiant(), indices);
            }
        }
        return ecrits;
    }

    private int ecrire(UUID article, IdentifiantEntite entite, List<String> indices) {
        return jdbc.modifier("""
                INSERT INTO entite_article (element_id, entite, indices, rattache_le)
                SELECT ?, identifiant, ?, ? FROM entite WHERE identifiant = ?
                ON CONFLICT (element_id, entite) DO NOTHING
                """, Jdbc.parametres(article, new Jdbc.Tableau("text", indices), Conversions.utc(horloge.instant()),
                entite.texte()));
    }

    /** Œuvres de chaque entité : les réponses de toutes les sources branchées s'ajoutent. */
    private Map<IdentifiantEntite, List<String>> oeuvres(Collection<IdentifiantEntite> entites) {
        Map<IdentifiantEntite, List<String>> oeuvres = new HashMap<>();
        referentiels.forEach(referentiel -> referentiel.oeuvresDe(entites).forEach(
                (entite, titres) -> oeuvres.computeIfAbsent(entite, cle -> new ArrayList<>()).addAll(titres)));
        return oeuvres;
    }
}
