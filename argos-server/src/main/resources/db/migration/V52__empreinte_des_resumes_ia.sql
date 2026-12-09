-- Empreinte du contenu résumé (changement OpenSpec enrichir-ma-veille, IAG-06 ; décision du porteur du 2026-12-09).
--
-- Un avis de sécurité révisé par sa source garde son identifiant : sans l'empreinte du contenu transmis au modèle, son
-- ancien résumé resterait servi jusqu'à la purge. La clé (nature, élément, version du prompt) est inchangée ; l'empreinte
-- est le SHA-256 des entrées transmises, et la lecture ne rend un résumé que si son empreinte est celle du contenu
-- courant de l'élément. Une ligne dont l'empreinte diffère est remplacée par la nouvelle production.
-- Les lignes existantes ont l'empreinte vide : aucune ne correspond à un contenu, elles sont reproduites à la
-- consultation suivante. La table, sa politique de lecture et ses droits sont inchangés.
-- Additive : la version antérieure de l'application fonctionne avec elle (elle ignore la colonne et écrit le défaut vide,
-- que la version courante reproduit à la consultation suivante).
-- Retour arrière : ne pas la défaire ; au besoin, ALTER TABLE ia_resume DROP COLUMN empreinte et retrait de la ligne de
-- flyway_schema_history (arc42 §8.7).
ALTER TABLE ia_resume
    ADD COLUMN empreinte varchar(64) NOT NULL DEFAULT '';

COMMENT ON COLUMN ia_resume.empreinte IS
    'SHA-256 des entrées transmises au modèle ; vide pour une ligne antérieure à cette colonne. Jamais utilisée pour une autorisation.';
