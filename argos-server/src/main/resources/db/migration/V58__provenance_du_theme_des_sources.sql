-- Provenance du thème d'une source web (changement ranger-les-sources-automatiquement, WEB-11, WEB-08 ; ADR-0016, ADR-0050).
--
-- Trois états, car l'absence de thème a deux sens que le thème seul ne distingue pas :
--   A_RANGER    : la règle automatique n'a pas encore été appliquée à la source (valeur par défaut) ;
--   AUTOMATIQUE : la règle a été appliquée, avec ou sans thème trouvé ; elle ne l'est plus ;
--   CHOISI      : le thème a été choisi ou retiré à la main ; la règle ne s'applique jamais.
-- Une source à ranger est une ligne A_RANGER sans thème : un thème écrit sur une source à ranger par une version du
-- serveur qui ne connaît pas cette colonne est tenu pour choisi, sans contrainte entre les deux colonnes.
--
-- Base remplie : colonne ajoutée avec un défaut constant, sans réécriture de la table ; une source déjà rangée l'a été à la
-- main, elle passe CHOISI. Une source dont le thème a été retiré à la main avant cette migration ne se distingue pas d'une
-- source jamais rangée : elle est à ranger. La règle est appliquée par le serveur (module signal), pas par cette migration :
-- elle dépend des sujets du catalogue et de la catégorie lue dans le flux.
--
-- Droits : argos_app modifie la provenance avec le thème, sous la politique source_web_modification de V41 (propriétaire ou
-- administrateur de l'espace). La provenance n'accorde aucun droit.
--
-- Retour à la version précédente du serveur sans défaire le schéma : elle ignore la colonne et fonctionne. Un thème
-- automatique qu'elle change reste signalé automatique, sans être recalculé ; un thème qu'elle pose puis retire sur une
-- source à ranger laisse celle-ci à ranger.
-- Retour arrière du schéma (arc42 §8.7) : ALTER TABLE source_web DROP COLUMN theme_provenance ; (la contrainte et le droit
-- partent avec la colonne) puis retirer la ligne de V58 de flyway_schema_history. Les thèmes attribués restent, sans leur
-- provenance : si V58 est appliquée de nouveau, ils sont tenus pour choisis et un thème retiré à la main redevient à ranger.
ALTER TABLE source_web ADD COLUMN theme_provenance varchar(12) NOT NULL DEFAULT 'A_RANGER';
ALTER TABLE source_web ADD CONSTRAINT source_web_theme_provenance_ck
    CHECK (theme_provenance IN ('A_RANGER', 'AUTOMATIQUE', 'CHOISI'));

UPDATE source_web SET theme_provenance = 'CHOISI' WHERE theme IS NOT NULL;

GRANT UPDATE (theme_provenance) ON source_web TO argos_app;
