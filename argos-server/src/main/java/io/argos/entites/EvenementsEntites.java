package io.argos.entites;

import java.sql.ResultSet;
import java.sql.SQLException;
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

    /**
     * Articles rattachés aux entités données puis articles des médias suivis, du plus récent au plus ancien. Chaque branche
     * est triée et bornée avant l'union : les articles d'un média se lisent par l'index {@code (media, collecte_le)}, les
     * rattachements d'une entité par {@code (entite, rattache_le)}. Un rattachement signalé hors sujet par l'exploitant
     * n'est pas restitué ; ses autres rattachements le sont (décision provisoire Q-6). Paramètres : entités, borne,
     * médias, borne, borne.
     */
    static final String SQL_ARTICLES = """
            SELECT t.id, t.entite, t.nom, t.indices, t.instant, m.titre, m.extrait, m.lien, m.rapporte_par
            FROM (
                (SELECT a.element_id AS id, a.entite, n.nom, a.indices, a.rattache_le AS instant
                 FROM entite_article a JOIN entite n ON n.identifiant = a.entite
                 WHERE a.entite = ANY (?)
                   AND NOT EXISTS (SELECT 1 FROM entite_signalement s WHERE s.element_id = a.element_id AND s.entite = a.entite)
                 ORDER BY a.rattache_le DESC, a.element_id, a.entite LIMIT ?)
              UNION ALL
                (SELECT d.id, 'media:' || d.media, n.nom, ARRAY[]::text[], d.collecte_le
                 FROM media_article d JOIN entite n ON n.identifiant = 'media:' || d.media
                 WHERE d.media = ANY (?)
                 ORDER BY d.collecte_le DESC, d.id LIMIT ?)
            ) t LEFT JOIN media_article m ON m.id = t.id
            ORDER BY t.instant DESC, t.id, t.entite LIMIT ?
            """;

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
            elements.addAll(articles(entites, textes));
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
                ligne.getObject(5, LocalDate.class), ligne.getString(6), List.of(), Conversions.instant(ligne, 7), null));
    }

    /**
     * Articles rattachés aux entités données, et articles collectés des médias qui en font partie : un média suivi
     * restitue tous ses articles, sans indice, son nom étant le motif.
     */
    private List<ElementEntite> articles(Collection<IdentifiantEntite> entites, Jdbc.Tableau textes) {
        Jdbc.Tableau medias = new Jdbc.Tableau("text", entites.stream()
                .filter(entite -> entite.source() == SourceEntite.MEDIA).map(IdentifiantEntite::valeur).toList());
        return jdbc.lister(SQL_ARTICLES, Jdbc.parametres(textes, LIMITE, medias, LIMITE, LIMITE),
                ligne -> new ElementEntite(ElementEntite.Type.ARTICLE, ligne.getObject(1, UUID.class),
                        identifiant(ligne.getString(2)), ligne.getString(3), null, null, null,
                        List.of((String[]) ligne.getArray(4).getArray()), Conversions.instant(ligne, 5), contenu(ligne)));
    }

    private static ElementEntite.ContenuArticle contenu(ResultSet ligne) throws SQLException {
        String titre = ligne.getString(6);
        return titre == null ? null
                : new ElementEntite.ContenuArticle(titre, ligne.getString(7), ligne.getString(8), ligne.getString(9));
    }

    private static IdentifiantEntite identifiant(String texte) {
        return IdentifiantEntite.analyser(texte)
                .orElseThrow(() -> new IllegalStateException("identifiant d'entité illisible en base : " + texte));
    }
}
