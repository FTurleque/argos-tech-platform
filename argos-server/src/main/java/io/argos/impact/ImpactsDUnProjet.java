package io.argos.impact;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import io.argos.commun.ContexteBase;
import io.argos.commun.Jdbc;

/**
 * Lectures bornées des impacts actifs (ouverts et confirmés) d'un projet (PERF-05) : la base agrège ou limite, le
 * serveur ne reçoit que les lignes restituées. Chaque lecture est faite sous la RLS avec le compte de l'appelant et
 * limitée aux espaces donnés (COR-08, ADR-0016) : un projet hors de ces espaces ne rend rien.
 */
@ApplicationScoped
public class ImpactsDUnProjet {

    private static final String DECOMPTE_PAR_NIVEAU = """
            SELECT i.level, count(*) FROM project_impact i
            WHERE i.project_id = ? AND i.workspace_id = ANY (?) AND i.state IN ('OUVERT', 'CONFIRME')
            GROUP BY i.level
            """;

    private static final String RECENTS = ImpactQueries.SELECT + """
            WHERE i.project_id = ? AND i.workspace_id = ANY (?) AND i.state IN ('OUVERT', 'CONFIRME')
            ORDER BY i.updated_at DESC, i.id LIMIT ?
            """;

    private static final String SIGNAUX_IMPACTANT = """
            SELECT s.id FROM signal_public s
            WHERE EXISTS (SELECT 1 FROM project_impact i WHERE i.signal_id = s.id AND i.project_id = ?
                            AND i.workspace_id = ANY (?) AND i.state IN ('OUVERT', 'CONFIRME'))
            ORDER BY s.modified_at DESC, s.id LIMIT ?
            """;

    @Inject
    ContexteBase contexteBase;

    /** Nombre d'impacts actifs du projet par niveau de confiance, les niveaux absents omis, triés par nom. */
    public Map<String, Long> decompteParNiveau(UUID projectId, UUID accountId, Set<UUID> espaces) {
        Map<String, Long> decompte = new TreeMap<>();
        contexteBase.executer(ContexteBase.Contexte.duCompte(accountId), connexion -> Jdbc.lister(connexion,
                DECOMPTE_PAR_NIVEAU,
                Jdbc.parametres(projectId, uuids(espaces)),
                resultat -> Map.entry(ImpactQueries.niveau(resultat.getString(1)).name(), resultat.getLong(2))))
                .forEach(ligne -> decompte.put(ligne.getKey(), ligne.getValue()));
        return decompte;
    }

    /**
     * Les {@code nombreMax} impacts actifs du projet les plus récemment mis à jour, par date de mise à jour décroissante
     * puis identifiant, comme {@link ImpactQueries#pourEspaces} (décision du porteur du projet, 2026-11-29).
     */
    public List<ImpactQueries.ImpactView> recents(UUID projectId, UUID accountId, Set<UUID> espaces, int nombreMax) {
        return contexteBase.executer(ContexteBase.Contexte.duCompte(accountId), connexion -> Jdbc.lister(connexion,
                RECENTS,
                Jdbc.parametres(projectId, uuids(espaces), nombreMax), ImpactQueries::view));
    }

    /**
     * Au plus {@code nombreMax} signaux qui impactent activement le projet, les plus récemment modifiés d'abord puis par
     * identifiant.
     */
    public List<UUID> signauxImpactant(UUID projectId, UUID accountId, Set<UUID> espaces, int nombreMax) {
        return contexteBase.executer(ContexteBase.Contexte.duCompte(accountId), connexion -> Jdbc.lister(connexion,
                SIGNAUX_IMPACTANT,
                Jdbc.parametres(projectId, uuids(espaces), nombreMax),
                resultat -> resultat.getObject(1, UUID.class)));
    }

    private static Jdbc.Tableau uuids(Set<UUID> ids) {
        return new Jdbc.Tableau("uuid", ids);
    }
}
