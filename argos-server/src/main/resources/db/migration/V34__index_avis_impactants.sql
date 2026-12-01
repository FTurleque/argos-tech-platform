-- Index des avis impactants de « Ma veille » (changement OpenSpec paginer-listes-restantes ; PRF-07, PRF-10, COR-13 ;
-- ADR-0032). Conception : design.md, D5 et « Persistance et intégrité ».
--
-- Les lectures des avis qui impactent activement un projet des espaces (impact.AvisImpactants) parcourent cet index par
-- sauts : un impact lu par couple (espace, avis), puis le premier de l'avis suivant. La politique project_impact_lecture
-- (argos_espace_lisible, fonction SECURITY DEFINER non intégrable) est évaluée sur ces seules lignes, jamais sur chaque
-- impact actif de l'espace. Le prédicat partiel écarte les impacts résolus ou écartés, qui s'accumulent.
--
-- Aucune donnée, aucun droit ni aucune politique RLS ne change. Retour arrière : DROP INDEX
-- project_impact_actifs_avis (arc42 §8.7).
CREATE INDEX project_impact_actifs_avis ON project_impact (workspace_id, signal_id)
    WHERE state IN ('OUVERT', 'CONFIRME');
