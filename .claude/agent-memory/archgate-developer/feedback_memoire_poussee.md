---
name: feedback-memoire-poussee
description: La mémoire de l'agent (.claude/agent-memory) est versionnée : les entrées créées ou modifiées pendant un lot sont poussées avec les PR du lot
metadata:
  type: feedback
---

Les fichiers de `.claude/agent-memory/archgate-developer/` sont suivis par Git. Quand une session les modifie, les commiter en chemins explicites et les pousser sur une PR ouverte du lot, sans attendre qu'on le redemande.

**Why:** le porteur l'a demandé le 2026-12-07 (« tu peux push l'agent memory aussi ») pendant le Sprint 4 : une mémoire qui reste locale se perd d'un worktree à l'autre.

**How to apply:** avant le compte rendu d'un lot, `git status` sur `.claude/agent-memory/` ; ajouter les entrées à la branche d'une PR encore ouverte (une PR déjà fusionnée ne porterait rien). Voir aussi [[feedback-cycle-lots]] et [[feedback-pr-autopilot]].

Le dépôt est public : relire chaque note avant de la pousser. Un emplacement de clé privée, un identifiant de sauvegarde ou un détail du poste du porteur reste hors de Git, ou se soumet à lui d'abord.
