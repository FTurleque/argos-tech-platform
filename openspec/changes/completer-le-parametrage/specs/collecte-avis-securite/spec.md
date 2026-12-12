# Delta de spécification : collecte-avis-securite

## ADDED Requirements

### Requirement: COL-18 Écran des sources officielles
L'IHM DOIT (MUST) offrir à l'administrateur plateforme l'état de chaque source d'avis, ses avis écartés, ses événements et la relance de sa synchronisation, ainsi que l'état de la collecte du Journal officiel et le rejeu d'un jour. Elle NE DOIT PAS (MUST NOT) montrer une donnée de cet écran à une autre personne.
Source : porteur, 2026-12-12 ; COL-07 ; COL-08 ; COL-12 ; REG-01. Statut : [EXIGENCE].

#### Scenario: COL-18-S1 Source dégradée
- **GIVEN** une source en état `DEGRADED`
- **WHEN** l'administrateur plateforme ouvre « Sources officielles »
- **THEN** la source est dite dégradée par un texte, avec sa dernière réussite et sa dernière erreur

#### Scenario: COL-18-S2 Relance
- **WHEN** il relance une synchronisation
- **THEN** la page annonce que le traitement est démarré, sans attendre sa fin

#### Scenario: COL-18-S3 Synchronisation déjà en cours
- **WHEN** la relance reçoit `SYNCHRONISATION_EN_COURS`
- **THEN** la page le dit et aucune seconde synchronisation n'est démarrée

#### Scenario: COL-18-S4 Jour du Journal officiel rejoué
- **GIVEN** un jour abandonné
- **WHEN** l'administrateur plateforme le rejoue
- **THEN** la page affiche le résultat de la collecte et l'état à jour de la source

#### Scenario: COL-18-S5 Autre compte
- **GIVEN** un compte qui n'est pas administrateur plateforme
- **WHEN** il ouvre l'adresse de l'écran
- **THEN** il voit le refus du serveur et aucune donnée
