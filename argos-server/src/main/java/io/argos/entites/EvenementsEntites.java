package io.argos.entites;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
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

    /**
     * Sorties du territoire : en salle limitée et en salle d'une œuvre, ou diffusion d'une série ; jamais une sortie
     * numérique, physique ou télévisée d'un film ni une avant-première (ENT-05-S2, S3). Une sortie retirée de la source
     * (DC-4) n'est pas lue. La borne garde d'abord les sorties à venir, de la plus proche à la plus lointaine, puis les sorties
     * passées, de la plus récente à la plus ancienne ; le résultat est rendu par date. Paramètres : entités, territoire,
     * borne.
     */
    static final String SQL_SORTIES = """
            SELECT * FROM (
                SELECT e.id, e.entite, n.nom, e.pays, e.date_sortie, e.statut, e.observe_le
                FROM entite_evenement e JOIN entite n ON n.identifiant = e.entite
                WHERE e.entite = ANY (?) AND e.pays = ? AND e.statut <> 'RETIRE'
                  AND e.type_evenement = 'SORTIE'
                  AND (e.type_sortie IN ('SALLE_LIMITEE', 'SALLE')
                       OR (e.type_sortie = 'TELEVISION' AND e.entite LIKE 'tmdb-serie:%'))
                ORDER BY (e.statut = 'PASSE'),
                         CASE WHEN e.statut = 'PASSE' THEN date '2200-01-01' - e.date_sortie
                              ELSE e.date_sortie - date '1970-01-01' END,
                         e.id LIMIT ?
            ) retenues ORDER BY retenues.date_sortie, retenues.id
            """;

    /**
     * Offres de visionnage du territoire, de la plus récemment repérée à la plus ancienne.
     * Paramètres : entités, territoire, borne.
     */
    static final String SQL_DISPONIBILITES = """
            SELECT d.id, d.entite, n.nom, d.pays, (d.repere_le AT TIME ZONE 'UTC')::date, d.offre, d.vu_le, d.plateforme, d.lien
            FROM entite_disponibilite d JOIN entite n ON n.identifiant = d.entite
            WHERE d.entite = ANY (?) AND d.pays = ?
            ORDER BY d.repere_le DESC, d.id LIMIT ?
            """;

    /**
     * Parutions musicales des entités : nouveaux groupes de parutions et participations des types choisis, nouvelles éditions
     * si les rééditions sont cochées ou si leur format l'est, dans le territoire choisi ou dans le monde ({@code XW}). Une
     * parution enregistrée par la première collecte de son entité n'est pas restituée. La plus récente d'abord. Paramètres :
     * entités, natures, rééditions, formats, territoire, borne.
     */
    static final String SQL_PARUTIONS = """
            SELECT e.id, e.entite, n.nom, e.pays, e.date_sortie, e.statut, e.observe_le, e.type_evenement, e.titre,
                   e.type_sortie, e.format, e.label, e.role, e.precision_date
            FROM entite_evenement e JOIN entite n ON n.identifiant = e.entite
            WHERE e.entite = ANY (?) AND e.restitue AND e.type_evenement = ANY (?)
              AND (e.type_evenement <> 'EDITION' OR ((?::boolean OR e.format = ANY (?)) AND e.pays IN (?, 'XW')))
            ORDER BY e.date_sortie DESC, e.id LIMIT ?
            """;

    @Inject
    Jdbc jdbc;

    /**
     * Sorties du territoire (type {@link FamilleEvenement#SORTIES}) : les sorties en salle limitée et en salle d'une œuvre,
     * la diffusion d'une série, jamais une sortie numérique, physique, télévisée d'un film ou une avant-première (ENT-05-S2,
     * S3), par date puis identifiant, avec les disponibilités du territoire (ENT-06) ; les bandes-annonces (type
     * {@link FamilleEvenement#BANDES_ANNONCES}) ; puis les articles rattachés (type {@link FamilleEvenement#ACTUALITES}), le
     * plus récemment rattaché d'abord, des entités données. Au plus {@value #LIMITE} éléments de chaque nature.
     */
    public List<ElementEntite> lire(Collection<IdentifiantEntite> entites, OptionsSuivi options) {
        List<ElementEntite> elements = new ArrayList<>();
        if (entites.isEmpty()) {
            return elements;
        }
        Jdbc.Tableau textes = new Jdbc.Tableau("text", entites.stream().map(IdentifiantEntite::texte).toList());
        if (options.familles().contains(FamilleEvenement.SORTIES)) {
            elements.addAll(sorties(textes, options.territoire()));
            elements.addAll(disponibilites(textes, options.territoire()));
        }
        if (options.familles().contains(FamilleEvenement.BANDES_ANNONCES)) {
            elements.addAll(bandesAnnonces(textes));
        }
        elements.addAll(parutions(textes, options));
        if (options.familles().contains(FamilleEvenement.ACTUALITES)) {
            elements.addAll(articles(entites, textes));
        }
        return elements;
    }

    /**
     * Parutions musicales des entités selon les options : les nouveaux groupes de parutions ({@link FamilleEvenement#PARUTIONS}),
     * les participations ({@link FamilleEvenement#PARTICIPATIONS}) et les nouvelles éditions d'un groupe connu, avec
     * {@link FamilleEvenement#REEDITIONS} ou dans l'un des formats choisis (ENT-13 à ENT-15).
     */
    private List<ElementEntite> parutions(Jdbc.Tableau entites, OptionsSuivi options) {
        boolean reeditions = options.familles().contains(FamilleEvenement.REEDITIONS);
        List<String> natures = new ArrayList<>();
        if (options.familles().contains(FamilleEvenement.PARUTIONS)) {
            natures.add(ElementEntite.Parution.Nature.PARUTION.name());
        }
        if (options.familles().contains(FamilleEvenement.PARTICIPATIONS)) {
            natures.add(ElementEntite.Parution.Nature.PARTICIPATION.name());
        }
        if (reeditions || !options.formats().isEmpty()) {
            natures.add(ElementEntite.Parution.Nature.EDITION.name());
        }
        if (natures.isEmpty()) {
            return List.of();
        }
        List<String> formats = options.formats().stream().map(Enum::name).toList();
        return jdbc.lister(SQL_PARUTIONS, Jdbc.parametres(entites, new Jdbc.Tableau("text", natures), reeditions,
                new Jdbc.Tableau("text", formats), options.territoire(), LIMITE), EvenementsEntites::parution);
    }

    private static ElementEntite parution(ResultSet ligne) throws SQLException {
        ElementEntite.Parution.Nature nature = ElementEntite.Parution.Nature.valueOf(ligne.getString(8));
        String role = ligne.getString(13);
        return new ElementEntite(ElementEntite.Type.PARUTION, ligne.getObject(1, UUID.class), identifiant(ligne.getString(2)),
                ligne.getString(3), ligne.getString(4), ligne.getObject(5, LocalDate.class), ligne.getString(6), List.of(),
                Conversions.instant(ligne, 7), null, null, new ElementEntite.Parution(nature, ligne.getString(9),
                        ligne.getString(10), ligne.getString(11), ligne.getString(12), role.isEmpty() ? null : role,
                        ligne.getString(14)));
    }

    private List<ElementEntite> sorties(Jdbc.Tableau entites, String territoire) {
        return jdbc.lister(SQL_SORTIES, Jdbc.parametres(entites, territoire, LIMITE), ligne -> new ElementEntite(
                ElementEntite.Type.EVENEMENT, ligne.getObject(1, UUID.class), identifiant(ligne.getString(2)), ligne.getString(3),
                ligne.getString(4), ligne.getObject(5, LocalDate.class), ligne.getString(6), List.of(),
                Conversions.instant(ligne, 7), null, null, null));
    }

    /** Offres de visionnage du territoire, de la plus récemment repérée à la plus ancienne ; jamais de lien profond. */
    private List<ElementEntite> disponibilites(Jdbc.Tableau entites, String territoire) {
        return jdbc.lister(SQL_DISPONIBILITES, Jdbc.parametres(entites, territoire, LIMITE), ligne -> new ElementEntite(
                ElementEntite.Type.DISPONIBILITE, ligne.getObject(1, UUID.class), identifiant(ligne.getString(2)),
                ligne.getString(3), ligne.getString(4), ligne.getObject(5, LocalDate.class), ligne.getString(6), List.of(),
                Conversions.instant(ligne, 7), null, new ElementEntite.Complement(ligne.getString(8), ligne.getString(9)), null));
    }

    /** Bandes-annonces des entités : liens externes, la plus récemment publiée d'abord. */
    private List<ElementEntite> bandesAnnonces(Jdbc.Tableau entites) {
        return jdbc.lister("""
                SELECT v.id, v.entite, n.nom, v.publie_le, v.observe_le, v.nom, v.lien
                FROM entite_video v JOIN entite n ON n.identifiant = v.entite
                WHERE v.entite = ANY (?)
                ORDER BY v.publie_le DESC NULLS LAST, v.id LIMIT ?
                """, Jdbc.parametres(entites, LIMITE), ligne -> new ElementEntite(ElementEntite.Type.BANDE_ANNONCE,
                ligne.getObject(1, UUID.class), identifiant(ligne.getString(2)), ligne.getString(3), null, null, null,
                List.of(), instantOu(ligne, 4, 5), null, new ElementEntite.Complement(ligne.getString(6), ligne.getString(7)),
                null));
    }

    private static Instant instantOu(ResultSet ligne, int principal, int repli) throws SQLException {
        Instant instant = Conversions.instant(ligne, principal);
        return instant == null ? Conversions.instant(ligne, repli) : instant;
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
                        List.of((String[]) ligne.getArray(4).getArray()), Conversions.instant(ligne, 5), contenu(ligne), null, null));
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
