-- Index des clés étrangères qui référencent une table purgée (changement OpenSpec fiabiliser-purges-conservation ;
-- EXP-17-S8, AUD-PER-39 ; ADR-0032, ADR-0041). Conception : design.md, D1 et « Persistance et intégrité ».
--
-- À la suppression d'une ligne référencée, PostgreSQL vérifie chaque clé étrangère qui la vise par une recherche dans la
-- table qui porte la clé. Sans index mené par les colonnes de la clé, chaque ligne purgée parcourt cette table en
-- entier. IndexClesEtrangeresPurgeesTest tient la liste : toute clé vers une table de journal, d'échec ou d'historique
-- a un index dont les premières colonnes sont celles de la clé.
--   - signal.signal_current_version_fk (current_version_id → signal_version), vérifiée par la règle versions-avis ;
--   - actualite_impact.actualite_impact_actualite_fk ((actualite_id, workspace_id) → actualite), vérifiée par la règle
--     actualites (ON DELETE CASCADE).
--
-- Sans CONCURRENTLY : Flyway applique la migration dans une transaction ; chaque table est verrouillée en écriture le
-- temps de construire son index. Aucune donnée, aucun droit ni aucune politique RLS ne change. Retour arrière :
-- DROP INDEX signal_version_courante, actualite_impact_actualite (arc42 §8.7).
CREATE INDEX signal_version_courante ON signal (current_version_id);

CREATE INDEX actualite_impact_actualite ON actualite_impact (actualite_id, workspace_id);
