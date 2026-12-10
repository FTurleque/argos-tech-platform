# Delta de spécification : profils-veille

## ADDED Requirements

### Requirement: PRF-16 Profil culture
Le système DOIT (MUST) publier au catalogue un profil `culture` et la page « Actualités » (PRF-20) DOIT (MUST) y restituer, dans le thème « Cinéma et séries », les éléments retenus par les entités que l'utilisateur suit.
Source : D-6 de l'étude des vignettes, 2026-11-29 ; étude « Entités suivies » ; ADR-0024 (Accepté) ; ENT-03, ENT-05, ENT-06, ENT-08 ; décision du porteur du projet, 2026-12-07 (PRF-21, changement `regrouper-navigation-et-actualites`). Statut : [PROPOSITION].

#### Scenario: PRF-16-S1 Rubriques du profil
- **GIVEN** `bea`, de profil `developpeur`, qui suit un film pour la première fois
- **WHEN** elle ouvre « Actualités »
- **THEN** les rubriques « Actualités », « Sorties » et « Disponibilités » du profil `culture` s'ajoutent aux siennes, les deux profils se cumulant (PRF-01, PRF-04)

#### Scenario: PRF-16-S2 Aucune entité suivie
- **GIVEN** `paul`, de profil `culture`, qui ne suit aucune entité
- **WHEN** il ouvre « Actualités »
- **THEN** les trois rubriques sont vides et proposent d'ouvrir la page « Découvrir »

#### Scenario: PRF-16-S3 Contenu d'un élément
- **GIVEN** `bea` qui suit un film dont un article, une sortie et une disponibilité sont retenus
- **WHEN** elle ouvre « Actualités »
- **THEN** chaque élément porte sa source et ses motifs, et la disponibilité porte en plus l'attribution JustWatch

#### Scenario: PRF-16-S4 Contenu des rubriques
- **GIVEN** `bea` qui suit un film dont un article, une sortie et une disponibilité sont retenus
- **WHEN** elle ouvre « Actualités »
- **THEN** « Actualités » restitue les articles des médias, « Sorties » les événements datés annoncés et « Disponibilités » les disponibilités observées

#### Scenario: PRF-16-S5 Absents de « Ma veille »
- **GIVEN** `bea` qui suit un film dont une sortie est retenue
- **WHEN** elle ouvre « Ma veille »
- **THEN** aucun élément du thème « Cinéma et séries » n'y paraît (PRF-21)
