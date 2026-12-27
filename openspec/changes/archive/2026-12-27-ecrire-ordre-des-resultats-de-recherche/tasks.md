# Tâches : écrire dans RCH-01 l'ordre des résultats que RCH-07-S2 lui attribue

Partie touchée : Veille web et recherche, documentation durable. Aucun code de production n'est modifié.

## 1. Texte des exigences

- [x] 1.1 Relire RCH-01 face aux faits de `design.md`, « Exigences couvertes » — vérification : `openspec validate ecrire-ordre-des-resultats-de-recherche --strict` valide ; la requête trie par rang, date puis identifiant
- [x] 1.2 Écrire un test par scénario ajouté (RCH-01-S3) et un test du départage par identifiant ; chacun passe dès son écriture, le code ne changeant pas — vérification : `RechercheVeilleTest`, 13 tests verts ; les deux échouent quand les tris par date et par identifiant sont retirés de la requête

## 2. Documentation durable

- [x] 2.1 Mettre à jour la fiche `docs/specifications/recherche-veille.md` et la ligne de la capacité au registre ; l'inventaire OpenSpec du registre est tenu à l'archivage — vérification : `node scripts/verifier-docs.mjs` : seule erreur, la mention « archivé » du registre, levée par l'archivage ; aucune avec la mention « en cours »

## 3. Vérifications d'intégration

- [x] 3.1 `openspec validate --all --strict` et `node scripts/verifier-docs.mjs` — vérification : 43 éléments valides, aucun échec ; documentation : même résultat que 2.1

## Matrice de traçabilité

| Exigence | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| RCH-01 | — | design.md, D1 | 1.1 | `argos-server/src/main/java/io/argos/signal/recherche/RechercheVeille.java:148` | écrit |
| RCH-01 | RCH-01-S3 | design.md, D1 | 1.2 | `RechercheVeilleTest#rch01S3PertinenceEgalePlusRecentDAbord` | écrit |
| RCH-01 | départage par identifiant | design.md, D1 | 1.2 | `RechercheVeilleTest#rch01PertinenceEtDateEgalesParIdentifiant` | écrit |

## Workflow follow-up

- Archiver le changement sur demande du porteur du projet.
