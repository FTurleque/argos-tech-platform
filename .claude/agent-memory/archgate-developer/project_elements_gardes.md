---
name: elements-gardes-au-menage
description: Worktrees et fichiers que le porteur garde lors d'un ménage de branches, worktrees ou sessions ARGOS
metadata:
  type: project
---

À ne pas supprimer lors d'un ménage :

- `inscription-premiere-connexion.local` : worktree qui porte un travail non commité, présent nulle part ailleurs.
- `maj-installation.local` : procédure de mise à jour et de retour arrière de l'installation du poste.
- `suivis.local` (simple dossier, pas un worktree) : `creer-suivis.ps1`, `argos-sbom.json` et `mcp-search-net-package.json`. Le script amorce, sur l'ARGOS installé (port 8088), le jeu de démonstration demandé par le porteur le 2026-12-03 (6 à 10 exemples de suivis, puis tout l'officiel sur l'IA et Anthropic) : espace « Veille techno », deux projets avec inventaire, 7 abonnements aux avis de sécurité, une trentaine de flux et pages. Il se relance sans doublon ; le 2026-12-03, trois sources de remplacement restaient à ajouter en le relançant. Absent du dépôt, rien n'est fusionné.

**Why:** travail non sauvegardé ailleurs ; le porteur demande de ne supprimer que ce qui est déjà fusionné (2026-12-08), et seulement dans le périmètre qu'il a accepté.

**How to apply:** les citer comme conservés sans redemander ; vérifier qu'ils existent encore avant de les citer. Voir [[feedback_sessions]].
