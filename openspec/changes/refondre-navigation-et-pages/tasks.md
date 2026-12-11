# Tâches : refondre la navigation et la mise en page des pages

Indépendant des changements `afficher-un-profil-a-la-fois`, `proposer-un-theme-sombre` et `ranger-les-sources-automatiquement`, qui s'appuient sur la barre qu'il pose.

## 1. Cadre

- [x] 1.1 Barre fixe, `scroll-padding-top`, zone de droite (icône de paramétrage, nom, « Se déconnecter ») — couvre AFF-10, AFF-11 — vérification : Vitest de `App.vue`, E2E défilement et focus
- [x] 1.2 Largeur de 80 % au-delà de 48rem, pleine largeur en deçà ; retrait de `pleine-largeur` — couvre AFF-11 — vérification : E2E à 1920 et 320 px

## 2. Navigation et adresses

- [x] 2.1 `construireNavigation` : « S'abonner », « À propos », icône de paramétrage à droite, « Actualités » en lien simple — couvre AFF-10 — vérification : `node --test` de `navigation.ts`
- [x] 2.2 Routes `#/abonner/veille`, `#/abonner/actualite`, `#/a-propos/guide` ; redirection de `#/decouvrir` — couvre AFF-10-S5, AFF-10-S6 — vérification : Vitest du routeur

## 3. Pages

- [x] 3.1 « Gérer ma veille » (sujets) et « Gérer l'actualité » (thèmes des sources, entités, marché) — couvre SUJ-02, SUJ-13 — vérification : Vitest des deux vues
- [x] 3.2 « Actualités » : filtre par thème dans la page, adresse `?theme=` — couvre PRF-23 — vérification : Vitest `actualites.spec.ts`
- [x] 3.3 « Recherche » combinée — couvre RCH-08 — vérification : Vitest de `RechercheView`
- [x] 3.4 « Sources » : thème affiché comme valeur modifiable (liste des thèmes existants ou nouveau nom) — couvre WEB-08 — vérification : Vitest de `SourcesWebView`
- [x] 3.5 « ARGOS en bref » : encadré d'état puis présentation — couvre APR-01 — vérification : Vitest d'`AProposView`

## 4. Mises en page

- [x] 4.1 Vignettes : trois par ligne au plus, jusqu'à une, dans les quatre mises en page — couvre AFF-08-S4 — vérification : E2E à trois largeurs
- [x] 4.2 Composable de maçonnerie et branchement dans les quatre mises en page pour « Ma veille » et « Actualités » — couvre AFF-08-S3, AFF-08-S5 — vérification : Vitest du composable, E2E sans trou ni chevauchement
- [x] 4.3 Audit RGAA des quatre mises en page (ordre de tabulation, zoom 200 %) — couvre AFF-05 — vérification : audit scripté du dépôt (`e2e/accessibilite/`, contrastes, clavier, redistribution à 320 px), le dépôt n'embarquant pas axe

## 5. Guide

- [x] 5.1 Script Playwright de production des captures sur le jeu de démonstration — couvre APR-02-S5 — vérification : script relancé deux fois sans différence
- [x] 5.2 Guide détaillé : sommaire, une rubrique par page avec actions pas à pas et capture légendée — couvre APR-02 — vérification : test « chaque rubrique a sa capture »
- [x] 5.3 Poids des captures mesuré dans l'IHM et l'installeur desktop, rapporté au porteur — vérification : chiffres dans la pull request (15 images, 739 608 octets dans `argos-ui/dist`, autant dans l'IHM embarquée par le desktop ; installeur non reconstruit)

## 6. Documentation

- [x] 6.1 Fiches `affichage-personnalise`, `a-propos-aide`, `profils-veille`, `catalogue-sujets`, `entites-suivies`, `recherche-veille` ; arc42 §5 si la liste des vues change — vérification : `node scripts/verifier-docs.mjs` passe

## Décisions de mise en œuvre

Prises dans la session pilotée, réversibles, sans question au porteur :

- **Maçonnerie dans `mises-en-page/`** : le composable `utiliserMaconnerie` est dans `argos-ui/src/mises-en-page/maconnerie.ts`, la couche mise en page ne pouvant importer que `vue`, ses fichiers et `contenu/MentionsObligatoires.vue` (ADR-0023, `tests/architecture.test.mjs`). Il range à l'image suivante (`requestAnimationFrame`) : écrire dans le rappel du `ResizeObserver` fait signaler une boucle au navigateur.
- **Maçonnerie d'« Actualités »** : sur la liste principale ; les sections d'entités (cinéma, musique, emploi) gardent leur grille de vignettes à trois colonnes.
- **SUJ-13-S1** : « Gérer ma veille » dit, une fois pour la page, que le suivi d'un sujet apporte aussi les articles de ses sources éditoriales dans « Actualités » (Q-24 de `catalogue-sujets`, réponse du porteur du 2026-12-11).
- **Vignettes des thèmes de sources** : rendues dans la couche contenu de « Gérer l'actualité », comme une liste de liens, et non déclinées dans les quatre mises en page.
- **Icône de paramétrage** : affichée aussi sans session ; ses pages exigent une session et mènent à la connexion.
- **Captures « Alertes » et « Poste »** : prises sur les routes du portail web, la pile E2E ne pilotant pas le client desktop pour les captures.
- **Pile E2E et Keycloak du poste** : l'attente de la page d'autorisation suit `ARGOS_E2E_EMETTEUR` (`e2e/support/fixtures.ts`) ; les captures se lancent avec le Keycloak de test sur 8181 (`e2e/README.md`).
- **Barre fixe et petits écrans** : la barre est collée en haut à partir de 48rem de large et 30rem de haut ; en deçà (320 px, zoom à 400 %, téléphone en paysage), étalée sur plusieurs lignes avec ses sous-menus dépliés, elle défile avec la page (RGAA 10.11, `e2e/accessibilite/cadre.spec.ts` à 320 × 256 et 568 × 320).
- **Adresses du sommaire du guide** : `#/a-propos/guide?rubrique=<id>`, pour qu'un lien ouvert dans un nouvel onglet mène à la rubrique ; le clic dans la page déplace le focus sans changer l'adresse.
- **Adresse de serveur des captures** : la capture remplace l'adresse de la pile E2E par `https://argos.example` (domaine réservé), aucune capture ne montre d'adresse réelle.
- **Client desktop** : le protocole `app://argos/` sert les captures en `image/webp` (`argos-desktop/src/ui-protocol.js`).

- **Réponses du porteur du 2026-12-11** : captures « vides » (jeu de démonstration sans source web rangée ni actualité) et captures horodatées (« Alertes », « Inventaire ») acceptées ; l'enrichissement du jeu de démonstration et la régénération des captures, ainsi que le logo de TMDB (ENT-10), relèvent de changements séparés.

## Matrice de traçabilité

| Exigence | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| AFF-08 | S1 à S5 | Rangement en maçonnerie | 4.1, 4.2 | `argos-ui/tests/maconnerie.test.mjs`, `tests/vues/maconnerie.spec.ts`, `tests/vues/largeur.spec.ts` ; `e2e/accessibilite/cadre.spec.ts` (sans trou ni chevauchement, quatre mises en page), `composition-gazette.spec.ts` ; `e2e/tests/sujets.spec.ts` (vignettes 3/2/1) | exécutée le 2026-12-11 : `npm --prefix argos-ui test` (472 node, 534 puis 537 Vitest), `npm --prefix e2e run test:accessibilite` (100 tests) ; `sujets.spec.ts` par la campagne E2E |
| AFF-10 | S1 à S6 | Arborescence / DC-1 | 1.1, 2.1, 2.2 | `argos-ui/tests/navigation-entrees.test.mjs`, `garde.test.mjs`, `tests/vues/navigation.spec.ts`, `sous-menu.spec.ts` ; `e2e/accessibilite/barre.spec.ts` ; `e2e/tests/actualites.spec.ts`, `veille.spec.ts` | exécutée le 2026-12-11 : `npm --prefix argos-ui test` (472 node, 534 puis 537 Vitest), `npm --prefix e2e run test:accessibilite` (100 tests) ; parcours E2E par la campagne `portail-web` |
| AFF-11 | S1 à S4 | Cadre de page | 1.1, 1.2 | `argos-ui/tests/vues/largeur.spec.ts`, `navigation.spec.ts` (`--hauteur-barre`) ; `e2e/accessibilite/cadre.spec.ts` (80 % à 1280 et 1920 px, 100 % à 320 px, barre fixe, `scroll-padding-top`) | exécutée le 2026-12-11 : `npm --prefix argos-ui test` (472 node, 534 puis 537 Vitest), `npm --prefix e2e run test:accessibilite` (100 tests) |
| APR-01 | S1 à S3 | Arborescence / DC-1 | 3.5 | `argos-ui/tests/vues/a-propos.spec.ts`, `a-propos-desktop.spec.ts`, `focus-bandeaux.spec.ts` ; `e2e/tests/connexion.spec.ts` | exécutée le 2026-12-11 : `npm --prefix argos-ui test` (472 node, 534 puis 537 Vitest) |
| APR-02 | S1 à S5 | Captures du guide | 5.1, 5.2 | `argos-ui/tests/guide.test.mjs`, `tests/vues/guide.spec.ts`, `a-propos-desktop.spec.ts` ; `e2e/captures/guide.spec.ts` lancé trois fois : 13 captures identiques d'une passe à l'autre, « Alertes » et « Inventaire » montrent l'horodatage de la passe | exécutée le 2026-12-11 : `npm --prefix argos-ui test` (472 node, 534 puis 537 Vitest) ; captures produites sur la pile E2E |
| PRF-23 | S1 à S3 | Arborescence / DC-1 | 3.2 | `argos-ui/tests/vues/actualites.spec.ts` ; `e2e/tests/actualites.spec.ts` | exécutée le 2026-12-11 : `npm --prefix argos-ui test` (472 node, 534 puis 537 Vitest) |
| SUJ-02 | S1 à S5 | Arborescence / DC-1 | 3.1 | `argos-ui/tests/vues/gerer-veille.spec.ts`, `sujets.test.mjs` ; `e2e/tests/sujets.spec.ts` | exécutée le 2026-12-11 : `npm --prefix argos-ui test` (472 node, 534 puis 537 Vitest) |
| SUJ-13 | S1 à S3 | Arborescence / DC-1 | 3.1 | `argos-ui/tests/vues/gerer-veille.spec.ts` (S1, S2), `gerer-actualite.spec.ts`, `sources-web.test.mjs` (S3) | exécutée le 2026-12-11 : `npm --prefix argos-ui test` (472 node, 534 puis 537 Vitest) ; S1 au niveau de la page (Q-24) |
| RCH-08 | S1 à S3 | Recherche combinée | 3.3 | `argos-ui/tests/vues/recherche-sujets.spec.ts`, `sujets.test.mjs` | exécutée le 2026-12-11 : `npm --prefix argos-ui test` (472 node, 534 puis 537 Vitest) |
| PRF-12 | S1 à S3 | Arborescence / DC-1 | 3.2 | renvoi à PRF-23 seulement : preuves de PRF-23 ; serveur inchangé | non exécutée dans ce changement (texte de l'exigence seul modifié) |
| PRF-13 | S1 à S5 | Arborescence / DC-1 | 3.2 | `argos-ui/tests/vues/actualites.spec.ts` (filtre de la page, PRF-13-S2) | exécutée le 2026-12-11 : `npm --prefix argos-ui test` (472 node, 534 puis 537 Vitest) |
| PRF-16 | S2 | Arborescence / DC-1 | 3.1, 3.2 | `argos-ui/src/views/ActualitesView.vue` (lien « Gérer l’actualité » de l’invitation), `argos-ui/tests/vues/actualites.spec.ts` | exécutée le 2026-12-11 : `npm --prefix argos-ui test` (472 node, 534 puis 537 Vitest) |
| SUJ-05 | S1 | Arborescence / DC-1 | 3.1 | `argos-ui/tests/vues/gerer-veille.spec.ts`, `sujets.test.mjs`, `mises-en-page-sujets.test.mjs` | exécutée le 2026-12-11 : `npm --prefix argos-ui test` (472 node, 534 puis 537 Vitest) |
| SUJ-07 | S1 | Arborescence / DC-1 | 3.1 | `argos-ui/tests/icones-sujets.test.mjs` ; `e2e/tests/sujets.spec.ts` | `icones-sujets.test.mjs` exécuté le 2026-12-11 par `npm --prefix argos-ui test` ; `sujets.spec.ts` par la campagne E2E |
| ENT-10 | S2 | Arborescence / DC-1 | 3.1 | `argos-ui/tests/vues/entites.spec.ts`, `entites.test.mjs`, `mises-en-page-entites.test.mjs` | exécutée le 2026-12-11 : `npm --prefix argos-ui test` (472 node, 534 puis 537 Vitest) |
| ENT-18 | S1, S2 | Arborescence / DC-1 | 3.2 | renvoi à PRF-23 seulement : preuves de PRF-23 ; serveur inchangé | non exécutée dans ce changement (texte de l'exigence seul modifié) |
