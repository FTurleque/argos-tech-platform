# a-propos-aide Specification

## Purpose

Dire à toute personne quelle application elle utilise, dans quel état et en quelle version, et comment s'en servir. Fiche : [/docs/specifications/a-propos-aide.md](/docs/specifications/a-propos-aide.md).

## Requirements

### Requirement: APR-01 Page « À propos »
Le système DOIT (MUST) offrir un menu « À propos », lisible sans session, dont la page « ARGOS en bref » montre d'abord, dans un encadré, l'état de la connexion au serveur, la version du serveur et de l'API et la version du client desktop quand il est utilisé, puis la présentation d'ARGOS (finalité, publics, grandes fonctions) et sa licence.
Source : porteur du projet, 2026-12-05 et 2026-12-11. Statut : [EXIGENCE].

#### Scenario: APR-01-S1 Portail web
- **GIVEN** une personne sans session dans le portail web et un serveur joignable
- **WHEN** elle ouvre « À propos », puis « ARGOS en bref »
- **THEN** l'encadré indique « Connecté », la version du serveur et celle de l'API
- **AND** la présentation d'ARGOS suit l'encadré et nomme sa licence, sans version de client desktop

#### Scenario: APR-01-S2 Client desktop
- **GIVEN** le client desktop installé
- **WHEN** l'utilisateur ouvre « ARGOS en bref »
- **THEN** l'encadré indique aussi la version installée du client

#### Scenario: APR-01-S3 Serveur injoignable
- **GIVEN** un serveur qui ne répond pas
- **WHEN** la personne ouvre « ARGOS en bref »
- **THEN** l'encadré indique « Hors ligne » et propose de réessayer
- **AND** la présentation reste lisible, et « Guide utilisateur » s'ouvre

### Requirement: APR-02 Guide d'utilisation dans l'application
Le système DOIT (MUST) offrir dans « À propos » une page « Guide utilisateur » en français qui décrit chaque page de la navigation : rôle, menu qui y mène, actions pas à pas, capture légendée avec texte alternatif, ainsi que « S'abonner » et la répartition entre « Ma veille » et « Actualités ». Il DOIT (MUST) être livré avec l'application, sans donnée réelle dans ses captures.
Source : porteur, 2026-12-05, 2026-12-07 et 2026-12-11 ; AFF-10 ; PRF-21. Statut : [EXIGENCE].

#### Scenario: APR-02-S1 Chaque menu est décrit
- **WHEN** le guide est affiché
- **THEN** chaque page de la navigation principale et de ses sous-menus y a sa rubrique, avec le sous-menu qui y mène, ses actions et une capture légendée
- **AND** les entrées propres au desktop ou à l'administrateur de la plateforme sont signalées comme telles

#### Scenario: APR-02-S2 Lecture hors ligne
- **GIVEN** un client desktop sans accès au serveur
- **WHEN** l'utilisateur ouvre le guide
- **THEN** le guide s'affiche en entier, captures comprises

#### Scenario: APR-02-S3 Répartition entre « Ma veille » et « Actualités » décrite
- **WHEN** le guide est affiché
- **THEN** la rubrique « S'abonner » dit quels éléments paraissent dans « Ma veille » et lesquels dans « Actualités », qu'un élément ne paraît jamais dans les deux, et quelle page de « S'abonner » règle chacune

#### Scenario: APR-02-S4 Sommaire
- **WHEN** le guide est affiché
- **THEN** un sommaire en tête mène à chaque rubrique, et chaque rubrique permet de revenir au sommaire

#### Scenario: APR-02-S5 Captures à jour
- **GIVEN** une page de l'IHM dont l'apparence change
- **WHEN** le script de production des captures est relancé sur le jeu de démonstration
- **THEN** la capture de sa rubrique est régénérée sans retouche manuelle
