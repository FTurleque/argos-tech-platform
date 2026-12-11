# Fiche capacité : `affichage-personnalise`

| Élément | Valeur |
|---|---|
| Préfixe d'exigences | `AFF` |
| Spec de référence | [`/openspec/specs/affichage-personnalise/spec.md`](/openspec/specs/affichage-personnalise/spec.md) |
| Changements en cours | [`refondre-navigation-et-pages`](/openspec/changes/refondre-navigation-et-pages/proposal.md) (AFF-08, AFF-10 modifiées, AFF-11, [PROPOSITION]) ; [`proposer-un-theme-sombre`](/openspec/changes/proposer-un-theme-sombre/proposal.md) (AFF-12, [PROPOSITION]) |
| Changements archivés | [`2026-11-19-personnaliser-profils-et-affichage`](/openspec/changes/archive/2026-11-19-personnaliser-profils-et-affichage/proposal.md) |
| Changement archivé du 2026-12-07 | [`revoir-navigation-et-veille`](/openspec/changes/archive/2026-12-07-revoir-navigation-et-veille/proposal.md) (AFF-08, AFF-09) |
| Changement archivé du 2026-12-08 | [`regrouper-navigation-et-actualites`](/openspec/changes/archive/2026-12-08-regrouper-navigation-et-actualites/proposal.md) (AFF-10) |
| Changement archivé du 2026-12-11 | [`enrichir-ma-veille`](/openspec/changes/archive/2026-12-11-enrichir-ma-veille/proposal.md) (AFF-06, AFF-07) |
| Statut de la capacité | livrée |
| Composants (arc42 §5) | `workspace`, `catalog`, `API & Security`, IHM `argos-ui` (couches contenu et mise en page) |

## Objectif

[EXIGENCE — ADR-0023 (Accepté)] Laisser chaque utilisateur choisir comment Argos s'affiche, pour une IHM « plus jolie et qui ne fasse pas penser au travail » (demande du porteur, 2026-11-15), sans jamais changer ce qui est affiché.

## Acteurs

| Acteur | Interaction | Statut |
|---|---|---|
| Utilisateur | choisit sa mise en page sur le web ou le desktop | [EXISTANT] — `#/affichage`, `api/preference/PreferencesResourceTest`, E2E `e2e/tests/affichage.spec.ts` et `e2e/desktop/affichage.spec.ts` |
| Administrateur plateforme | publie ou retire une mise en page du catalogue | [EXISTANT] — par configuration (`argos.catalogue.mises-en-page.retirees`), `api/preference/PreferencesResourceUnitaireTest` |

## Périmètre et exclusions

Inclus : catalogue des mises en page, choix par utilisateur, défaut, contenu identique, accessibilité. Exclus : réglages fins d'une mise en page (couleurs, densité), prévus plus tard.

Mises en page initiales [EXIGENCE — ADR-0023] :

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

[EXISTANT] Les écrans « Ma veille » (`#/veille`) et « Mise en page » (`#/affichage`) occupent la largeur de la fenêtre, jusqu'à 120rem ; les autres écrans gardent une colonne de lecture de 860 px (largeurs : `argos-ui/src/assets/main.css` ; écrans concernés : `argos-ui/tests/vues/largeur.spec.ts`). Dans les quatre mises en page, les éléments se rangent en colonnes selon la largeur disponible, trois par ligne au plus (AFF-08), et un texte sans espace (identifiant, adresse) passe à la ligne dans sa vignette, à 320, 768, 1280 et 1920 px (`e2e/accessibilite/mises-en-page.spec.ts`).

[EXIGENCE] — AFF-09 ; [`revoir-navigation-et-veille`](/openspec/changes/archive/2026-12-07-revoir-navigation-et-veille/proposal.md) ; implémentée : l'extrait de la source se montre sur quatre lignes au plus ; « Lire la suite » l'affiche en entier et « Réduire l’extrait » le replie, état annoncé aux aides techniques (AFF-09). Le texte reste entier dans le document ; paquets, versions, geste à faire et mentions ne se replient pas (`argos-ui/src/mises-en-page/ASavoir.vue`).

[EXISTANT — changement `suivre-des-sujets` (archivé), sans delta sur AFF] Les quatre mises en page dessinent aussi la vignette d'un sujet de la page « Découvrir » à partir d'un même modèle (`VignetteSujet` de `argos-ui/src/mises-en-page/modele.ts`, listes `ListeSujets*.vue` de chaque mise en page, icône `IconeSujet.vue`) ; le bouton de suivi est transmis par la couche contenu, une mise en page ne porte aucune commande. Preuves : `argos-ui/tests/mises-en-page-sujets.test.mjs`, `argos-ui/tests/vues/decouvrir.spec.ts`, `argos-ui/tests/contrastes.test.mjs`. Détail : fiche [`catalogue-sujets`](catalogue-sujets.md) (SUJ-02-S3).

[EXISTANT — [`regrouper-navigation-et-actualites`](/openspec/changes/archive/2026-12-08-regrouper-navigation-et-actualites/proposal.md), archivé le 2026-12-08 ; AFF-10 [EXIGENCE]] La barre de navigation (`argos-ui/src/App.vue`, entrées et sous-menus décrits par `argos-ui/src/contenu/navigation.ts`, composant `argos-ui/src/contenu/SousMenu.vue`) présente, dans cet ordre : « Ma veille », « Actualités » ▾, « Suivre » ▾, « Inventaire », « Alertes » avec son nombre d'alertes ouvertes (client desktop), puis une icône de paramètres de nom accessible « Paramètres ». « Suivre » regroupe Découvrir (`#/decouvrir`, page des vignettes de sujets du changement `suivre-des-sujets`, fiche [`catalogue-sujets`](catalogue-sujets.md)), Abonnements et Recherche (`argos-ui/src/contenu/navigation.ts`, `construireNavigation` ; `argos-ui/src/router.ts:43`). Les paramètres regroupent Profil, Mise en page, Poste (client desktop), Intégrité (administrateur plateforme) et À propos. Le sous-menu « Actualités » propose « Toutes les actualités », un lien par thème non vide avec son nombre et « Gérer mes sujets » (lien vers `#/decouvrir`, sans jamais porter le repère de page) ; sa page est décrite par PRF-20 (fiche [`profils-veille`](profils-veille.md)). Un sous-menu suit le modèle d'un bouton `aria-expanded` qui montre une liste de liens, sans rôle ARIA `menu` (D2 du changement) : il s'ouvre au clic ou à Entrée, se ferme par Échap et au choix d'une entrée (le focus revient au bouton du sous-menu, décision du porteur du 2026-12-08), au clic ailleurs et à la sortie du focus, et un seul sous-menu reste ouvert. Le bouton parent porte `aria-current="true"` quand la page courante est l'une des siennes, le lien de la page porte `aria-current="page"`, et un soulignement s'ajoute à la couleur. Sous 48rem, la liste s'affiche dans le flux, sans défilement horizontal à 320 px. La navigation appartient au cadre de l'application : elle est la même dans les quatre mises en page. Les adresses `#/veille`, `#/abonnements`, `#/recherche`, `#/profil`, `#/affichage` et `#/a-propos` restent valables. Preuves (tests écrits ; leur résultat d'exécution n'est pas consigné dans cette fiche) : `argos-ui/tests/navigation-entrees.test.mjs` (AFF-10-S1, S2, S4 ; ordre « Suivre [Découvrir | Abonnements | Recherche] » et lien « Gérer mes sujets » vers `/decouvrir`), `argos-ui/tests/vues/sous-menu.spec.ts` (AFF-10-S3, S4), `argos-ui/tests/vues/navigation.spec.ts` (AFF-10-S1, S4, S5), banc `e2e/accessibilite/barre.spec.ts` (AFF-10-S3, S4, lecture à 320 px) et `e2e/tests/veille.spec.ts` (navigation identique dans les quatre mises en page).

[EXISTANT] Un changement de page de « Ma veille », réussi ou en échec, ramène l'affichage et le focus sur le titre de l'écran ; une lecture abandonnée ne déplace rien (`argos-ui/tests/vues/veille.spec.ts`). La date de composition que montrent les mises en page est le jour du poste (`argos-ui/tests/selection.test.mjs`).

## Préconditions et déclencheurs

Utilisateur authentifié ; mise en page publiée au catalogue.

## Entrées, sorties et validations

| Entrée / sortie | Contenu | Validation ou contrainte | Statut |
|---|---|---|---|
| Choix de mise en page | `PUT /api/v1/preferences/mise-en-page` `{"miseEnPage": "gazette"}` | doit être publié au catalogue, sinon refus 400 `MISE_EN_PAGE_INCONNUE` (AFF-01) | [EXISTANT] — `PreferencesResource`, `api/preference/PreferencesResourceTest` |
| Préférence | `GET /api/v1/preferences` : mise en page appliquée, mise en page choisie, indicateur et message de retrait | enregistrée côté serveur, table `workspace_preference_utilisateur` (AFF-03) | [EXISTANT] — `PreferencesRepository`, migration `V7__preferences_utilisateur.sql`, clé : compte Argos |
| Catalogue | `GET /api/v1/catalogue/mises-en-page` : mises en page publiées, défaut signalé | une mise en page retirée (`argos.catalogue.mises-en-page.retirees`) n'est plus listée ni choisissable | [EXISTANT] — `CatalogueMisesEnPage`, `api/catalogue/CatalogueResourceTest`, `api/preference/PreferencesResourceUnitaireTest` |

## Règles métier

| Règle | Exigence(s) | Source | Statut |
|---|---|---|---|
| Le choix se fait parmi le catalogue | AFF-01 | ADR-0023 | [EXISTANT] — serveur ; tests AFF-01-S1, AFF-01-S2 |
| Contenu, droits et mentions identiques dans toute mise en page | AFF-02 | ADR-0023 ; dossier v2.4 §A.3 | [EXIGENCE] — implémentée : couches séparées (`argos-ui/tests/architecture.test.mjs`) ; mêmes faits, liens et mentions dans les quatre mises en page sur un même jeu (`argos-ui/tests/mises-en-page.test.mjs`, banc `e2e/accessibilite/`) ; veille réelle transposée rendue dans les quatre mises en page (`argos-ui/tests/veille-affichee.test.mjs`, `argos-ui/tests/mises-en-page.test.mjs`) ; E2E `e2e/tests/veille.spec.ts` « 2.4 (AFF-02-S1, AFF-02-S2) » sur la veille réelle (2026-11-17) |
| Préférence partagée web / desktop | AFF-03 | ADR-0023 ; ADR-0022 | [EXIGENCE] — implémentée : préférence serveur ; E2E web puis desktop (`e2e/desktop/affichage.spec.ts`, application Electron réelle) passe ; la connexion du desktop avec le navigateur réellement installé sur le poste reste à vérifier à la main (navigateur du système simulé dans l'E2E) |
| `classique` par défaut et en repli | AFF-04 | ADR-0023 | [EXISTANT] — serveur (`ResolutionPreferences`) et IHM (`resolution.ts`) ; tests AFF-04-S1, AFF-04-S2 |
| Accessibilité vérifiée avant publication | AFF-05 | ADR-0023 | [EXIGENCE] — partiellement implémentée : audit des quatre mises en page du 2026-11-17 ([rapport](../architecture/quality/audit-accessibilite-mises-en-page.md)) ; un couple de couleurs sous le seuil fait échouer les tests de l'IHM ; la publication au catalogue du serveur n'est pas bloquée par ce contrôle ([DÉCISION] du porteur du projet du 2026-11-19 : aucun contrôle côté serveur, voir « Qualités mesurables ») |
| Trois éléments de veille par ligne au plus, une colonne sur un écran étroit | AFF-08 | porteur, 2026-12-05 ; AFF-05 | [EXIGENCE] — [`revoir-navigation-et-veille`](/openspec/changes/archive/2026-12-07-revoir-navigation-et-veille/proposal.md) ; implémentée |
| Extrait de la source replié sur quatre lignes, avec « Lire la suite » | AFF-09 | porteur, 2026-12-05 ; AFF-02 ; AFF-05 | [EXIGENCE] — [`revoir-navigation-et-veille`](/openspec/changes/archive/2026-12-07-revoir-navigation-et-veille/proposal.md) ; implémentée |
| Décor propre à la nature : une actualité porte l'intertitre de sa nature, jamais le décor d'un avis de sécurité | AFF-06 | porteur, 2026-12-03 et 2026-12-08 (Q-11) ; ADR-0023 | [EXISTANT] — AFF-06-S1 : `argos-ui/src/views/ActualitesView.vue`, `argos-ui/src/contenu/actualite-affichee.ts`, `argos-ui/tests/vues/actualites.spec.ts` ; « Actualités » est une liste de cartes hors des quatre mises en page de « Ma veille » |
| Navigation regroupée : sous-menus « Actualités » et « Suivre », icône de paramètres, même barre dans les quatre mises en page | AFF-10 | porteur, 2026-12-07, sur maquette ; AFF-02 ; AFF-05 ; ADR-0023 | [EXISTANT] — `argos-ui/src/App.vue`, `argos-ui/src/contenu/navigation.ts`, `argos-ui/src/contenu/SousMenu.vue`, tests de la section « Navigation regroupée » ci-dessus ; l'exigence est [EXIGENCE] ([`regrouper-navigation-et-actualites`](/openspec/changes/archive/2026-12-08-regrouper-navigation-et-actualites/proposal.md), archivé le 2026-12-08) |

## Droits d'accès et restrictions

La mise en page ne change aucun droit : elle ne reçoit que des éléments déjà autorisés (voir DC-2 du changement).

## Effets de bord observables

Modification de la préférence de l'utilisateur ; aucune autre donnée.

## Qualités mesurables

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

## Critères d'acceptation

Scénarios AFF-01-S1 à AFF-05-S1 et AFF-10-S1 à AFF-10-S5 de la [spec de référence](/openspec/specs/affichage-personnalise/spec.md) (AFF-10 : [delta de `regrouper-navigation-et-actualites`](/openspec/changes/archive/2026-12-08-regrouper-navigation-et-actualites/specs/affichage-personnalise/spec.md)).

## Interprétations introduites par un changement

- Mise en page par défaut `classique` et repli en cas de retrait (AFF-04) : non précisé par la demande, à faire valider.
- Contrôle d'accessibilité avant publication (AFF-05) : ajouté par cohérence avec les mentions obligatoires, à faire valider.

## Écarts constatés

Aucun écart avec ADR-0022, ADR-0023 et le dossier v2.4 §A.3.

Écarts de AFF-10 (changement `regrouper-navigation-et-actualites`, archivé le 2026-12-08) : « Alertes » reste au premier niveau sur le client desktop (question Q-1 du changement, répondue par le porteur le 2026-12-08) ; la restitution de la barre par un lecteur d'écran n'est pas vérifiée. Écarts connus du banc `e2e/accessibilite/barre.spec.ts`, confirmés par le porteur le 2026-12-08 : les boutons de sous-menu, identifiés par leur texte comme les liens voisins, sont exclus de la vérification de bordure, et l'icône « Paramètres » n'a pas de mesure de contraste propre. [DÉCISION] Porteur du projet, 2026-12-08 : un changement de page (`CHANGEMENT_PAGE`) s'affiche comme un article dans « Actualités » (Q-2 du changement) ; « Découvrir » rejoint « Suivre » avec la page des vignettes, et « Gérer mes sujets » mène à `#/abonnements` d'ici là (Q-3 du changement) ; la page des vignettes existe (`suivre-des-sujets`), « Découvrir » figure dans « Suivre » et « Gérer mes sujets » mène à `#/decouvrir`. Écart avec les maquettes : la mise en page `fantaisie` fonce le sarcelle et le rouge de la maquette, qui n'atteignent pas 4,5:1 sur les cartes roses (écart E2 du [rapport d'audit](../architecture/quality/audit-accessibilite-mises-en-page.md)) ; les polices des maquettes sont embarquées au lieu d'être chargées depuis Google Fonts.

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
