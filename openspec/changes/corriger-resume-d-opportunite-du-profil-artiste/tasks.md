# Tâches : corriger ART-07-S3 : le résumé d'une opportunité n'est pas produit par l'IA

Partie touchée : Abonnements et profils, documentation durable. Aucun code de production n'est modifié.

## 1. Texte des exigences

- [ ] 1.1 Relire ART-07 face aux faits de `design.md`, « Exigences couvertes » — vérification : `openspec validate corriger-resume-d-opportunite-du-profil-artiste --strict`

## 2. Documentation durable

- [ ] 2.1 Mettre à jour l'en-tête de `docs/specifications/profil-artiste.md` et le registre à l'archivage — vérification : `node scripts/verifier-docs.mjs` sans erreur

## 3. Vérifications d'intégration

- [ ] 3.1 `openspec validate --all --strict` et `node scripts/verifier-docs.mjs` — vérification : aucun échec

## Matrice de traçabilité

| Exigence | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| ART-07 | ART-07-S3 | design.md, D1 | 1.1 | `argos-server/src/main/java/io/argos/impact/ResumeOpportunite.java:10-18` | écrit |

## Workflow follow-up

- Archiver le changement sur demande du porteur du projet.
