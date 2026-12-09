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

    /**
     * Avis impactant, date par laquelle la veille le trie (publication, à défaut modification) et rang de sa gravité
     * (0 à 4, 0 si elle est absente ou non graduée).
     */
    public record Avis(UUID signalId, Instant date, int gravite) {
    }

    /** Ordre dans lequel les avis impactants sont lus : du plus récent, ou du plus grave. */
    public enum Tri {
        DATE("date_avis DESC, avis.id"),
        GRAVITE("avis.gravite_rang DESC, date_avis DESC, avis.id");

        private final String clause;

        Tri(String clause) {
            this.clause = clause;
        }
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

    private static final String PREMIERS = IMPACTANTS + """
            SELECT avis.id, coalesce(avis.published_at, avis.modified_at) AS date_avis, avis.gravite_rang
            FROM signal_public avis
            WHERE avis.id IN (SELECT signal_id FROM impactant)
            ORDER BY %s LIMIT ?
            """;

    static final String PREMIERS_PAR_DATE = PREMIERS.formatted(Tri.DATE.clause);

    static final String PREMIERS_PAR_GRAVITE = PREMIERS.formatted(Tri.GRAVITE.clause);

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
     * Les {@code nombre} premiers avis impactants dans l'ordre demandé : par date décroissante, ou par gravité décroissante
     * puis date décroissante ; l'identifiant départage toujours.
     */
    public List<Avis> premiers(UUID accountId, Set<UUID> espaces, long nombre, Tri tri) {
        String requete = tri == Tri.GRAVITE ? PREMIERS_PAR_GRAVITE : PREMIERS_PAR_DATE;
        return contexteBase.executer(ContexteBase.Contexte.duCompte(accountId), connexion -> Jdbc.lister(connexion, requete,
                Jdbc.parametres(new Jdbc.Tableau("uuid", espaces), nombre),
                resultat -> new Avis(resultat.getObject(1, UUID.class), Conversions.instant(resultat, 2),
                        resultat.getInt(3))));
    }

    /** Décomptes des avis impactants distincts, lus en une requête. */
    public Nombres compter(UUID accountId, Set<UUID> espaces, Collection<UUID> exclus) {
        return contexteBase.executer(ContexteBase.Contexte.duCompte(accountId), connexion -> Jdbc.unique(connexion,
                NOMBRES, Jdbc.parametres(new Jdbc.Tableau("uuid", espaces), new Jdbc.Tableau("uuid", exclus)),
                resultat -> new Nombres(resultat.getLong(1), resultat.getLong(2))).orElse(new Nombres(0, 0)));
    }
}
