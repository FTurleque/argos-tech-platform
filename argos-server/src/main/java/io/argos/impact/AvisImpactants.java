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
 * comptés par la base pour « Ma veille » (PRF-10) : la mémoire suit la page demandée, jamais le nombre d'impacts. Les
 * lectures sont faites sous la RLS avec le compte de l'appelant (COR-08, ADR-0016).
 */
@ApplicationScoped
public class AvisImpactants {

    /** Avis impactant et date par laquelle la veille le trie : publication, à défaut modification. */
    public record Avis(UUID signalId, Instant date) {
    }

    private static final String PREMIERS = """
            SELECT s.id, coalesce(s.published_at, s.modified_at) AS date_avis FROM signal_public s
            WHERE EXISTS (SELECT 1 FROM project_impact i WHERE i.signal_id = s.id AND i.workspace_id = ANY (?)
                            AND i.state IN ('OUVERT', 'CONFIRME'))
            ORDER BY date_avis DESC, s.id LIMIT ?
            """;

    private static final String NOMBRE_HORS_EXCLUS = """
            SELECT count(DISTINCT i.signal_id) FROM project_impact i
            WHERE i.workspace_id = ANY (?) AND i.state IN ('OUVERT', 'CONFIRME') AND i.signal_id <> ALL (?)
            """;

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

    /** Nombre d'avis impactants distincts, ceux de {@code exclus} non comptés. */
    public long compterHors(UUID accountId, Set<UUID> espaces, Collection<UUID> exclus) {
        return contexteBase.executer(ContexteBase.Contexte.duCompte(accountId), connexion -> Jdbc.unique(connexion,
                NOMBRE_HORS_EXCLUS, Jdbc.parametres(new Jdbc.Tableau("uuid", espaces), new Jdbc.Tableau("uuid", exclus)),
                resultat -> resultat.getLong(1)).orElse(0L));
    }
}
