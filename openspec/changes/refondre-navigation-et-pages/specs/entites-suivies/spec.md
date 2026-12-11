# Delta de spécification : entites-suivies

## MODIFIED Requirements

### Requirement: ENT-10 Collecte mutualisée et attribution des sources
Le système DOIT (MUST) collecter une entité une seule fois pour toute l'instance, quel que soit le nombre de personnes qui la suivent, DOIT (MUST) afficher la mention et le logo de TMDB dans la page « Gérer l'actualité » et dans « Actualités », et NE DOIT PAS (MUST NOT) charger d'image externe (affiche, photo de personne, logo de plateforme).
Source : conditions de l'API TMDB ; D-6 de l'étude des vignettes ; CSP `img-src 'self' data:` ; PRF-21 ; SUJ-13. Statut : [EXIGENCE].

#### Scenario: ENT-10-S1 Deux abonnés
- **GIVEN** `bea` et `paul` qui suivent le même film
- **WHEN** la collecte planifiée s'exécute
- **THEN** une seule requête de détail est adressée à TMDB pour ce film

#### Scenario: ENT-10-S2 Aucune image externe
- **WHEN** l'utilisateur ouvre la vignette d'une personne
- **THEN** aucune requête n'est adressée à un domaine autre qu'Argos

### Requirement: ENT-18 Rubrique Parutions et presse musicale
Le profil `culture` DOIT (MUST) comporter une rubrique « Parutions » où la page « Actualités » (PRF-23) restitue, dans le thème « Musique », les parutions retenues par les artistes et labels suivis, et les médias musicaux DOIVENT (MUST) être lus par flux RSS seulement, selon ENT-08 et ENT-09.
Source : PRF-16 ; décision DE-3 du 2026-11-29 ; ENT-08 ; porteur, 2026-12-07 et 2026-12-11 (PRF-21, PRF-23). Statut : [EXIGENCE].

#### Scenario: ENT-18-S1 Rubrique ajoutée
- **GIVEN** `bea`, de profil `culture`, qui suit un artiste
- **WHEN** elle ouvre « Actualités »
- **THEN** la rubrique « Parutions » figure avec « Actualités », « Sorties » et « Disponibilités »

#### Scenario: ENT-18-S2 Mention de MusicBrainz
- **GIVEN** une parution restituée dans la rubrique « Parutions »
- **WHEN** `bea` la lit dans « Actualités »
- **THEN** la mention de MusicBrainz l’accompagne, en texte
