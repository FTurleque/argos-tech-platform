-- Vieillissement du jeu volumineux de la campagne de performance, pour mesurer la première purge de conservation :
-- les impacts résolus de l'espace volumineux sont résolus par le système il y a 400 jours ; chaque avis du jeu porte
-- cinq versions de plus, collectées il y a 400 jours, dont la plus haute devient la version courante.
BEGIN;
SET CONSTRAINTS ALL DEFERRED;

CREATE TEMP TABLE vieillissement_constantes ON COMMIT DROP AS
SELECT interval '400 days' AS age, md5('perf-espace-volumineux')::uuid AS espace_volumineux,
       'RESOLU'::text AS etat_resolu, 'PERF-2099-%'::text AS avis_du_jeu;

UPDATE project_impact SET updated_at = now() - constantes.age
FROM vieillissement_constantes constantes
WHERE state = constantes.etat_resolu AND workspace_id = constantes.espace_volumineux;

INSERT INTO project_impact_transition (id, impact_id, workspace_id, from_state, to_state, actor_account_id, actor_system,
                                       occurred_at)
SELECT gen_random_uuid(), impact.id, impact.workspace_id, 'OUVERT', constantes.etat_resolu, NULL, true,
       now() - constantes.age
FROM project_impact impact, vieillissement_constantes constantes
WHERE impact.state = constantes.etat_resolu AND impact.workspace_id = constantes.espace_volumineux;

INSERT INTO signal_version (id, signal_id, version_no, content_hash, source_modified_at, collected_at, raw_content)
SELECT gen_random_uuid(), avis.id, numero, md5(avis.id::text || numero) || md5(numero || avis.id::text),
       now() - constantes.age, now() - constantes.age, '{}'
FROM signal avis, vieillissement_constantes constantes, generate_series(2, 6) numero
WHERE avis.external_id LIKE constantes.avis_du_jeu;

UPDATE signal avis SET current_version_id = version_avis.id
FROM signal_version version_avis, vieillissement_constantes constantes
WHERE version_avis.signal_id = avis.id AND version_avis.version_no = 6 AND avis.external_id LIKE constantes.avis_du_jeu;

COMMIT;
ANALYZE;
