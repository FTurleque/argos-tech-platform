-- Présentation de « Ma veille » choisie par l'utilisateur (changement OpenSpec enrichir-ma-veille, tâche 3.3 ; PRF-14-S3).
--
-- Une colonne nulle par défaut sur les préférences du compte : nulle, la veille se présente par date ; DATE ou PRIORITE
-- sinon. La table, sa politique RLS (workspace_preference_compte) et les droits d'argos_app (V7) sont inchangés : le compte
-- ne lit et n'écrit que ses préférences. Additive : la version antérieure de l'application fonctionne sans la défaire.
-- Retour arrière : ALTER TABLE workspace_preference_utilisateur DROP COLUMN presentation_veille (la contrainte part avec la
-- colonne) et retrait de la ligne de flyway_schema_history ; les choix de présentation sont perdus, rien d'autre (arc42 §8.7).
ALTER TABLE workspace_preference_utilisateur
    ADD COLUMN presentation_veille varchar(16),
    ADD CONSTRAINT workspace_preference_presentation_ck CHECK (presentation_veille IN ('DATE', 'PRIORITE'));

COMMENT ON COLUMN workspace_preference_utilisateur.presentation_veille IS
    'Présentation de Ma veille : DATE (défaut si nulle) ou PRIORITE. Jamais utilisée pour une autorisation.';
