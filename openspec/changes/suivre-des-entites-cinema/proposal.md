# Proposition : suivre des entités du cinéma et des séries

## Why — Pourquoi

Le lot 1 (changement [`suivre-des-sujets`](/openspec/changes/suivre-des-sujets/proposal.md)) propose des sujets fixes tenus par l'exploitant [PROPOSITION]. Le catalogue étendu fourni par le porteur du projet le 2026-11-29 demande davantage : suivre une personne, un film, une saga, une série, un studio, un univers comme Marvel ou Star Wars, une plateforme ou un média spécialisé, avec des options (actualités, bandes-annonces, sorties) et la France comme territoire par défaut [EXIGENCE]. L'étude « Entités suivies » du 2026-11-29 propose une seconde famille du catalogue, les entités, identifiées par une source ouverte ou par une fiche locale ; ses six questions ont été tranchées le même jour (décisions DE-1 à DE-6) [DÉCISION]. Ce changement couvre le lot E1 de l'étude et le socle commun aux entités, réutilisé par le lot E2 (changement [`suivre-des-entites-musique`](/openspec/changes/archive/2026-12-10-suivre-des-entites-musique/proposal.md)). Il reprend aussi ce que l'étude des vignettes réservait à un lot 3 pour le cinéma : le profil `culture` et le connecteur TMDB.

## What Changes — Changements

- Une famille « entités » dans la page « Découvrir » : une recherche interroge TMDB (personnes, films, collections, séries, sociétés) et les fiches locales ; chaque résultat montre un indice de désambiguïsation (métier, œuvre connue, années).
- Une entité suivie est un abonnement personnel au nouveau filtre `ENTITE=<source>:<identifiant>`, avec des options : types d'événements, territoire (France par défaut), fonction pour une personne.
- Une copie locale minimale de chaque entité suivie : nom, type, identifiants externes, alias, date de mise à jour.
- Des listes éditoriales d'univers tenues par l'exploitant (`catalog/univers/*.json`) : Marvel (MCU), Marvel (toutes adaptations), DC, Star Wars, Star Trek, Alien, Le Seigneur des anneaux.
- Les sorties sont des événements datés par œuvre, pays et type de sortie TMDB, avec leur historique : un report modifie l'événement.
- La disponibilité sur les plateformes s'affiche « repéré le », avec l'attribution JustWatch obligatoire.
- La presse spécialisée est lue par flux RSS seulement, en titre, extrait court et lien ; une information non confirmée garde la mention « rapporté par ».
- Un article est rattaché à une entité par deux indices au moins ; le motif affiché cite l'indice retenu. Le signalement « hors sujet » est réservé à l'exploitant.
- Un profil de veille `culture`, activé au premier suivi d'une entité, avec les rubriques « Actualités », « Sorties » et « Disponibilités », restituées dans la page « Actualités », thème « Cinéma et séries », et non dans « Ma veille » (PRF-16, PRF-21 ; question Q-3).

## Capabilities — Capacités

### New Capabilities — Nouvelles capacités

- `entites-suivies` (préfixe `ENT`) : fiches d'entités, recherche, suivi avec options, univers, événements de sortie, disponibilités, presse, rattachement et motifs, attribution des sources, confidentialité.

### Modified Capabilities — Capacités modifiées

- `abonnements-veille` : ajout d'ABO-11 (filtre `ENTITE`).
- `profils-veille` : ajout de PRF-16 (profil `culture`).

## Périmètre

### Inclus

- Socle commun : fiche locale, filtre `ENTITE`, options, page de recherche, rattachement des articles et motifs, presse par flux RSS, confidentialité.
- Connecteur TMDB : recherche, détails, crédits combinés, dates de sortie par pays, fournisseurs de visionnage.
- Univers de départ (DE-2) et médias de départ choisis parmi ceux qui publient un flux (DE-3).
- Profil `culture` et ses trois rubriques pour le cinéma et les séries.

### Exclu

- Musique : lot E2, changement [`suivre-des-entites-musique`](/openspec/changes/archive/2026-12-10-suivre-des-entites-musique/proposal.md).
- Agendas, salles, festivals, concerts à proximité : lot E3.
- Moissonnage de pages sans flux (DE-3).
- Images : affiches, photos de personnes, logos.
- Signalement « hors sujet » par les utilisateurs (DE-6).
- Bandes-annonces hébergées : seul le lien vidéo fourni par TMDB est restitué, après vérification (tâche 3.5).

## Acteurs et parties prenantes

| Acteur | Rôle dans ce changement | Statut |
|---|---|---|
| Utilisateur | cherche, suit et ne suit plus des entités ; choisit les options | [EXIGENCE] — catalogue étendu du 2026-11-29 |
| Exploitant | tient les listes d'univers et les fiches de médias ; traite les signalements | [DÉCISION] — DE-2, DE-3, DE-6 |
| TMDB | source des identifiants, crédits, dates de sortie et disponibilités | [DÉCISION] — D-6 de l'étude des vignettes |
| JustWatch | fournisseur des disponibilités relayées par TMDB, à citer | [EXISTANT] — conditions de TMDB |

## Sources et preuves

| Élément | Statut | Source |
|---|---|---|
| Suivre personnes, œuvres, univers, studios, plateformes et médias ; options Actualités, Bandes-annonces, Sorties ; France par défaut | [EXIGENCE] | catalogue étendu fourni par le porteur du projet, 2026-11-29 |
| Un seul élément pour plusieurs motifs ; rumeur marquée jusqu'à l'annonce officielle | [EXIGENCE] | même catalogue |
| D-6 : profil `culture` distinct ; TMDB tant qu'Argos reste non commercial | [DÉCISION] | étude des vignettes, porteur du projet, 2026-11-29 |
| DE-1 : lots E1 et E2 menés en parallèle | [DÉCISION] | étude des entités, Q1, 2026-11-29 |
| DE-2 : univers de départ Marvel, DC, Star Wars, Star Trek, Alien, Le Seigneur des anneaux et comparables | [DÉCISION] | Q2 |
| DE-3 : presse par flux RSS seulement, aucun moissonnage ; titres de départ à proposer parmi les médias qui publient un flux | [DÉCISION] | Q3 |
| DE-4 : disponibilité observée affichée (« repéré le », attribution JustWatch) | [DÉCISION] | Q4 |
| DE-5 : concerts à proximité, rayon par défaut agrandissable (lot E3) | [DÉCISION] | Q5 |
| DE-6 : signalement « hors sujet » réservé à l'exploitant | [DÉCISION] | Q6 |
| Types de sortie TMDB 1 à 6 par pays | [EXISTANT] | documentation de l'API TMDB (dates de sortie d'un film) |
| Disponibilités fournies par JustWatch, attribution obligatoire ; usage non commercial | [EXISTANT] | documentation et conditions d'utilisation de l'API TMDB |
| Filtre de sujet, élément unique avec motifs, règle de sélection | [PROPOSITION] | SUJ-09, SUJ-10, ABO-10 du changement `suivre-des-sujets` |
| Contenu collecté non fiable | [EXISTANT] | WEB-04 |
| CSP du portail : images d'Argos seulement | [EXISTANT] | en-tête `Content-Security-Policy` servi par Argos (`img-src 'self' data:`) |

## Écarts constatés

- Aucun connecteur TMDB n'existe ; le seul connecteur culturel est `LecteurDataCulture` (données publiques de la culture, profil `artiste`), sans rapport avec les œuvres.

## Impact

- **Composants** (noms de arc42 §5) : Vue.js 3 SPA (recherche d'entités, vignette d'entité, options) ; Client desktop Electron (sans code propre) ; Quarkus Backend : `catalog` (univers, médias), `ingestion` (connecteur TMDB, flux des médias), un module d'entités suivies (copie locale, événements), `workspace` (abonnements), `api` (recherche, suivi, lecture d'« Actualités »).
- **Contrats d'interface** : recherche, détail, suivi et fin de suivi d'une entité ; filtre `ENTITE` accepté par `POST /api/v1/subscriptions` ; éléments des entités restitués par `GET /api/v1/me/actualites` (changement `regrouper-navigation-et-actualites`), `GET /api/v1/me/veille` n'en reçoit aucun.
- **Données et persistance** : tables des entités, de leurs événements datés et de l'historique des événements ; migration Flyway.
- **Sécurité, confidentialité, droits** : abonnements `PERSONAL` sous RLS ; aucun compteur sur une personne réelle ; aucune image externe ; contenu non fiable (WEB-04) ; clé d'API TMDB en secret de configuration.
- **Exploitation et observabilité** : santé du connecteur TMDB et des flux de médias dans l'état des sources ; quotas visibles.
- **Documentation durable à mettre à jour** : nouvelle fiche entites-suivies.md (à créer) et registre des capacités ; fiches `abonnements-veille` et `profils-veille` ; arc42 §5 ; guide d'exploitation (rédiger une liste d'univers, ajouter un média) ; mentions TMDB et JustWatch.
- **ADR** : [ADR-0045](/docs/architecture/adr/0045-entites-suivies-par-identifiant-externe.md) (Accepté), qui précise ADR-0044.

## Conception requise

complète — nouvelle capacité, nouveau connecteur externe soumis à conditions, nouveau filtre interprété, nouvelles tables sous RLS.

## Questions ouvertes

| ID | Question | Bloquante ? | Destinataire |
|---|---|---|---|
| Q-1 | Titres de presse de départ : liste proposée parmi les médias cinéma qui publient un flux RSS, à valider avant activation | répondue le 2026-12-09 : Critikat seul (décisions B-Q1 et E-Q35 du porteur), ses conditions de réutilisation lues et compatibles ; fiche publiée (tâche 4.1) | porteur du projet |
| Q-2 | Liens de bandes-annonces fournis par TMDB : restitués comme simple lien ou écartés | répondue le 2026-12-08 : simple lien externe (tâche 3.5) ; vérification de ce que TMDB fournit consignée le 2026-12-09 dans la décision D5 de la conception | porteur du projet |
| Q-3 | La page « Actualités » (PRF-20) se présente par thèmes : comment paraissent dans l'interface les rubriques « Actualités », « Sorties » et « Disponibilités » du profil `culture` (sections du thème « Cinéma et séries », ou autre présentation) ? | répondue le 2026-12-08 : trois sections du thème « Cinéma et séries » | porteur du projet |
