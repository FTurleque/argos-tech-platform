-- Thème d'une source web (changement enrichir-ma-veille, WEB-08, PRF-13 ; ADR-0016).
--
-- Une source web se range dans un thème nommé librement par son propriétaire (source personnelle) ou par un administrateur
-- de l'espace (source d'espace). Le thème est facultatif : une source existante n'en a pas (colonne nulle par défaut,
-- ajout sans réécriture de la table). Il est borné à 40 caractères, sans blanc de bord ni nom vide (décision du porteur du
-- 2026-12-08, question Q-3) ; la contrainte est vérifiée sur l'existant, qui n'a que des valeurs nulles. Un thème n'accorde
-- aucun droit : la lecture reste régie par les politiques de V10, et seule la colonne theme se modifie, par les seuls
-- propriétaire et administrateurs, comme la suppression d'une source.
-- Retour arrière : DROP POLICY source_web_modification ON source_web ; REVOKE UPDATE (theme) ON source_web FROM argos_app ;
-- ALTER TABLE source_web DROP COLUMN theme (le thème est perdu, rien d'autre).
ALTER TABLE source_web ADD COLUMN theme varchar(40);
ALTER TABLE source_web ADD CONSTRAINT source_web_theme_ck
    CHECK (theme IS NULL OR (theme = btrim(theme) AND char_length(theme) >= 1));

GRANT UPDATE (theme) ON source_web TO argos_app;
CREATE POLICY source_web_modification ON source_web FOR UPDATE TO argos_app
    USING ((portee = 'PERSONNELLE' AND proprietaire_id = argos_compte_courant())
           OR (portee = 'ESPACE' AND argos_espace_autorise(espace_id)
               AND argos_role_dans(espace_id) = 'ADMINISTRATEUR'))
    WITH CHECK ((portee = 'PERSONNELLE' AND proprietaire_id = argos_compte_courant())
                OR (portee = 'ESPACE' AND argos_espace_autorise(espace_id)
                    AND argos_role_dans(espace_id) = 'ADMINISTRATEUR'));
