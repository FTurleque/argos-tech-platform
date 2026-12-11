-- Thème d'affichage choisi par l'utilisateur (changement OpenSpec proposer-un-theme-sombre, tâche 1.1 ; AFF-12).
--
-- Une colonne nulle par défaut sur les préférences du compte : nulle, l'IHM suit le thème du système (SYSTEME) ;
-- SYSTEME, CLAIR ou SOMBRE sinon. La table, sa politique RLS (workspace_preference_compte) et les droits d'argos_app (V7)
-- sont inchangés : le compte ne lit et n'écrit que ses préférences. Le choix n'accorde aucun droit.
-- Additive : la version antérieure de l'application fonctionne sans la défaire.
-- Retour arrière : ALTER TABLE workspace_preference_utilisateur DROP COLUMN theme (la contrainte part avec la colonne) et
-- retrait de la ligne de flyway_schema_history ; les choix de thème sont perdus, rien d'autre (arc42 §8.7).
ALTER TABLE workspace_preference_utilisateur
    ADD COLUMN theme varchar(8),
    ADD CONSTRAINT workspace_preference_theme_ck CHECK (theme IN ('SYSTEME', 'CLAIR', 'SOMBRE'));

COMMENT ON COLUMN workspace_preference_utilisateur.theme IS
    'Thème d''affichage : SYSTEME (défaut si nulle), CLAIR ou SOMBRE. Jamais utilisée pour une autorisation.';
