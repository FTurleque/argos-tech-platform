# Delta de spécification : profils-veille

## ADDED Requirements

### Requirement: PRF-16 Profil culture
Le système DOIT (MUST) publier au catalogue un profil `culture`, cumulable avec les autres (PRF-01, PRF-04), dont les rubriques sont « Actualités » (articles des médias), « Sorties » (événements datés annoncés) et « Disponibilités » (disponibilités observées), et « Ma veille » DOIT (MUST) y restituer les éléments retenus par les entités que l'utilisateur suit, chacun avec sa source, ses motifs et, pour une disponibilité, l'attribution JustWatch.
Source : D-6 de l'étude des vignettes, 2026-11-29 ; étude « Entités suivies » ; ADR-0024 (Accepté) ; ENT-03, ENT-05, ENT-06, ENT-08. Statut : [PROPOSITION].

#### Scenario: PRF-16-S1 Rubriques du profil
- **GIVEN** `bea`, de profil `developpeur`, qui suit un film pour la première fois
- **WHEN** elle ouvre « Ma veille »
- **THEN** les rubriques « Actualités », « Sorties » et « Disponibilités » s'ajoutent aux siennes

#### Scenario: PRF-16-S2 Aucune entité suivie
- **GIVEN** `paul`, de profil `culture`, qui ne suit aucune entité
- **WHEN** il ouvre « Ma veille »
- **THEN** les trois rubriques sont vides et proposent d'ouvrir la page « Découvrir »
