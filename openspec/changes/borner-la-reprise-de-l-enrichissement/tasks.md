# Tâches : borner dans COL-04 la reprise de l'enrichissement par COL-15

Partie touchée : Collecte et signaux, documentation durable. Aucun code de production n'est modifié.

## 1. Texte des exigences

- [ ] 1.1 Relire COL-04 face aux faits de `design.md`, « Exigences couvertes » — vérification : `openspec validate borner-la-reprise-de-l-enrichissement --strict`

## 2. Documentation durable

- [ ] 2.1 Mettre à jour l'en-tête de `docs/specifications/collecte-avis-securite.md` et le registre à l'archivage — vérification : `node scripts/verifier-docs.mjs` sans erreur

## 3. Vérifications d'intégration

- [ ] 3.1 `openspec validate --all --strict` et `node scripts/verifier-docs.mjs` — vérification : aucun échec

## Matrice de traçabilité

| Exigence | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| COL-04 | — | design.md, D1 | 1.1 | COL-15 ; `argos-server/src/test/java/io/argos/chain/EnrichmentTest.java` | écrit |

## Workflow follow-up

- Archiver le changement sur demande du porteur du projet.
