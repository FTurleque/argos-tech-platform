# Tâches : écrire dans PERF-03 les listes exceptées du format paginé

Partie touchée : Socle transverse, documentation durable. Aucun code de production n'est modifié.

## 1. Texte des exigences

- [x] 1.1 Relire PERF-03 face aux faits de `design.md`, « Exigences couvertes » — preuve : quatre exceptions trouvées dans le code, `openspec validate ecrire-exceptions-au-format-pagine --strict` valide
- [x] 1.2 Écrire un test par scénario ajouté (PERF-03-S6) ; chacun passe dès son écriture, le code ne changeant pas — preuve : `ListesPagineesTest#alertesExcepteesDuFormatPagine` vert, et rouge quand la réponse devient une page ou que `limite` est ignorée

## 2. Documentation durable

- [x] 2.1 Mettre à jour `docs/specifications/performance-api-mcp.md` et la ligne de la capacité au registre ; l'inventaire OpenSpec et les liens vers l'archive sont tenus par le pilote à l'archivage — preuve : `node scripts/verifier-docs.mjs` : aucune erreur, sauf RI-9 sur la ligne du registre, qui dit le changement archivé avant son archivage

## 3. Vérifications d'intégration

- [x] 3.1 `openspec validate --all --strict` et `node scripts/verifier-docs.mjs` — preuve : 45 éléments valides ; documentation sans erreur, sauf l'écart RI-9 de la tâche 2.1, que l'archivage lève (aucune erreur avec la mention « en cours »)

## Matrice de traçabilité

| Exigence | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| PERF-03 | — | design.md, D1 | 1.1 | `docs/architecture/adr/ARCH-0059-surfaces-exposees-api-paginee-et-mcp-lecture-seule.md`, point 5 | écrit |
| PERF-03 | PERF-03-S6 | design.md, D1 | 1.2 | `argos-server/src/test/java/io/argos/api/ListesPagineesTest.java`, `alertesExcepteesDuFormatPagine` | vert |

## Workflow follow-up

- Archiver le changement sur demande du porteur du projet.
