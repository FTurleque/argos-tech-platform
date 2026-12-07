# Delta de spécification : a-propos-aide

## Purpose

Dire à toute personne quelle application elle utilise, dans quel état et en quelle version, et comment s'en servir. Fiche : [/docs/specifications/a-propos-aide.md](/docs/specifications/a-propos-aide.md).

## ADDED Requirements

### Requirement: APR-01 Page « À propos »
Le système DOIT (MUST) offrir un menu « À propos », lisible sans session, qui montre l'état de la connexion au serveur, la version du serveur et de l'API, la version du client desktop quand il est utilisé, la présentation d'ARGOS et sa licence.
Source : porteur du projet, 2026-12-05. Statut : [PROPOSITION].

#### Scenario: APR-01-S1 Portail web
- **GIVEN** une personne sans session dans le portail web et un serveur joignable
- **WHEN** elle ouvre « À propos »
- **THEN** la page indique « Connecté », la version du serveur et celle de l'API
- **AND** elle présente ARGOS et nomme sa licence, sans version de client desktop

#### Scenario: APR-01-S2 Client desktop
- **GIVEN** le client desktop installé
- **WHEN** l'utilisateur ouvre « À propos »
- **THEN** la page indique aussi la version installée du client

#### Scenario: APR-01-S3 Serveur injoignable
- **GIVEN** un serveur qui ne répond pas
- **WHEN** la personne ouvre « À propos »
- **THEN** la page indique « Hors ligne » et propose de réessayer
- **AND** la présentation et le guide restent lisibles

### Requirement: APR-02 Guide d'utilisation dans l'application
Le système DOIT (MUST) présenter dans « À propos » un guide en français qui décrit, pour chaque entrée de la navigation principale, à quoi elle sert et ses actions principales. Le guide DOIT (MUST) être livré avec l'application et NE DOIT PAS (MUST NOT) demander une ressource extérieure.
Source : porteur du projet, 2026-12-05 ; arc42 §5.4.1. Statut : [PROPOSITION].

#### Scenario: APR-02-S1 Chaque menu est décrit
- **WHEN** le guide est affiché
- **THEN** chaque entrée de la navigation principale y a sa rubrique
- **AND** les entrées propres au desktop ou à l'administrateur de la plateforme sont signalées comme telles

#### Scenario: APR-02-S2 Lecture hors ligne
- **GIVEN** un client desktop sans accès au serveur
- **WHEN** l'utilisateur ouvre le guide
- **THEN** le guide s'affiche en entier
