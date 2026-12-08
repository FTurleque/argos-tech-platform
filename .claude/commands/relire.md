---
description: Revue de code multi-angles de la branche courante, d'une PR ou de chemins donnés
argument-hint: "[PR | branche | chemins]"
allowed-tools: Bash(git diff:*), Bash(git log:*), Bash(git show:*), Bash(gh pr diff:*), Bash(gh pr view:*), Bash(archgate check:*)
---

Revue de code d'ARGOS. Cible : $ARGUMENTS (par défaut : `git diff origin/main...HEAD` et les fichiers non validés).

1. Détermine la liste des fichiers de la cible. Pour une PR, lis-la avec `gh pr diff`.
2. Lance en parallèle, dans un seul message, les agents que les fichiers concernent :
   - `argos-server/src/main` : `relecteur-serveur` ;
   - `argos-server/src/main/resources/db/migration`, SQL dans le Java : `relecteur-donnees` ;
   - `argos-ui`, `argos-desktop` : `relecteur-ihm-desktop` ;
   - API, accès, appels sortants, contenu externe, MCP, session, desktop, workflows : `relecteur-securite` ;
   - dans tous les cas : `relecteur-non-regression`.
   Donne à chacun la cible exacte et l'intention du changement, pas tes conclusions.
3. Pour chaque constat Critique, Élevé ou Bloquant, relis toi-même le code cité et écarte ce qui n'est pas prouvé.
4. Contrôle les ADR : `archgate check`, puis le skill `archgate:reviewer`.
5. Rends une seule liste dédoublonnée, par gravité : `fichier:ligne`, défaut, scénario, correction. Sépare les défauts antérieurs au changement. Donne un verdict : prêt, prêt avec réserves, à corriger ; un agent qui rend `Verdict : à corriger avant livraison` avec un constat confirmé rend la cible « à corriger ».

Ne modifie aucun fichier sans demande ; aucune option `--output` à `git diff` ni `git log`. Ne publie aucun commentaire sur la PR sans accord.
