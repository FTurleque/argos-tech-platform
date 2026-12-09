-- Jeu d'actualités de la campagne de performance (PRF-07, PRF-13, PRF-14) : sources web d'espace rangées par thème et
-- actualités de l'espace d'alice, lues par GET /api/v1/me/actualites (toutes, par thème) et ses totaux par thème.
-- Écrit sous l'utilisateur de connexion, hors RLS, comme donnees-performance.sql. Idempotent : identifiants dérivés des
-- numéros (md5), ON CONFLICT DO NOTHING.
-- Variables : espace (espace d'alice créé par l'API), sources_web, actualites, themes.
-- Les sources se rangent dans `themes` thèmes (« Theme 1 » à « Theme <themes> ») ; une source sur neuf n'a pas de
-- thème. Une actualité sur dix est aussi portée par une seconde source, pour que le regroupement par empreinte travaille.
BEGIN;
SET CONSTRAINTS ALL DEFERRED;

CREATE TEMP TABLE actu_constantes ON COMMIT DROP AS
SELECT :'espace'::uuid AS espace, :sources_web AS sources, :actualites AS actualites,
       (SELECT a.compte_id FROM appartenance a WHERE a.espace_id = :'espace'::uuid AND a.role = 'ADMINISTRATEUR'
        ORDER BY a.depuis LIMIT 1) AS createur,
       'perf-source-web-'::text AS prefixe_source, 'perf-actualite-'::text AS prefixe_actualite, :themes AS themes,
       9 AS une_sur_neuf, 10 AS une_sur_dix, interval '1 minute' AS pas;

INSERT INTO source_web (id, portee, espace_id, type, adresse, libelle, theme, cree_par)
SELECT md5(k.prefixe_source || s)::uuid, 'ESPACE', k.espace, 'FLUX', 'https://perf.example.org/flux-' || s || '.xml',
       'Source performance ' || s, CASE WHEN s % k.une_sur_neuf = 0 THEN NULL ELSE 'Theme ' || (1 + s % k.themes) END, k.createur
FROM actu_constantes k, generate_series(1, k.sources) s
ON CONFLICT DO NOTHING;

INSERT INTO actualite (id, espace_id, empreinte, type, titre, lien, texte, publie_le, recu_le)
SELECT md5(k.prefixe_actualite || n)::uuid, k.espace, md5('empreinte-' || n), 'ARTICLE', 'Actualité de performance ' || n,
       'https://perf.example.org/article-' || n, 'Texte fictif de la campagne de performance.',
       now() - n * k.pas, now() - n * k.pas
FROM actu_constantes k, generate_series(1, k.actualites) n
ON CONFLICT DO NOTHING;

INSERT INTO actualite_source (actualite_id, source_id, lien, recu_le)
SELECT md5(k.prefixe_actualite || n)::uuid, md5(k.prefixe_source || (1 + n % k.sources))::uuid,
       'https://perf.example.org/article-' || n, now() - n * k.pas
FROM actu_constantes k, generate_series(1, k.actualites) n
ON CONFLICT DO NOTHING;

INSERT INTO actualite_source (actualite_id, source_id, lien, recu_le)
SELECT md5(k.prefixe_actualite || n)::uuid, md5(k.prefixe_source || (1 + (n + 1) % k.sources))::uuid,
       'https://perf.example.org/miroir-' || n, now() - n * k.pas
FROM actu_constantes k, generate_series(1, k.actualites) n
WHERE n % k.une_sur_dix = 0
ON CONFLICT DO NOTHING;

COMMIT;
