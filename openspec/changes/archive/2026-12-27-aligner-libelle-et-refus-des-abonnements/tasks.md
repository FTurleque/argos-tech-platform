# Tâches : aligner le libellé « Mes abonnements » et le refus d'ABO-06-S1

Partie touchée : Abonnements et profils, documentation durable. Aucun code de production n'est modifié.

## 1. Texte des exigences

- [x] 1.1 Relire ABO-13, ABO-06 face aux faits de `design.md`, « Exigences couvertes » — vérification : `openspec validate aligner-libelle-et-refus-des-abonnements --strict` — preuve : change valide ; `SubscriptionTest` (30 tests), `navigation-entrees.test.mjs` (13 tests) et les vues `abonnements`, `veille` et `navigation` (79 tests) réussis le 2026-12-27

## 2. Documentation durable

- [x] 2.1 Mettre à jour `docs/specifications/abonnements-veille.md` : en-tête, libellé « Mes abonnements », refus 403 d'ABO-06, traçabilité ; le registre `docs/specifications/README.md` et les liens vers l'archive relèvent de l'archivage — vérification : `node scripts/verifier-docs.mjs` sans erreur — preuve : aucune erreur le 2026-12-27

## 3. Vérifications d'intégration

- [x] 3.1 `openspec validate --all --strict` et `node scripts/verifier-docs.mjs` — vérification : aucun échec — preuve : 48 éléments valides, aucune erreur de documentation le 2026-12-27

## Matrice de traçabilité

| Exigence | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| ABO-13 | ABO-13-S1 à ABO-13-S4 | design.md, D1 | 1.1 | `argos-ui/tests/vues/abonnements.spec.ts` ; `argos-ui/tests/navigation-entrees.test.mjs` ; `argos-ui/tests/vues/veille.spec.ts` | réussi |
| ABO-06 | ABO-06-S1 | design.md, D1 | 1.1 | `SubscriptionTest#abo06SeulLAdministrateurDeLEspaceCreeUnAbonnementTeam` ; ABO-09-S2 | réussi |
| ABO-06 | ABO-06-S2, ABO-06-S3 (texte inchangé) | design.md, D1 | 1.1 | `SubscriptionTest#abo06TeamObligatoireNonQuittableEtFacultatifQuittable` | réussi ; le test lit la liste des abonnements, pas la veille citée par ABO-06-S2 |

## Workflow follow-up

- Archiver le changement sur demande du porteur du projet.
