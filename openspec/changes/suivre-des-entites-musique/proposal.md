# Proposition : suivre des entités de la musique

## Why — Pourquoi

Le catalogue étendu fourni par le porteur du projet le 2026-11-29 demande de suivre des artistes, groupes, orchestres, compositeurs, producteurs, labels, formats d'édition et la presse musicale [EXIGENCE]. L'étude « Entités suivies » du même jour propose de les identifier par MusicBrainz ; le porteur décide de mener ce lot en parallèle du cinéma (décision DE-1) [DÉCISION]. Ce changement couvre le lot E2. Il réutilise le socle commun aux entités livré par la section 1 des tâches du changement [`suivre-des-entites-cinema`](/openspec/changes/suivre-des-entites-cinema/proposal.md) : fiche locale, filtre `ENTITE`, recherche, presse par flux, rattachement et motifs [PROPOSITION].

## What Changes — Changements

- Les artistes et labels de MusicBrainz deviennent des entités (`mb-artiste`, `mb-label`) trouvées par la recherche de la page « Découvrir », avec type, pays, années et mention de désambiguïsation.
- Un nouvel album, EP ou single est un nouveau groupe de parutions MusicBrainz ; une nouvelle édition d'un album connu n'alerte que qui suit les rééditions ou ce format.
- Options du suivi d'un artiste : nouvelles parutions (par défaut), rééditions, formats, participations et crédits.
- Le suivi d'un label restitue les parutions publiées sous ce label, sans les déduire de la maison mère.
- Un connecteur MusicBrainz qui respecte une requête par seconde pour l'instance, avec User-Agent et cache par MBID.
- Une rubrique « Parutions » dans le profil `culture`, restituée dans la page « Actualités », thème « Musique », et non dans « Ma veille » (ENT-18, PRF-21 ; présentation des rubriques : question Q-3 du changement `suivre-des-entites-cinema`) ; des médias musicaux lus par flux RSS seulement.

## Capabilities — Capacités

### New Capabilities — Nouvelles capacités

- Aucune : la capacité `entites-suivies` est créée par le changement `suivre-des-entites-cinema`.

### Modified Capabilities — Capacités modifiées

- `entites-suivies` : ajout d'ENT-12 à ENT-18.

## Périmètre

### Inclus

- Connecteur MusicBrainz, collecte des groupes de parutions, éditions et crédits.
- Options propres aux artistes et labels.
- Rubrique « Parutions » ; médias musicaux de départ choisis parmi ceux qui publient un flux.

### Exclu

- Tournées, concerts, salles, festivals et concerts à proximité : lot E3 (rayon par défaut agrandissable, DE-5).
- Troupes et compagnies sans enregistrement : lot E3, par fiche locale.
- Pochettes et photos ; écoute ou extraits audio.
- Moissonnage de pages (DE-3).

## Acteurs et parties prenantes

| Acteur | Rôle dans ce changement | Statut |
|---|---|---|
| Utilisateur | cherche, suit et ne suit plus artistes et labels ; choisit les options | [EXIGENCE] — catalogue étendu du 2026-11-29 |
| Exploitant | tient les fiches des médias musicaux | [DÉCISION] — DE-3 |
| MusicBrainz | source des identifiants, groupes de parutions, éditions et crédits | [DÉCISION] — étude « Entités suivies » |

## Sources et preuves

| Élément | Statut | Source |
|---|---|---|
| Suivre artistes, groupes, compositeurs, producteurs, labels, formats d'édition, presse musicale | [EXIGENCE] | catalogue étendu fourni par le porteur du projet, 2026-11-29 |
| DE-1 : lots cinéma et musique en parallèle | [DÉCISION] | étude des entités, Q1, 2026-11-29 |
| DE-3 : presse par flux RSS seulement | [DÉCISION] | Q3 |
| Au plus une requête par seconde par adresse IP, User-Agent descriptif obligatoire | [EXISTANT] | documentation MusicBrainz (limitation de débit) |
| Données de base de MusicBrainz sous CC0 | [EXISTANT] | documentation de l'API MusicBrainz |
| Socle des entités, filtre `ENTITE`, profil `culture` | [PROPOSITION] | ENT-01 à ENT-11, ABO-11, PRF-16 du changement `suivre-des-entites-cinema` |

## Écarts constatés

- Aucun connecteur MusicBrainz n'existe.

## Impact

- **Composants** (noms de arc42 §5) : Vue.js 3 SPA (options propres à la musique) ; Quarkus Backend : `ingestion` (connecteur MusicBrainz), `entites` (collecte des parutions), `catalog` (manifeste du profil `culture`, médias musicaux).
- **Contrats d'interface** : options supplémentaires dans `POST /api/v1/entites/{id}/suivi` ; aucun point d'entrée nouveau ; les parutions sont restituées par `GET /api/v1/me/actualites` (changement `regrouper-navigation-et-actualites`).
- **Données et persistance** : événements de parution dans les tables du socle (`entite_evenement`), type d'événement et format en plus ; migration Flyway additive.
- **Sécurité, confidentialité, droits** : inchangés par rapport au socle (ENT-10, ENT-11) ; contact du User-Agent en configuration.
- **Exploitation et observabilité** : file de collecte MusicBrainz et réponses 503 visibles dans la santé des sources.
- **Documentation durable à mettre à jour** : fiche entites-suivies.md (à créer par le changement cinéma) ; mention MusicBrainz ; guide d'exploitation (contact du User-Agent).
- **ADR** : [ADR-0045](/docs/architecture/adr/0045-entites-suivies-par-identifiant-externe.md) (Accepté).

## Conception requise

complète — nouveau connecteur externe soumis à une limite de débit stricte, nouvelles règles de détection d'événements.

## Questions ouvertes

| ID | Question | Bloquante ? | Destinataire |
|---|---|---|---|
| Q-1 | Titres de presse musicale de départ : liste proposée parmi les médias qui publient un flux RSS, à valider avant activation | répondue le 2026-12-09 : les cinq médias proposés, activés si leurs conditions de réutilisation le permettent ; Consequence publié, les quatre autres inactifs (tâche 3.1, détail dans la [fiche](/docs/specifications/entites-suivies.md#médias-musicaux-q-1-tâche-31)) ; articles d'un média musical suivi rangés sous « Musique » (F-Q60) | porteur du projet |
| Q-2 | Adresse de contact à placer dans le User-Agent MusicBrainz | non : tâche 1.1 | exploitant |
