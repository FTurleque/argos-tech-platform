# Conception : refondre la navigation et la mise en page des pages

**Niveau de conception** : allégée — aucun contrat REST ou MCP ni aucune donnée ne change ; la conception fixe l'arborescence, les adresses, le rangement en maçonnerie et la production des captures du guide.

## Contexte technique

- [EXISTANT] La navigation est une liste pure construite par `construireNavigation` (`argos-ui/src/contenu/navigation.ts`) et rendue par `App.vue` ; les sous-menus passent par `SousMenu.vue`.
- [EXISTANT] Les routes sont déclarées dans `argos-ui/src/router.ts` ; « À propos » est une vue publique (ACC-07).
- [EXISTANT] `.content` limite les pages à `860px`, et à `120rem` pour « Ma veille » et « Mise en page » (`argos-ui/src/assets/main.css`).
- [EXISTANT] Les grilles de veille et de vignettes de chaque mise en page sont rangées par lignes (`grid-template-columns: repeat(auto-fill|auto-fit, …)`), d'où les trous sous les cartes courtes.
- [EXISTANT] Le guide est un texte livré avec l'IHM (`argos-ui/src/contenu/guide.ts`), sans image.

## Exigences couvertes

| Exigence | Section(s) de conception | Diagramme(s) |
|---|---|---|
| AFF-10 | Arborescence et adresses | DC-1 |
| AFF-11 | Cadre de page | — |
| AFF-08 | Rangement en maçonnerie | — |
| APR-01, APR-02 | Arborescence et adresses ; Captures du guide | DC-1 |
| PRF-23 | Arborescence et adresses | DC-1 |
| SUJ-02, SUJ-13 | Arborescence et adresses | DC-1 |
| RCH-08 | Recherche combinée | — |

## Objectifs et non-objectifs

**Objectifs :**
- Une arborescence unique, testée par `node --test` sur `construireNavigation`, et identique dans les quatre mises en page.
- Aucune ancienne adresse cassée.

**Non-objectifs :**
- Sélecteur de profil, thème sombre, rangement automatique des sources (changements `afficher-un-profil-a-la-fois`, `proposer-un-theme-sombre`, `ranger-les-sources-automatiquement`).

## Composants impactés, responsabilités et frontières

| Composant | Responsabilité dans ce changement | Ne doit pas | Statut |
|---|---|---|---|
| Vue.js 3 SPA — cadre (`App.vue`, `main.css`) | barre fixe, zone de droite (paramétrage, nom, déconnexion), largeur de 80 % | porter une règle de droits | modifié |
| Vue.js 3 SPA — couche contenu (`navigation.ts`, `guide.ts`) | arborescence, repère de page, texte du guide | importer un composant à l'exécution | modifié |
| Vue.js 3 SPA — vues | « Gérer ma veille », « Gérer l'actualité », « ARGOS en bref », « Guide utilisateur », « Recherche », « Actualités », « Sources » | appeler une route REST nouvelle | modifié |
| Vue.js 3 SPA — mises en page | trois vignettes par ligne, maçonnerie | porter une commande (ADR-0023) | modifié |
| Client desktop Electron | aucune modification de code ; « Alertes » et « Poste » restent conditionnés par `isDesktop` | — | inchangé |
| `e2e` (Playwright) | script de production des captures sur le jeu de démonstration | lire la pile `idp-local` ou des données réelles | nouveau |

## Arborescence et adresses

```mermaid
flowchart LR
    NAV["Barre fixe"] --> VEILLE["Ma veille\n#/veille"]
    NAV --> ACTU["Actualités\n#/actualites?theme="]
    NAV --> ABO["S'abonner ▾"]
    ABO --> RCH["Recherche\n#/recherche"]
    ABO --> GACT["Gérer l'actualité\n#/abonner/actualite"]
    ABO --> GVEI["Gérer ma veille\n#/abonner/veille"]
    ABO --> MAB["Mes abonnements\n#/abonnements"]
    ABO --> SRC["Sources\n#/sources"]
    NAV --> INV["Inventaire\n#/inventaire"]
    NAV --> ALE["Alertes (desktop)\n#/alertes"]
    NAV --> APR["À propos ▾"]
    APR --> BREF["ARGOS en bref\n#/a-propos"]
    APR --> GUIDE["Guide utilisateur\n#/a-propos/guide"]
    NAV --> PAR["⚙ ▾ (à droite)"]
    PAR --> PRO["Profils\n#/profil"]
    PAR --> MEP["Mise en page\n#/affichage"]
    PAR --> POS["Poste (desktop)\n#/poste"]
    PAR --> INT["Intégrité (admin)\n#/exploitation/integrite"]
```

**DC-1 — Organigramme cible de la navigation (cible ; AFF-10, APR-01, APR-02, PRF-23, SUJ-13).** Chaque feuille porte son adresse. `#/decouvrir` redirige vers `#/abonner/veille` ; les autres adresses existantes restent celles de leur vue (AFF-10-S5). « À propos » et ses deux pages sont publiques. « Gérer l'actualité » réutilise `RechercheEntites.vue` et `SuiviMarche.vue`, qui quittent « Découvrir », et ajoute une vignette par thème de source, lue dans la liste des sources web existante.

[DÉCISION] Le libellé « Profil » devient « Profils », celui d'« Abonnements » « Mes abonnements », conformément à l'arborescence du porteur ; les adresses ne changent pas.

## Cadre de page

- `.content` prend `width: 80%` sans `max-width` au-delà de 48rem, `width: 100%` avec ses marges en deçà ; la classe `pleine-largeur` disparaît.
- La barre est `position: sticky; top: 0` ; `scroll-padding-top` du document vaut la hauteur de la barre, pour qu'un élément focalisé ou une ancre du guide ne passe pas dessous (AFF-11-S3).

## Rangement en maçonnerie

[DÉCISION] Rangement en grille CSS à rangées fines : chaque carte reçoit `grid-row-end: span N`, où N découle de sa hauteur mesurée par un `ResizeObserver`. L'ordre du DOM reste l'ordre de restitution (lecture et Tab inchangés, RGAA 12.8), le placement automatique de la grille (`grid-auto-flow: row`, sans `dense`) pose chaque carte dans l'ordre, à la première place libre, donc sous la colonne la plus courte. Le calcul vit dans un composable partagé de la couche contenu, appelé par les quatre mises en page, qui ne connaissent pas sa logique. Un dépliage « Lire la suite » ou un zoom déclenche l'observateur (AFF-08-S5). `grid-template-rows: masonry` n'est pas retenu : non pris en charge par Chromium, donc par Electron.

## Recherche combinée

« Recherche » envoie le texte à la lecture du catalogue des sujets (`GET` existant, filtre texte, taille de page réduite) et à la recherche plein texte existante, en parallèle ; chaque section garde sa propre lecture et ses erreurs.

## Captures du guide

[DÉCISION] Un script Playwright de `e2e` ouvre chaque page sur le jeu de démonstration des tests de bout en bout, à 1440 × 900 en mise en page « classique », et écrit des images WebP dans un dossier `guide` sous `argos-ui/src/assets/`. Les images sont versionnées et livrées avec l'IHM ; le guide les importe, avec légende et texte alternatif écrits dans `guide.ts`. Un test vérifie que chaque rubrique du guide a sa capture et que chaque capture est citée.

## Persistance et intégrité

Non applicable — aucune donnée.

## Sécurité et isolation

Les captures sont faites sur des comptes et données fictifs du jeu de démonstration ; aucune adresse de serveur ni nom réel n'y figure (APR-02).

## Performance et stratégie de mesure

[QUESTION] Aucun budget de poids de l'IHM n'existe dans les sources ; le poids ajouté par les captures est mesuré et rapporté au porteur (tâche 5.3).
