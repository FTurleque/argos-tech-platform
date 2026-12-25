# Tâches : écrire dans PERF-03 les listes exceptées du format paginé

Partie touchée : Socle transverse, documentation durable. Aucun code de production n'est modifié.

## 1. Texte des exigences

- [ ] 1.1 Relire PERF-03 face aux faits de `design.md`, « Exigences couvertes » — vérification : `openspec validate ecrire-exceptions-au-format-pagine --strict`
- [ ] 1.2 Écrire un test par scénario ajouté (PERF-03-S6) ; chacun passe dès son écriture, le code ne changeant pas — vérification : tests verts

## 2. Documentation durable

- [ ] 2.1 Mettre à jour l'en-tête de `docs/specifications/performance-api-mcp.md` et le registre à l'archivage — vérification : `node scripts/verifier-docs.mjs` sans erreur

## 3. Vérifications d'intégration

- [ ] 3.1 `openspec validate --all --strict` et `node scripts/verifier-docs.mjs` — vérification : aucun échec

## Matrice de traçabilité

| Exigence | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| PERF-03 | — | design.md, D1 | 1.1 | `docs/architecture/adr/ARCH-0059-surfaces-exposees-api-paginee-et-mcp-lecture-seule.md`, point 5 | écrit |
| PERF-03 | PERF-03-S6 | design.md, D1 | 1.2 | à écrire | absent |

## Workflow follow-up

- Archiver le changement sur demande du porteur du projet.
