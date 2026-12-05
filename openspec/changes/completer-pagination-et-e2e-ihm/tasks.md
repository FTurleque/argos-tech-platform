# Tâches : compléter la pagination partagée et les parcours E2E de l'IHM

<!--
Sprint 4 (AUD-QUA-35, AUD-TST-36), skip_specs: true. Aucune migration Flyway, aucun ADR.
Constats : /docs/audit/2026-12-05/findings.md.
-->

## 1. Pagination partagée (AUD-QUA-35)

- [ ] 1.1 Fonction partagée du nombre de pages (design.md D2, RP-1), avec son test unitaire (total nul, total multiple de la taille, total non multiple, taille nulle), puis remplacer les six calculs (`DettesVersion.vue:17`, `SuggestionsEnAttente.vue:23`, `inventaire-listes.ts:174`, `veille-affichee.ts:165`, `recherche-criteres.ts:176-179`, `RadarView.vue:101`) — couvre AUD-QUA-35 — vérification : `grep -rn "Math.ceil" argos-ui/src` ne relève plus de calcul de pages ; `npm --prefix argos-ui test` vert, avec l'attendu de `recherche.test.mjs:97` changé et motivé (design.md D2)
- [ ] 1.2 Étendre `PaginationListe.vue` des props `position` et `annonce` (design.md D1) et compléter son test (position fournie, région vivante, `aria-disabled` aux bornes et pendant un chargement, clic ignoré) — couvre AUD-QUA-35, RP-2 — vérification : test du composant écrit avant l'extension et en échec, puis vert ; `argos-ui/tests/vues/radar.spec.ts` vert
- [ ] 1.3 Employer le composant dans `ComposantsInventories.vue` (et retirer sa CSS de pagination), `VeilleView.vue` et `RechercheView.vue` (passage de `disabled` à `aria-disabled`) ; adapter `argos-ui/tests/inventaire-listes.test.mjs:219-232` à l'attribut `data-page` sans retirer la vérification d'`aria-disabled` à chaque borne — couvre AUD-QUA-35, RP-2 — vérification : `grep -rn "class=\"pagination\"\|class=\"card pagination\"" argos-ui/src` ne relève que `PaginationListe.vue` ; `npm --prefix argos-ui test`, `run typecheck`, `run build` verts
- [ ] 1.4 Parcours clavier de la recherche : dans `e2e/tests/recherche.spec.ts`, « Page précédente » reste focalisable à la page 1 et porte `aria-disabled="true"` — couvre RP-2 — vérification : le test échoue avant 1.3 (bouton `disabled`) et passe après ; `e2e/tests/inventaire.spec.ts` et `veille.spec.ts` verts

## 2. Parcours E2E de l'écran d'intégrité et du radar (AUD-TST-36)

- [ ] 2.1 Jeu de données du radar : script SQL sous `e2e/donnees/` (espace dédié, au moins 51 dettes de version et 51 suggestions en attente, identifiants fixes, idempotent) et fonction de préparation dans `e2e/support/donnees.ts`, appelée par la préparation du projet `portail-web` — couvre PERF-04-S5, PERF-06-S2 — vérification : sur la pile E2E, `GET /api/v1/radar/espaces/{id}/dettes` et `…/suggestions` rendent `total` > 50
- [ ] 2.2 Ajouter à `e2e/tests/accessibilite-ecrans.spec.ts` le test de l'écran « Intégrité des impacts » (`alice`, administrateur plateforme : rapport affiché ; puis un compte sans ce droit : refus sans chiffre) et le test du radar (dettes puis suggestions, avant et après « Page suivante »), chacun audité par `auditerZone` (design.md D3) ; mettre à jour le commentaire d'en-tête de la spec — couvre COR-15, PERF-04-S5, PERF-06-S2, AUD-TST-36 — vérification : `npm --prefix e2e test` (projet `portail-web`, spec `accessibilite-ecrans.spec.ts`) vert localement ou dans le job `e2e` de la CI, captures à 320 px produites
- [ ] 2.3 Corriger dans l'IHM tout écart d'accessibilité révélé par 2.2 (contraste, ordre de tabulation, débordement à 320 px), sans modifier les seuils de `audit-accessibilite.ts` — vérification : 2.2 vert ; `git diff e2e/support/audit-accessibilite.ts` vide
- [ ] 2.4 Documentation : `/e2e/README.md` (paragraphe de `accessibilite-ecrans.spec.ts` et table des parcours, avec les scénarios couverts), arc42 §8 (`/docs/architecture/arc42/08-concepts-transverses.md`, écrans audités), preuves dans `/docs/specifications/correlation-impact.md` (COR-15) et `/docs/specifications/performance-api-mcp.md` (PERF-04-S5, PERF-06-S2) — vérification : `node scripts/verifier-docs.mjs` sans erreur

## 3. Vérifications d'intégration

- [ ] 3.1 Valider le changement — vérification : `openspec validate completer-pagination-et-e2e-ihm --strict` réussit
- [ ] 3.2 IHM (`npm --prefix argos-ui test`, `run typecheck`, `run build`), E2E complet du projet `portail-web` et contrôles documentaires — vérification : tout est vert, job `e2e` de la CI compris

## Matrice de traçabilité

| Constat / exigence | Scénario ou invariant | Conception | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| AUD-QUA-35 | RP-1 | D2 | 1.1 | test de la fonction partagée ; `argos-ui/tests/recherche.test.mjs` | à écrire / à adapter |
| AUD-QUA-35 | RP-2 (composant) | D1 | 1.2, 1.3 | test de `PaginationListe` ; `argos-ui/tests/inventaire-listes.test.mjs` ; `argos-ui/tests/vues/radar.spec.ts` | à écrire / à adapter |
| AUD-QUA-35 | RP-2 (recherche au clavier) | D1 | 1.4 | `e2e/tests/recherche.spec.ts` | à écrire |
| AUD-TST-36, COR-15 | écran d'intégrité, droit et refus | D3 | 2.2 | `e2e/tests/accessibilite-ecrans.spec.ts` | à écrire |
| AUD-TST-36, PERF-04 | PERF-04-S5 (dettes par pages dans le radar) | D3 | 2.1, 2.2 | `e2e/tests/accessibilite-ecrans.spec.ts` | à écrire |
| AUD-TST-36, PERF-06 | PERF-06-S2 (suggestions en attente par pages) | D3 | 2.1, 2.2 | `e2e/tests/accessibilite-ecrans.spec.ts` | à écrire |

## Preuves

Aucune à la rédaction (2026-12-05).

## Workflow follow-up

- Mettre à jour le statut d'AUD-QUA-35 et d'AUD-TST-36 dans le prochain état d'audit.
- Archiver le changement uniquement sur demande explicite, après revue (`openspec archive completer-pagination-et-e2e-ihm`).
