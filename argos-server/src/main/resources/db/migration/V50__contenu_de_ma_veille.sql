-- Contenu des éléments de veille choisi par l'utilisateur (changement OpenSpec enrichir-ma-veille, tâche 4.2 ; IAG-06).
--
-- Une colonne nulle par défaut sur les préférences du compte : nulle, la veille montre les faits seuls (aucun résumé
-- demandé, IAG-06-S4) ; FAITS ou FAITS_ET_RESUME sinon. La table, sa politique RLS (workspace_preference_compte) et les
-- droits d'argos_app (V7) sont inchangés : le compte ne lit et n'écrit que ses préférences. Le choix n'accorde aucun droit.
-- Additive : la version antérieure de l'application fonctionne sans la défaire.
-- Retour arrière : ALTER TABLE workspace_preference_utilisateur DROP COLUMN contenu_veille (la contrainte part avec la
-- colonne) et retrait de la ligne de flyway_schema_history ; les choix de contenu sont perdus, rien d'autre (arc42 §8.7).
ALTER TABLE workspace_preference_utilisateur
    ADD COLUMN contenu_veille varchar(16),
    ADD CONSTRAINT workspace_preference_contenu_ck CHECK (contenu_veille IN ('FAITS', 'FAITS_ET_RESUME'));

COMMENT ON COLUMN workspace_preference_utilisateur.contenu_veille IS
    'Contenu de la veille : FAITS (défaut si nulle) ou FAITS_ET_RESUME. Jamais utilisée pour une autorisation.';
