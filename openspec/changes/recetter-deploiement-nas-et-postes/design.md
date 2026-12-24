# Conception : recetter le déploiement sur le NAS et depuis un second poste

<!-- Statuts : [EXIGENCE] [EXISTANT] [DÉCISION] [PROPOSITION] [QUESTION] — légende : /docs/specifications/README.md#statuts-des-informations. -->

**Niveau de conception** : non applicable — changement de recette, sans code ni comportement nouveau.

## Exigences couvertes

Non applicable — `skip_specs: true` ; scénarios existants recettés : voir le tableau « Inclus » de proposal.md et la matrice de tasks.md.

## Vues du changement

Non applicable — le changement ne modifie aucun comportement exécutable : il joue des recettes existantes sur un NAS et un second poste, et consigne leurs constats. Les vues en vigueur du déploiement restent D-11 et D-12.

## Déroulement

- D1 [DÉCISION — décision du porteur du projet, 2026-12-09] : chaque recette suit la procédure de `/docs/project/validation/recette-poste.md` et le seul guide `/docs/user/deploiement/synology-et-pc.md`, sans étape hors guide ; une étape manquante au guide est un écart consigné et corrigé dans le guide.
- D2 : ordre imposé par les prérequis : installation complète du NAS (R-8) avant l'isolement du modèle et les restaurations (R-6, R-6b) ; proxy inversé HTTPS du NAS avant les recettes depuis le second poste (R-7, client desktop).
- D3 : un constat se consigne daté, avec la machine, le système, le navigateur et les adresses, dans la colonne « Résultat » de la recette et sous « Preuves » de tasks.md ; aucun secret, aucune clé, aucun jeton.

## Risques

- Container Manager du NAS pourrait ne pas respecter `internal: true` : la requête sortante depuis `ollama` (EXP-29-S1) le constate ; un échec ouvre un changement de correction avant toute mise en service du profil `ia`.
- Restaurations R-6 et R-6b sur une installation qui porte des données : les jouer avant toute donnée réelle, ou sur une sauvegarde de l'instance du NAS.

## Vérification

Constats datés des tâches 1.1 à 2.3 ; `openspec validate recetter-deploiement-nas-et-postes --strict` et `node scripts/verifier-docs.mjs` sans erreur.
