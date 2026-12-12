---
name: depot-principal-intouchable
description: Le dépôt principal d'ARGOS reste sur main, propre ; aucune session ni moi n'y travaille, ne le détache ni ne change de dossier dans le worktree d'une autre session
metadata:
  type: feedback
---

Le dépôt principal (`N:\workspace-dev\argos-tech-platform`) reste sur `main`, à jour et propre. Ni moi ni les sessions que je lance n'y travaillons : tout se fait dans un worktree sous `.claude/worktrees/`, avec `git -C <worktree>`.

**Why:** le 2026-12-08, le porteur n'a plus pu faire `checkout` sur `main` ni mettre à jour : le dépôt principal était détaché (une session y avait lancé ses tests) et j'avais déplacé le dossier de travail de ma session dans le worktree d'une autre par un `cd`. Il a répondu « Oui, interdire ».

**How to apply:** dans chaque consigne de session, écrire cette interdiction ; ne jamais `cd` dans un worktree (utiliser `git -C`) ; mettre `main` à jour par `git -C <racine> pull --ff-only`, jamais `git fetch origin main:main` depuis un worktree ; si le dépôt principal est détaché, le dire au porteur ou faire `git switch main` seulement quand il est propre. Voir [[project_elements_gardes]].
