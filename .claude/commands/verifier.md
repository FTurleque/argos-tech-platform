---
description: Lancer les contrôles de non-régression des fichiers modifiés (mêmes commandes que l'intégration continue)
argument-hint: "[--rapide] [--tout] [--liste]"
---

Contrôles de non-régression d'ARGOS. Options demandées : $ARGUMENTS

1. Liste ce qui sera exécuté : `node .claude/scripts/verifier-changements.mjs --liste $ARGUMENTS`.
2. Si la liste contient le contrôle `serveur` sans `--rapide`, vérifie que Docker est démarré, puis lance le script en arrière-plan (la durée dépasse le délai d'une commande au premier plan).
3. Lance `node .claude/scripts/verifier-changements.mjs $ARGUMENTS`.
4. Lance `archgate check`.
5. En cas d'échec, trouve la cause et corrige-la dans le code ; ne désactive ni test ni contrôle. Relance les contrôles en échec.

Sur le poste, `scripts/verifier-docs.mjs` parcourt aussi les rapports locaux du superviseur (`docs/rapport-supervisor/`, ignorés par Git) : leurs erreurs ne concernent pas la CI. Juge le contrôle sur les autres lignes `ERREUR`.

Termine par un tableau contrôle / résultat réel. Cite à part ce qui n'a pas été exécuté et pourquoi : parcours E2E sur l'image (Linux, `e2e/README.md`), profil `integration-continue` (JDK 17), rendu Mermaid (`mmdc`).
