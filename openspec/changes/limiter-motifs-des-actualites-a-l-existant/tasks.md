# Tâches : limiter les motifs de la page « Actualités » aux éléments qui en portent

Partie touchée : Abonnements et profils, documentation durable. Aucun code de production n'est modifié.

## 1. Texte des exigences

- [ ] 1.1 Relire PRF-23 face aux faits de `design.md`, « Exigences couvertes » — vérification : `openspec validate limiter-motifs-des-actualites-a-l-existant --strict`
- [ ] 1.2 Écrire un test par scénario ajouté (PRF-23-S4, PRF-23-S5) ; chacun passe dès son écriture, le code ne changeant pas — vérification : tests verts

## 2. Documentation durable

- [ ] 2.1 Mettre à jour l'en-tête de `docs/specifications/profils-veille.md` et le registre à l'archivage — vérification : `node scripts/verifier-docs.mjs` sans erreur

## 3. Vérifications d'intégration

- [ ] 3.1 `openspec validate --all --strict` et `node scripts/verifier-docs.mjs` — vérification : aucun échec

## Matrice de traçabilité

| Exigence | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| PRF-23 | — | design.md, D1 | 1.1 | `argos-server/src/main/java/io/argos/api/veille/ActualitesResource.java`, méthode `depuis` de `ActualiteVue` | écrit |
| PRF-23 | PRF-23-S4 | design.md, D1 | 1.1 | `argos-server/src/test/java/io/argos/api/veille/ActualitesParThemeTest.java:332` ; `argos-ui/src/contenu/ElementActualite.vue:58` | écrit |
| PRF-23 | PRF-23-S5 | design.md, D1 | 1.2 | à écrire | absent |

## Workflow follow-up

- Archiver le changement sur demande du porteur du projet.
