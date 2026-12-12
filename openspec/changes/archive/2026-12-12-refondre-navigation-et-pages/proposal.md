# Proposition : refondre la navigation et la mise en page des pages

## Why — Pourquoi

Le 2026-12-11, le porteur du projet a annoté six captures du portail web servi sur le poste [EXIGENCE] : les pages n'occupent qu'une colonne étroite au centre de l'écran, « Découvrir » range deux vignettes par ligne, « Ma veille » laisse des trous blancs entre des cartes de hauteurs différentes, « À propos » mêle l'état du serveur et un long guide sans capture, et la barre de navigation disparaît au défilement. Il a fixé le même jour une nouvelle arborescence des menus, où « S'abonner » regroupe tout ce qui règle le contenu de « Ma veille » et d'« Actualités » [DÉCISION]. Ce changement applique ces décisions à l'IHM, sans toucher au contrat REST.

## What Changes — Changements

- Barre de navigation fixe en haut de la fenêtre, visible pendant le défilement.
- Nouvelle arborescence : « Ma veille », « Actualités » (lien simple), « S'abonner » ▾ (Recherche, Gérer l'actualité, Gérer ma veille, Mes abonnements, Sources), « Inventaire », « Alertes » (desktop), « À propos » ▾ (ARGOS en bref, Guide utilisateur). À droite : l'icône de paramétrage ▾ (Profils, Mise en page, Poste sur le desktop, Intégrité pour l'administrateur plateforme), le nom de la personne, « Se déconnecter », puis l'indication du client.
- Chaque page occupe 80 % de la largeur de la fenêtre ; sous 48rem elle en prend toute la largeur, marges comprises.
- « Gérer ma veille » et « Gérer l'actualité » remplacent « Découvrir » : trois vignettes par ligne au plus, jusqu'à une seule sur écran étroit.
- « Ma veille » et « Actualités » rangent leurs éléments en maçonnerie : trois colonnes au plus, sans trou, l'ordre du document restant l'ordre par date.
- « Actualités » devient un lien simple ; la page garde un filtre par thème (« Tous » et les thèmes non vides, avec leur nombre).
- « À propos » devient un menu : « ARGOS en bref » (état et versions encadrés, puis présentation de l'application) et « Guide utilisateur » (une rubrique détaillée par page, avec captures d'écran).
- « Recherche » cherche d'un même champ les sujets à suivre et les éléments de veille.
- « Sources » présente le thème de chaque source comme une valeur modifiable, et non plus comme un champ vide suivi de « Ranger » (le rangement automatique relève du changement `ranger-les-sources-automatiquement`).

## Capabilities — Capacités

### New Capabilities — Nouvelles capacités

Aucune.

### Modified Capabilities — Capacités modifiées

- `affichage-personnalise` : AFF-08 et AFF-10 modifiées ; AFF-11 ajoutée (largeur des pages et barre fixe).
- `a-propos-aide` : APR-01 et APR-02 modifiées (menu « À propos », guide détaillé avec captures).
- `profils-veille` : PRF-20 retirée ; PRF-23 ajoutée (« Actualités » en lien simple, filtre par thème dans la page) ; PRF-13 modifiée (filtre par thème dans la page) ; PRF-12 et PRF-16 modifiées (renvoi à PRF-23, page « Gérer l'actualité »).
- `catalogue-sujets` : SUJ-02, SUJ-05 et SUJ-07 modifiées (page « Gérer ma veille ») ; SUJ-13 ajoutée (« Gérer ma veille » et « Gérer l'actualité »).
- `entites-suivies` : ENT-10 modifiée (mentions dans « Gérer l'actualité ») ; ENT-18 modifiée (renvoi à PRF-23).
- `recherche-veille` : RCH-08 ajoutée (sujets à suivre dans la recherche).

## Périmètre

### Inclus

- Cadre de l'IHM (`App.vue`, `contenu/navigation.ts`, `assets/main.css`), routes, vues « Découvrir », « Actualités », « À propos », « Recherche », « Sources », les quatre mises en page et le guide.
- Captures du guide produites par Playwright sur un jeu de démonstration.

### Exclu

- Sélecteur de profil dans la barre et abonnements rattachés à un profil : changement `afficher-un-profil-a-la-fois`.
- Thème clair ou sombre : changement `proposer-un-theme-sombre`.
- Rangement automatique des sources dans un thème : changement `ranger-les-sources-automatiquement`.
- Toute modification du contrat REST ou MCP.

## Acteurs et parties prenantes

| Acteur | Rôle dans ce changement | Statut |
|---|---|---|
| Utilisateur | navigue, règle ses abonnements depuis « S'abonner », lit le guide | [EXIGENCE] — porteur, 2026-12-11 |
| Personne sans session | lit « ARGOS en bref » et le guide | [EXIGENCE] — ACC-07, APR-01 |
| Administrateur plateforme | trouve « Intégrité » sous l'icône de paramétrage | [EXIGENCE] — AFF-10 |
| Utilisateur du client desktop | garde « Alertes » au premier niveau et « Poste » dans les paramètres | [DÉCISION] — porteur, 2026-12-11 |

## Sources et preuves

| Élément | Statut | Source |
|---|---|---|
| Arborescence des menus et sous-menus | [DÉCISION] | porteur du projet, message du 2026-12-11 |
| Pages à 80 % de la largeur disponible | [EXIGENCE] | captures annotées du 2026-12-11 (Actualités, Découvrir, Sources) |
| Trois vignettes par ligne, jusqu'à une sur écran étroit | [EXIGENCE] | capture annotée « Découvrir », 2026-12-11 |
| Aucun trou blanc entre les cartes de « Ma veille » ; rangement en maçonnerie | [DÉCISION] | captures annotées « Ma veille » ; réponse du porteur, 2026-12-11 |
| Barre de navigation toujours visible | [EXIGENCE] | porteur, 2026-12-11 |
| Icône de paramétrage à gauche du nom, l'ensemble à droite de la barre | [EXIGENCE] | capture annotée « À propos », 2026-12-11 |
| « À propos » en menu ; première page nommée « ARGOS en bref » ; guide sous « À propos » | [DÉCISION] | réponses du porteur, 2026-12-11 |
| Guide détaillé avec captures d'écran, produites par Playwright sur données fictives | [DÉCISION] | capture annotée « À propos » ; réponse du porteur, 2026-12-11 |
| « Actualités » en lien simple, filtre par thème dans la page | [DÉCISION] | réponses du porteur, 2026-12-11 |
| Répartition des vignettes selon ce qu'apporte le suivi | [DÉCISION] | réponse du porteur, 2026-12-11 |
| Recherche : un champ, deux sections de résultats | [DÉCISION] | réponse du porteur, 2026-12-11 |
| « Alertes » et « Poste » gardés sur le desktop | [DÉCISION] | réponse du porteur, 2026-12-11 |
| Largeur actuelle : `max-width: 860px`, `120rem` pour « Ma veille » et « Mise en page » | [EXISTANT] | `argos-ui/src/assets/main.css` |
| Vignettes à deux colonnes au plus | [EXISTANT] | `argos-ui/src/mises-en-page/*/ListeSujets*.vue` |
| Grille de « Ma veille » rangée par lignes (`auto-fill`/`auto-fit`) | [EXISTANT] | `argos-ui/src/mises-en-page/*/MiseEnPage*.vue` |

## Écarts constatés

- AFF-10 décrit « Suivre » et place « À propos » sous l'icône de paramètres ; la décision du 2026-12-11 les remplace.
- PRF-20 exige un sous-menu des thèmes ; la décision du 2026-12-11 le retire au profit d'un filtre dans la page (PRF-23).
- SUJ-02, SUJ-05 et SUJ-07 nomment la page « Découvrir » ; elle devient « Gérer ma veille ».
- PRF-13 décrit un sous-menu des thèmes ; PRF-12, PRF-13, PRF-16 et ENT-18 renvoient à PRF-20 ; PRF-16 et ENT-10 nomment « Découvrir » la page des entités, qui devient « Gérer l'actualité ».

## Impact

- **Composants** (noms de arc42 §5) : Vue.js 3 SPA (cadre, navigation, vues, mises en page) ; client desktop Electron (même IHM, entrées propres au poste).
- **Contrats d'interface** : aucun changement REST ni MCP ; les lectures existantes (`/api/v1/me/actualites`, catalogue des sujets, recherche) suffisent.
- **Données et persistance** : aucune.
- **Sécurité, confidentialité, droits** : aucune règle de droits dans l'IHM ; « Intégrité » reste refusée par le serveur à qui n'est pas administrateur plateforme. Les captures du guide ne contiennent que des données fictives.
- **Exploitation et observabilité** : les captures alourdissent l'IHM livrée et le client desktop ; leur poids est mesuré (tâche 5.3).
- **Documentation durable à mettre à jour** : fiches `affichage-personnalise`, `a-propos-aide`, `profils-veille`, `catalogue-sujets`, `entites-suivies`, `recherche-veille` ; guide intégré ; arc42 §5 (vues de l'IHM) si la liste des vues change.
- **ADR** : ADR-0023 (Accepté) — la navigation et la maçonnerie restent identiques dans les quatre mises en page. Aucune décision candidate à un nouvel ADR.

## Conception requise

allégée — aucun contrat ni donnée ne change ; la conception fixe le rangement en maçonnerie, les adresses et la production des captures.

## Questions ouvertes

| ID | Question | Bloquante ? | Destinataire |
|---|---|---|---|
| Q-1 | « Actualités » range aussi ses éléments en maçonnerie à trois colonnes, pour ne pas étirer une seule colonne sur 80 % de l'écran ; à confirmer | répondue le 2026-12-11 : oui (AFF-08) | porteur du projet |
