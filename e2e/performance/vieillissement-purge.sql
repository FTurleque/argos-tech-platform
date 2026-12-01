-- Vieillissement du jeu volumineux de la campagne de performance, pour mesurer la première purge de conservation :
-- les impacts résolus de l'espace volumineux sont résolus par le système il y a 400 jours ; chaque avis du jeu porte
-- cinq versions de plus, collectées il y a 400 jours, dont la plus haute devient la version courante.
BEGIN;
SET CONSTRAINTS ALL DEFERRED;

CREATE TEMP TABLE vieillissement_constantes ON COMMIT DROP AS
SELECT interval '400 days' AS age, md5('perf-espace-volumineux')::uuid AS espace_volumineux,
       'RESOLU'::text AS etat_resolu, 'PERF-2099-%'::text AS avis_du_jeu;

UPDATE project_impact SET updated_at = now() - k.age
FROM vieillissement_constantes k
WHERE state = k.etat_resolu AND workspace_id = k.espace_volumineux;

INSERT INTO project_impact_transition (id, impact_id, workspace_id, from_state, to_state, actor_account_id, actor_system,
                                       occurred_at)
SELECT gen_random_uuid(), i.id, i.workspace_id, 'OUVERT', k.etat_resolu, NULL, true, now() - k.age
FROM project_impact i, vieillissement_constantes k
WHERE i.state = k.etat_resolu AND i.workspace_id = k.espace_volumineux;

INSERT INTO signal_version (id, signal_id, version_no, content_hash, source_modified_at, collected_at, raw_content)
SELECT gen_random_uuid(), s.id, n, md5(s.id::text || n) || md5(n || s.id::text), now() - k.age, now() - k.age, '{}'
FROM signal s, vieillissement_constantes k, generate_series(2, 6) n
WHERE s.external_id LIKE k.avis_du_jeu;

UPDATE signal s SET current_version_id = v.id
FROM signal_version v, vieillissement_constantes k
WHERE v.signal_id = s.id AND v.version_no = 6 AND s.external_id LIKE k.avis_du_jeu;

COMMIT;
ANALYZE;
