# Tâches : aligner le libellé « Mes abonnements » et le refus d'ABO-06-S1

Partie touchée : Abonnements et profils, documentation durable. Aucun code de production n'est modifié.

## 1. Texte des exigences

- [ ] 1.1 Relire ABO-13, ABO-06 face aux faits de `design.md`, « Exigences couvertes » — vérification : `openspec validate aligner-libelle-et-refus-des-abonnements --strict`

## 2. Documentation durable

- [ ] 2.1 Mettre à jour l'en-tête de `docs/specifications/abonnements-veille.md` et le registre à l'archivage — vérification : `node scripts/verifier-docs.mjs` sans erreur

## 3. Vérifications d'intégration

- [ ] 3.1 `openspec validate --all --strict` et `node scripts/verifier-docs.mjs` — vérification : aucun échec

## Matrice de traçabilité

| Exigence | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| ABO-13 | — | design.md, D1 | 1.1 | `argos-ui/src/contenu/navigation.ts:96` ; `argos-ui/src/views/AbonnementsView.vue:183` | écrit |
| ABO-06 | ABO-06-S1 | design.md, D1 | 1.1 | `argos-server/src/main/java/io/argos/api/SubscriptionResource.java:81`, `:88` ; ABO-09-S2 | écrit |

## Workflow follow-up

- Archiver le changement sur demande du porteur du projet.
