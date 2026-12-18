# Tâches : mettre en cache les fichiers de l'IHM selon leur nature

## 1. En-têtes de cache

- [x] 1.1 Écrire d'abord le test du serveur — couvre ACC-26-S1 à S3 — vérification : en échec avant le code — preuve : `argos-server/src/test/java/io/argos/api/EnTetesCacheTest.java`, six cas en échec (page servie avec `public, immutable, max-age=86400`, fichier de build avec la même valeur), inscrit dans `src/test/tests-docker.txt`
- [x] 1.2 Poser les en-têtes (design.md D1, D2) — couvre ACC-26 — vérification : test de 1.1 vert — preuve : `argos-server/src/main/java/io/argos/api/EnTetesCache.java` ; `EnTetesCacheTest`, `EnTetesSecuriteTest`, `CompressionReponsesTest`, `CheminsPublicsTest`, `ModuleBoundariesTest`, `MethodesAtteintesEnProductionTest` verts
- [x] 1.3 Garder l'empreinte dans le nom des fichiers construits — couvre ACC-26-S2 — vérification : `npm --prefix argos-ui test` vert — preuve : `argos-ui/tests/noms-a-empreinte.test.mjs`
- [x] 1.4 Contrôler les en-têtes sur l'image construite — couvre ACC-26-S1, S2 — vérification : `e2e/tests/cache-ihm.spec.ts` vert dans le job « E2E et accessibilité sur l'image construite » de la pull request — preuve : job « E2E et accessibilité sur l'image construite » en succès sur la tête `66e8d511` de la pull request 347, fusionnée le 2026-12-16
- [x] 1.6 Revalider les fichiers sans empreinte (design.md D3) — couvre ACC-26-S4 — vérification : `EnTetesCacheTest` et `npm --prefix argos-ui test`, en échec avant le code puis verts — preuve : deux cas en échec (`public, immutable, max-age=86400`), puis `mvn clean verify` et tests de l'IHM verts
- [x] 1.5 Documentation : fiche `comptes-acces`, arc42 §8.1, `e2e/README.md` — vérification : `node scripts/verifier-docs.mjs` sans erreur — preuve : contrôle exécuté, aucune erreur

## 2. Vérifications d'intégration

- [x] 2.1 Valider le changement — vérification : `openspec validate mettre-en-cache-les-fichiers-de-l-ihm --strict` réussit
- [x] 2.2 CI de la pull request verte, `mvn clean verify` compris — preuve : sept contrôles en succès sur la tête `66e8d511` de la pull request 347 (serveur `mvn clean verify`, IHM, desktop, scripts et e2e, E2E sur l'image, migrations, SonarCloud) ; le contrôle des licences, sans changement de dépendance, est ignoré

## Matrice de traçabilité

| Exigence | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| ACC-26 | ACC-26-S1 | design.md D1, D2 | 1.1, 1.2, 1.4 | `EnTetesCacheTest`, `cache-ihm.spec.ts` | test serveur vert ; E2E dans la CI |
| ACC-26 | ACC-26-S2 | design.md D1, D2 | 1.1 à 1.4 | `EnTetesCacheTest`, `noms-a-empreinte.test.mjs`, `cache-ihm.spec.ts` | tests locaux verts ; E2E dans la CI |
| ACC-26 | ACC-26-S3 | design.md D1 | 1.1, 1.2 | `EnTetesCacheTest` | vert |
| ACC-26 | ACC-26-S4 | design.md D3 | 1.6 | `EnTetesCacheTest`, `noms-a-empreinte.test.mjs`, `cache-ihm.spec.ts` | tests locaux verts ; E2E dans la CI |

## Workflow follow-up

- Archiver le changement uniquement sur demande explicite, après revue (`openspec archive mettre-en-cache-les-fichiers-de-l-ihm`).
