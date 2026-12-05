# Proposition : compléter la pagination partagée et les parcours E2E de l'IHM

<!-- Statuts : [EXIGENCE] [EXISTANT] [DÉCISION] [PROPOSITION] [QUESTION] — légende : /docs/specifications/README.md#statuts-des-informations. -->

## Why — Pourquoi

Deux reliquats de l'IHM restent ouverts au sprint 4 [EXISTANT — `/docs/audit/2026-12-05/README.md`, constats AUD-QUA-35 et AUD-TST-36].

- Le composant de pagination partagé n'est employé que par les deux listes du radar ; l'inventaire, « Ma veille » et la recherche gardent chacun leur navigation écrite à la main, et le calcul du nombre de pages est recopié six fois. La recherche désactive ses boutons (`disabled`), ce qui peut faire perdre le focus clavier, contrairement aux autres listes (`aria-disabled`) (AUD-QUA-35).
- L'écran « Intégrité des impacts » et les listes paginées du radar n'ont ni parcours E2E ni mesure d'accessibilité sur la pile réelle (contrastes, clavier, redistribution à 320 px, droit d'administrateur plateforme, pagination servie) ; seuls des tests Vitest les couvrent (AUD-TST-36, même famille qu'AUD-TST-23).

Critère de sortie du sprint 4 : « la pagination des listes de l'IHM a une seule écriture ; l'écran d'intégrité et les listes paginées du radar ont un parcours E2E avec mesure d'accessibilité » [EXISTANT — `/docs/audit/2026-12-05/sprints.md`, « Sprint 4 »].

## What Changes — Changements

- Faire employer le composant de pagination partagé par la vue d'inventaire, « Ma veille » et la recherche ; lui permettre d'afficher le libellé de position propre à chaque liste et, pour « Ma veille », de l'annoncer (région vivante) [PROPOSITION — action d'AUD-QUA-35].
- Partager une seule fonction de calcul du nombre de pages, employée par les six calculs relevés [PROPOSITION — action d'AUD-QUA-35].
- La recherche passe de `disabled` à `aria-disabled` : ses boutons restent focalisables à la première et à la dernière page, comme dans les autres listes (comportement d'accessibilité aligné, aucun contrat d'API touché) [PROPOSITION].
- Ajouter à `e2e/tests/accessibilite-ecrans.spec.ts` l'écran « Intégrité des impacts » avec un compte administrateur plateforme et le radar d'un espace (dettes de version et suggestions en attente, au-delà d'une page), audités par `auditerZone`, avec le jeu de données nécessaire [PROPOSITION — action d'AUD-TST-36].
- Aucun comportement spécifié ne change (**BREAKING** : aucun) ; aucune migration Flyway.

## Capabilities — Capacités

### New Capabilities — Nouvelles capacités

Aucune.

### Modified Capabilities — Capacités modifiées

Aucune — refactoring de l'IHM et tests E2E (`skip_specs: true` dans `.openspec.yaml`). Les parcours apportent des preuves à des exigences existantes : COR-15 (écran d'intégrité), PERF-04-S5 et PERF-06-S2 (listes paginées du radar), arc42 §8 (accessibilité RGAA).

## Périmètre

### Inclus

- `argos-ui/src/contenu/PaginationListe.vue`, `contenu/ComposantsInventories.vue`, `views/VeilleView.vue`, `views/RechercheView.vue`, `views/RadarView.vue`, `contenu/DettesVersion.vue`, `contenu/SuggestionsEnAttente.vue`, `contenu/inventaire-listes.ts`, `contenu/veille-affichee.ts`, `api/recherche-criteres.ts` et leurs tests.
- `e2e/tests/accessibilite-ecrans.spec.ts`, un jeu de données SQL du radar sous `e2e/donnees/`, `e2e/support/donnees.ts`, `e2e/README.md`.

### Exclu

- Les listes paginées sans navigation de pages dans l'IHM (opportunités du profil artiste : « N affichées sur M »), hors du constat.
- Les quatre mises en page de « Ma veille » : elles reçoivent les éléments de la page, la navigation reste dans la vue.
- Le client desktop : il sert la même IHM ; les parcours desktop ne sont pas étendus.

## Acteurs et parties prenantes

| Acteur | Rôle dans ce changement | Statut |
|---|---|---|
| Développeur, agent de codage | factorise la pagination, écrit les parcours | [PROPOSITION] |
| Utilisateur au clavier ou d'aide technique | garde le focus sur les boutons de page de la recherche | [PROPOSITION] |
| Administrateur plateforme (exploitant) | ouvre l'écran d'intégrité dans le parcours | [EXISTANT] — `alice`, premier compte (`e2e/support/donnees.ts:64`) |

## Sources et preuves

| Élément | Statut | Source |
|---|---|---|
| Composant partagé employé par deux listes seulement | [EXISTANT] | `grep -rln PaginationListe argos-ui/src` : `contenu/DettesVersion.vue`, `contenu/SuggestionsEnAttente.vue` |
| Navigations écrites à la main | [EXISTANT] | `contenu/ComposantsInventories.vue:59-77` (CSS identique `:88-89`), `views/VeilleView.vue:232-250`, `views/RechercheView.vue:407-423` |
| `disabled` dans la recherche | [EXISTANT] | `views/RechercheView.vue:411`, `:420` |
| Calcul du nombre de pages recopié | [EXISTANT] | `contenu/DettesVersion.vue:17`, `contenu/SuggestionsEnAttente.vue:23`, `contenu/inventaire-listes.ts:174`, `contenu/veille-affichee.ts:165`, `api/recherche-criteres.ts:176-179` (`nombrePages`, 0 page pour un total nul), `views/RadarView.vue:101` |
| Focus jamais perdu : `aria-disabled` | [EXISTANT] | `contenu/PaginationListe.vue:1-4` (commentaire d'en-tête), `contenu/ComposantsInventories.vue:7` ; parcours clavier de l'inventaire `e2e/tests/inventaire.spec.ts:93-112` |
| Écrans sans parcours E2E | [EXISTANT] | `argos-ui/src/router.ts:39` (`/exploitation/integrite`), `:46` (`/espaces/:id/radar`) ; `grep -rlni "integrit\|radar" e2e --include=*.ts` : aucun résultat |
| Spec d'accessibilité actuelle | [EXISTANT] | `e2e/tests/accessibilite-ecrans.spec.ts` (inventaire, abonnements, traitement des impacts) ; `e2e/support/audit-accessibilite.ts:105` (`auditerZone`) |
| Taille de page par défaut du radar : 50 | [EXIGENCE] | ADR-0040 (Accepté) ; `argos-ui/src/api/radar.ts:132`, `:146` (seul `page` est transmis) |
| Écran d'intégrité réservé à l'administrateur plateforme | [EXISTANT] | `argos-ui/src/views/IntegriteImpactsView.vue:1-4` ; COR-15 |

## Écarts constatés

- **Preuves revérifiées au HEAD 8ec6271** : tiennent ; `veille-affichee.ts` calcule à la ligne 165 (l'audit d'origine cite `:158`, la vérification du 05/12 `:165`), et un sixième calcul existe dans `views/RadarView.vue:101` (relevé par la vérification du 05/12).
- **Libellés de position différents** : « Ma veille » annonce sa position dans une région vivante (`<output aria-live="polite">`, `VeilleView.vue:240`) et la vue d'inventaire emploie le libellé de `libellePage` ; le composant partagé n'affiche que « Page N sur M » : il doit accepter le libellé de la liste (design.md D1).
- **Nombre de pages d'un total nul** : `nombrePages` rend 0, les autres calculs 1 ; sans effet visible (aucune navigation sous deux pages), mais la fonction partagée doit fixer une seule règle (design.md D2).
- **Tests Vitest liés au balisage** : `argos-ui/tests/inventaire-listes.test.mjs:219-232` vérifient l'ordre exact des attributs des boutons ; le composant partagé ajoute `data-page`. Ces assertions s'adaptent sans perdre ce qu'elles vérifient (`aria-disabled` à la bonne page).

## Impact

- **Composants** (arc42 §5) : IHM, couche contenu (pagination) ; aucun composant serveur.
- **Contrats d'interface** : aucun.
- **Données et persistance** : aucune ; un jeu de données E2E du radar (SQL de test, comme `e2e/donnees/inventaire.sql`).
- **Sécurité, confidentialité, droits** : aucune ; le parcours d'intégrité emploie le compte administrateur plateforme existant.
- **Exploitation et observabilité** : le job `e2e` de l'intégration continue joue deux parcours de plus.
- **Documentation durable à mettre à jour** : `/e2e/README.md` (table des parcours, paragraphe de `accessibilite-ecrans.spec.ts`) ; arc42 §8 (accessibilité : écrans mesurés) ; fiches `correlation-impact` (preuve de COR-15) et `performance-api-mcp` (preuves de PERF-04-S5, PERF-06-S2).
- **ADR** : ADR-0040 (Accepté) inchangé ; aucun nouvel ADR.

## Conception requise

allégée — factorisation locale de l'IHM et ajout de parcours ; la conception fixe l'extension du composant et la fonction partagée.

## Questions ouvertes

Aucune question bloquante. Le nombre d'éléments du jeu de données du radar découle de la taille de page par défaut fixée par ADR-0040 (50) : au moins 51 dettes et 51 suggestions en attente.
