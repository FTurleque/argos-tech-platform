# Conception : compléter la pagination partagée et les parcours E2E de l'IHM

<!-- Statuts : [EXIGENCE] [EXISTANT] [DÉCISION] [PROPOSITION] [QUESTION] — légende : /docs/specifications/README.md#statuts-des-informations. -->

**Niveau de conception** : allégée — factorisation de l'IHM et parcours de test ; seules les sections utiles sont remplies.

## Contexte technique

- `PaginationListe.vue` : props `page`, `pages`, `libelle` (nom de la navigation), `champ` (`data-champ` de la position), `chargement` ; événement `page` ; boutons `data-page="precedente|suivante"` à `aria-disabled` ; rien n'est rendu sous deux pages ; position « Page N sur M » dans un `span` [EXISTANT — `contenu/PaginationListe.vue:7-52`].
- Les trois navigations manuelles reproduisent la même structure, avec : la position de `libellePage` (`ComposantsInventories.vue:25`, `:68`, `data-champ="position-page"`) ; une région vivante `<output data-champ="position-veille" aria-live="polite">` et la classe `card` (`VeilleView.vue:232-250`) ; des boutons `disabled` sans `data-champ` (`RechercheView.vue:407-423`) [EXISTANT].
- Le focus après un changement de page est géré par chaque vue (tableau de l'inventaire, titre de « Ma veille ») et reste hors du composant [EXISTANT — `VeilleView.vue:138-153`, `e2e/tests/inventaire.spec.ts:93-112`].
- `auditerZone(page, sélecteur, textesMin)` enchaîne contrastes, parcours clavier et redistribution à 320 px [EXISTANT — `e2e/support/audit-accessibilite.ts:105-110`]. Les jeux de données E2E sont des scripts SQL appliqués par `sql()` (`e2e/support/donnees.ts:52`) [EXISTANT].

Motivation : proposal.md.

## Exigences couvertes

Non applicable — `skip_specs: true` ; le changement traite AUD-QUA-35 et AUD-TST-36 et apporte des preuves E2E à COR-15, PERF-04-S5 et PERF-06-S2.

## Objectifs et non-objectifs

**Objectifs :**
- Une seule écriture de la navigation de pages et du nombre de pages dans l'IHM.
- Boutons de page toujours focalisables, partout.
- Écran d'intégrité et radar paginé mesurés sur la pile réelle.

**Non-objectifs :**
- Changer les libellés visibles des positions de l'inventaire et de « Ma veille ».
- Déplacer la gestion du focus après changement de page dans le composant.

## Composants impactés, responsabilités et frontières

| Composant | Responsabilité dans ce changement | Ne doit pas | Statut |
|---|---|---|---|
| Couche contenu de l'IHM (`PaginationListe.vue`) | navigation de pages, libellé de position fourni par la liste, annonce facultative | lire l'API ; déplacer le focus | modifié |
| Couche contenu (fonction partagée du nombre de pages, module `contenu/` ou `api/`) | nombre de pages d'un total et d'une taille | — | nouveau |
| Vues inventaire, « Ma veille », recherche, radar | emploient le composant et la fonction | recopier la navigation | modifié |
| E2E (`accessibilite-ecrans.spec.ts`, jeu du radar) | deux parcours audités | modifier des données hors du jeu préparé | modifié |

## Modèle de domaine et invariants

- RP-1 : le nombre de pages vaut `max(1, ⌈total / max(1, taille)⌉)` pour un total positif ou nul ; les appelants qui affichent « aucun résultat » le décident sur le total, pas sur le nombre de pages.
- RP-2 : aucun bouton de page de l'IHM ne porte l'attribut `disabled` ; aux bornes ou pendant un chargement il porte `aria-disabled="true"` et ne déclenche rien.

## Traitements et interactions

Non applicable — aucune interaction nouvelle ; chaque vue garde sa lecture de page et son focus.

## États et transitions

Non applicable.

## Contrats d'interface

Contrat du composant [PROPOSITION] : props existantes, plus `position` (texte facultatif, à défaut « Page N sur M ») et `annonce` (booléen facultatif : la position est rendue dans une région vivante `<output aria-live="polite">`). Les attributs non déclarés (`class`, par exemple `card` dans « Ma veille ») passent à l'élément racine, comportement par défaut de Vue.

## Persistance et intégrité

Non applicable côté produit. Jeu E2E du radar : un espace dédié, des projets et composants assez nombreux pour au moins 51 dettes de version, et au moins 51 suggestions en attente (taille de page par défaut 50, ADR-0040), inséré par un script SQL du même modèle que `e2e/donnees/inventaire.sql`.

## Transactions, concurrence et idempotence

Le jeu E2E est idempotent (identifiants fixes, insertion conditionnelle), comme les jeux existants.

## Sécurité et isolation

Le parcours d'intégrité emploie `alice` (administrateur plateforme) ; un second passage avec un compte sans ce droit mesure l'écran de refus (aucun chiffre affiché, `IntegriteImpactsView.vue:1-4`).

## Gestion des erreurs et reprise

Non applicable.

## Observabilité

Non applicable — captures à 320 px produites par `auditerZone` dans les sorties de test.

## Performance et stratégie de mesure

Non applicable.

## Compatibilité, migration et retour arrière

Aucune donnée ni contrat. Retour arrière : `git revert`.

## Décisions, alternatives et compromis

### D1 — Étendre le composant au lieu de changer les libellés

- **Statut** : [PROPOSITION] — action d'AUD-QUA-35.
- **Choix** : props `position` et `annonce` (« Contrats d'interface ») ; inventaire avec `champ="position-page"` et le libellé de `libellePage` ; « Ma veille » avec `champ="position-veille"`, `annonce` et la classe `card` ; recherche avec le libellé actuel et un `champ` nouveau.
- **Justification** : les libellés et l'annonce de « Ma veille » sont des comportements visibles éprouvés (tests Vitest, E2E) ; le composant garde une seule écriture des boutons.
- **Alternatives écartées** : un emplacement (`slot`) pour la position — laisse chaque vue réécrire le balisage de la position ; uniformiser tous les libellés sur « Page N sur M » — change l'annonce de « Ma veille » et le libellé de l'inventaire, hors du constat.
- **Compromis** : deux props de plus.
- **ADR** : non : décision locale.

### D2 — Une fonction partagée du nombre de pages

- **Statut** : [PROPOSITION] — action d'AUD-QUA-35.
- **Choix** : une fonction exportée (RP-1), employée par `DettesVersion.vue`, `SuggestionsEnAttente.vue`, `inventaire-listes.ts`, `veille-affichee.ts`, `recherche-criteres.ts` (qui garde son nom exporté ou est remplacé, au choix de l'implémentation) et `RadarView.vue`.
- **Justification** : une seule règle ; la différence 0/1 pour un total nul n'a pas d'effet visible (aucune navigation sous deux pages) et la recherche décide « aucun résultat » sur le total.
- **Alternatives écartées** : garder `nombrePages` à 0 pour un total nul — deux règles subsistent.
- **Compromis** : le test `argos-ui/tests/recherche.test.mjs:97` (`nombrePages(0, 20) === 0`) change d'attendu : la règle change pour un cas sans effet visible, consigné dans le commit.
- **ADR** : non.

### D3 — Parcours E2E dans la spec d'accessibilité existante

- **Statut** : [PROPOSITION] — action d'AUD-TST-36.
- **Choix** : deux tests de plus dans `accessibilite-ecrans.spec.ts` : écran d'intégrité (`alice`, puis compte sans droit) ; radar d'un espace (liste des dettes, page suivante, liste des suggestions, page suivante), `auditerZone` sur chaque liste avant et après le changement de page.
- **Justification** : même banc et même jeu de mesures que les écrans de gestion d'AUD-TST-23.
- **Alternatives écartées** : une spec dédiée au radar — dispersion des audits d'accessibilité.
- **Compromis** : le jeu du radar allonge la préparation des données du projet `portail-web`.
- **ADR** : non.

## Risques

- Le passage de la recherche à `aria-disabled` laisse un clic sur un bouton « désactivé » atteindre le gestionnaire → le composant ignore le clic aux bornes et pendant un chargement (existant, `PaginationListe.vue:25-28`).
- Un contraste insuffisant révélé par les nouveaux parcours → corrigé dans le même changement (tâche 2.3), sans affaiblir le seuil.

## Écarts code / tests / specs / documentation

Voir proposal.md, « Écarts constatés ».

## Stratégie de vérification

| Exigence / scénario | Niveau de test | Moyen de preuve | État |
|---|---|---|---|
| RP-1 | unitaire | test de la fonction partagée ; `argos-ui/tests/recherche.test.mjs`, `inventaire-listes.test.mjs`, `veille-affichee.test.mjs` | prouvée (tâche 1.1, `tests/pagination.test.mjs`) |
| RP-2, D1 | unitaire (composant) | test de `PaginationListe` (position fournie, annonce, `aria-disabled`) ; `argos-ui/tests/vues/radar.spec.ts` ; tests des vues inventaire, veille, recherche | prouvée (tâches 1.2 et 1.3, `tests/vues/pagination-liste.spec.ts`) |
| RP-2 (recherche) | vue (Vitest) | `argos-ui/tests/vues/recherche.spec.ts` : bouton « Page précédente » focalisable à la page 1, `aria-disabled`, clic sans effet (le jeu E2E de la recherche ne dépasse pas 20 résultats) | prouvée |
| COR-15 (écran d'intégrité) | E2E accessibilité | `e2e/tests/accessibilite-ecrans.spec.ts`, test « intégrité des impacts » | prouvée par le job `e2e` de la CI (2026-12-08, `tasks.md` « Preuves ») |
| PERF-04-S5, PERF-06-S2 (radar paginé) | E2E accessibilité | `e2e/tests/accessibilite-ecrans.spec.ts`, test « radar » | prouvée par le job `e2e` de la CI (2026-12-08, `tasks.md` « Preuves ») |
| Non-régression inventaire et veille | E2E | `e2e/tests/inventaire.spec.ts:89-112`, `e2e/tests/veille.spec.ts` | prouvée par le job `e2e` de la CI (tâche 3.2, 2026-12-08) |

## Documentation durable impactée

- `/e2e/README.md` (paragraphe de `accessibilite-ecrans.spec.ts`, table des parcours).
- arc42 §8 (`/docs/architecture/arc42/08-concepts-transverses.md`, accessibilité : écrans audités).
- `/docs/specifications/correlation-impact.md` (preuve de COR-15), `/docs/specifications/performance-api-mcp.md` (preuves de PERF-04-S5, PERF-06-S2).
- Aucun diagramme.

## Questions ouvertes

Aucune.
