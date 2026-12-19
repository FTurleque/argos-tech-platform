---
name: numerotation-adr
description: Numéros d'ADR et de questions Q-n des spécifications : prendre le premier libre dans toutes les branches et worktrees ouverts, pas seulement main
metadata:
  type: project
---

Un numéro d'ADR se choisit après avoir listé les ADR de toutes les branches ouvertes, pas seulement ceux de `main` : plusieurs sessions et worktrees rédigent des ADR en parallèle, et deux branches qui prennent le même numéro entrent en conflit à la fusion.

**Why:** les sprints et changements OpenSpec sont menés en parallèle dans des worktrees distincts (`.claude/worktrees/*`, `*.local`), chacun pouvant créer des ADR.

**How to apply:** avant de créer `docs/architecture/adr/{PRÉFIXE}-{NNNN}-*.md`, lancer `node .claude/scripts/numeros-libres.mjs` ou lister `git worktree list` et `ls <worktree>/docs/architecture/adr` pour chacun (ou `git log --all -- 'docs/architecture/adr/*NNNN*'`) ; le numéro est unique registre et archive compris, le préfixe suit le domaine (GEN-0063), puis prendre le premier numéro libre partout.

Même règle pour les questions `Q-n` d'une spécification (`docs/specifications/<domaine>.md`), numérotées par fichier : chercher les lignes `| Q-` du même fichier dans toutes les branches (`git show <branche>:<fichier>`) et dans les worktrees non commités.
