# Tâches : refondre la navigation et la mise en page des pages

Indépendant des changements `afficher-un-profil-a-la-fois`, `proposer-un-theme-sombre` et `ranger-les-sources-automatiquement`, qui s'appuient sur la barre qu'il pose.

## 1. Cadre

- [ ] 1.1 Barre fixe, `scroll-padding-top`, zone de droite (icône de paramétrage, nom, « Se déconnecter ») — couvre AFF-10, AFF-11 — vérification : Vitest de `App.vue`, E2E défilement et focus
- [ ] 1.2 Largeur de 80 % au-delà de 48rem, pleine largeur en deçà ; retrait de `pleine-largeur` — couvre AFF-11 — vérification : E2E à 1920 et 320 px

## 2. Navigation et adresses

- [ ] 2.1 `construireNavigation` : « S'abonner », « À propos », icône de paramétrage à droite, « Actualités » en lien simple — couvre AFF-10 — vérification : `node --test` de `navigation.ts`
- [ ] 2.2 Routes `#/abonner/veille`, `#/abonner/actualite`, `#/a-propos/guide` ; redirection de `#/decouvrir` — couvre AFF-10-S5, AFF-10-S6 — vérification : Vitest du routeur

## 3. Pages

- [ ] 3.1 « Gérer ma veille » (sujets) et « Gérer l'actualité » (thèmes des sources, entités, marché) — couvre SUJ-02, SUJ-13 — vérification : Vitest des deux vues
- [ ] 3.2 « Actualités » : filtre par thème dans la page, adresse `?theme=` — couvre PRF-23 — vérification : Vitest `actualites.spec.ts`
- [ ] 3.3 « Recherche » combinée — couvre RCH-08 — vérification : Vitest de `RechercheView`
- [ ] 3.4 « Sources » : thème affiché comme valeur modifiable (liste des thèmes existants ou nouveau nom) — couvre WEB-08 — vérification : Vitest de `SourcesWebView`
- [ ] 3.5 « ARGOS en bref » : encadré d'état puis présentation — couvre APR-01 — vérification : Vitest d'`AProposView`

## 4. Mises en page

- [ ] 4.1 Vignettes : trois par ligne au plus, jusqu'à une, dans les quatre mises en page — couvre AFF-08-S4 — vérification : E2E à trois largeurs
- [ ] 4.2 Composable de maçonnerie et branchement dans les quatre mises en page pour « Ma veille » et « Actualités » — couvre AFF-08-S3, AFF-08-S5 — vérification : Vitest du composable, E2E sans trou ni chevauchement
- [ ] 4.3 Audit RGAA des quatre mises en page (ordre de tabulation, zoom 200 %) — couvre AFF-05 — vérification : E2E axe

## 5. Guide

- [ ] 5.1 Script Playwright de production des captures sur le jeu de démonstration — couvre APR-02-S5 — vérification : script relancé deux fois sans différence
- [ ] 5.2 Guide détaillé : sommaire, une rubrique par page avec actions pas à pas et capture légendée — couvre APR-02 — vérification : test « chaque rubrique a sa capture »
- [ ] 5.3 Poids des captures mesuré dans l'IHM et l'installeur desktop, rapporté au porteur — vérification : chiffres dans la pull request

## 6. Documentation

- [ ] 6.1 Fiches `affichage-personnalise`, `a-propos-aide`, `profils-veille`, `catalogue-sujets`, `recherche-veille` ; arc42 §5 si la liste des vues change — vérification : `node scripts/verifier-docs.mjs` passe

## Matrice de traçabilité

| Exigence | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| AFF-08 | S1 à S5 | Rangement en maçonnerie | 4.1, 4.2 | à écrire | non exécutée |
| AFF-10 | S1 à S6 | Arborescence / DC-1 | 1.1, 2.1, 2.2 | à écrire | non exécutée |
| AFF-11 | S1 à S4 | Cadre de page | 1.1, 1.2 | à écrire | non exécutée |
| APR-01 | S1 à S3 | Arborescence / DC-1 | 3.5 | à écrire | non exécutée |
| APR-02 | S1 à S5 | Captures du guide | 5.1, 5.2 | à écrire | non exécutée |
| PRF-23 | S1 à S3 | Arborescence / DC-1 | 3.2 | à écrire | non exécutée |
| SUJ-02 | S1 à S5 | Arborescence / DC-1 | 3.1 | à écrire | non exécutée |
| SUJ-13 | S1 à S3 | Arborescence / DC-1 | 3.1 | à écrire | non exécutée |
| RCH-08 | S1 à S3 | Recherche combinée | 3.3 | à écrire | non exécutée |
