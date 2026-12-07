-- Jeu de données des parcours « radar paginé » (AUD-TST-36 ; PERF-04-S5, PERF-06-S2) : projet « Radar E2E »,
-- 51 dettes de version et 51 suggestions de l'IA en attente, soit une page de 50 puis une page d'un élément
-- (taille de page par défaut, ADR-0040). Écrit sous l'utilisateur de connexion, hors RLS, comme l'actualisation du radar
-- et la production des suggestions. Idempotent : identifiants fixes.
-- Variable : espace (identifiant de l'espace « Espace E2E radar » d'alice, créé par l'API).
-- Aucun signal, impact ni standard : le projet n'apparaît dans aucune recherche ni veille des autres parcours.
BEGIN;
SET CONSTRAINTS ALL DEFERRED;

INSERT INTO project (id, workspace_id, name) VALUES
  ('0e2e0000-0000-4000-8000-000000000201', :'espace', 'Radar E2E')
ON CONFLICT DO NOTHING;

INSERT INTO inventory (project_id, origin, source_date, spec_version, source_ref, import_id, imported_at)
VALUES ('0e2e0000-0000-4000-8000-000000000201', 'SBOM', now(), '1.6', 'e2e', '0e2e0000-0000-4000-8000-0000000002f1', now())
ON CONFLICT DO NOTHING;

-- 51 composants en fin de support : lib-01 à lib-51.
INSERT INTO component (id, project_id, package_key, purl, version, import_id)
SELECT format('0e2e0000-0000-4000-8000-0000000003%s', lpad(n::text, 2, '0'))::uuid,
       '0e2e0000-0000-4000-8000-000000000201',
       format('pkg:maven/org.e2e.radar/lib-%s', lpad(n::text, 2, '0')),
       format('pkg:maven/org.e2e.radar/lib-%s@1.0', lpad(n::text, 2, '0')),
       '1.0',
       '0e2e0000-0000-4000-8000-0000000002f1'
FROM generate_series(1, 51) AS n
ON CONFLICT DO NOTHING;

-- Une dette par composant ; fins de support échelonnées d'un jour, donc ordre stable.
INSERT INTO dette_version (id, project_id, workspace_id, component_id, cle, version, cycle, fin_support_le, source, cree_le)
SELECT format('0e2e0000-0000-4000-8000-0000000004%s', lpad(n::text, 2, '0'))::uuid,
       '0e2e0000-0000-4000-8000-000000000201',
       :'espace',
       format('0e2e0000-0000-4000-8000-0000000003%s', lpad(n::text, 2, '0'))::uuid,
       format('pkg:maven/org.e2e.radar/lib-%s', lpad(n::text, 2, '0')),
       '1.0', '1', date '2025-01-01' + n, 'endoflife', now()
FROM generate_series(1, 51) AS n
ON CONFLICT DO NOTHING;

-- Une suggestion en attente par technologie, de la plus récente (1) à la plus ancienne (51).
INSERT INTO standard_suggestion (id, espace_id, cle, statut, version_recommandee, justification, origine, etat, cree_le)
SELECT format('0e2e0000-0000-4000-8000-0000000005%s', lpad(n::text, 2, '0'))::uuid,
       :'espace',
       format('pkg:maven/org.e2e.radar/suggestion-%s', lpad(n::text, 2, '0')),
       'TRIAL', '2.0', format('Suggestion E2E %s : montée de version proposée.', lpad(n::text, 2, '0')),
       'IA', 'EN_ATTENTE', now() - n * interval '1 minute'
FROM generate_series(1, 51) AS n
ON CONFLICT DO NOTHING;

COMMIT;
