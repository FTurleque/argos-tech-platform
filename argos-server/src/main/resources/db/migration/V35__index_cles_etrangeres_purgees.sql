-- Index des clés étrangères qui référencent une table purgée (changement OpenSpec fiabiliser-purges-conservation ;
-- EXP-17-S8, AUD-PER-39 ; ADR-0032, ADR-0041). Conception : design.md, D1 et « Persistance et intégrité ».
--
-- À la suppression d'une ligne référencée, PostgreSQL vérifie chaque clé étrangère qui la vise par une recherche par
-- égalité dans la table qui porte la clé. IndexClesEtrangeresPurgeesTest exige, pour toute clé vers une table de
-- journal, d'échec ou d'historique, un index B-tree dont les premières colonnes sont celles de la clé :
--   - signal.signal_current_version_fk (current_version_id → signal_version), vérifiée à la validation de chaque lot de
--     la règle versions-avis : sans index, chaque version supprimée parcourt signal ;
--   - actualite_impact.actualite_impact_actualite_fk ((actualite_id, workspace_id) → actualite, ON DELETE CASCADE),
--     suivie à chaque actualité purgée par la règle actualites : l'index unique actualite_impact_uk, mené par
--     actualite_id seul, sert déjà la recherche avec un filtre sur workspace_id ; l'index mené par la clé complète tient
--     la règle du test.
--
-- Sans CONCURRENTLY : Flyway applique la migration dans une transaction, qui garde jusqu'à sa fin un verrou bloquant
-- les écritures sur signal et actualite_impact ; les migrations s'appliquent au démarrage, avant que le serveur ne
-- serve. Aucune donnée, aucun droit ni aucune politique RLS ne change. Retour arrière : la version précédente de
-- l'application fonctionne avec ces index ; pour les retirer, DROP INDEX signal_version_courante,
-- actualite_impact_actualite puis suppression de la ligne V35 de flyway_schema_history (arc42 §8.7).
CREATE INDEX signal_version_courante ON signal (current_version_id);

CREATE INDEX actualite_impact_actualite ON actualite_impact (actualite_id, workspace_id);
