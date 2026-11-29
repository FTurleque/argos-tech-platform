---
name: numerotation-adr
description: Avant de prendre un numéro d'ADR, vérifier les numéros déjà utilisés dans toutes les branches et worktrees non fusionnés, pas seulement main
metadata:
  type: project
---

Un numéro d'ADR se choisit après avoir listé les ADR de toutes les branches ouvertes, pas seulement ceux de `main` : plusieurs sessions et worktrees rédigent des ADR en parallèle, et deux branches qui prennent le même numéro entrent en conflit à la fusion.

**Why:** les sprints et changements OpenSpec sont menés en parallèle dans des worktrees distincts (`.claude/worktrees/*`, `*.local`), chacun pouvant créer des ADR.

**How to apply:** avant de créer `docs/architecture/adr/NNNN-*.md`, lister `git worktree list` et `ls <worktree>/docs/architecture/adr` pour chacun (ou `git log --all -- 'docs/architecture/adr/NNNN*'`), puis prendre le premier numéro libre partout.
