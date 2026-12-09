package io.argos.entites;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import io.argos.commun.Conversions;
import io.argos.commun.Jdbc;

/**
 * Lecture des événements et des articles rattachés à des entités, selon les options d'un suivi (ABO-11, ENT-05). Les
 * entités lui sont données : le module ne lit aucun abonnement. Une sortie retirée de la source (DC-4) n'est pas lue.
 *
 * <p>Les tables d'entités ne portent aucune donnée de compte : elles se lisent sous le rôle technique.
 */
@ApplicationScoped
public class EvenementsEntites {

    /** Nombre maximal d'éléments lus de chaque nature par appel. */
    static final int LIMITE = 100;

    @Inject
    Jdbc jdbc;

    /**
     * Événements du territoire (type {@link FamilleEvenement#SORTIES}), par date puis identifiant, puis articles rattachés
     * (type {@link FamilleEvenement#ACTUALITES}), le plus récemment rattaché d'abord, des entités données. Au plus
     * {@value #LIMITE} éléments de chaque nature.
     */
    public List<ElementEntite> lire(Collection<IdentifiantEntite> entites, OptionsSuivi options) {
        List<ElementEntite> elements = new ArrayList<>();
        if (entites.isEmpty()) {
            return elements;
        }
        Jdbc.Tableau textes = new Jdbc.Tableau("text", entites.stream().map(IdentifiantEntite::texte).toList());
        if (options.familles().contains(FamilleEvenement.SORTIES)) {
            elements.addAll(sorties(textes, options.territoire()));
        }
        if (options.familles().contains(FamilleEvenement.ACTUALITES)) {
            elements.addAll(articles(textes));
        }
        return elements;
    }

    private List<ElementEntite> sorties(Jdbc.Tableau entites, String territoire) {
        return jdbc.lister("""
                SELECT e.id, e.entite, n.nom, e.pays, e.date_sortie, e.statut, e.observe_le
                FROM entite_evenement e JOIN entite n ON n.identifiant = e.entite
                WHERE e.entite = ANY (?) AND e.pays = ? AND e.statut <> 'RETIRE'
                ORDER BY e.date_sortie, e.id LIMIT ?
                """, Jdbc.parametres(entites, territoire, LIMITE), ligne -> new ElementEntite(ElementEntite.Type.EVENEMENT,
                ligne.getObject(1, UUID.class), identifiant(ligne.getString(2)), ligne.getString(3), ligne.getString(4),
                ligne.getObject(5, LocalDate.class), ligne.getString(6), List.of(), Conversions.instant(ligne, 7)));
    }

    private List<ElementEntite> articles(Jdbc.Tableau entites) {
        return jdbc.lister("""
                SELECT a.element_id, a.entite, n.nom, a.indices, a.rattache_le
                FROM entite_article a JOIN entite n ON n.identifiant = a.entite
                WHERE a.entite = ANY (?)
                ORDER BY a.rattache_le DESC, a.element_id, a.entite LIMIT ?
                """, Jdbc.parametres(entites, LIMITE), ligne -> new ElementEntite(ElementEntite.Type.ARTICLE,
                ligne.getObject(1, UUID.class), identifiant(ligne.getString(2)), ligne.getString(3), null, null, null,
                List.of((String[]) ligne.getArray(4).getArray()), Conversions.instant(ligne, 5)));
    }

    private static IdentifiantEntite identifiant(String texte) {
        return IdentifiantEntite.analyser(texte)
                .orElseThrow(() -> new IllegalStateException("identifiant d'entité illisible en base : " + texte));
    }
}
