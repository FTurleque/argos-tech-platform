package io.argos.catalog.standard;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import io.argos.commun.ContexteBase;
import io.argos.commun.ContexteBase.Contexte;
import io.argos.commun.Conversions;
import io.argos.commun.Jdbc;
import io.argos.commun.Page;
import io.argos.commun.Pagination;

/**
 * Listes du référentiel d'un espace qui croissent avec l'usage, lues par pages (ARCH-0059, PERF-06) : historique d'une
 * technologie et suggestions de l'IA. Elles s'exécutent sous le rôle {@code argos_app} avec l'espace courant, comme
 * les autres accès demandés par un compte ({@link ReferentielEspace}) : le total et la page sont lus par la même
 * transaction.
 */
@ApplicationScoped
public class LecturesReferentiel {

    /**
     * Page des suggestions d'un espace, au format des listes paginées, complétée du nombre de suggestions en attente :
     * le tri les place en tête, avant les suggestions décidées.
     */
    public record PageSuggestions(List<ReferentielEspace.Suggestion> items, int page, int size, long total, long enAttente) {

        public PageSuggestions {
            items = List.copyOf(items);
        }
    }

    /** Nombres de suggestions d'un espace : toutes, et celles qui attendent une décision. */
    private record Comptes(long total, long enAttente) {
    }

    private static final String TOTAL_DES_VERSIONS = """
            SELECT count(*)
            FROM standard_historique h JOIN standard_technologie s ON s.id = h.standard_id
            WHERE s.espace_id = ? AND s.cle = ?
            """;

    private static final String PAGE_DES_VERSIONS = """
            SELECT h.statut, h.version_recommandee, h.responsable, h.justification, h.date_revue, h.origine,
                   h.modifie_par, h.modifie_le
            FROM standard_historique h JOIN standard_technologie s ON s.id = h.standard_id
            WHERE s.espace_id = ? AND s.cle = ?
            ORDER BY h.modifie_le DESC, h.id LIMIT ? OFFSET ?
            """;

    private static final String PAGE_DES_SUGGESTIONS = """
            SELECT id, espace_id, cle, statut, version_recommandee, justification, origine, etat, cree_le, decide_le
            FROM standard_suggestion WHERE espace_id = ?
            ORDER BY (etat = 'EN_ATTENTE') DESC, cree_le DESC, id LIMIT ? OFFSET ?
            """;

    /** Suggestion d'un espace par son identifiant, aux colonnes lues par {@link #suggestion}. */
    static final String SUGGESTION_PAR_ID = """
            SELECT id, espace_id, cle, statut, version_recommandee, justification, origine, etat, cree_le, decide_le
            FROM standard_suggestion WHERE id = ? AND espace_id = ?
            """;

    @Inject
    ContexteBase base;

    /** Page de l'historique d'une technologie, du plus récent au plus ancien ; vide si elle est absente. */
    public Page<ReferentielEspace.Version> historique(UUID compteId, UUID espaceId, String cle, Pagination pagination) {
        return base.executer(new Contexte(compteId, null, espaceId), connexion -> {
            long total = Jdbc.unique(connexion, TOTAL_DES_VERSIONS, Jdbc.parametres(espaceId, cle),
                    resultat -> resultat.getLong(1)).orElse(0L);
            List<ReferentielEspace.Version> versions = Jdbc.lister(connexion, PAGE_DES_VERSIONS,
                    Jdbc.parametres(espaceId, cle, pagination.taille(), pagination.decalage()), LecturesReferentiel::version);
            return Page.depuis(versions, pagination, total);
        });
    }

    /** Page des suggestions de l'espace, en attente d'abord puis les plus récentes. */
    public PageSuggestions suggestions(UUID compteId, UUID espaceId, Pagination pagination) {
        return base.executer(new Contexte(compteId, null, espaceId), connexion -> {
            Comptes comptes = compterSuggestions(connexion, espaceId);
            List<ReferentielEspace.Suggestion> suggestions = Jdbc.lister(connexion, PAGE_DES_SUGGESTIONS,
                    Jdbc.parametres(espaceId, pagination.taille(), pagination.decalage()), LecturesReferentiel::suggestion);
            return new PageSuggestions(suggestions, pagination.page(), pagination.taille(), comptes.total(), comptes.enAttente());
        });
    }

    private static Comptes compterSuggestions(Connection connexion, UUID espaceId) {
        return Jdbc.unique(connexion, """
                SELECT count(*), count(*) FILTER (WHERE etat = 'EN_ATTENTE')
                FROM standard_suggestion WHERE espace_id = ?
                """, Jdbc.parametres(espaceId), resultat -> new Comptes(resultat.getLong(1), resultat.getLong(2)))
                .orElseThrow();
    }

    private static ReferentielEspace.Version version(ResultSet resultat) throws SQLException {
        return new ReferentielEspace.Version(ReferentielStandards.Statut.valueOf(resultat.getString(1)), resultat.getString(2),
                resultat.getString(3), resultat.getString(4), resultat.getObject(5, LocalDate.class), resultat.getString(6),
                resultat.getObject(7, UUID.class), Conversions.instant(resultat, 8));
    }

    static ReferentielEspace.Suggestion suggestion(ResultSet resultat) throws SQLException {
        return new ReferentielEspace.Suggestion(resultat.getObject(1, UUID.class), resultat.getObject(2, UUID.class),
                resultat.getString(3), ReferentielStandards.Statut.valueOf(resultat.getString(4)), resultat.getString(5),
                resultat.getString(6), resultat.getString(7), resultat.getString(8), Conversions.instant(resultat, 9),
                Conversions.instant(resultat, 10));
    }
}
