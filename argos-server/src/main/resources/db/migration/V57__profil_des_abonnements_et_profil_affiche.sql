-- Profil d'un abonnement personnel et profil affiché (changement OpenSpec afficher-un-profil-a-la-fois, tâche 2.1 ;
-- ABO-14, PRF-22 ; ADR-0051, ADR-0016).
--
-- subscription.profil : profil du catalogue auquel un abonnement PERSONAL est rattaché ; nul pour un abonnement TEAM,
-- socle commun à tous les profils (INV-1, contrainte subscription_profil_ck). L'identifiant n'est pas confronté au
-- catalogue en base : l'application le fait à l'écriture.
-- workspace_preference_utilisateur.profil_affiche : profil choisi pour « Ma veille » et « Actualités » ; nul tant que le
-- compte n'a pas choisi. Un profil affiché inactif laisse place, à la lecture, au premier profil actif du catalogue.
-- Aucune des deux colonnes ne porte de droit (PRF-05) : les politiques RLS de V6, V7 et V18 sont inchangées. argos_app
-- reçoit le droit de modifier la colonne profil ; subscription_mise_a_jour (V18) le limite au propriétaire d'un abonnement
-- PERSONAL et à l'administrateur de l'espace d'un TEAM, auquel la contrainte refuse tout profil.
--
-- Reprise des abonnements personnels, actifs ou suspendus, règle du porteur du 2026-12-11 (ABO-14-S4) :
--   1. profil de l'objet suivi, d'après le premier filtre qui en désigne un : developpeur pour un sujet (tous les sujets
--      publiés en relèvent), culture pour une entité, emploi pour un baromètre ;
--   2. sinon developpeur, s'il est actif ou si le compte n'a enregistré aucun profil publié (profil par défaut de la
--      plateforme) ;
--   3. sinon le premier profil actif dans l'ordre du catalogue.
-- Les profils et leur ordre sont ceux du catalogue à la date de la migration (argos.catalogue.profils.manifestes).
--
-- Base remplie : colonnes ajoutées sans défaut ni réécriture, une mise à jour de subscription en une passe, contrainte
-- validée en une passe. La migration s'exécute au démarrage, en une transaction, avant que le serveur ne serve.
--
-- Retour à la version précédente du serveur sans défaire le schéma : supprimer d'abord la contrainte (ALTER TABLE
-- subscription DROP CONSTRAINT subscription_profil_ck) ; cette version crée des abonnements personnels sans profil et la
-- contrainte les refuserait. Avant de remonter à la version courante, rejouer l'UPDATE ci-dessous sur les seules lignes
-- PERSONAL dont le profil est nul (AND profil IS NULL), puis recréer la contrainte : V57, déjà appliquée, ne l'est pas de
-- nouveau, et un abonnement personnel sans profil ne paraîtrait avec aucun profil.
-- Retour arrière du schéma (arc42 §8.7) : ALTER TABLE subscription DROP COLUMN profil (contrainte et droit de colonne
-- partent avec elle) ; ALTER TABLE workspace_preference_utilisateur DROP COLUMN profil_affiche ; retirer la ligne de V57
-- de flyway_schema_history. Les rattachements et le profil affiché choisis sont perdus, rien d'autre.

ALTER TABLE subscription ADD COLUMN profil varchar(64);

UPDATE subscription s
SET profil = COALESCE(
    (SELECT CASE f.filtre ->> 'type' WHEN 'SUJET' THEN 'developpeur' WHEN 'ENTITE' THEN 'culture' ELSE 'emploi' END
     FROM jsonb_array_elements(s.filters) WITH ORDINALITY AS f(filtre, rang)
     WHERE f.filtre ->> 'type' IN ('SUJET', 'ENTITE', 'BAROMETRE')
     ORDER BY f.rang LIMIT 1),
    (SELECT c.profil
     FROM workspace_preference_utilisateur p
     JOIN unnest(ARRAY['developpeur', 'expert-metier', 'artiste', 'culture', 'emploi']) WITH ORDINALITY AS c(profil, rang)
         ON c.profil = ANY (p.profils_actifs)
     WHERE p.compte_id = s.owner_user_id
     ORDER BY c.rang LIMIT 1),
    'developpeur')
WHERE s.scope = 'PERSONAL';

ALTER TABLE subscription ADD CONSTRAINT subscription_profil_ck CHECK ((scope = 'PERSONAL') = (profil IS NOT NULL));

GRANT UPDATE (profil) ON subscription TO argos_app;

COMMENT ON COLUMN subscription.profil IS
    'Profil de veille d''un abonnement PERSONAL ; nul pour un abonnement TEAM. Jamais utilisé pour une autorisation.';

ALTER TABLE workspace_preference_utilisateur ADD COLUMN profil_affiche varchar(64);

COMMENT ON COLUMN workspace_preference_utilisateur.profil_affiche IS
    'Profil affiché dans « Ma veille » et « Actualités » ; nul si jamais choisi. Jamais utilisé pour une autorisation.';
