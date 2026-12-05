# Delta de spécification : comptes-acces

## ADDED Requirements

### Requirement: ACC-19 Lecture des invitations réservée en base
La base DOIT (MUST) ne rendre les invitations d'un espace, et par elles le compte de leur auteur, qu'aux administrateurs de cet espace et au destinataire de chaque invitation, même pour une requête qui contourne le service ; un membre lecteur ou contributeur NE DOIT PAS (MUST NOT) les lire.
Source : AUD-DOC-41 (audit du 2026-12-05) ; décisions du porteur du projet, 2026-12-05 (Q-1 ; Q-2) ; ADR-0016 ; ACC-04, ACC-05. Statut : [PROPOSITION].

#### Scenario: ACC-19-S1 Contributeur sans accès en base
- **GIVEN** l'espace « Atelier » avec une invitation en attente et un membre contributeur
- **WHEN** une requête en base, exécutée sous le compte du contributeur avec « Atelier » pour espace courant, lit les invitations
- **THEN** aucune invitation n'est rendue
- **AND** aucune donnée n'est modifiée

#### Scenario: ACC-19-S2 Administrateur de l'espace
- **GIVEN** l'espace « Atelier » avec deux invitations et un administrateur
- **WHEN** l'administrateur liste les invitations de l'espace
- **THEN** les deux invitations sont rendues

#### Scenario: ACC-19-S3 Destinataire de l'invitation
- **GIVEN** une invitation en attente de l'espace « Atelier » adressée à l'adresse vérifiée d'une personne qui n'en est pas membre
- **WHEN** cette personne liste ses invitations puis accepte celle-ci
- **THEN** l'invitation est rendue et l'acceptation réussit (ACC-05)

#### Scenario: ACC-19-S4 Rôle retiré
- **GIVEN** un administrateur de « Atelier » rétrogradé lecteur
- **WHEN** une requête en base suivante, sous son compte, lit les invitations de l'espace
- **THEN** aucune invitation n'est rendue

#### Scenario: ACC-19-S5 Auteur d'invitation invisible d'un membre non administrateur
- **GIVEN** un compte qui a émis une invitation dans « Atelier » puis a quitté l'espace, sans autre espace commun avec un contributeur de « Atelier »
- **WHEN** une requête en base, sous le compte du contributeur, lit les comptes
- **THEN** le compte de l'auteur n'est pas rendu
- **AND** il reste visible du destinataire de l'invitation et des administrateurs de « Atelier »
