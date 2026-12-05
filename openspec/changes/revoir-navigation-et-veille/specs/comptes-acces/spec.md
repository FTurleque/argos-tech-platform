# Delta de spécification : comptes-acces

## MODIFIED Requirements

### Requirement: ACC-07 Connexion à l'IHM
L'IHM, portail web comme client desktop, DOIT (MUST) exiger une session pour toute vue autre que « À propos » et obtenir cette session auprès du fournisseur d'identité par le flux code d'autorisation avec PKCE S256, en vérifiant le state du retour ; aucun mot de passe n'est saisi dans Argos.
Source : ADR-0027 ; ADR-0022 point 6 ; ADR-0033 ; demande du lot 7 (connecter-ihm-oidc) ; porteur du projet, 2026-12-05. Statut : [EXIGENCE].

#### Scenario: ACC-07-S1 Vue protégée sans session
- **GIVEN** une personne sans session dans l'IHM
- **WHEN** elle ouvre une vue autre que « À propos »
- **THEN** l'écran de connexion s'affiche à la place de la vue
- **AND** aucune donnée de cette vue n'est demandée à l'API

#### Scenario: ACC-07-S2 Retour réussi du fournisseur
- **GIVEN** une connexion lancée depuis une vue protégée
- **WHEN** le fournisseur renvoie un code avec le state de la demande
- **THEN** le code est échangé avec le vérificateur PKCE et la vue demandée s'affiche
- **AND** ni le code ni le state ne restent dans l'adresse de la page ni dans son historique

#### Scenario: ACC-07-S3 State invalide
- **GIVEN** une connexion en cours
- **WHEN** un retour arrive avec un state absent ou différent de celui de la demande
- **THEN** la connexion échoue avec un message d'erreur
- **AND** aucun code n'est échangé et aucune session n'est ouverte

#### Scenario: ACC-07-S4 Refus du fournisseur
- **GIVEN** une connexion en cours
- **WHEN** le fournisseur renvoie un refus avec le state de la demande
- **THEN** l'IHM affiche un message explicite choisi dans une liste fixe, sans reprendre le texte reçu
- **AND** aucune session n'est ouverte

#### Scenario: ACC-07-S5 État du serveur public
- **GIVEN** une personne sans session
- **WHEN** elle ouvre « À propos »
- **THEN** la vue s'affiche et interroge l'identité du serveur sans jeton

#### Scenario: ACC-07-S6 Ouverture de l'application
- **GIVEN** une personne sans session
- **WHEN** elle ouvre l'application à son adresse racine
- **THEN** l'écran de connexion s'affiche, avec « Ma veille » comme vue de retour
