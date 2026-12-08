# Proposition : regrouper la navigation et séparer « Actualités » de « Ma veille »

## Why — Pourquoi

[DÉCISION — porteur du projet, 2026-12-07] La barre de navigation compte jusqu'à dix entrées (changement [`revoir-navigation-et-veille`](/openspec/changes/archive/2026-12-07-revoir-navigation-et-veille/proposal.md), archivé le 2026-12-07) et va s'allonger avec les sujets, les entités et les baromètres. Le porteur demande des sous-menus, une icône de paramètres, et un menu « Actualités » distinct de « Ma veille » : la veille réunit ce qui peut demander une action, l'actualité ce qui informe sur les sujets suivis.

## What Changes — Changements

- La navigation se lit : Ma veille, Actualités ▾, Suivre ▾, Inventaire, Alertes (desktop), puis une icône de paramètres.
- « Suivre » regroupe Découvrir (quand la page des vignettes existe), Abonnements et Recherche.
- L'icône de paramètres regroupe Profil, Mise en page, Poste (desktop), Intégrité (administrateur plateforme) et À propos.
- Les sous-menus s'ouvrent au clic, suivent le modèle « bouton qui montre ou masque une liste de liens », se ferment par Échap, et l'entrée parente porte le repère de la page courante.
- Une page « Actualités » réunit les éléments informatifs des sujets suivis, présentés par thème ; son sous-menu liste « Toutes les actualités », les thèmes non vides avec leur nombre d'éléments, et « Gérer mes sujets ».
- Règle de répartition : avis de sécurité, nouvelles versions et fins de support, textes officiels restent dans « Ma veille » ; articles des sources web, sorties de films et de séries, disponibilités, parutions musicales et baromètres de l'emploi vont dans « Actualités ».
- Les changements de suivi non implémentés sont alignés sur cette règle (voir Impact).

## Capabilities — Capacités

### New Capabilities — Nouvelles capacités

- Aucune.

### Modified Capabilities — Capacités modifiées

- `affichage-personnalise` : ajoute AFF-10 (navigation regroupée).
- `a-propos-aide` : modifie APR-02 (le guide décrit chaque page de la navigation et de ses sous-menus, et la répartition entre « Ma veille » et « Actualités »).
- `profils-veille` : ajoute PRF-20 (page « Actualités ») et PRF-21 (répartition entre « Ma veille » et « Actualités »).

## Périmètre

### Inclus

- Portail web et client desktop (IHM partagée), dans les quatre mises en page.
- Page « Actualités » pour les actualités des sources web, dès aujourd'hui ; les autres natures d'éléments y arrivent avec leurs changements.

### Exclu

- Indicateur « non lu » : les nombres du sous-menu comptent les éléments de la fenêtre de veille, pas les éléments non lus.
- Ouverture des sous-menus au survol (écartée : inutilisable au toucher et au clavier).
- Changement d'adresse des vues existantes : `#/veille`, `#/abonnements`, `#/recherche`, `#/profil`, `#/affichage`, `#/a-propos` restent valables.

## Acteurs et parties prenantes

| Acteur | Rôle dans ce changement | Statut |
|---|---|---|
| Utilisateur | navigue, lit sa veille et ses actualités | [DÉCISION] porteur, 2026-12-07 |
| Administrateur plateforme | retrouve « Intégrité » sous l'icône de paramètres | [DÉCISION] porteur, 2026-12-07 |
| Porteur du projet | valide la maquette et la règle de répartition | [EXIGENCE] méthode du projet |

## Sources et preuves

| Élément | Statut | Source |
|---|---|---|
| Sous-menus, icône de paramètres, ouverture au clic | [DÉCISION] | porteur, 2026-12-07, sur maquette |
| Menu « Actualités » distinct de « Ma veille » | [DÉCISION] | porteur, 2026-12-07 |
| Nouvelles versions et fins de support des sujets suivis dans « Ma veille » | [DÉCISION] | porteur, 2026-12-07 (« ça fait partie de la veille ») |
| Baromètres de l'emploi dans « Actualités », thème « Emploi » | [DÉCISION] | porteur, 2026-12-07 (« pour l'instant ») |
| Navigation actuelle et ses entrées conditionnelles | [EXISTANT] | `argos-ui/src/App.vue` |
| Actualités des sources web et thèmes, non implémentés | [PROPOSITION] | PRF-12, PRF-13, WEB-08 du changement `enrichir-ma-veille` |
| Mêmes éléments et mentions dans les quatre mises en page | [EXIGENCE] | AFF-02, ADR-0023 (Accepté) |

## Écarts constatés

- La liste d'entrées de `revoir-navigation-et-veille` (archivé le 2026-12-07) est remplacée par AFF-10 ; ses vues et adresses restent.

## Impact

- **Composants** (arc42 §5) : `argos-ui` (navigation, route `#/actualites`, vue « Actualités », mises en page) ; `api` (lecture des actualités par thème, à partir de la lecture de « Ma veille »).
- **Contrats d'interface** : `GET /api/v1/me/actualites` paginé par thème, et `GET /api/v1/me/actualites/themes` pour le sous-menu ; `GET /api/v1/me/veille` ne renvoie plus d'actualités une fois PRF-12 livré dans « Actualités ».
- **Données et persistance** : aucune.
- **Sécurité, confidentialité, droits** : mêmes règles de visibilité que « Ma veille » (sources personnelles et d'espaces dont l'utilisateur est membre) ; les éléments du profil `emploi` restent dans l'application (EMP-08).
- **Changements alignés dans cette branche** : `enrichir-ma-veille` (PRF-12 et PRF-13 portés par « Actualités »), `suivre-des-entites-cinema` (rubriques du profil `culture`), `suivre-des-entites-musique` (rubrique « Parutions »), `barometres-emploi` (restitution des baromètres), `suivre-des-sujets` (élément unique dans « Ma veille » ou « Actualités ») ; PRF-15 (versions et fins de support des sujets) reste dans « Ma veille ».
- **Documentation durable à mettre à jour** : fiches `affichage-personnalise`, `profils-veille`, `a-propos-aide` (le guide décrit chaque entrée et sous-entrée) ; arc42 §5.4.1 ; inventaire des diagrammes.
- **ADR** : ADR-0023 (Accepté) respecté ; aucun nouvel ADR.

## Conception requise

Allégée : changement d'IHM et une lecture d'API dérivée de celle de « Ma veille », sans donnée nouvelle.

## Questions ouvertes

| ID | Question | Bloquante ? | Destinataire |
|---|---|---|---|
| Q-1 | « Alertes » (desktop) reste-t-elle une entrée visible avec son nombre, plutôt que sous l'icône de paramètres ? | répondue le 2026-12-08 : « Alertes » reste au premier niveau sur le desktop | porteur du projet |
| Q-2 | Un changement de page (`CHANGEMENT_PAGE`) s'affiche-t-il autrement qu'un article dans « Actualités » ? | non | porteur du projet |
| Q-3 | « Découvrir » rejoint « Suivre » avec sa page des vignettes ; d'ici là, « Gérer mes sujets » mène à `#/abonnements` | non | porteur du projet |
