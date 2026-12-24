# Fiche capacité : `affichage-personnalise`

| Élément | Valeur |
|---|---|
| Préfixe d'exigences | `AFF` |
| Spec de référence | [`/openspec/specs/affichage-personnalise/spec.md`](/openspec/specs/affichage-personnalise/spec.md) |
| Changements archivés du 2026-12-12 | [`refondre-navigation-et-pages`](/openspec/changes/archive/2026-12-12-refondre-navigation-et-pages/proposal.md) (AFF-08, AFF-10 modifiées, AFF-11) ; [`proposer-un-theme-sombre`](/openspec/changes/archive/2026-12-12-proposer-un-theme-sombre/proposal.md) (AFF-12) |
| Changements archivés | [`2026-11-19-personnaliser-profils-et-affichage`](/openspec/changes/archive/2026-11-19-personnaliser-profils-et-affichage/proposal.md) |
| Changement archivé du 2026-12-07 | [`revoir-navigation-et-veille`](/openspec/changes/archive/2026-12-07-revoir-navigation-et-veille/proposal.md) (AFF-08, AFF-09) |
| Changement archivé du 2026-12-08 | [`regrouper-navigation-et-actualites`](/openspec/changes/archive/2026-12-08-regrouper-navigation-et-actualites/proposal.md) (AFF-10) |
| Changement archivé du 2026-12-11 | [`enrichir-ma-veille`](/openspec/changes/archive/2026-12-11-enrichir-ma-veille/proposal.md) (AFF-06, AFF-07) |
| Changement archivé du 2026-12-13 | [`completer-le-parametrage`](/openspec/changes/archive/2026-12-13-completer-le-parametrage/proposal.md) (AFF-10 modifiée) |
| Statut de la capacité | livrée |
| Composants (arc42 §5) | `workspace`, `catalog`, `API & Security`, IHM `argos-ui` (couches contenu et mise en page) |

## Objectif

[EXIGENCE — ARCH-0023 (Accepté)] Laisser chaque utilisateur choisir comment Argos s'affiche, pour une IHM « plus jolie et qui ne fasse pas penser au travail » (demande du porteur, 2026-11-15), sans jamais changer ce qui est affiché.

## Acteurs

| Acteur | Interaction | Statut |
|---|---|---|
| Utilisateur | choisit sa mise en page sur le web ou le desktop | [EXISTANT] — `#/affichage`, `api/preference/PreferencesResourceTest`, E2E `e2e/tests/affichage.spec.ts` et `e2e/desktop/affichage.spec.ts` |
| Administrateur plateforme | publie ou retire une mise en page du catalogue | [EXISTANT] — par configuration (`argos.catalogue.mises-en-page.retirees`), `api/preference/PreferencesResourceUnitaireTest` |

## Périmètre et exclusions

Inclus : catalogue des mises en page, choix par utilisateur, défaut, contenu identique, accessibilité. Exclus : réglages fins d'une mise en page (couleurs, densité), prévus plus tard.

Mises en page initiales [EXIGENCE — ARCH-0023] :

| Identifiant | Esprit | Maquette |
|---|---|---|
| `classique` (défaut) | application de travail : menu, filtres, listes | page « Version classique » |
| `journal` | quotidien contemporain : une, rubriques, colonnes | page « Version journal » |
| `fantaisie` | magazine décalé et coloré | page « Version fantaisie » |
| `gazette` | presse imprimée du XIXᵉ siècle | page « Version gazette » |

Les maquettes se trouvent dans l'artefact « ARGOS desktop — maquettes des écrans ».

[EXISTANT — tâche 2.4] Les quatre mises en page reçoivent un même modèle de données typé, `VeilleAffichee` (`argos-ui/src/mises-en-page/modele.ts`) : rubriques des profils actifs et éléments avec titre, nature, gravité, résumé, faits de la source, projets concernés et niveau de correspondance, action, rubriques et mentions obligatoires (source et lien, date, niveau de confiance, mention « résumé produit par l'IA », mention de paternité et de licence de la source, mention de validation humaine, textes des garde-fous des profils actifs, origine : profils et abonnements personnels, sujets suivis qui ont retenu l'élément). Les faits de la source forment la rubrique « À savoir » (`ASavoir.vue`, commune aux quatre mises en page : extrait présenté comme citation de la source, paquets, versions touchées, version corrigée et mention de ce qui n'en a pas) ; les textes des garde-fous paraissent sous « Précautions ». Elles n'en retirent ni n'en ajoutent aucun fait et ne réordonnent pas les éléments ; le décor est ignoré des technologies d'assistance et l'humour reste dans la forme. Le composant affiché est choisi par `MiseEnPage.vue` d'après l'identifiant de la préférence, avec repli `classique` pour un identifiant inconnu de l'IHM.

[EXISTANT — tâche 2.4] L'écran « Ma veille » (`#/veille`) affiche la veille restituée par `GET /api/v1/me/veille` dans la mise en page de la préférence de l'utilisateur. La couche contenu transpose la réponse vers `VeilleAffichee` (`argos-ui/src/contenu/veille-affichee.ts`) : un élément reçu donne un élément affiché, dans l'ordre reçu ; types et gravités du serveur deviennent des natures et gravités du modèle (un type inconnu garde son libellé sous la nature `actualite`, une gravité hors échelle garde son libellé sous `non-classee`, sauf un vecteur CVSS donné pour toute gravité, affiché « non graduée (vecteur CVSS seul) » ; la recherche et les écrans d'alertes emploient le même libellé ; la fiche d'un avis (`#/signaux/:id`), atteinte depuis le détail d'une alerte, donne le vecteur en entier) ; dans l'origine d'un élément comme dans la liste « Mes abonnements », ses annonces et sa confirmation de suppression, un paquet est désigné par son nom d'usage et son écosystème (« hyper (Cargo) »), sans qualificatifs ni sous-chemin, les paquets d'un même abonnement étant nommés ensemble, et la gravité minimale est dite en français ; le sommaire donne, pour chaque rubrique, le nombre d'éléments de toute la veille, repris du `sommaire` de la réponse (décision du porteur, 2026-12-05) ; le catalogue des profils et les éléments complètent les rubriques que la réponse ne donne pas, comptées alors parmi les éléments affichés. Le catalogue des profils et la liste des abonnements ne servent qu'à nommer ; leur échec, comme celui de la lecture de la préférence, n'empêche pas l'affichage (mise en page `classique` par défaut).

[DÉCISION — porteur du projet, 2026-11-18 ; tâche 2.4] Polices : celles des maquettes, toutes sous SIL Open Font License 1.1, embarquées par les paquets `@fontsource/*` (sous-ensemble latin) et servies par l'application ; aucun service de polices externe n'est appelé (CSP du desktop `font-src 'self'` inchangée). La licence SIL OFL 1.1 est acceptée pour les seules polices embarquées de `argos-ui` : licence libre et gratuite, usage commercial permis, sans effet sur la licence du code (ADR-0021 point 4). Licences enregistrées dans `argos-ui/NOTICE`, avis livrés dans `argos-ui/public/licences-polices.txt`.

[EXIGENCE — [`refondre-navigation-et-pages`](/openspec/changes/archive/2026-12-12-refondre-navigation-et-pages/proposal.md) (archivé), AFF-11 ; implémentée dans `argos-ui`] Chaque page occupe 80 % de la largeur de la fenêtre, centrée, au-delà de 48rem, et toute la largeur, marges comprises, en deçà (`.content` de `argos-ui/src/assets/main.css`), dans les quatre mises en page. La barre de navigation reste en haut de la fenêtre pendant le défilement (`position: sticky`) ; `argos-ui/src/App.vue` mesure sa hauteur, qui change quand la barre passe à la ligne, dans la variable `--hauteur-barre`, et le `scroll-padding-top` du document la réserve : une ancre du guide ou l'élément qui reçoit le focus ne passe pas sous la barre (AFF-11-S3). Preuves : `argos-ui/tests/vues/largeur.spec.ts` (S1, S2, S4), `argos-ui/tests/vues/navigation.spec.ts` (S3), banc `e2e/accessibilite/cadre.spec.ts` (largeur de la page à plusieurs largeurs de fenêtre et à 320 px, barre fixe au défilement).

[EXIGENCE — `refondre-navigation-et-pages` (archivé), AFF-08 ; implémentée] Dans les quatre mises en page, les éléments de « Ma veille » et les vignettes (sujets, entités, baromètres, thèmes de sources) se rangent trois par ligne au plus, puis deux, puis un quand la largeur diminue, sans défilement horizontal (pistes `repeat(auto-fill, minmax(min(100%, max(…, (100% - écarts) / 3)), 1fr))` des listes `ListeSujets*.vue`, `ListeEntites*.vue`, `ListeBarometres*.vue` et `MiseEnPage*.vue` de `argos-ui/src/mises-en-page/`) ; un texte sans espace (identifiant, adresse) passe à la ligne dans sa vignette, à 320, 768, 1280 et 1920 px (`e2e/accessibilite/mises-en-page.spec.ts`).

[EXIGENCE — `refondre-navigation-et-pages` (archivé), AFF-08-S3, AFF-08-S5 ; implémentée] « Ma veille », dans les quatre mises en page, et la liste principale d'« Actualités » rangent leurs éléments en maçonnerie par le composable `utiliserMaconnerie` (`argos-ui/src/mises-en-page/maconnerie.ts`) : la liste devient une grille CSS à rangées fines de 4 px, chaque élément couvre autant de rangées que sa hauteur mesurée (`grid-row-end: span N`), et le placement automatique de la grille, sans `dense`, pose chaque élément dans l'ordre du document à la première place libre, donc sous la colonne la plus courte. L'ordre du document, de lecture et de tabulation reste celui de restitution. Un `ResizeObserver` relance le rangement à l'image suivante quand un élément change de hauteur (« Lire la suite », texte agrandi) ou quand la liste change de largeur ; un `MutationObserver` observe les éléments ajoutés ou retirés (page suivante, autre thème). Sans `ResizeObserver`, la liste garde sa grille ordinaire, sans chevauchement. Chaque élément reçoit `data-colonne`, rang de sa colonne, pour les filets entre colonnes. Les mises en page appellent le composable sans connaître son calcul. Les sections des thèmes « Cinéma et séries », « Musique » et « Emploi » d'« Actualités » restent des listes simples. Preuves : `argos-ui/tests/maconnerie.test.mjs` (calcul des rangées et des colonnes), `argos-ui/tests/vues/maconnerie.spec.ts` (S3, S5), banc `e2e/accessibilite/cadre.spec.ts` (sans trou, sans chevauchement, dans l'ordre reçu, une colonne à 320 px), `e2e/accessibilite/composition-gazette.spec.ts`.

[EXIGENCE] — AFF-09 ; [`revoir-navigation-et-veille`](/openspec/changes/archive/2026-12-07-revoir-navigation-et-veille/proposal.md) ; implémentée : l'extrait de la source se montre sur quatre lignes au plus ; « Lire la suite » l'affiche en entier et « Réduire l’extrait » le replie, état annoncé aux aides techniques (AFF-09). Le texte reste entier dans le document ; paquets, versions, geste à faire et mentions ne se replient pas (`argos-ui/src/mises-en-page/ASavoir.vue`).

[EXISTANT — changement `suivre-des-sujets` (archivé), sans delta sur AFF] Les quatre mises en page dessinent aussi la vignette d'un sujet de la page « Gérer ma veille » à partir d'un même modèle (`VignetteSujet` de `argos-ui/src/mises-en-page/modele.ts`, listes `ListeSujets*.vue` de chaque mise en page, icône `IconeSujet.vue`) ; le bouton de suivi est transmis par la couche contenu, une mise en page ne porte aucune commande. Preuves : `argos-ui/tests/mises-en-page-sujets.test.mjs`, `argos-ui/tests/vues/gerer-veille.spec.ts`, `argos-ui/tests/contrastes.test.mjs`. Détail : fiche [`catalogue-sujets`](catalogue-sujets.md) (SUJ-02-S3).

[EXIGENCE — [`refondre-navigation-et-pages`](/openspec/changes/archive/2026-12-12-refondre-navigation-et-pages/proposal.md) (archivé), AFF-10 modifiée ; implémentée] La barre de navigation (`argos-ui/src/App.vue`, entrées décrites par `construireNavigation` de `argos-ui/src/contenu/navigation.ts`, composant `argos-ui/src/contenu/SousMenu.vue`) présente à gauche, dans cet ordre : « Ma veille » (`#/veille`), « Actualités » (`#/actualites`, lien simple ; le filtre par thème est dans la page, PRF-23, fiche [`profils-veille`](profils-veille.md)), « S'abonner » ▾, « Inventaire » (`#/inventaire`), « Alertes » avec son nombre d'alertes ouvertes (client desktop seulement), « À propos » ▾. « S'abonner » regroupe Recherche (`#/recherche`), Gérer l'actualité (`#/abonner/actualite`), Gérer ma veille (`#/abonner/veille`), Mes abonnements (`#/abonnements`) et Sources (`#/sources`) ; « À propos » regroupe ARGOS en bref (`#/a-propos`) et Guide utilisateur (`#/a-propos/guide`), fiche [`a-propos-aide`](a-propos-aide.md). À droite, une navigation à part, de nom accessible « Paramètres », porte l'icône de paramétrage ▾, qui regroupe Profils (`#/profil`), Mise en page (`#/affichage`), Espaces (`#/espaces`, avec le nombre d'invitations reçues, fiche [`comptes-acces`](comptes-acces.md)), Poste (`#/poste`, client desktop) et Intégrité (`#/exploitation/integrite`, administrateur plateforme) ; suivent le nom de la personne et « Se déconnecter », ou « Se connecter » sans session, puis l'indication du client. `#/decouvrir` redirige vers `#/abonner/veille` (`argos-ui/src/router.ts`, `REDIRECTIONS`) ; les autres adresses restent celles de leur vue (AFF-10-S5). Un sous-menu suit le modèle d'un bouton `aria-expanded` qui montre une liste de liens, sans rôle ARIA `menu` : il s'ouvre au clic ou à Entrée, se ferme par Échap et au choix d'une entrée (le focus revient au bouton du sous-menu), au clic ailleurs et à la sortie du focus, et un seul sous-menu reste ouvert. Le bouton parent porte `aria-current="true"` quand la page courante est l'une des siennes ou une page enfant (`/recherche/vues/:id`, `/espaces/:id`), le lien de la page porte `aria-current="page"` quelle que soit la requête (`?theme=`), et un soulignement s'ajoute à la couleur. La liste des paramètres s'aligne sur le bord droit de l'icône ; sous 48rem, chaque liste s'affiche dans le flux, sans défilement horizontal à 320 px. À partir de 75rem, le menu se centre dans l'espace libre entre la liste des profils et la zone de droite, et la liste s'écarte de « ARGOS » avec la largeur de la fenêtre (maquettes du porteur, 2026-12-13 ; `argos-ui/src/assets/main.css`, banc `e2e/accessibilite/cadre.spec.ts`). La navigation appartient au cadre de l'application : elle est la même dans les quatre mises en page. Preuves (tests écrits ; leur exécution n'est pas consignée dans cette fiche) : `argos-ui/tests/navigation-entrees.test.mjs` (AFF-10-S1, S2, S4, S6, PRF-23), `argos-ui/tests/vues/navigation.spec.ts` (AFF-10-S1, S2, S4 à S6), `argos-ui/tests/vues/sous-menu.spec.ts` (AFF-10-S3, S4), `argos-ui/tests/garde.test.mjs` (AFF-10-S6), `argos-ui/tests/vues/integrite.spec.ts` (AFF-10-S2), banc `e2e/accessibilite/barre.spec.ts` (AFF-10-S3, S4, lecture à 320 px), `e2e/tests/veille.spec.ts` (navigation identique dans les quatre mises en page) et `e2e/tests/actualites.spec.ts`.

[EXIGENCE — [`proposer-un-theme-sombre`](/openspec/changes/archive/2026-12-12-proposer-un-theme-sombre/proposal.md) (archivé), AFF-12, AFF-14 ; implémentée] Thème « Système » (défaut), « Clair » ou « Sombre », choisi par le bouton de thème de la barre, à gauche de l'icône de paramétrage (`argos-ui/src/contenu/BoutonTheme.vue`), ou dans « Mise en page » (`argos-ui/src/views/AffichageView.vue`), enregistré sur le compte (`PUT /api/v1/preferences/theme`, colonne `theme` de `workspace_preference_utilisateur`, migration V56) et appliqué sans rechargement par l'attribut `data-theme` de la racine (`argos-ui/src/theme.ts`). Les couleurs du cadre sont des variables par thème (`argos-ui/src/assets/theme.css`) ; chaque palette des quatre mises en page a une variante claire et une sombre, contrôlées par `argos-ui/src/mises-en-page/contraste.ts`. Sur le portail web, avant le premier rendu et sans session, l'IHM suit le système (`argos-ui/public/theme-initial.js`). Le client desktop retient le dernier thème du compte pour le fond et le thème natif de sa prochaine fenêtre (`argos-desktop/src/fenetre.js`) : sans session, il suit ce dernier thème ([DÉCISION — porteur, 2026-12-12], AFF-12-S6).

[EXISTANT] Un changement de page de « Ma veille », réussi ou en échec, ramène l'affichage et le focus sur le titre de l'écran ; une lecture abandonnée ne déplace rien (`argos-ui/tests/vues/veille.spec.ts`). La date de composition que montrent les mises en page est le jour du poste (`argos-ui/tests/selection.test.mjs`).

## Préconditions et déclencheurs

Utilisateur authentifié ; mise en page publiée au catalogue.

## Entrées, sorties et validations

| Entrée / sortie | Contenu | Validation ou contrainte | Statut |
|---|---|---|---|
| Choix de mise en page | `PUT /api/v1/preferences/mise-en-page` `{"miseEnPage": "gazette"}` | doit être publié au catalogue, sinon refus 400 `MISE_EN_PAGE_INCONNUE` (AFF-01) | [EXISTANT] — `PreferencesResource`, `api/preference/PreferencesResourceTest` |
| Préférence | `GET /api/v1/preferences` : mise en page appliquée, mise en page choisie, indicateur et message de retrait | enregistrée côté serveur, table `workspace_preference_utilisateur` (AFF-03) | [EXISTANT] — `PreferencesRepository`, migration `V7__preferences_utilisateur.sql`, clé : compte Argos |
| Choix du thème (AFF-12) | `PUT /api/v1/preferences/theme` `{"theme": "SOMBRE"}` ; `GET /api/v1/preferences` renvoie `theme` (appliqué) et `themeChoisi` | `SYSTEME`, `CLAIR` ou `SOMBRE` exactement, sinon refus 400 `DONNEE_INVALIDE` et préférence inchangée (AFF-12-S5) | [EXIGENCE] — `2026-12-12-proposer-un-theme-sombre` (archivé) ; `PreferencesThemeTest`, migration `V56__theme_d_affichage.sql` |
| Catalogue | `GET /api/v1/catalogue/mises-en-page` : mises en page publiées, défaut signalé | une mise en page retirée (`argos.catalogue.mises-en-page.retirees`) n'est plus listée ni choisissable | [EXISTANT] — `CatalogueMisesEnPage`, `api/catalogue/CatalogueResourceTest`, `api/preference/PreferencesResourceUnitaireTest` |

## Règles métier

| Règle | Exigence(s) | Source | Statut |
|---|---|---|---|
| Le choix se fait parmi le catalogue | AFF-01 | ARCH-0023 | [EXISTANT] — serveur ; tests AFF-01-S1, AFF-01-S2 |
| Contenu, droits et mentions identiques dans toute mise en page | AFF-02 | ARCH-0023 ; dossier v2.4 §A.3 | [EXIGENCE] — implémentée : couches séparées (`argos-ui/tests/architecture.test.mjs`) ; mêmes faits, liens et mentions dans les quatre mises en page sur un même jeu (`argos-ui/tests/mises-en-page.test.mjs`, banc `e2e/accessibilite/`) ; veille réelle transposée rendue dans les quatre mises en page (`argos-ui/tests/veille-affichee.test.mjs`, `argos-ui/tests/mises-en-page.test.mjs`) ; E2E `e2e/tests/veille.spec.ts` « 2.4 (AFF-02-S1, AFF-02-S2) » sur la veille réelle (2026-11-17) |
| Préférence partagée web / desktop | AFF-03 | ARCH-0023 ; ARCH-0061 | [EXIGENCE] — implémentée : préférence serveur ; E2E web puis desktop (`e2e/desktop/affichage.spec.ts`, application Electron réelle) passe ; la connexion du desktop avec le navigateur réellement installé sur le poste reste à vérifier à la main (navigateur du système simulé dans l'E2E) |
| `classique` par défaut et en repli | AFF-04 | ARCH-0023 | [EXISTANT] — serveur (`ResolutionPreferences`) et IHM (`resolution.ts`) ; tests AFF-04-S1, AFF-04-S2 |
| Accessibilité vérifiée avant publication | AFF-05 | ARCH-0023 | [EXIGENCE] — partiellement implémentée : audit des quatre mises en page du 2026-11-17 ([rapport](../architecture/quality/audit-accessibilite-mises-en-page.md)) ; un couple de couleurs sous le seuil fait échouer les tests de l'IHM ; la publication au catalogue du serveur n'est pas bloquée par ce contrôle ([DÉCISION] du porteur du projet du 2026-11-19 : aucun contrôle côté serveur, voir « Qualités mesurables ») |
| Trois éléments ou vignettes par ligne au plus, puis deux et un ; « Ma veille » et « Actualités » en maçonnerie, dans l'ordre de restitution | AFF-08 | porteur, 2026-12-05 et 2026-12-11 ; AFF-05 | [EXIGENCE] — [`revoir-navigation-et-veille`](/openspec/changes/archive/2026-12-07-revoir-navigation-et-veille/proposal.md) (archivé) ; vignettes et maçonnerie : `2026-12-12-refondre-navigation-et-pages` (archivé) |
| Page à 80 % de la fenêtre, toute la largeur sous 48rem ; barre fixe qui ne masque ni le titre ni l'élément focalisé | AFF-11 | porteur, captures annotées du 2026-12-11 ; AFF-05 ; ARCH-0023 | [EXIGENCE] — `2026-12-12-refondre-navigation-et-pages` (archivé) (`argos-ui/src/assets/main.css`, `argos-ui/src/App.vue`) |
| Extrait de la source replié sur quatre lignes, avec « Lire la suite » | AFF-09 | porteur, 2026-12-05 ; AFF-02 ; AFF-05 | [EXIGENCE] — [`revoir-navigation-et-veille`](/openspec/changes/archive/2026-12-07-revoir-navigation-et-veille/proposal.md) ; implémentée |
| Décor propre à la nature : une actualité porte l'intertitre de sa nature, jamais le décor d'un avis de sécurité | AFF-06 | porteur, 2026-12-03 et 2026-12-08 (Q-11) ; ARCH-0023 | [EXISTANT] — AFF-06-S1 : `argos-ui/src/views/ActualitesView.vue`, `argos-ui/src/contenu/actualite-affichee.ts`, `argos-ui/tests/vues/actualites.spec.ts` ; « Actualités » est une liste de cartes hors des quatre mises en page de « Ma veille » |
| Navigation regroupée : « Actualités » en lien simple, sous-menus « S'abonner » et « À propos », icône de paramétrage à droite avant le nom et « Se déconnecter », même barre dans les quatre mises en page | AFF-10 | porteur, 2026-12-07 et 2026-12-11 ; AFF-02 ; AFF-05 ; ARCH-0023 | [EXIGENCE] — AFF-10 modifiée par `2026-12-12-refondre-navigation-et-pages` (archivé) (`argos-ui/src/App.vue`, `argos-ui/src/contenu/navigation.ts`, `argos-ui/src/contenu/SousMenu.vue`, tests cités ci-dessus) ; première version : [`regrouper-navigation-et-actualites`](/openspec/changes/archive/2026-12-08-regrouper-navigation-et-actualites/proposal.md) (archivé) |
| Thème « Système », « Clair » ou « Sombre », partagé web et desktop, appliqué au cadre et aux quatre mises en page, contrastes conformes dans les deux thèmes | AFF-12, AFF-14 | porteur, 2026-12-11 ; AFF-03 ; AFF-05 ; ARCH-0023 | [EXIGENCE] — `2026-12-12-proposer-un-theme-sombre` (archivé) (`argos-ui/src/theme.ts`, `argos-ui/src/contenu/BoutonTheme.vue`, `argos-ui/src/assets/theme.css`) |

## Droits d'accès et restrictions

La mise en page ne change aucun droit : elle ne reçoit que des éléments déjà autorisés (voir DC-2 du changement).

## Effets de bord observables

Modification de la préférence de l'utilisateur ; aucune autre donnée.

## Qualités mesurables

[DÉCISION — porteur du projet, 2026-12-12 ; [`proposer-un-theme-sombre`](/openspec/changes/archive/2026-12-12-proposer-un-theme-sombre/proposal.md), AFF-13] Navigateurs pris en charge par le portail web : versions de 2024 et après, soit Chrome et Edge 123, Firefox 120 et Safari 17.5 ou plus récents. Les palettes des mises en page emploient la fonction CSS `light-dark()` (`couleursSelonTheme` de `argos-ui/src/mises-en-page/contraste.ts`), que les versions antérieures ignorent. Le client desktop embarque son propre moteur (Electron).

[DÉCISION — 2026-11-16] Référentiel d'accessibilité : RGAA 4.1.2 (aligné sur WCAG 2.1 AA), vérifié sur les mêmes écrans de référence pour chaque mise en page (AFF-05).

[DÉCISION — porteur du projet, 2026-11-19 (F6)] AFF-05 : aucun contrôle d'accessibilité côté serveur. La conformité des mises en page est vérifiée par les tests de l'IHM (`argos-ui/tests/contrastes.test.mjs`, `e2e/accessibilite/mises-en-page.spec.ts`) et par l'audit d'accessibilité ; AFF-05 reste partiellement implémentée, le catalogue du serveur ne refusant pas lui-même une mise en page non conforme. Décision consignée dans la [spec de référence](/openspec/specs/affichage-personnalise/spec.md) (AFF-05).

[EXISTANT] Audit du 2026-11-17 ([rapport](../architecture/quality/audit-accessibilite-mises-en-page.md)) : contraste minimal du texte rendu 4,97:1 (`fantaisie`) à 6,67:1 (`gazette`), lecture à 320 px sans défilement horizontal, tabulation et focus, mouvement réduit, structure et décor contrôlés ; restitution par lecteur d'écran non vérifiée.

## Diagrammes

### DF-AFF-1 — Mise en page appliquée à l'ouverture

- **Question** : quelle mise en page s'affiche quand un utilisateur ouvre Argos ?
- **Type** : organigramme
- **Portée** : implémentation de `personnaliser-profils-et-affichage`
- **Exigences** : AFF-01, AFF-03, AFF-04

```mermaid
flowchart TD
    A["L'utilisateur ouvre Argos<br/>(web ou desktop)"] --> B{"Préférence de<br/>mise en page ?"}
    B -- "aucune" --> D["Afficher classique"]
    B -- "renseignée" --> C{"Mise en page publiée<br/>au catalogue ?"}
    C -- "oui" --> E["Afficher la mise en page choisie"]
    C -- "non, retirée" --> F["Afficher classique<br/>et informer l'utilisateur"]
```

La préférence est lue sur le serveur : le portail web et le desktop suivent le même chemin et affichent donc la même mise en page.

La présentation de « Ma veille », par date ou par priorité, est une seconde préférence du même compte, enregistrée et lue de la même façon (`PUT /api/v1/preferences/presentation`, colonne `presentation_veille`, [`profils-veille`](profils-veille.md), PRF-14-S3) : le choix fait sur le web est retrouvé sur le desktop.

### DF-AFF-2 — Choix d'une mise en page

- **Question** : que traverse le choix d'une mise en page, de l'écran à la base, et qu'est-ce qui le refuse ?
- **Type** : UML séquence
- **Portée** : [EXISTANT] vérifié (`argos-ui/src/views/AffichageView.vue`, `argos-ui/src/api/veille.ts`, `io.argos.api.preference.PreferencesResource` et `ResolutionPreferences`, `io.argos.catalog.miseenpage.CatalogueMisesEnPage`, `io.argos.workspace.preference.PreferencesService` et `PreferencesRepository`, migration `V7__preferences_utilisateur.sql` ; `api/preference/PreferencesResourceUnitaireTest`, `argos-ui/tests/vues/affichage.spec.ts`)
- **Exigences** : AFF-01, AFF-03, AFF-04

```mermaid
%%{init: {"sequence": {"wrap": true, "width": 120, "actorMargin": 24}}}%%
sequenceDiagram
    actor U as Utilisateur
    participant V as AffichageView
    participant R as PreferencesResource
    participant C as CatalogueMisesEnPage
    participant S as PreferencesService
    participant DB as PostgreSQL
    participant X as ResolutionPreferences

    U->>V: choisit une mise en page
    V->>R: PUT /api/v1/preferences/mise-en-page
    alt sans session
        R-->>V: 401
        V-->>U: invite à se connecter, classique reste appliquée
    else session ouverte
        R->>C: estPubliee(identifiant)
        alt absente du catalogue ou retirée
            R-->>V: 400 MISE_EN_PAGE_INCONNUE
            V-->>U: message du refus, mise en page inchangée (AFF-01-S2)
        else publiée
            R->>S: choisirMiseEnPage(compte, identifiant)
            S->>DB: écrire mise_en_page pour le compte
            S->>DB: relire les préférences du compte
            R->>X: resoudre(préférences enregistrées)
            X-->>R: PreferencesEffectives
            R-->>V: 200 PreferencesEffectives
            V-->>U: aperçu dans la mise en page choisie (AFF-01-S1)
        end
    end
```

| Étape | Précision |
|---|---|
| Entrée | Corps `ChoixMiseEnPage` ; `choisirMiseEnPage` de `argos-ui/src/api/veille.ts`. Le client desktop embarque la même IHM et suit le même chemin (AFF-03). |
| 401 | Refus de la ressource `@Authenticated`, avant tout contrôle du catalogue (`argos-server/src/test/resources/securite/matrice-roles.tsv`). |
| Catalogue | `catalog/mises-en-page.json`, moins les identifiants de `argos.catalogue.mises-en-page.retirees` ; `classique` ne peut pas être retirée. |
| Écriture | Table `workspace_preference_utilisateur`, une ligne par compte (`compte_id`), insérée ou mise à jour, sous le contexte du compte (`ContexteBase`). |
| Résolution | Une préférence absente ou retirée du catalogue rend `classique`, avec `miseEnPageIndisponible` et un message dans le second cas (AFF-04, DF-AFF-1). |
| Affichage | `resoudreMiseEnPage` de `argos-ui/src/contenu/resolution.ts` ne retient que les identifiants de `argos-ui/src/mises-en-page/registre.ts`. |

Le thème suit le même chemin par `PUT /api/v1/preferences/theme` (colonne `theme`, refus 400 `DONNEE_INVALIDE`, AFF-12-S5) ; `choisirEtAppliquerTheme` de `argos-ui/src/theme.ts` applique ensuite le thème rendu par le serveur, sans rechargement.

### DF-AFF-3 — Modèle commun des mises en page

- **Question** : que reçoit chaque mise en page, et qu'est-ce qui garantit les mêmes éléments et les mêmes mentions dans les quatre ?
- **Type** : UML classes (interfaces TypeScript, toutes en lecture seule)
- **Portée** : [EXISTANT] vérifié (`argos-ui/src/mises-en-page/modele.ts`, `argos-ui/src/mises-en-page/registre.ts`, `argos-ui/src/contenu/veille-affichee.ts` ; `argos-ui/tests/mises-en-page.test.mjs`, `argos-ui/tests/architecture.test.mjs`)
- **Exigences** : AFF-02, AFF-06, AFF-09

```mermaid
classDiagram
    class ProprietesMiseEnPage {
        niveauTitre
    }
    class VeilleAffichee {
        exemple
        composeeLe
    }
    class RubriqueAffichee {
        profil
        identifiant
        libelle
    }
    class RubriqueSommaire {
        nombre
    }
    class ElementAffiche {
        identifiant
        titre
        resume
        type
        gravite
        action
    }
    class MentionsElement {
        source
        publieLe
        niveauConfiance
        resumeProduitParIA
        attribution
        validation
    }
    class FaitsElement {
        extrait
        precision
    }
    class PaquetAffiche {
        nom
        versions
        correctif
    }
    class ProjetConcerne {
        nom
        niveau
    }

    ProprietesMiseEnPage "1" *-- "1" VeilleAffichee : veille
    VeilleAffichee "1" *-- "0..*" RubriqueSommaire : rubriques
    VeilleAffichee "1" *-- "0..*" ElementAffiche : elements, ordre reçu
    RubriqueAffichee <|-- RubriqueSommaire
    ElementAffiche "1" *-- "1" MentionsElement : mentions
    ElementAffiche "1" *-- "0..1" FaitsElement : faits
    ElementAffiche "1" *-- "0..*" RubriqueAffichee : rubriques
    ElementAffiche "1" *-- "0..*" ProjetConcerne : projets
    FaitsElement "1" *-- "0..*" PaquetAffiche : paquets
```

Les quatre composants de `MISES_EN_PAGE` (`classique`, `journal`, `fantaisie`, `gazette`) reçoivent `ProprietesMiseEnPage` et rien d'autre : ni client d'API ni règle de droits (`argos-ui/tests/architecture.test.mjs`). La couche contenu construit le modèle à partir de `GET /api/v1/me/veille` (`argos-ui/src/contenu/veille-affichee.ts`) ; le serveur a déjà appliqué droits, profils et garde-fous.

| Invariant | Portée dans le modèle | Preuve |
|---|---|---|
| Tous les éléments, une fois chacun, dans l'ordre reçu | `VeilleAffichee.elements` | `argos-ui/tests/mises-en-page.test.mjs`, test « chaque mise en page restitue tous les éléments » |
| Mentions jamais omises | `ElementAffiche.mentions` est obligatoire ; `source` et `resumeProduitParIA` n'admettent pas l'absence | même fichier, tests « mêmes faits, mêmes liens et mêmes mentions » et « résumé produit par l’IA » |
| Libellés fournis par la couche contenu | `type`, `gravite` et `niveauConfiance` sont des `Libelle` (code et libellé) : une mise en page ne traduit aucun code | `argos-ui/src/mises-en-page/modele.ts` |
| Nature de l'élément | `type.code` vaut `avis-securite`, `fiche-reglementaire`, `nouvelle-version`, `fin-de-support`, `echeance` ou `actualite` ; il choisit le décor (AFF-06) | `argos-ui/src/mises-en-page/modele.ts` |
| Extrait entier dans le document | `FaitsElement.extrait` porte l'extrait complet ; le repli sur quatre lignes est une affaire de forme (AFF-09) | `argos-ui/src/mises-en-page/ASavoir.vue` |

`MentionsElement` porte aussi `gardeFous`, `origines` et `sujets` (listes de textes) ; `ElementAffiche` porte `resumeAttendu`. Les vignettes de sujets, d'entités et de baromètres ont leurs propres modèles dans le même fichier (`VignetteSujet`, `VignetteEntite`, `VignetteBarometre`), sans relation avec `VeilleAffichee`.

## Critères d'acceptation

Scénarios AFF-01-S1 à AFF-05-S1, AFF-08-S1 à S5, AFF-10-S1 à S6, AFF-11-S1 à S4, AFF-12-S1 à S6, AFF-13-S1 et AFF-14-S1 de la [spec de référence](/openspec/specs/affichage-personnalise/spec.md) ; [delta de `refondre-navigation-et-pages`](/openspec/changes/archive/2026-12-12-refondre-navigation-et-pages/specs/affichage-personnalise/spec.md). Sur le poste, AFF-10 est vue en recette R-11 ; la largeur de 320 px, le compte sans administration et le client desktop sont en recette R-13, non jouée (`docs/project/validation/recette-poste.md`).

## Interprétations introduites par un changement

- Mise en page par défaut `classique` et repli en cas de retrait (AFF-04) : non précisé par la demande, à faire valider.
- Contrôle d'accessibilité avant publication (AFF-05) : ajouté par cohérence avec les mentions obligatoires, à faire valider.
- [PROPOSITION — `refondre-navigation-et-pages` (archivé)] Le composable de maçonnerie vit dans la couche mise en page (`argos-ui/src/mises-en-page/maconnerie.ts`), et non dans la couche contenu comme le prévoit la conception : ARCH-0023 interdit à une mise en page d'importer `contenu/`, et le composable n'importe que `vue`. `ActualitesView.vue` l'appelle aussi.
- [PROPOSITION — `refondre-navigation-et-pages` (archivé)] « Actualités » range en maçonnerie sa liste principale seulement ; les sections des thèmes « Cinéma et séries », « Musique » et « Emploi » restent des listes simples.
- [PROPOSITION — `refondre-navigation-et-pages` (archivé)] L'icône de paramétrage paraît aussi sans session : Profils et Mise en page y mènent alors à la connexion (garde des vues).

## Écarts constatés

Aucun écart avec ARCH-0061, ARCH-0023 et le dossier v2.4 §A.3.

Écarts de AFF-10 : « Alertes » reste au premier niveau sur le client desktop ([DÉCISION] porteur, 2026-12-08 et 2026-12-11) ; la restitution de la barre par un lecteur d'écran n'est pas vérifiée. Écarts connus du banc `e2e/accessibilite/barre.spec.ts`, confirmés par le porteur le 2026-12-08 : les boutons de sous-menu, identifiés par leur texte comme les liens voisins, sont exclus de la vérification de bordure, et l'icône « Paramètres » n'a pas de mesure de contraste propre. [DÉCISION] Porteur du projet, 2026-12-08 : un changement de page (`CHANGEMENT_PAGE`) s'affiche comme un article dans « Actualités ». Écart avec les maquettes : la mise en page `fantaisie` fonce le sarcelle et le rouge de la maquette, qui n'atteignent pas 4,5:1 sur les cartes roses (écart E2 du [rapport d'audit](../architecture/quality/audit-accessibilite-mises-en-page.md)) ; les polices des maquettes sont embarquées au lieu d'être chargées depuis Google Fonts.

## Questions ouvertes

| ID | Question | Impact | Destinataire |
|---|---|---|---|
| Q-4 | Référentiel d'accessibilité (RGAA, WCAG 2.1 AA) ? | répondue le 2026-11-16 : RGAA 4.1.2 (aligné sur WCAG 2.1 AA) [DÉCISION] | RSSI / référent accessibilité |

## Traçabilité

| Exigence | Scénarios | Conception / diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| AFF-01 | AFF-01-S1, AFF-01-S2 | DC-1, DF-AFF-1 | 2.1, 2.2 | `argos-server/src/test/java/io/argos/api/preference/PreferencesResourceTest.java`, `api/OpenApiContractTest` — passent |
| AFF-02 | AFF-02-S1, AFF-02-S2 | DC-2 | 2.3, 2.4 | `argos-ui/tests/architecture.test.mjs`, `argos-ui/tests/mises-en-page.test.mjs` passent ; banc `e2e/accessibilite/mises-en-page.spec.ts` passe ; `argos-ui/tests/veille-affichee.test.mjs` passe ; E2E `e2e/tests/veille.spec.ts` « 2.4 » et « 3.9, AFF-02-S2 (PRF-02-S4) » passent (2026-11-17) |
| AFF-03 | AFF-03-S1 | DC-1, DF-AFF-1 | 2.5, 5.2 | `api/preference/PreferencesResourceTest` ; E2E web `e2e/tests/affichage.spec.ts` ; E2E web puis desktop `e2e/desktop/affichage.spec.ts` (« fantaisie » choisie sur le web, appliquée par l'application Electron ; « gazette » choisie sur le web, « Ma veille » en gazette sur le desktop) — passent |
| AFF-04 | AFF-04-S1, AFF-04-S2 | DF-AFF-1 | 2.2 | `api/preference/PreferencesResourceTest`, `api/preference/PreferencesResourceUnitaireTest`, `argos-ui/tests/resolution.test.mjs` — passent |
| AFF-05 | AFF-05-S1 | — | 1.4, 2.6 | [rapport d'audit](../architecture/quality/audit-accessibilite-mises-en-page.md) ; `argos-ui/tests/contrastes.test.mjs`, `e2e/accessibilite/mises-en-page.spec.ts` passent |
| AFF-06 | AFF-06-S1 | `enrichir-ma-veille` « Composants » | 2.2 | `argos-ui/tests/vues/actualites.spec.ts` (intertitre de la nature, aucun « Avis de recherche », « Signalement » ni « Alerte ») |
| AFF-08 | AFF-08-S1, -S2 | `revoir-navigation-et-veille`, D1 | 1.1 | banc `e2e/accessibilite/mises-en-page.spec.ts` (768 à 2560 px, 320 et 375 px) — passe (2026-12-05) |
| AFF-09 | AFF-09-S1, -S2 | `revoir-navigation-et-veille`, D2 | 1.2 | `argos-ui/tests/vues/a-savoir.spec.ts` ; banc `e2e/accessibilite/mises-en-page.spec.ts` — passent (2026-12-05) |
| AFF-10 | AFF-10-S1 à -S5 | [`regrouper-navigation-et-actualites`](/openspec/changes/archive/2026-12-08-regrouper-navigation-et-actualites/design.md) D1, D2, DC-1 | 1.1 à 1.3 | `argos-ui/tests/navigation-entrees.test.mjs`, `argos-ui/tests/vues/sous-menu.spec.ts`, `argos-ui/tests/vues/navigation.spec.ts` ; banc `e2e/accessibilite/barre.spec.ts` ; E2E `e2e/tests/veille.spec.ts` et `e2e/tests/actualites.spec.ts` — écrits, exécution à lire dans la CI de la pull request |
| AFF-08 (modifiée) | AFF-08-S1 à S5 | [`refondre-navigation-et-pages`](/openspec/changes/archive/2026-12-12-refondre-navigation-et-pages/design.md) « Rangement en maçonnerie » | 4.1, 4.2 | `argos-ui/tests/maconnerie.test.mjs`, `argos-ui/tests/vues/maconnerie.spec.ts` (S3, S5) ; banc `e2e/accessibilite/mises-en-page.spec.ts` (S1, S2), `e2e/accessibilite/cadre.spec.ts` (S3, S2), `e2e/accessibilite/composition-gazette.spec.ts` ; E2E `e2e/tests/sujets.spec.ts` (S4) — écrits, exécution non consignée |
| AFF-10 (modifiée) | AFF-10-S1 à S6 | `refondre-navigation-et-pages` « Arborescence et adresses », DC-1 | 1.1, 2.1, 2.2 | `argos-ui/tests/navigation-entrees.test.mjs` (S1, S2, S4, S6), `argos-ui/tests/vues/navigation.spec.ts` (S1, S2, S4 à S6), `argos-ui/tests/vues/sous-menu.spec.ts` (S3, S4), `argos-ui/tests/garde.test.mjs` (S6), `argos-ui/tests/vues/integrite.spec.ts` (S2) ; banc `e2e/accessibilite/barre.spec.ts` (S3, S4) ; E2E `e2e/tests/actualites.spec.ts`, `e2e/tests/veille.spec.ts` — écrits, exécution non consignée |
| AFF-11 | AFF-11-S1 à S4 | `refondre-navigation-et-pages` « Cadre de page » | 1.1, 1.2 | `argos-ui/tests/vues/largeur.spec.ts` (S1, S2, S4), `argos-ui/tests/vues/navigation.spec.ts` (S3) ; banc `e2e/accessibilite/cadre.spec.ts` (S1, S2, S4) — écrits, exécution non consignée |
| AFF-12 | AFF-12-S1 à S6 | [`proposer-un-theme-sombre`](/openspec/changes/archive/2026-12-12-proposer-un-theme-sombre/design.md) | 1.1 à 4.1 | `PreferencesThemeTest` (S1, S5), `MigrationV56Test` ; `argos-ui/tests/vues/theme.spec.ts` (S1, S2, S5), `argos-ui/tests/vues/bouton-theme.spec.ts` (S1, S4, S5), `argos-ui/tests/vues/affichage.spec.ts` (S1, S5), `argos-ui/tests/demarrage.test.mjs` (S2), `argos-ui/tests/contrastes.test.mjs` et `argos-ui/tests/theme-cadre.test.mjs` (S3) ; banc `e2e/accessibilite/mises-en-page.spec.ts` (S3) ; `argos-desktop/test/main.test.js` (S1, S6) — passent (2026-12-12) |
| AFF-13 | AFF-13-S1 | [`proposer-un-theme-sombre`](/openspec/changes/archive/2026-12-12-proposer-un-theme-sombre/design.md) | — | aucun test automatisé des versions de navigateurs |
| AFF-14 | AFF-14-S1 | [`proposer-un-theme-sombre`](/openspec/changes/archive/2026-12-12-proposer-un-theme-sombre/design.md) | — | `argos-ui/tests/demarrage.test.mjs` et `argos-ui/tests/vues/theme.spec.ts` (portail web) ; client desktop : AFF-12-S6, `argos-desktop/test/main.test.js` |
