---
description: Faire le point sur le travail en cours (branches, worktrees, changements OpenSpec, numéros libres, PR)
allowed-tools: Bash(git status:*), Bash(git worktree list:*), Bash(git branch --list:*), Bash(git branch -vv:*), Bash(git log:*), Bash(git fetch:*), Bash(openspec list:*), Bash(node .claude/scripts/numeros-libres.mjs:*), Bash(gh pr list:*), Bash(gh pr checks:*)
---

Fais le point sur ARGOS, en lecture seule.

1. `git fetch origin`, puis `git status`, `git worktree list`, branches et écart avec `origin/main` (`git log --oneline origin/main..HEAD`).
2. `openspec list` : changements actifs, tâches restantes, tâches bloquées par une décision.
3. `node .claude/scripts/numeros-libres.mjs`.
4. `gh pr list`, puis `gh pr checks <numéro>` pour chacune : contrôle en échec, branche en retard, fusion automatique active.
5. Notes de `.claude/agent-memory/archgate-developer/MEMORY.md` qui s'appliquent.

N'exécute aucune commande qui modifie un worktree ou une branche. Rends un résumé court : travail en cours par branche, risques de collision (mêmes fichiers, numéros d'ADR ou de migration), décisions attendues du porteur, prochaine action proposée.
