## RENAMED Requirements

- FROM: `### Requirement: ABO-13 Vue « Abonnements »`
- TO: `### Requirement: ABO-13 Vue « Mes abonnements »`

## MODIFIED Requirements

### Requirement: ABO-13 Vue « Mes abonnements »
L'IHM DOIT (MUST) offrir un menu « Mes abonnements » qui liste les abonnements de l'utilisateur avec leur état et les actions permises (ABO-07, ABO-08). « Ma veille » NE DOIT PAS (MUST NOT) les lister.
Source : porteur du projet, 2026-12-05 ; ABO-07 ; ABO-08. Statut : [EXIGENCE].

#### Scenario: ABO-13-S1 Liste et actions
- **GIVEN** un utilisateur avec un abonnement actif et un abonnement suspendu
- **WHEN** il ouvre « Mes abonnements »
- **THEN** les deux sont listés avec leur état et leurs actions
- **AND** « Ma veille » n'en montre aucune liste

#### Scenario: ABO-13-S2 Suppression confirmée
- **WHEN** l'utilisateur demande la suppression d'un abonnement personnel puis la confirme dans la page
- **THEN** l'abonnement disparaît de la liste et la suppression est annoncée

#### Scenario: ABO-13-S3 Aucun abonnement
- **GIVEN** un utilisateur sans abonnement
- **WHEN** il ouvre « Mes abonnements »
- **THEN** la page indique qu'il n'a aucun abonnement

#### Scenario: ABO-13-S4 Lecture en échec
- **GIVEN** une lecture des abonnements refusée par le serveur
- **WHEN** l'utilisateur ouvre « Mes abonnements »
- **THEN** la page affiche l'échec et propose de réessayer, sans annoncer une liste vide

### Requirement: ABO-06 Socle d'équipe administré et obligatoire ou facultatif
Le système DOIT (MUST) réserver la création d'un abonnement `TEAM` à un administrateur de l'espace de l'équipe, refuser qu'un utilisateur quitte un abonnement `TEAM` obligatoire, et permettre à un utilisateur de quitter un abonnement `TEAM` facultatif sans effet sur les autres membres.
Source : décision du porteur du projet du 2026-11-16 (question Q-5) ; SEC-0055. Statut : [EXIGENCE].

#### Scenario: ABO-06-S1 Création d'un abonnement TEAM par un non-administrateur
- **GIVEN** un membre de l'espace qui n'en est pas administrateur
- **WHEN** il demande la création d'un abonnement `TEAM` pour cet espace
- **THEN** la demande est refusée par une réponse 403 (ABO-09) et le refus est journalisé
- **AND** aucun abonnement n'est créé

#### Scenario: ABO-06-S2 Abonnement TEAM obligatoire
- **GIVEN** un abonnement `TEAM` obligatoire de l'équipe d'un utilisateur
- **WHEN** l'utilisateur demande à le quitter
- **THEN** la demande est refusée
- **AND** sa veille inclut toujours les éléments de cet abonnement

#### Scenario: ABO-06-S3 Abonnement TEAM facultatif
- **GIVEN** un abonnement `TEAM` facultatif de l'équipe d'un utilisateur
- **WHEN** l'utilisateur demande à le quitter
- **THEN** l'abonnement ne s'applique plus à cet utilisateur
- **AND** il s'applique toujours aux autres membres de l'équipe
