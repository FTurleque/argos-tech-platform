# Tâches : écrire dans RCH-01 l'ordre des résultats que RCH-07-S2 lui attribue

Partie touchée : Veille web et recherche, documentation durable. Aucun code de production n'est modifié.

## 1. Texte des exigences

- [ ] 1.1 Relire RCH-01 face aux faits de `design.md`, « Exigences couvertes » — vérification : `openspec validate ecrire-ordre-des-resultats-de-recherche --strict`
- [ ] 1.2 Écrire un test par scénario ajouté (RCH-01-S3) ; chacun passe dès son écriture, le code ne changeant pas — vérification : tests verts

## 2. Documentation durable

- [ ] 2.1 Mettre à jour l'en-tête de `docs/specifications/recherche-veille.md` et le registre à l'archivage — vérification : `node scripts/verifier-docs.mjs` sans erreur

## 3. Vérifications d'intégration

- [ ] 3.1 `openspec validate --all --strict` et `node scripts/verifier-docs.mjs` — vérification : aucun échec

## Matrice de traçabilité

| Exigence | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| RCH-01 | — | design.md, D1 | 1.1 | `argos-server/src/main/java/io/argos/signal/recherche/RechercheVeille.java:148` | écrit |
| RCH-01 | RCH-01-S3 | design.md, D1 | 1.2 | à écrire | absent |

## Workflow follow-up

- Archiver le changement sur demande du porteur du projet.
