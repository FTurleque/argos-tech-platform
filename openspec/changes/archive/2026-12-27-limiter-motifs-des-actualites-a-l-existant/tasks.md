# Tâches : limiter les motifs de la page « Actualités » aux éléments qui en portent

Partie touchée : Abonnements et profils, documentation durable. Aucun code de production n'est modifié.

## 1. Texte des exigences

- [x] 1.1 Relire PRF-23 face aux faits de `design.md`, « Exigences couvertes » — vérification : `openspec validate limiter-motifs-des-actualites-a-l-existant --strict` : valide le 2026-12-27
- [x] 1.2 Prouver chaque scénario ajouté par un test : PRF-23-S4 par `ActualitesParThemeTest#prf16S3S4ContenuDesSections`, existant ; PRF-23-S5 par `ActualitesParThemeTest#prf23S5ActualiteDUneSourceWebSansMotif`, ajouté, qui passe dès son écriture ; affichage des deux dans `argos-ui/tests/vues/actualites.spec.ts` — vérification : tests verts le 2026-12-27

## 2. Documentation durable

- [x] 2.1 Mettre à jour la fiche `docs/specifications/profils-veille.md` et la ligne `profils-veille` du registre, écrites comme après l'archivage ; l'inventaire OpenSpec et les liens vers l'archive relèvent de l'archivage — vérification : `node scripts/verifier-docs.mjs`, dont la seule erreur, « actif, cité comme archivé » pour ce changement, est levée par son archivage

## 3. Vérifications d'intégration

- [x] 3.1 `openspec validate --all --strict` et `node scripts/verifier-docs.mjs` — vérification : 44 éléments valides, 0 échec, le 2026-12-27 ; même réserve qu'en 2.1 pour la documentation

## Matrice de traçabilité

| Exigence | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| PRF-23 | — | design.md, D1 | 1.1 | `argos-server/src/main/java/io/argos/api/veille/ActualitesResource.java`, méthode `depuis` de `ActualiteVue` | écrit |
| PRF-23 | PRF-23-S4 | design.md, D1 | 1.2 | `ActualitesParThemeTest#prf16S3S4ContenuDesSections` ; `argos-ui/tests/vues/actualites.spec.ts` | vert |
| PRF-23 | PRF-23-S5 | design.md, D1 | 1.2 | `ActualitesParThemeTest#prf23S5ActualiteDUneSourceWebSansMotif` ; `argos-ui/tests/vues/actualites.spec.ts` | vert |

## Workflow follow-up

- Archiver le changement sur demande du porteur du projet.
