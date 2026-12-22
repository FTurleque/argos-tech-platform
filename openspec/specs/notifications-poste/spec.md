# notifications-poste Specification

## Purpose
Faire apparaître sur le poste de l'utilisateur les alertes immédiates qui le concernent et lui permettre d'y accéder en un clic ; faire du client de poste un client fiable de son serveur : il appelle le serveur et l'émetteur réglés pour le poste, annonce les nouvelles versions sans jamais les installer à l'insu de l'utilisateur et ne propose qu'une version issue de `main`, vérifiée et approuvée par le mainteneur. Fiche : [/docs/specifications/notifications-poste.md](/docs/specifications/notifications-poste.md).

## Requirements

### Requirement: NOT-01 Notification d'une alerte immédiate
Le client desktop DOIT (MUST) afficher une notification système pour chaque alerte immédiate destinée à l'utilisateur connecté, que sa fenêtre soit visible ou masquée.
Source : ARCH-0061 ; ALR-06. Statut : [EXIGENCE].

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
Source : ARCH-0061. Statut : [EXIGENCE].

#### Scenario: NOT-02-S1 Clic sur la notification
- **WHEN** l'utilisateur clique sur la notification d'une alerte
- **THEN** la fenêtre d'Argos s'ouvre au premier plan sur cette alerte

### Requirement: NOT-03 Compteur dans la zone de notification
Le client desktop DOIT (MUST) indiquer dans la zone de notification le nombre d'alertes ouvertes de l'utilisateur.
Source : ARCH-0061. Statut : [EXIGENCE].

#### Scenario: NOT-03-S1 Nouvelle alerte
- **GIVEN** deux alertes ouvertes
- **WHEN** une troisième alerte est émise
- **THEN** la zone de notification indique trois alertes ouvertes

### Requirement: NOT-04 Préférence de notification du poste
Le système DOIT (MUST) permettre à l'utilisateur de couper les notifications de son poste sans modifier ses autres canaux d'alerte.
Source : ABO-02 (canal) ; ARCH-0061. Statut : [EXIGENCE].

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
Source : ARCH-0061 ; arc42 §8.5. Statut : [EXIGENCE].

#### Scenario: NOT-06-S1 Serveur injoignable puis rétabli
- **GIVEN** le serveur injoignable pendant que deux alertes sont émises
- **WHEN** la connexion revient
- **THEN** le client indique les deux alertes émises pendant la coupure
- **AND** aucune alerte n'est perdue ni dupliquée

### Requirement: NOT-10 Liens ouverts dans le navigateur du système
Le client desktop DOIT (MUST) n'ouvrir dans le navigateur du système qu'une adresse `https`, ou `http` sans identifiants d'hôte exactement `localhost`, `127.0.0.1` ou `[::1]` ; toute autre adresse (lien, autorisation de l'émetteur) NE DOIT PAS (MUST NOT) être ouverte, et son refus DOIT (MUST) être signalé par un message explicite.
Source : AUD-DOC-41 (audit du 2026-12-05) ; décisions du porteur du projet, 2026-12-05 (Q-3 ; Q-1) ; ARCH-0061 (Accepté). Statut : [PROPOSITION].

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

### Requirement: NOT-07 Adresse du serveur et émetteur du poste
Le client desktop DOIT (MUST) appeler le serveur et l'émetteur réglés pour le poste, sans dépendre d'une adresse fixée au build de l'interface embarquée, et conserver ce réglage après l'installation d'une mise à jour publiée.
Source : AUD-DEP-29, AUD-DOC-04 (`/docs/project/audits/2026-11-28/findings.md`) ; sprint 2 ; ARCH-0061 (Accepté) décision 3, partiellement remplacée par ARCH-0061 (Accepté) [DÉCISION — porteur du projet, 2026-11-29, Q-2 ; design.md, D1]. Statut : [EXIGENCE].

#### Scenario: NOT-07-S1 Client emballé pour un serveur distant
- **GIVEN** un client desktop emballé avec l'adresse d'un serveur distant et son émetteur public
- **WHEN** l'utilisateur ouvre l'application
- **THEN** les appels de l'interface et la lecture de l'émetteur visent ce serveur
- **AND** la politique de sécurité du contenu autorise ce serveur et cet émetteur, et aucun autre

#### Scenario: NOT-07-S2 Variable du poste prioritaire
- **GIVEN** un client emballé pour un serveur A et une variable du poste désignant un serveur B
- **WHEN** l'utilisateur ouvre l'application
- **THEN** l'interface appelle le serveur B
- **AND** la politique de sécurité du contenu autorise le serveur B

#### Scenario: NOT-07-S3 Mise à jour publiée sans adresse
- **GIVEN** un poste dont le client vise le serveur A par son emballage
- **WHEN** une version publiée, emballée sans adresse, est installée sur ce poste
- **THEN** le client continue d'appeler le serveur A et son émetteur
- **AND** l'utilisateur n'a rien à ressaisir

#### Scenario: NOT-07-S4 Installeur publié sans adresse figée
- **GIVEN** un installeur produit par la publication
- **WHEN** son contenu est inspecté
- **THEN** l'interface embarquée ne contient aucune adresse de serveur `localhost` figée

### Requirement: NOT-08 Nouvelle version annoncée, jamais installée automatiquement
Le client desktop NE DOIT PAS (MUST NOT) télécharger ni installer automatiquement une nouvelle version ; il DOIT (MUST) l'annoncer et renvoyer à la page de la release, où l'installeur est vérifiable par attestation de provenance.
Source : AUD-SEC-33, AUD-DEP-15 (`/docs/project/audits/2026-11-28/findings.md`) ; sprint 2 ; [DÉCISION — porteur du projet, 2026-11-29, Q-1 ; design.md, D3] ; ARCH-0061 (Accepté) remplace la partie mise à jour d'ARCH-0061 (Accepté). Statut : [EXIGENCE].

#### Scenario: NOT-08-S1 Nouvelle version disponible
- **GIVEN** une version plus récente publiée comme dernière version
- **WHEN** le client la détecte au démarrage
- **THEN** aucun fichier de cette version n'est téléchargé
- **AND** rien n'est installé, ni à la fermeture de l'application ni au démarrage suivant
- **AND** une notification annonce la version disponible et le journal du client la consigne

#### Scenario: NOT-08-S2 Annonce renvoyant à la release
- **GIVEN** une notification annonçant une nouvelle version
- **WHEN** l'utilisateur la sélectionne
- **THEN** la page de la release de cette version s'ouvre dans le navigateur
- **AND** l'installeur proposé sur cette page est vérifiable par son attestation de provenance avant installation

#### Scenario: NOT-08-S3 Mise à jour coupée sur le poste
- **GIVEN** la recherche de mise à jour désactivée par la variable du poste
- **WHEN** l'utilisateur ouvre l'application
- **THEN** aucune version n'est recherchée, téléchargée ni installée

### Requirement: NOT-09 Version proposée seulement si issue de main, vérifiée et approuvée
Une version du client desktop NE DOIT PAS (MUST NOT) être proposée aux postes si son commit n'est pas sur la branche principale, si les tests du client et de l'interface ou l'audit des dépendances au seuil de la CI échouent, ou sans approbation du mainteneur.
Source : AUD-DEP-30, fusionne AUD-TST-28 (`/docs/project/audits/2026-11-28/findings.md`) ; sprint 2 ; [DÉCISION — porteur du projet, 2026-11-29, Q-3 ; design.md, D5]. Statut : [EXIGENCE].

#### Scenario: NOT-09-S1 Étiquette posée hors de la branche principale
- **GIVEN** une étiquette de version posée sur un commit absent de la branche principale
- **WHEN** la publication est déclenchée
- **THEN** elle échoue avant toute construction d'installeur
- **AND** aucune release n'est publiée et aucune version n'est proposée aux postes

#### Scenario: NOT-09-S2 Vérification en échec
- **GIVEN** une étiquette posée sur un commit de la branche principale dont un test du client échoue, ou dont une dépendance présente une vulnérabilité au seuil de l'intégration continue
- **WHEN** la publication est déclenchée
- **THEN** elle échoue avant toute construction d'installeur
- **AND** aucune release n'est publiée

#### Scenario: NOT-09-S3 Version conforme
- **GIVEN** une étiquette égale à la version du client, posée sur un commit de la branche principale dont toutes les vérifications réussissent
- **WHEN** la publication est déclenchée et que le mainteneur l'approuve
- **THEN** la release est publiée comme dernière version avec ses installeurs, empreintes et attestation de provenance

#### Scenario: NOT-09-S4 Publication non approuvée
- **GIVEN** une étiquette égale à la version du client, posée sur un commit de la branche principale dont toutes les vérifications réussissent
- **WHEN** le mainteneur rejette la publication, ou ne l'approuve pas dans le délai de l'environnement
- **THEN** aucun fichier n'est déposé dans une release
- **AND** aucune version n'est proposée aux postes
