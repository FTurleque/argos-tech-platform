# Tâches : corriger la dépendance vulnérable livrée avec le client desktop

<!-- Sprint 1 de l'audit du 2026-12-22 (AUD-DEP-40), skip_specs: true. À livrer avant les recettes desktop de `recetter-deploiement-nas-et-postes`. -->

## 1. Dépendance

- [x] 1.1 Relever l'échec avant correction : `npm audit --omit=dev --audit-level=moderate` dans `argos-desktop` — vérification : code non nul et avis GHSA-rfgr-cjwv-66j6 sous « Preuves »
- [x] 1.2 Ajouter la surcharge de design.md D1 et régénérer le verrou sans autre montée de version — vérification : `git diff argos-desktop/package-lock.json` limité à `semver` ; `npm ls semver` : 7.8.6 ou plus sous `electron-updater` ; la commande de 1.1 réussit
- [x] 1.3 Rejouer les tests et essayer la recherche de version dans une application emballée — couvre NOT-08 (inchangée) — vérification : `npm --prefix argos-desktop run check` et `node scripts/verifier-licences-npm.mjs --paquet argos-desktop` verts ; recherche de version aboutie sans erreur dans l'application emballée, constat daté sous « Preuves »
- [x] 1.4 Refuser une dépendance obligatoire livrée marquée `dev` ou `devOptional` dans le verrou (design.md D3) et régénérer celui du desktop — couvre INV-2 — vérification : `node --test scripts/verifier-licences-npm.test.mjs` ; `node scripts/verifier-licences-npm.mjs --paquet argos-desktop` en échec avant, vert après ; l'audit de 1.1 échoue sur un verrou d'essai où `semver` racine vaut 7.7.4

## 2. Seuil des dépendances livrées

- [x] 2.1 `integration-continue.yml` : variable et étapes de design.md D2 pour l'IHM et le desktop — vérification : étape en échec avec le verrou d'avant 1.2, verte avec le nouveau
- [x] 2.2 `publication-desktop.yml` : même variable, mêmes étapes — couvre INV-1 — vérification : valeurs identiques dans les deux fichiers (`git grep -n NPM_AUDIT_NIVEAU -- .github`)

## 3. Documentation

- [x] 3.1 arc42 §8.11, guide de déploiement (publication du desktop), `README.md` (vérifications locales) et `.claude/rules/deploiement-configuration.md` : les deux seuils et leurs décisions (2026-11-24, 2026-12-22) — vérification : `node scripts/verifier-docs.mjs` sans erreur

## 4. Vérifications d'intégration

- [x] 4.1 Valider le changement — vérification : `openspec validate corriger-dependance-livree-desktop --strict` réussit
- [x] 4.2 Contrôles des fichiers modifiés — vérification : `node .claude/scripts/verifier-changements.mjs` et `archgate check` sans erreur ; CI verte, installeur Linux compris

## Matrice de traçabilité

| Constat | Exigence / scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| AUD-DEP-40 (dépendance) | aucune (`skip_specs`) | D1 | 1.1, 1.2 | `npm audit --omit=dev`, `npm ls semver` | faite (2026-12-23) |
| AUD-DEP-40 (marques du verrou) | aucune | D3, INV-2 | 1.4 | `scripts/verifier-licences-npm.test.mjs` ; audit d'un verrou d'essai | faite (2026-12-23) |
| AUD-DEP-40 (comportement) | NOT-08 (inchangée) | D1 | 1.3 | `argos-desktop/test/mise-a-jour.test.js` ; application emballée | faite (2026-12-23) |
| AUD-DEP-40 (seuil) | aucune | D2, INV-1 | 2.1, 2.2 | étapes `npm audit` des deux workflows | faite (2026-12-23), CI comprise |

## Preuves

Relevées le 2026-12-23 sur un poste Windows 10 (Node.js 24.18.0, npm 11.16.0) ; la CI emploie Node.js 22.

- **1.1** — `npm audit --omit=dev --audit-level=moderate` dans `argos-desktop`, verrou d'origine : code 1, 2 vulnérabilités modérées, `semver 7.0.0 - 7.8.5`, GHSA-rfgr-cjwv-66j6, sous `electron-updater` 6.8.12.
- **1.2** — verrou : l'entrée `node_modules/electron-updater/node_modules/semver` (7.7.4) et la marque `dev` de `node_modules/semver` disparaissent, sans autre changement ; `electron-updater` emploie `semver` 7.8.6 de la racine. `npm ci --ignore-scripts` accepte le verrou ; `npm ls semver --omit=dev` : 7.8.6. La commande de 1.1 : code 0, 0 vulnérabilité ; ce résultat porte bien sur `semver`, comme le montre 1.4.
- **1.3** — `npm --prefix argos-desktop run check` : 160 tests réussis ; `node scripts/verifier-licences-npm.mjs --paquet argos-desktop` : 16 dépendances livrées, code 0. Application construite par `electron-builder --win --dir --publish never` : `app.asar` contient `electron-updater` 6.8.12 et `semver` 7.8.6. Lancée avec un profil isolé (`--user-data-dir`), son journal porte `Checking for update`, puis `Update for version 0.4.0 is not available (latest version: 0.4.0, downgrade is disallowed)`, sans erreur : la version publiée est lue sur GitHub et comparée par `semver` 7.8.6.
  - Limites : la cible `--dir` n'écrit pas `app-update.yml`, que seul l'installeur NSIS reçoit ; l'essai l'a créé à partir de `build.publish` d'`argos-desktop/package.json`. Aucune version plus récente que 0.4.0 n'est publiée : l'annonce n'est couverte que par `argos-desktop/test/mise-a-jour.test.js`.
- **1.4** — test unitaire en échec avant l'ajout du contrôle (export absent), 9 tests réussis après. `verifier-licences-npm.mjs` : code 1 (`semver 7.8.6`) sur le verrou où `node_modules/semver` porte `dev`, code 0 après `npm install --package-lock-only --ignore-scripts`, qui ne retire que cette marque ; code 0 pour `argos-ui`. Verrou d'essai (`semver` racine ramené à 7.7.4), commande de 1.1 : code 1 et GHSA-rfgr-cjwv-66j6 sans marque, code 0 avec `dev`, code 1 avec `devOptional`.
- **2.1** — commande de l'étape rejouée en local : code 1 avec le `package.json` et le verrou d'avant 1.2, code 0 avec les nouveaux, `semver` compris dans l'audit (1.4), et dans `argos-ui`. L'étape `high` réussit dans les trois cas : elle ne voit pas l'avis.
- **2.2** — `git grep -n NPM_AUDIT_NIVEAU -- .github` : `high` et `moderate` dans les deux workflows.
- **3.1** — `node scripts/verifier-docs.mjs` : code 0.
- **4.1** — `openspec validate corriger-dependance-livree-desktop --strict` : valide.
- **4.2** — `node .claude/scripts/verifier-changements.mjs` : 0 commande en échec ; `archgate check` : code 0, mais aucune règle évaluée (`total: 0`), ce qui ne prouve pas une conformité ; aucun ADR n'est modifié. [Exécution de la pull request 390](https://github.com/FTurleque/argos-tech-platform/actions/runs/51244762698) au commit `823fd70f` : tous les contrôles exigés verts, job « Licences des dépendances du serveur » ignoré ; le [job desktop](https://github.com/FTurleque/argos-tech-platform/actions/runs/51244762698/job/158289544586) construit l'installeur Linux et réussit l'étape « npm audit des dépendances livrées ».

## Workflow follow-up

- Retirer la surcharge quand `electron-updater` demandera une version corrigée de `semver`.
- Mettre à jour le statut d'AUD-DEP-40 dans le prochain état d'audit.
- Archiver le changement uniquement sur demande explicite, après revue (`openspec archive corriger-dependance-livree-desktop`).
