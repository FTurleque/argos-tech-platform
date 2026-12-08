---
description: Vérifier, relire, commiter, pousser, ouvrir la pull request et la mener jusqu'à main par pr-autopilot
argument-hint: "[titre]"
disable-model-invocation: true
---

Livrer la branche courante. Titre proposé : $ARGUMENTS

1. Refuse de continuer sur `main` : crée une branche préfixée selon la nature du travail (`feat/`, `fix/`, `docs/`, `chore/`, comme le skill `pr-autopilot`), dans un worktree `.claude/worktrees/<nom>` si d'autres sessions travaillent dans le dépôt.
2. Ne prends que les fichiers du travail en cours ; signale les fichiers non suivis étrangers, `.env`, journaux et archives, sans les ajouter.
3. Exécute la commande `/verifier` (sans `--rapide`), puis `/relire`. Corrige les défauts avant de continuer.
4. Documentation : fiches `docs/specifications/`, arc42, diagrammes, `tasks.md` du changement OpenSpec avec des preuves réellement exécutées.
5. Commits en français, à la manière de `git log`.
6. Invoque le skill `pr-autopilot` dès l'ouverture de la pull request. Elle décrit : but, changements, vérifications exécutées avec leur résultat, vérifications non exécutées, risques et retour arrière.

## Fusion

Fusion automatique, méthode « merge » (décision du porteur, 2026-11-30), puis ménage des branches et du worktree. Les pull requests Renovate ne se fusionnent pas automatiquement (arc42 §8.11).

La règle « Protect main » exige une branche à jour et les contrôles de la CI, job « E2E et accessibilité sur l'image construite » compris (arc42 §8.11) : la fusion automatique les attend. Un contrôle en échec se corrige dans le code, jamais en le contournant.
