# Delta de spécification : comptes-acces

## ADDED Requirements

### Requirement: ACC-16 Contexte non sécurisé signalé avant la connexion du portail
Le portail web ouvert dans un contexte que le navigateur ne tient pas pour sécurisé (adresse HTTP autre que l'hôte local) NE DOIT PAS (MUST NOT) lancer la connexion ; il DOIT (MUST) afficher un message qui nomme une adresse non sécurisée comme cause et invite à ouvrir le portail en HTTPS, distinct du message d'indisponibilité du fournisseur d'identité.
Source : /docs/audit/2026-12-05/README.md (AUD-QUA-38) ; décision du porteur du projet, 2026-12-05 ; ACC-07. Statut : [PROPOSITION].

#### Scenario: ACC-16-S1 Portail ouvert en HTTP depuis un autre poste
- **GIVEN** le portail ouvert depuis un autre poste à une adresse HTTP de l'instance
- **WHEN** la personne demande à se connecter
- **THEN** le portail affiche le message d'adresse non sécurisée invitant à ouvrir le portail en HTTPS
- **AND** aucune demande n'est envoyée au fournisseur d'identité et le message d'indisponibilité du fournisseur n'est pas affiché

#### Scenario: ACC-16-S2 Fournisseur réellement injoignable en contexte sécurisé
- **GIVEN** le portail ouvert en HTTPS, ou depuis l'hôte local, et un fournisseur d'identité qui ne répond pas
- **WHEN** la personne demande à se connecter
- **THEN** le portail affiche le message d'indisponibilité du fournisseur d'identité
- **AND** le message d'adresse non sécurisée n'est pas affiché

## MODIFIED Requirements

### Requirement: ACC-11 Connexion au portail servi selon la configuration de l'instance
Le portail web servi par le serveur Argos DOIT (MUST) mener la connexion auprès de l'émetteur OIDC et du client configurés pour l'instance, avec une adresse de retour égale à l'adresse publique configurée d'Argos ; il NE DOIT PAS (MUST NOT) dépendre d'un émetteur ou d'un port figés lors de la construction de l'image.
Source : AUD-DEP-21, AUD-DEP-25, AUD-QUA-38 ; ADR-0026, 0027, 0033 (Acceptés) ; ACC-07 ; porteur, 2026-12-05. Statut : [PROPOSITION].

#### Scenario: ACC-11-S1 Connexion depuis l'hôte avec les valeurs par défaut
- **GIVEN** une installation selon le guide avec le profil Keycloak local et les valeurs par défaut du fichier d'exemple de configuration
- **WHEN** une personne ouvre le portail à l'adresse publiée par défaut sur l'hôte et se connecte avec un compte du royaume
- **THEN** le fournisseur accepte l'adresse de retour et l'origine du portail
- **AND** le portail affiche la vue demandée avec une session ouverte

#### Scenario: ACC-11-S2 Connexion depuis un autre poste
- **GIVEN** une instance dont l'adresse publique d'Argos et l'émetteur public sont des adresses HTTPS servies par le proxy inversé selon le guide
- **WHEN** une personne ouvre le portail depuis un autre poste du réseau à l'adresse publique HTTPS et se connecte
- **THEN** son navigateur est dirigé vers l'émetteur public HTTPS configuré, jamais vers une adresse de bouclage
- **AND** la connexion aboutit et le portail affiche la vue demandée

#### Scenario: ACC-11-S3 Émetteur modifié sans reconstruction de l'image
- **GIVEN** une image déjà construite et une instance démarrée avec un premier émetteur
- **WHEN** l'exploitant change l'émetteur public dans la configuration et redémarre le conteneur sans reconstruire l'image
- **THEN** le portail mène la connexion auprès du nouvel émetteur
- **AND** aucune ressource servie de l'IHM ne contient l'ancien émetteur

#### Scenario: ACC-11-S4 Adresse de retour non déclarée
- **GIVEN** un royaume livré importé avec l'adresse publique configurée
- **WHEN** une demande d'autorisation du client du portail porte une adresse de retour d'une autre origine ou d'un autre chemin
- **THEN** le fournisseur refuse la demande
- **AND** aucun code d'autorisation n'est émis
