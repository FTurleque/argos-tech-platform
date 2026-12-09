# Delta de spécification : comptes-acces

## MODIFIED Requirements

### Requirement: ACC-02 Création du compte à la première connexion
Le système DOIT (MUST) créer le compte d'un utilisateur à sa première connexion OIDC réussie quand son inscription est admise par le mode d'inscription configuré (`invitation` par défaut, ou `ouverte`) ou qu'il est l'administrateur plateforme initial, sans lui donner accès à aucun espace existant.
Source : ADR-0025 (Accepté) ; ADR-0016 ; décision du porteur du projet (2026-12-05) ; scénarios S3 à S5 : AUD-DOC-41, décision du porteur du projet, 2026-12-05. Statut : [PROPOSITION].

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
- **GIVEN** le mode d'inscription `invitation`, réglage par défaut
- **AND** une personne sans compte Argos ni invitation en attente et non expirée adressée à son adresse vérifiée, qui n'est pas l'administrateur plateforme initial
- **WHEN** elle se connecte avec succès auprès du fournisseur d'identité puis appelle l'API
- **THEN** la requête est refusée en 403 avec le code `INSCRIPTION_SUR_INVITATION`
- **AND** aucun compte n'est créé

#### Scenario: ACC-02-S4 Administrateur plateforme initial
- **GIVEN** une personne sans compte Argos ni invitation, dont l'adresse vérifiée est celle de l'administrateur plateforme initial désigné par la configuration
- **WHEN** elle se connecte avec succès auprès du fournisseur d'identité
- **THEN** un compte Argos est créé à son nom, avec l'administration de la plateforme
- **AND** elle n'est membre d'aucun espace existant

#### Scenario: ACC-02-S5 Inscription ouverte
- **GIVEN** le mode d'inscription `ouverte`
- **AND** une personne sans compte Argos ni invitation, qui n'est pas l'administrateur plateforme initial
- **WHEN** elle se connecte avec succès auprès du fournisseur d'identité
- **THEN** un compte Argos est créé à son nom, sans l'administration de la plateforme
- **AND** elle n'est membre d'aucun espace existant
