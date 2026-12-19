# Delta de spécification : comptes-acces

## MODIFIED Requirements

### Requirement: ACC-02 Création du compte à la première connexion
Le système DOIT (MUST) créer le compte d'un utilisateur à sa première connexion OIDC réussie seulement s'il est l'administrateur plateforme initial ou s'il a une invitation en attente et non expirée à son adresse vérifiée, sans lui donner accès à aucun espace existant ; aucun réglage ne dispense d'invitation.
Source : GEN-0062 (Accepté) ; ADR-0016 ; porteur du projet, 2026-12-05 et 2026-12-19. Statut : [PROPOSITION].

#### Scenario: ACC-02-S1 Première connexion
- **GIVEN** une personne sans compte Argos dont l'inscription est admise
- **WHEN** elle se connecte avec succès auprès du fournisseur d'identité
- **THEN** un compte Argos est créé à son nom
- **AND** elle n'est membre d'aucun espace existant

#### Scenario: ACC-02-S2 Connexion refusée par le fournisseur
- **GIVEN** une personne sans compte Argos
- **WHEN** le fournisseur d'identité refuse son authentification
- **THEN** la connexion échoue avec un message explicite
- **AND** aucun compte n'est créé

#### Scenario: ACC-02-S3 Première connexion sans invitation
- **GIVEN** une personne sans compte Argos ni invitation en attente et non expirée adressée à son adresse vérifiée, qui n'est pas l'administrateur plateforme initial
- **WHEN** elle se connecte avec succès auprès du fournisseur d'identité puis appelle l'API
- **THEN** la requête est refusée en 403 avec le code `INSCRIPTION_SUR_INVITATION`
- **AND** aucun compte n'est créé

#### Scenario: ACC-02-S4 Administrateur plateforme initial
- **GIVEN** une personne sans compte Argos ni invitation, dont l'adresse vérifiée est celle de l'administrateur plateforme initial désigné par la configuration
- **WHEN** elle se connecte avec succès auprès du fournisseur d'identité
- **THEN** un compte Argos est créé à son nom, avec l'administration de la plateforme
- **AND** elle n'est membre d'aucun espace existant

#### Scenario: ACC-02-S5 Inscription ouverte
- **GIVEN** une instance où l'exploitant a posé `argos.comptes.inscription=ouverte`
- **AND** une personne sans compte Argos ni invitation, qui n'est pas l'administrateur plateforme initial
- **WHEN** elle se connecte avec succès auprès du fournisseur d'identité puis appelle l'API
- **THEN** la requête est refusée en 403 avec le code `INSCRIPTION_SUR_INVITATION`
- **AND** aucun compte n'est créé

## ADDED Requirements

### Requirement: ACC-27 Un compte par sujet OIDC
Le système NE DOIT PAS (MUST NOT) créer un second compte pour un sujet OIDC qui en a déjà un : une personne authentifiée n'a qu'un compte, retrouvé à chacune de ses connexions.
Source : décision du porteur du projet, 2026-12-19 ; `compte.sujet_oidc` unique (`V2__comptes_et_acces.sql`). Statut : [PROPOSITION].

#### Scenario: ACC-27-S1 Reconnexion
- **GIVEN** une personne qui a déjà un compte Argos
- **WHEN** elle se connecte de nouveau avec succès auprès du fournisseur d'identité
- **THEN** son compte existant est renvoyé
- **AND** aucun second compte n'est créé

#### Scenario: ACC-27-S2 Second compte pour le même sujet
- **GIVEN** une personne qui a déjà un compte Argos
- **WHEN** l'enregistrement d'un second compte pour le même sujet OIDC est tenté
- **THEN** la base refuse l'enregistrement
- **AND** le compte existant est inchangé
