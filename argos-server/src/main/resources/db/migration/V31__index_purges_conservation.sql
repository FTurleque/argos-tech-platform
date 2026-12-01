-- Index des purges de conservation et de leurs gardes (changement OpenSpec completer-conservation-donnees, tâche 2.1 ;
-- constats AUD-PER-34 et AUD-PER-35). Exigences : EXP-17-S6, EXP-26. Conception : design.md, « Persistance et
-- intégrité », D1.
--
-- Aucune donnée ni politique RLS ne change. Retour arrière : une migration suivante supprime ces index et la vue
-- impact_version_citee_public (arc42 §8.7).

-- ---------------------------------------------------------------------------
-- Colonnes comparées à la limite par les règles de conservation : chaque lot trouve ses lignes sans parcourir la table.
-- ---------------------------------------------------------------------------
CREATE INDEX ingestion_failure_recu ON ingestion_failure (received_at);
CREATE INDEX ops_event_survenu ON ops_event (occurred_at);
CREATE INDEX inventory_import_failure_recu ON inventory_import_failure (received_at);
CREATE INDEX opportunite_recue_sans_limite ON opportunite (recu_le) WHERE date_limite IS NULL;
CREATE INDEX sync_run_terminee ON sync_run (finished_at) WHERE state IN ('SUCCEEDED', 'FAILED');

-- ---------------------------------------------------------------------------
-- Versions d'avis : âge de collecte, et garde « citée par un impact » (aussi lue par le contrôle de clé étrangère à la
-- suppression d'une version).
-- ---------------------------------------------------------------------------
CREATE INDEX signal_version_collectee ON signal_version (collected_at);
CREATE INDEX project_impact_version ON project_impact (signal_version_id);

-- ---------------------------------------------------------------------------
-- Alertes purgeables (annulées et résumés) et leurs éléments de résumé (aussi lus par ON DELETE SET NULL).
-- ---------------------------------------------------------------------------
CREATE INDEX alerte_purgeable ON alerte (cree_le) WHERE etat = 'ANNULEE' OR nature IN ('DAILY', 'WEEKLY');
CREATE INDEX resume_element_alerte ON resume_element (alerte_id) WHERE alerte_id IS NOT NULL;

-- ---------------------------------------------------------------------------
-- Impacts résolus, qui s'accumulent.
-- ---------------------------------------------------------------------------
CREATE INDEX project_impact_resolus ON project_impact (updated_at) WHERE state = 'RESOLU';

-- ---------------------------------------------------------------------------
-- Vue publiée par le module impact, propriétaire de project_impact : versions d'avis citées par un impact, que la
-- conservation des versions (module signal, qui ne dépend pas d'impact) ne supprime pas (ADR-0037). La vue s'exécute
-- avec les droits de l'appelant (security_invoker) et n'expose que la version citée ; seuls les traitements techniques
-- la lisent (droits par défaut d'argos_technique, migration V22).
-- ---------------------------------------------------------------------------
CREATE VIEW impact_version_citee_public WITH (security_invoker = true) AS
    SELECT signal_version_id FROM project_impact;
