-- Issue DESACTIVEE du journal des appels IA (changement OpenSpec enrichir-ma-veille, IAG-06-S3 ; décision du porteur
-- du 2026-12-09).
--
-- Une demande de résumé reçue alors que l'IA est désactivée (argos.ia.active=false) est tracée : l'issue DESACTIVEE
-- rejoint celles admises par la contrainte de ia_appel.issue. La contrainte est recréée dans la transaction de la
-- migration, qui tient le verrou de la table jusqu'à sa fin : le parcours de validation porte sur le journal purgé,
-- court, au démarrage. Aucun droit ni politique ne change.
-- Additive : la version antérieure de l'application fonctionne avec elle (elle n'écrit jamais DESACTIVEE).
-- Retour arrière : ne pas la défaire ; la défaire supprimerait des lignes du journal des appels (arc42 §8.7).
ALTER TABLE ia_appel DROP CONSTRAINT ia_appel_issue_check;

ALTER TABLE ia_appel
    ADD CONSTRAINT ia_appel_issue_ck CHECK (issue IN ('PRODUIT', 'REFUS_CLASSE', 'REFUS_DONNEE_SENSIBLE', 'PLAFOND_INSTANCE',
        'QUOTA_ESPACE', 'QUOTA_COMPTE', 'SORTIE_INVALIDE', 'INDISPONIBLE', 'DESACTIVEE')) NOT VALID;

ALTER TABLE ia_appel VALIDATE CONSTRAINT ia_appel_issue_ck;
