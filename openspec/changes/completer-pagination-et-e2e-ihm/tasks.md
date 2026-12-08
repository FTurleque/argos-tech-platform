# Tâches : compléter la pagination partagée et les parcours E2E de l'IHM

<!--
Sprint 4 (AUD-QUA-35, AUD-TST-36), skip_specs: true. Aucune migration Flyway, aucun ADR.
Constats : /docs/audit/2026-12-05/findings.md.
-->

## 1. Pagination partagée (AUD-QUA-35)

- [x] 1.1 Fonction partagée du nombre de pages (design.md D2, RP-1), avec son test unitaire (total nul, total multiple de la taille, total non multiple, taille nulle), puis remplacer les six calculs (`DettesVersion.vue:17`, `SuggestionsEnAttente.vue:23`, `inventaire-listes.ts:174`, `veille-affichee.ts:165`, `recherche-criteres.ts:176-179`, `RadarView.vue:101`) — couvre AUD-QUA-35 — vérification : `grep -rn "Math.ceil" argos-ui/src` ne relève plus de calcul de pages ; `npm --prefix argos-ui test` vert, avec l'attendu de `recherche.test.mjs:97` changé et motivé (design.md D2)
- [x] 1.2 Étendre `PaginationListe.vue` des props `position` et `annonce` (design.md D1) et compléter son test (position fournie, région vivante, `aria-disabled` aux bornes et pendant un chargement, clic ignoré) — couvre AUD-QUA-35, RP-2 — vérification : test du composant écrit avant l'extension et en échec, puis vert ; `argos-ui/tests/vues/radar.spec.ts` vert
- [x] 1.3 Employer le composant dans `ComposantsInventories.vue` (et retirer sa CSS de pagination), `VeilleView.vue` et `RechercheView.vue` (passage de `disabled` à `aria-disabled`) ; adapter `argos-ui/tests/inventaire-listes.test.mjs:219-232` à l'attribut `data-page` sans retirer la vérification d'`aria-disabled` à chaque borne — couvre AUD-QUA-35, RP-2 — vérification : `grep -rn "class=\"pagination\"\|class=\"card pagination\"" argos-ui/src` ne relève que `PaginationListe.vue` ; `npm --prefix argos-ui test`, `run typecheck`, `run build` verts
- [x] 1.4 Parcours clavier de la recherche : dans `argos-ui/tests/vues/recherche.spec.ts`, « Page précédente » reste focalisable à la page 1, porte `aria-disabled="true"` sans `disabled` et son clic reste sans effet — couvre RP-2 — vérification : le test échoue avant 1.3 (bouton `disabled`) et passe après ; le jeu E2E de la recherche ne produit pas plus de 20 résultats, d'où un test de vue et non de `e2e/tests/recherche.spec.ts`

## 2. Parcours E2E de l'écran d'intégrité et du radar (AUD-TST-36)

- [x] 2.1 Jeu de données du radar : script SQL sous `e2e/donnees/` (espace dédié, au moins 51 dettes de version et 51 suggestions en attente, identifiants fixes, idempotent) et fonction de préparation dans `e2e/support/donnees.ts`, appelée par la préparation du projet `portail-web` — couvre PERF-04-S5, PERF-06-S2 — vérification : sur la pile E2E, `GET /api/v1/radar/espaces/{id}/dettes` et `…/suggestions` rendent `total` > 50
- [x] 2.2 Ajouter à `e2e/tests/accessibilite-ecrans.spec.ts` le test de l'écran « Intégrité des impacts » (`alice`, administrateur plateforme : rapport affiché ; puis un compte sans ce droit : refus sans chiffre) et le test du radar (dettes puis suggestions, avant et après « Page suivante »), chacun audité par `auditerZone` (design.md D3) ; mettre à jour le commentaire d'en-tête de la spec — couvre COR-15, PERF-04-S5, PERF-06-S2, AUD-TST-36 — vérification : `npm --prefix e2e test` (projet `portail-web`, spec `accessibilite-ecrans.spec.ts`) vert localement ou dans le job `e2e` de la CI, captures à 320 px produites
- [x] 2.3 Corriger dans l'IHM tout écart d'accessibilité révélé par 2.2 (contraste, ordre de tabulation, débordement à 320 px), sans modifier les seuils de `audit-accessibilite.ts` — vérification : 2.2 vert ; `git diff e2e/support/audit-accessibilite.ts` vide
- [x] 2.4 Documentation : `/e2e/README.md` (paragraphe de `accessibilite-ecrans.spec.ts` et table des parcours, avec les scénarios couverts), arc42 §8 (`/docs/architecture/arc42/08-concepts-transverses.md`, écrans audités), preuves dans `/docs/specifications/correlation-impact.md` (COR-15) et `/docs/specifications/performance-api-mcp.md` (PERF-04-S5, PERF-06-S2) — vérification : `node scripts/verifier-docs.mjs` sans erreur

## 3. Vérifications d'intégration

- [x] 3.1 Valider le changement — vérification : `openspec validate completer-pagination-et-e2e-ihm --strict` réussit
- [x] 3.2 IHM (`npm --prefix argos-ui test`, `run typecheck`, `run build`), E2E complet du projet `portail-web` et contrôles documentaires — vérification : tout est vert, job `e2e` de la CI compris

## Matrice de traçabilité

| Constat / exigence | Scénario ou invariant | Conception | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| AUD-QUA-35 | RP-1 | D2 | 1.1 | `argos-ui/tests/pagination.test.mjs` ; `argos-ui/tests/recherche.test.mjs` | prouvée |
| AUD-QUA-35 | RP-2 (composant) | D1 | 1.2, 1.3 | `argos-ui/tests/vues/pagination-liste.spec.ts` ; `argos-ui/tests/inventaire-listes.test.mjs` ; `argos-ui/tests/vues/radar.spec.ts` | prouvée |
| AUD-QUA-35 | RP-2 (recherche au clavier) | D1 | 1.4 | `argos-ui/tests/vues/recherche.spec.ts` | prouvée |
| AUD-TST-36, COR-15 | écran d'intégrité, droit et refus | D3 | 2.2 | `e2e/tests/accessibilite-ecrans.spec.ts` | prouvée par le job `e2e` de la CI (2026-12-08) |
| AUD-TST-36, PERF-04 | PERF-04-S5 (dettes par pages dans le radar) | D3 | 2.1, 2.2 | `e2e/tests/accessibilite-ecrans.spec.ts` | prouvée par le job `e2e` de la CI (2026-12-08) |
| AUD-TST-36, PERF-06 | PERF-06-S2 (suggestions en attente par pages) | D3 | 2.1, 2.2 | `e2e/tests/accessibilite-ecrans.spec.ts` | prouvée par le job `e2e` de la CI (2026-12-08) |

## Preuves

- 2026-12-07 : `node .claude/scripts/verifier-changements.mjs` vert (nommage, documentation, typage E2E, `npm --prefix argos-ui test`, typage, construction). `grep -rn "Math.ceil" argos-ui/src` ne relève que `api/pagination.ts` ; `tests/pagination.test.mjs` garde cette règle.
- Parcours E2E d'intégrité et de radar : non exécutés localement (le port 8180 de la pile `quarkus:dev` est pris par un autre processus du poste) ; leur preuve est celle du job `e2e` de la CI.
- 2026-12-08 : le job « E2E et accessibilité sur l'image construite » est vert sur la tête de la PR #204 (d0258053), ainsi que tous les autres jobs de l'intégration continue ; les parcours d'intégrité et de radar n'ont donc révélé aucun écart d'accessibilité (2.3) et le contrôle complet est vert (3.2). `e2e/support/audit-accessibilite.ts` n'a pas changé.

## Motif du maintien

Changement livré, maintenu actif jusqu'à la demande explicite d'archivage du porteur du projet (règle d'archivage d'OpenSpec) : toutes les tâches sont cochées et leurs preuves consignées ci-dessus (tests de pagination de l'IHM, parcours `e2e/tests/accessibilite-ecrans.spec.ts` vert dans le job `e2e` de la CI le 2026-12-08).

## Workflow follow-up

- Mettre à jour le statut d'AUD-QUA-35 et d'AUD-TST-36 dans le prochain état d'audit.
- Archiver le changement uniquement sur demande explicite, après revue (`openspec archive completer-pagination-et-e2e-ihm`).
