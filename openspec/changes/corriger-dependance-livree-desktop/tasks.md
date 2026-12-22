# Tâches : corriger la dépendance vulnérable livrée avec le client desktop

<!-- Sprint 1 de l'audit du 2026-12-22 (AUD-DEP-40), skip_specs: true. À livrer avant les recettes desktop de `recetter-deploiement-nas-et-postes`. -->

## 1. Dépendance

- [ ] 1.1 Relever l'échec avant correction : `npm audit --omit=dev --audit-level=moderate` dans `argos-desktop` — vérification : code non nul et avis GHSA-rfgr-cjwv-66j6 sous « Preuves »
- [ ] 1.2 Ajouter la surcharge de design.md D1 et régénérer le verrou sans autre montée de version — vérification : `git diff argos-desktop/package-lock.json` limité à `semver` ; `npm ls semver` : 7.8.6 ou plus sous `electron-updater` ; la commande de 1.1 réussit
- [ ] 1.3 Rejouer les tests et essayer la recherche de version dans une application emballée — couvre NOT-08 (inchangée) — vérification : `npm --prefix argos-desktop run check` et `node scripts/verifier-licences-npm.mjs --paquet argos-desktop` verts ; recherche de version aboutie sans erreur dans l'application emballée, constat daté sous « Preuves »

## 2. Seuil des dépendances livrées

- [ ] 2.1 `integration-continue.yml` : variable et étapes de design.md D2 pour l'IHM et le desktop — vérification : étape en échec avec le verrou d'avant 1.2, verte avec le nouveau
- [ ] 2.2 `publication-desktop.yml` : même variable, mêmes étapes — couvre INV-1 — vérification : valeurs identiques dans les deux fichiers (`git grep -n NPM_AUDIT_NIVEAU -- .github`)

## 3. Documentation

- [ ] 3.1 arc42 §8.11, guide de déploiement (publication du desktop) et `.claude/rules/deploiement-configuration.md` : les deux seuils et leurs décisions (2026-11-24, 2026-12-22) — vérification : `node scripts/verifier-docs.mjs` sans erreur

## 4. Vérifications d'intégration

- [ ] 4.1 Valider le changement — vérification : `openspec validate corriger-dependance-livree-desktop --strict` réussit
- [ ] 4.2 Contrôles des fichiers modifiés — vérification : `node .claude/scripts/verifier-changements.mjs` et `archgate check` sans erreur ; CI verte, installeur Linux compris

## Matrice de traçabilité

| Constat | Exigence / scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| AUD-DEP-40 (dépendance) | aucune (`skip_specs`) | D1 | 1.1, 1.2 | `npm audit --omit=dev`, `npm ls semver` | à faire |
| AUD-DEP-40 (comportement) | NOT-08 (inchangée) | D1 | 1.3 | `argos-desktop/test/mise-a-jour.test.js` ; application emballée | à faire |
| AUD-DEP-40 (seuil) | aucune | D2, INV-1 | 2.1, 2.2 | étapes `npm audit` des deux workflows | à faire |

## Preuves

Aucune à ce jour.

## Workflow follow-up

- Retirer la surcharge quand `electron-updater` demandera une version corrigée de `semver`.
- Mettre à jour le statut d'AUD-DEP-40 dans le prochain état d'audit.
- Archiver le changement uniquement sur demande explicite, après revue (`openspec archive corriger-dependance-livree-desktop`).
