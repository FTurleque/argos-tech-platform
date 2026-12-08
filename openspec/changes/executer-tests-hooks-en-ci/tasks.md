# Tâches : exécuter les tests des hooks de l'assistant dans l'intégration continue

<!--
Outillage (skip_specs: true) : AUD-TST-35 (/docs/audit/2026-12-05/README.md). Aucune migration Flyway.
Voisin de prouver-sauvegarde-restauration (même job outils, même fichier de test) : rebase simple.
-->

## 1. Garde de saut en CI

- [x] 1.1 Ajouter à `.claude/hooks/hooks.test.mjs` le test de design.md D2 (échec si `CI=true` et aucune branche principale) — couvre AUD-TST-35, INV-1 — vérification : dans un clone jetable sans `main` ni `origin/main` (scratchpad), `CI=true node --test ".claude/hooks/*.test.mjs"` échoue sur ce test ; dans le worktree, `node --test ".claude/hooks/*.test.mjs"` vert

## 2. Exécution dans la CI

- [x] 2.1 Ajouter au job `outils` de `.github/workflows/integration-continue.yml`, après « Tests des scripts et de la campagne de performance », l'étape de récupération de `origin/main` puis l'étape « Tests des hooks de l'assistant » (design.md D1), commentaire citant AUD-TST-35 — couvre AUD-TST-35 — vérification : étape verte sur la pull request du changement ; le journal montre les deux tests de `hooks.test.mjs` qui dépendent de la branche principale exécutés, aucun `# SKIP` ; aucune permission ajoutée
- [x] 2.2 Prouver que la CI rattrape une garde désarmée : sur une branche d'essai jetable, remplacer temporairement le refus de `docker compose down -v` de `garde-commande.mjs` par une autorisation — couvre AUD-TST-35 — vérification : job `outils` rouge sur cette branche (lien consigné sous « Preuves »), branche supprimée ensuite
- [x] 2.3 Documentation du groupe : arc42 §8.11 (`/docs/architecture/arc42/08-concepts-transverses.md`, ligne « Outils » : tests des hooks de l'assistant) , `.claude/README.md` (« Maintenir cette configuration » : tests exécutés aussi par le job `outils`) et `README.md` (« Vérifications locales », « Outillage d'assistant ») — vérification : `node scripts/verifier-docs.mjs` sans erreur

## 3. Vérifications d'intégration

- [x] 3.1 Valider le changement — vérification : `openspec validate executer-tests-hooks-en-ci --strict` réussit ; `node scripts/verifier-docs.mjs` sans erreur
- [x] 3.2 CI complète verte sur la pull request — vérification : lien de l'exécution consigné (« Preuves »)

## Matrice de traçabilité

| Constat | Exigence / scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| AUD-TST-35 (tests hors CI) | aucune (`skip_specs`) | design.md D1 | 2.1, 2.2 | étape « Tests des hooks de l'assistant » ; branche d'essai rouge | réalisée (« Preuves ») |
| AUD-TST-35 (saut silencieux) | aucune | design.md D2, INV-1 | 1.1, 2.1 | test de garde de `hooks.test.mjs` ; journal sans `# SKIP` | test écrit, échec prouvé en local sans branche principale ; journal de CI consigné (« Preuves ») |

## Preuves

- **2.1, 3.2 (2026-12-05, pull request 160)** : exécution [47534200585](https://github.com/FTurleque/argos-tech-platform/actions/runs/47534200585), toutes les vérifications vertes. Dans le job « Scripts, documentation et e2e », les étapes « Récupération de origin/main » et « Tests des hooks de l'assistant » réussissent. Sur la pull request 161 (exécution [47559817741](https://github.com/FTurleque/argos-tech-platform/actions/runs/47559817741)), le journal de l'étape donne `# tests 18`, `# pass 18`, `# skipped 0` : les deux cas qui dépendent de la branche principale s'exécutent (chiffres du 2026-12-05, le nombre de tests des hooks évolue ; au 2026-12-08, `node --test ".claude/hooks/*.test.mjs"` en local donne 21 tests, 20 réussis et 1 ignoré volontairement hors intégration continue). Aucune permission ajoutée au workflow.
- **2.2 (2026-12-07, pull request jetable 196, fermée sans fusion, branche supprimée)** : le refus de `docker compose down -v` de `.claude/hooks/garde-commande.mjs` remplacé par une autorisation (`decision: 'allow'`). En local, `node --test ".claude/hooks/*.test.mjs"` : 14 réussis, 3 en échec. Sur GitHub Actions, exécution [47781754751](https://github.com/FTurleque/argos-tech-platform/actions/runs/47781754751) : le job « Scripts, documentation et e2e (types, tests sans pile) » échoue à l'étape « Tests des hooks de l'assistant » (16 s). Une garde désarmée ne se fusionne donc plus avec une CI verte.

## Motif du maintien

Changement livré, maintenu actif jusqu'à la demande explicite d'archivage du porteur du projet (règle d'archivage d'OpenSpec) : toutes les tâches sont cochées et leurs preuves consignées ci-dessus (étape « Tests des hooks de l'assistant » du job `outils`, exécutions 47559817741 et 47781754751).

## Workflow follow-up

- Mettre à jour le statut d'AUD-TST-35 dans le prochain état d'audit.
- Archiver le changement uniquement sur demande explicite, après revue (`openspec archive executer-tests-hooks-en-ci`).
