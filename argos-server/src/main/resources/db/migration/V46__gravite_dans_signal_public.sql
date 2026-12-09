-- Rang de gravité d'un avis, lu par « Ma veille » pour ranger les avis impactants du plus grave au moins grave
-- (changement OpenSpec enrichir-ma-veille, tâche 3.2 ; PRF-14 ; ADR-0037, ADR-0032).
--
-- La vue signal_public (V33) gagne une colonne en dernière position : gravite_rang, de 1 (LOW) à 4 (CRITICAL), 0 pour une
-- gravité absente ou non graduée (vecteur CVSS brut), comme alerting.Gravite.rang. La vue reste security_invoker : aucune
-- donnée copiée, aucune table ni politique modifiée, les droits de la vue sont conservés. Retour arrière : recréer la vue
-- de V33 (CREATE OR REPLACE ne retire pas de colonne : DROP VIEW puis CREATE VIEW, avec une application qui ne lit pas
-- gravite_rang), arc42 §8.7.
CREATE OR REPLACE VIEW signal_public WITH (security_invoker = true) AS
    SELECT id, source, external_id, title, published_at, modified_at,
           CASE upper(btrim(severity))
               WHEN 'CRITICAL' THEN 4
               WHEN 'HIGH' THEN 3
               WHEN 'MODERATE' THEN 2
               WHEN 'MEDIUM' THEN 2
               WHEN 'LOW' THEN 1
               ELSE 0
           END AS gravite_rang
    FROM signal;
