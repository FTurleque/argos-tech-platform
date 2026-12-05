package io.argos.impact;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import io.argos.commun.ContexteBase;
import io.argos.commun.Conversions;
import io.argos.commun.Jdbc;

/**
 * Avis qui impactent activement (impacts ouverts ou confirmés) un projet des espaces donnés, lus par préfixe trié et
 * comptés par la base pour « Ma veille » (PRF-10) : la mémoire suit la page demandée et le coût le nombre d'avis
 * impactants, jamais le nombre d'impacts. Les lectures sont faites sous la RLS avec le compte de l'appelant (COR-08,
 * ADR-0016).
 */
@ApplicationScoped
public class AvisImpactants {

    /** Avis impactant et date par laquelle la veille le trie : publication, à défaut modification. */
    public record Avis(UUID signalId, Instant date) {
    }

    /**
     * Couples (espace, avis) portés par au moins un impact actif lisible, lus par sauts dans l'ordre de l'index partiel
     * {@code project_impact_actifs_avis} (migration V34) : chaque pas lit le premier impact de l'avis suivant. La politique
     * {@code project_impact_lecture} est ainsi évaluée une fois par couple et non pour chaque impact, dont le nombre croît
     * avec celui des projets. Le prédicat d'état reprend celui de l'index, littéral, pour que le planificateur l'emploie.
     */
    private static final String IMPACTANTS = """
            WITH RECURSIVE impactant(espace_id, signal_id) AS (
                SELECT espace.id, premier.signal_id FROM unnest(?::uuid[]) espace(id)
                CROSS JOIN LATERAL (SELECT impact.signal_id FROM project_impact impact
                                    WHERE impact.workspace_id = espace.id AND impact.state IN ('OUVERT', 'CONFIRME')
                                    ORDER BY impact.signal_id LIMIT 1) premier
                UNION ALL
                SELECT precedent.espace_id, suivant.signal_id FROM impactant precedent
                CROSS JOIN LATERAL (SELECT impact.signal_id FROM project_impact impact
                                    WHERE impact.workspace_id = precedent.espace_id AND impact.state IN ('OUVERT', 'CONFIRME')
                                      AND impact.signal_id > precedent.signal_id
                                    ORDER BY impact.signal_id LIMIT 1) suivant
            )
            """;

    static final String PREMIERS = IMPACTANTS + """
            SELECT avis.id, coalesce(avis.published_at, avis.modified_at) AS date_avis FROM signal_public avis
            WHERE avis.id IN (SELECT signal_id FROM impactant)
            ORDER BY date_avis DESC, avis.id LIMIT ?
            """;

    static final String NOMBRES = IMPACTANTS + """
            SELECT count(*), count(*) FILTER (WHERE signal_id <> ALL (?))
            FROM (SELECT DISTINCT signal_id FROM impactant) distincts
            """;

    /** Nombres d'avis impactants distincts : tous, et ceux qui ne figurent pas parmi les exclus. */
    public record Nombres(long tous, long horsExclus) {
    }

    @Inject
    ContexteBase contexteBase;

    /**
     * Les {@code nombre} premiers avis impactants, par date décroissante puis identifiant (l'ordre des identifiants en
     * base est celui de leur forme textuelle).
     */
    public List<Avis> premiers(UUID accountId, Set<UUID> espaces, long nombre) {
        return contexteBase.executer(ContexteBase.Contexte.duCompte(accountId), connexion -> Jdbc.lister(connexion, PREMIERS,
                Jdbc.parametres(new Jdbc.Tableau("uuid", espaces), nombre),
                resultat -> new Avis(resultat.getObject(1, UUID.class), Conversions.instant(resultat, 2))));
    }

    /** Décomptes des avis impactants distincts, lus en une requête. */
    public Nombres compter(UUID accountId, Set<UUID> espaces, Collection<UUID> exclus) {
        return contexteBase.executer(ContexteBase.Contexte.duCompte(accountId), connexion -> Jdbc.unique(connexion,
                NOMBRES, Jdbc.parametres(new Jdbc.Tableau("uuid", espaces), new Jdbc.Tableau("uuid", exclus)),
                resultat -> new Nombres(resultat.getLong(1), resultat.getLong(2))).orElse(new Nombres(0, 0)));
    }
}
