# entites-suivies Specification

## Purpose

Permettre à une personne de suivre des entités désignées par leur identifiant dans une source externe, dont les artistes et les labels de MusicBrainz, et d'en restituer les parutions dans la page « Actualités ». Les exigences du socle des entités, du cinéma et des séries (ENT-01 à ENT-11) sont portées par le changement `suivre-des-entites-cinema`. Fiche : [/docs/specifications/entites-suivies.md](/docs/specifications/entites-suivies.md).

## Requirements

### Requirement: ENT-12 Entités musicales
Le système DOIT (MUST) accepter comme entités les artistes (personnes, groupes, orchestres, compositeurs, producteurs) et les labels de MusicBrainz, désignés par `mb-artiste:<MBID>` et `mb-label:<MBID>`, et la recherche d'entités (ENT-02) DOIT (MUST) les restituer avec un indice de désambiguïsation.
Source : catalogue étendu du 2026-11-29 ; étude « Entités suivies » ; ADR-0045 (Accepté). Statut : [EXIGENCE].

#### Scenario: ENT-12-S1 Homonymes musicaux
- **GIVEN** deux groupes nommés « Nirvana » dans MusicBrainz
- **WHEN** l'utilisateur cherche « Nirvana »
- **THEN** les deux sont restitués, chacun avec son pays et ses années d'activité

#### Scenario: ENT-12-S2 Suivi d'un label
- **WHEN** `bea` suit un label
- **THEN** un abonnement personnel `ENTITE=mb-label:<MBID>` est créé et le profil `culture` est actif

#### Scenario: ENT-12-S3 Indice de désambiguïsation musical
- **WHEN** la recherche d'entités restitue un artiste ou un label de MusicBrainz
- **THEN** son indice de désambiguïsation donne le type (personne ou groupe), le pays, les années d'activité et, si MusicBrainz en fournit une, sa mention de désambiguïsation

### Requirement: ENT-13 Nouvelles parutions d'un artiste
Le système DOIT (MUST) restituer comme nouvelle parution d'un artiste suivi l'apparition d'un nouveau groupe de parutions MusicBrainz dont il est l'artiste principal, avec son type (album, EP, single) et sa première date de parution, et NE DOIT PAS (MUST NOT) restituer comme nouvelle parution une nouvelle édition d'un groupe de parutions déjà connu (ENT-14).
Source : étude « Entités suivies » ; documentation de l'API MusicBrainz. Statut : [EXIGENCE].

#### Scenario: ENT-13-S1 Nouvel album
- **GIVEN** `bea` qui suit un artiste
- **WHEN** un nouveau groupe de parutions de type album apparaît pour cet artiste
- **THEN** il lui est restitué dans la rubrique « Parutions » avec sa date

#### Scenario: ENT-13-S2 Nouvelle édition seulement
- **GIVEN** `bea` qui suit le même artiste avec les options par défaut
- **WHEN** seule une édition vinyle d'un album déjà connu apparaît
- **THEN** rien ne lui est restitué

### Requirement: ENT-14 Éditions, formats et rééditions
Le système DOIT (MUST) proposer, dans les options du suivi d'un artiste ou d'un label, les types d'événements « Rééditions » et « Formats » (vinyle, CD, cassette, numérique), décochés par défaut, et DOIT (MUST) restituer une nouvelle édition d'un groupe de parutions connu à qui a coché « Rééditions » ou le format de cette édition.
Source : catalogue étendu du 2026-11-29 ; étude « Entités suivies ». Statut : [EXIGENCE].

#### Scenario: ENT-14-S1 Suivi du vinyle
- **GIVEN** `paul` qui suit un artiste avec le format « vinyle »
- **WHEN** une édition vinyle d'un album déjà connu apparaît
- **THEN** elle lui est restituée avec le format et le label de l'édition

### Requirement: ENT-15 Participations et crédits
Le système DOIT (MUST) proposer, dans les options du suivi d'un artiste, le type d'événement « Participations et crédits », décoché par défaut, et DOIT (MUST) restituer alors les nouveaux groupes de parutions où l'artiste figure comme artiste invité ou dans un crédit de production, de composition ou d'arrangement, avec son rôle.
Source : catalogue étendu du 2026-11-29 (compositeurs, producteurs) ; étude « Entités suivies ». Statut : [EXIGENCE].

#### Scenario: ENT-15-S1 Crédit de production
- **GIVEN** `paul` qui suit un producteur avec « Participations et crédits »
- **WHEN** un album d'un autre artiste le crédite comme producteur
- **THEN** l'album lui est restitué avec le rôle « production »

### Requirement: ENT-16 Parutions d'un label
Le système DOIT (MUST) restituer à qui suit un label les nouvelles parutions publiées sous ce label, et NE DOIT PAS (MUST NOT) déduire les parutions d'un label de celles de sa maison mère ou de ses sous-labels sans rattachement daté documenté par MusicBrainz.
Source : étude « Entités suivies ». Statut : [EXIGENCE].

#### Scenario: ENT-16-S1 Sous-label
- **GIVEN** `bea` qui suit un label dont un sous-label publie un album
- **WHEN** aucune relation datée ne rattache ce sous-label au label suivi
- **THEN** l'album ne lui est pas restitué au titre du label

### Requirement: ENT-17 Débit et cache MusicBrainz
Le système DOIT (MUST) adresser à MusicBrainz au plus une requête par seconde pour toute l'instance, avec un User-Agent qui nomme Argos, sa version et un contact, DOIT (MUST) mettre en cache les réponses par MBID et collecter un artiste ou un label une seule fois par passage quel que soit le nombre de personnes qui le suivent, et DOIT (MUST) ralentir puis reprendre sans perte quand MusicBrainz répond 503.
Source : documentation MusicBrainz (limitation de débit) ; ENT-10. Statut : [EXIGENCE].

#### Scenario: ENT-17-S1 Débit respecté
- **GIVEN** 120 artistes à collecter
- **WHEN** la collecte planifiée s'exécute
- **THEN** deux requêtes successives à MusicBrainz sont toujours espacées d'au moins une seconde

#### Scenario: ENT-17-S2 Réponse 503
- **WHEN** MusicBrainz répond 503 pendant une collecte
- **THEN** la collecte attend, reprend à l'entité interrompue et n'en saute aucune

### Requirement: ENT-18 Rubrique Parutions et presse musicale
Le profil `culture` DOIT (MUST) comporter une rubrique « Parutions » où la page « Actualités » (PRF-20) restitue, dans le thème « Musique », les parutions retenues par les artistes et labels suivis, et les médias musicaux DOIVENT (MUST) être lus par flux RSS seulement, selon ENT-08 et ENT-09.
Source : PRF-16 ; décision DE-3 du 2026-11-29 ; ENT-08 ; décision du porteur du projet, 2026-12-07 (PRF-21, changement `regrouper-navigation-et-actualites`). Statut : [EXIGENCE].

#### Scenario: ENT-18-S1 Rubrique ajoutée
- **GIVEN** `bea`, de profil `culture`, qui suit un artiste
- **WHEN** elle ouvre « Actualités »
- **THEN** la rubrique « Parutions » figure avec « Actualités », « Sorties » et « Disponibilités »

#### Scenario: ENT-18-S2 Mention de MusicBrainz
- **GIVEN** une parution restituée dans la rubrique « Parutions »
- **WHEN** `bea` la lit dans « Actualités »
- **THEN** la mention de MusicBrainz l’accompagne, en texte
