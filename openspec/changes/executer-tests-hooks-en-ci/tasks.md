# Tâches : exécuter les tests des hooks de l'assistant dans l'intégration continue

<!--
Outillage (skip_specs: true) : AUD-TST-35 (/docs/audit/2026-12-05/README.md). Aucune migration Flyway.
Voisin de prouver-sauvegarde-restauration (même job outils, même fichier de test) : rebase simple.
-->

## 1. Garde de saut en CI

- [x] 1.1 Ajouter à `.claude/hooks/hooks.test.mjs` le test de design.md D2 (échec si `CI=true` et aucune branche principale) — couvre AUD-TST-35, INV-1 — vérification : dans un clone jetable sans `main` ni `origin/main` (scratchpad), `CI=true node --test ".claude/hooks/*.test.mjs"` échoue sur ce test ; dans le worktree, `node --test ".claude/hooks/*.test.mjs"` vert

## 2. Exécution dans la CI

- [ ] 2.1 Ajouter au job `outils` de `.github/workflows/integration-continue.yml`, après « Tests des scripts et de la campagne de performance », l'étape de récupération de `origin/main` puis l'étape « Tests des hooks de l'assistant » (design.md D1), commentaire citant AUD-TST-35 — couvre AUD-TST-35 — vérification : étape verte sur la pull request du changement ; le journal montre les tests `hooks.test.mjs:179` et `:235` exécutés, aucun `# SKIP` ; aucune permission ajoutée
- [ ] 2.2 Prouver que la CI rattrape une garde désarmée : sur une branche d'essai jetable, remplacer temporairement le refus de `docker compose down -v` de `garde-commande.mjs` par une autorisation — couvre AUD-TST-35 — vérification : job `outils` rouge sur cette branche (lien consigné sous « Preuves »), branche supprimée ensuite
- [x] 2.3 Documentation du groupe : arc42 §8.11 (`/docs/architecture/arc42/08-concepts-transverses.md`, ligne « Outils » : tests des hooks de l'assistant) , `.claude/README.md` (« Maintenir cette configuration » : tests exécutés aussi par le job `outils`) et `README.md` (« Vérifications locales », « Outillage d'assistant ») — vérification : `node scripts/verifier-docs.mjs` sans erreur

## 3. Vérifications d'intégration

- [x] 3.1 Valider le changement — vérification : `openspec validate executer-tests-hooks-en-ci --strict` réussit ; `node scripts/verifier-docs.mjs` sans erreur
- [ ] 3.2 CI complète verte sur la pull request — vérification : lien de l'exécution consigné

## Matrice de traçabilité

| Constat | Exigence / scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| AUD-TST-35 (tests hors CI) | aucune (`skip_specs`) | design.md D1 | 2.1, 2.2 | étape « Tests des hooks de l'assistant » ; branche d'essai rouge | non réalisée |
| AUD-TST-35 (saut silencieux) | aucune | design.md D2, INV-1 | 1.1, 2.1 | test de garde de `hooks.test.mjs` ; journal sans `# SKIP` | test écrit, échec prouvé en local sans branche principale ; journal de CI à consigner |

## Workflow follow-up

- Mettre à jour le statut d'AUD-TST-35 dans le prochain état d'audit.
- Archiver le changement uniquement sur demande explicite, après revue (`openspec archive executer-tests-hooks-en-ci`).
