---
description: Faire le point sur le travail en cours (branches, worktrees, changements OpenSpec, numéros libres, PR)
---

Fais le point sur ARGOS, en lecture seule.

1. `git status`, `git worktree list`, branches et écart avec `origin/main`.
2. `openspec list` : changements actifs, tâches restantes, tâches bloquées par une décision.
3. `node .claude/scripts/numeros-libres.mjs`.
4. `gh pr list` et l'état de leurs contrôles.
5. Notes de `.claude/agent-memory/archgate-developer/MEMORY.md` qui s'appliquent.

Rends un résumé court : travail en cours par branche, risques de collision (mêmes fichiers, numéros d'ADR ou de migration), décisions attendues du porteur, prochaine action proposée.
