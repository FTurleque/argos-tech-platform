# Tâches : corriger ART-07-S3 : le résumé d'une opportunité n'est pas produit par l'IA

Partie touchée : Abonnements et profils, documentation durable. Aucun code de production n'est modifié.

## 1. Texte des exigences

- [x] 1.1 Relire ART-07 face aux faits de `design.md`, « Exigences couvertes » — vérification : `openspec validate corriger-resume-d-opportunite-du-profil-artiste --strict` — preuve : change valide ; `profil-artiste.spec.ts` (24 tests), `StrategieDisciplineTerritoireTest` (8 tests) et `ProfilArtisteTest` (17 tests) réussis le 2026-12-27

## 2. Documentation durable

- [x] 2.1 Mettre à jour `docs/specifications/profil-artiste.md` : en-tête, règle ART-07, critères d'acceptation, écarts, traçabilité ; le registre `docs/specifications/README.md` et les liens vers l'archive relèvent de l'archivage — vérification : `node scripts/verifier-docs.mjs` sans erreur — preuve : aucune erreur le 2026-12-27

## 3. Vérifications d'intégration

- [x] 3.1 `openspec validate --all --strict` et `node scripts/verifier-docs.mjs` — vérification : aucun échec — preuve : 46 éléments valides, aucune erreur de documentation le 2026-12-27

## Matrice de traçabilité

| Exigence | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| ART-07 | ART-07-S1, ART-07-S2 | design.md, D1 | 1.1 | `argos-ui/tests/vues/profil-artiste.spec.ts`, « suivis » et « enregistrement des suivis » | réussi |
| ART-07 | ART-07-S3 | design.md, D1 | 1.1 | `argos-ui/tests/vues/profil-artiste.spec.ts`, « opportunité de l’adresse » ; `StrategieDisciplineTerritoireTest#art06LeGabaritDeResumeNeSePrononcePasSurLEligibilite` | réussi |

## Workflow follow-up

- Archiver le changement sur demande du porteur du projet.
