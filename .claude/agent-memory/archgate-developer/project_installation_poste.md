---
name: project-installation-poste
description: Installation locale d'ARGOS sur le poste du porteur (projet Compose argos-v2, port 8088, desktop installé) et procédure de mise à jour
metadata:
  type: project
---

Depuis le 2026-11-20, ARGOS tourne sur le poste du porteur avec des données réelles : `docker compose --profile idp-local up -d --build` (postgres, keycloak sur 8180, argos sur 8088 car le port 8080 est pris par AgentService), projet Compose `argos-v2`, volumes `argos-v2_argos-pgdata` et `argos-v2_argos-sync`, secrets dans `.env` (hors Git). Le client desktop est installé dans `%LOCALAPPDATA%\Programs\ARGOS`, ses réglages dans `%APPDATA%\argos-desktop`.

**Why:** le porteur veut tester en usage réel et faire des retours ; les changements OpenSpec sont archivés avec leurs vérifications réelles reportées en recette (`docs/project/validation/recette-poste.md`, qui porte l'état de chaque recette).

**How to apply:** un écart de recette ouvre un nouveau changement OpenSpec ; ne pas modifier SEC-0057 / D-11 sans validation humaine. L'image et le schéma en service se lisent sur le poste (`docker ps`, `docker images argos`), pas dans cette note.

**Mettre à jour la pile :**

1. `sh scripts/sauvegarder-base.sh` ;
2. étiqueter `argos:local` en `argos:avant-pr<n>` ;
3. `git pull --ff-only` dans le dépôt principal : l'image en service peut être en avance sur lui, et un `--build` reconstruirait un code plus ancien ;
4. `docker compose --profile idp-local up -d --build --wait` ; depuis un worktree, ajouter `--project-directory <racine> -f <racine>/compose.yaml` ;
5. comparer les comptages de tables avant et après, pour prouver que les données sont intactes.

**IA :** `compose.yaml` met `ARGOS_IA_ACTIVE` à `false` par défaut ; un `up` sans cette variable désactive les résumés (issue `DESACTIVEE`). Le porteur la règle lui-même dans `.env` ; sinon, préfixer la commande par `ARGOS_IA_ACTIVE=true`.

**Client desktop :** l'emballer avec `-c.extraMetadata.argos.apiUrl=http://localhost:8088` et `-c.extraMetadata.argos.oidcUrl=http://localhost:8180/realms/argos`, arguments entre guillemets, sans `VITE_ARGOS_API_URL`, avec powershell.exe dans le PATH (`$env:SystemRoot\System32\WindowsPowerShell\v1.0`). Fermer la fenêtre le laisse dans la zone de notification : « Quitter ARGOS » avant d'installer par `ARGOS-Setup-<version>.exe /S`.

**Retour arrière conservé :** les conteneurs arrêtés `argos-postgres-1`, `argos-keycloak-1` et `argos-argos-1`, le volume `argos_argos-pgdata` et le fichier hors Git `deploiement/postgres/creer-base-keycloak.sh` que l'ancien postgres monte. Aucun `prune` Docker. Leur suppression revient au porteur.

**Interdits en lecture :** `.env`, `.env.example` et `sauvegardes/`. Ce dépôt est public : n'écrire dans cette note ni emplacement de clé, ni identifiant de sauvegarde.

**Recette ouverte (au 2026-12-13) :** R-13 (`docs/project/validation/recette-poste.md`) : ce qui exige d'écrire dans un espace ou un second compte ; un espace ne se supprime pas, donc pile isolée ou accord du porteur. Sans `ARGOS_IA_ACTIVE=true` dans `.env`, que seul le porteur édite, un redémarrage désactive les résumés. Le mot de passe de la session web n’est saisi que par le porteur.

**Vérifier une mise à jour :** les journaux d'`argos` sont en JSON : chercher `"level":"ERROR"`, un motif ` ERROR ` ne trouve rien.
Depuis le 2026-12-13 au soir, l’image vient de `e9842589` (schéma V59, retour arrière `argos:avant-parametrage`) ; R-14 relève les motifs de rejet (8 `LANGUE`, 1 `JSON_ILLISIBLE`) et R-13 (écritures de `completer-le-parametrage`) reste à jouer sur une pile isolée.
