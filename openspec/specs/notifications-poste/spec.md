# notifications-poste Specification

## Purpose
Faire apparaître sur le poste de l'utilisateur les alertes immédiates qui le concernent et lui permettre d'y accéder en un clic. Fiche : [/docs/specifications/notifications-poste.md](/docs/specifications/notifications-poste.md).

## Requirements

### Requirement: NOT-01 Notification d'une alerte immédiate
Le client desktop DOIT (MUST) afficher une notification système pour chaque alerte immédiate destinée à l'utilisateur connecté, que sa fenêtre soit visible ou masquée.
Source : ADR-0022 ; ALR-06. Statut : [EXIGENCE].

#### Scenario: NOT-01-S1 Fenêtre masquée
- **GIVEN** le client desktop ouvert, fenêtre masquée dans la zone de notification
- **WHEN** une alerte immédiate est émise pour l'utilisateur
- **THEN** une notification système s'affiche

#### Scenario: NOT-01-S2 Notifications refusées par le système
- **GIVEN** les notifications d'Argos refusées dans les réglages du système
- **WHEN** une alerte immédiate est émise
- **THEN** aucune notification ne s'affiche
- **AND** l'alerte est comptée dans la zone de notification et visible dans l'application

### Requirement: NOT-02 Ouverture de l'élément au clic
Le client desktop DOIT (MUST) afficher l'élément concerné lorsque l'utilisateur clique sur une notification.
Source : ADR-0022. Statut : [EXIGENCE].

#### Scenario: NOT-02-S1 Clic sur la notification
- **WHEN** l'utilisateur clique sur la notification d'une alerte
- **THEN** la fenêtre d'Argos s'ouvre au premier plan sur cette alerte

### Requirement: NOT-03 Compteur dans la zone de notification
Le client desktop DOIT (MUST) indiquer dans la zone de notification le nombre d'alertes ouvertes de l'utilisateur.
Source : ADR-0022. Statut : [EXIGENCE].

#### Scenario: NOT-03-S1 Nouvelle alerte
- **GIVEN** deux alertes ouvertes
- **WHEN** une troisième alerte est émise
- **THEN** la zone de notification indique trois alertes ouvertes

### Requirement: NOT-04 Préférence de notification du poste
Le système DOIT (MUST) permettre à l'utilisateur de couper les notifications de son poste sans modifier ses autres canaux d'alerte.
Source : ABO-02 (canal) ; ADR-0022. Statut : [EXIGENCE].

#### Scenario: NOT-04-S1 Notifications coupées
- **GIVEN** un utilisateur qui a coupé les notifications du poste, alertes par e-mail actives
- **WHEN** une alerte immédiate est émise
- **THEN** aucune notification système ne s'affiche
- **AND** l'e-mail est envoyé

### Requirement: NOT-05 Contenu minimal affiché
Le client desktop NE DOIT PAS (MUST NOT) afficher dans une notification autre chose que le titre, la gravité et le nombre de projets concernés.
Source : interprétation du changement archivé `notifier-sur-le-poste` (écran verrouillé), validée par le porteur du projet [DÉCISION — 2026-12-08] ; ACC-04. Statut : [EXIGENCE] (changement archivé, test `NOT-05-S1`).

#### Scenario: NOT-05-S1 Alerte sur trois projets
- **WHEN** une notification est affichée pour une alerte touchant trois projets
- **THEN** elle indique le titre, la gravité et « 3 projets »
- **AND** elle ne nomme aucun projet ni composant

### Requirement: NOT-06 Reprise après une coupure
Le client desktop DOIT (MUST) signaler la perte de connexion au serveur et, à son retour, présenter les alertes émises pendant la coupure.
Source : ADR-0022 ; arc42 §8.5. Statut : [EXIGENCE].

#### Scenario: NOT-06-S1 Serveur injoignable puis rétabli
- **GIVEN** le serveur injoignable pendant que deux alertes sont émises
- **WHEN** la connexion revient
- **THEN** le client indique les deux alertes émises pendant la coupure
- **AND** aucune alerte n'est perdue ni dupliquée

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
