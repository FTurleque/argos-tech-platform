# Delta de spécification : notifications-poste

## ADDED Requirements

### Requirement: NOT-10 Liens ouverts dans le navigateur du système
Le client desktop DOIT (MUST) n'ouvrir dans le navigateur du système qu'une adresse `https`, ou `http` sans identifiants d'hôte exactement `localhost`, `127.0.0.1` ou `[::1]` ; toute autre adresse (lien, autorisation de l'émetteur) NE DOIT PAS (MUST NOT) être ouverte, et son refus DOIT (MUST) être signalé par un message explicite.
Source : AUD-DOC-41 (audit du 2026-12-05) ; décisions du porteur du projet, 2026-12-05 (Q-3 ; Q-1) ; ADR-0022 (Accepté). Statut : [PROPOSITION].

#### Scenario: NOT-10-S1 Lien https ouvert
- **GIVEN** le client desktop connecté
- **WHEN** l'utilisateur suit un lien `https://exemple.test/avis` de l'IHM
- **THEN** le lien s'ouvre dans le navigateur du système
- **AND** la fenêtre du client reste sur l'IHM

#### Scenario: NOT-10-S2 Lien http distant refusé
- **GIVEN** le client desktop connecté
- **WHEN** l'IHM demande l'ouverture de `http://exemple.test/avis`, par un lien ou une nouvelle fenêtre
- **THEN** rien ne s'ouvre dans le navigateur du système
- **AND** aucune fenêtre secondaire n'est créée et la fenêtre reste sur l'IHM

#### Scenario: NOT-10-S3 Adresse http de bouclage ouverte
- **WHEN** l'IHM demande l'ouverture de `http://localhost:8180/`, `http://127.0.0.1:8180/` ou `http://[::1]:8180/`
- **THEN** chacune s'ouvre dans le navigateur du système

#### Scenario: NOT-10-S4 Hôte qui imite le bouclage
- **WHEN** l'IHM demande l'ouverture de `http://localhost.exemple.test/` ou `http://127.0.0.1.exemple.test/`
- **THEN** rien ne s'ouvre dans le navigateur du système

#### Scenario: NOT-10-S5 Autres schémas refusés
- **WHEN** l'IHM demande l'ouverture d'une adresse `file:`, `mailto:` ou `javascript:`
- **THEN** rien ne s'ouvre dans le navigateur du système

#### Scenario: NOT-10-S6 Émetteur http hors bouclage
- **GIVEN** le client desktop configuré avec l'émetteur `http://nas.exemple.test:8180/realms/argos`
- **WHEN** l'utilisateur demande la connexion
- **THEN** la page d'autorisation n'est pas ouverte dans le navigateur du système
- **AND** aucune session n'est ouverte et un message explicite signale que l'adresse de l'émetteur n'est pas autorisée

#### Scenario: NOT-10-S7 Refus signalé à l'utilisateur
- **GIVEN** le client desktop connecté
- **WHEN** l'IHM demande l'ouverture de `http://exemple.test/avis`
- **THEN** un message explicite informe l'utilisateur que le lien n'est pas ouvert et que seules les adresses `https` (ou de bouclage) sont autorisées
- **AND** le refus est écrit dans le journal du processus principal
- **AND** aucun message n'est affiché pour une adresse ouverte (NOT-10-S1, NOT-10-S3)

#### Scenario: NOT-10-S8 Adresse http de bouclage avec identifiants
- **GIVEN** le client desktop connecté
- **WHEN** l'IHM demande l'ouverture de `http://jean:secret@localhost:8180/`
- **THEN** rien ne s'ouvre dans le navigateur du système
- **AND** le refus est signalé comme les autres et le journal n'écrit ni les identifiants, ni le chemin
- **AND** une adresse `http` de bouclage sans identifiants, avec ou sans port, reste ouverte (NOT-10-S3)
