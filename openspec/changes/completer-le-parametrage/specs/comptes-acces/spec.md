# Delta de spécification : comptes-acces

## ADDED Requirements

### Requirement: ACC-20 Quitter un espace
Le système DOIT (MUST) permettre à tout membre de quitter un espace, sans l'accord d'un administrateur, avec effet dès sa requête suivante. Il NE DOIT PAS (MUST NOT) laisser un espace sans administrateur, même quand deux demandes se croisent.
Source : porteur, 2026-12-12 ; ADR-0016. Statut : [EXIGENCE].

#### Scenario: ACC-20-S1 Départ d'un lecteur
- **GIVEN** un lecteur de l'espace « Atelier »
- **WHEN** il quitte l'espace
- **THEN** il ne figure plus parmi les membres
- **AND** sa requête suivante sur l'espace reçoit 404

#### Scenario: ACC-20-S2 Dernier administrateur
- **GIVEN** le seul administrateur de l'espace « Atelier »
- **WHEN** il quitte l'espace
- **THEN** la demande est refusée avec le code `DERNIER_ADMINISTRATEUR`
- **AND** il reste administrateur

#### Scenario: ACC-20-S3 Départ d'un tiers
- **GIVEN** un contributeur de l'espace « Atelier »
- **WHEN** il supprime en base l'appartenance d'un autre membre
- **THEN** aucune ligne n'est supprimée

#### Scenario: ACC-20-S4 Non-membre
- **WHEN** un compte qui n'est pas membre demande à quitter l'espace
- **THEN** la réponse est 404

### Requirement: ACC-21 Renommer un espace
Le système DOIT (MUST) permettre au seul administrateur d'un espace d'en changer le nom, de 1 à 120 caractères.
Source : porteur, 2026-12-12 ; ACC-03. Statut : [EXIGENCE].

#### Scenario: ACC-21-S1 Renommage
- **GIVEN** un administrateur de l'espace « Atelier »
- **WHEN** il le renomme « Atelier Java »
- **THEN** chaque membre lit « Atelier Java »

#### Scenario: ACC-21-S2 Contributeur
- **WHEN** un contributeur renomme l'espace
- **THEN** la réponse est 403 et le nom est inchangé

#### Scenario: ACC-21-S3 Nom invalide
- **WHEN** l'administrateur envoie un nom vide ou de plus de 120 caractères
- **THEN** la réponse est 400 et le nom est inchangé

### Requirement: ACC-22 Nom de l'espace dans une invitation reçue
Le système DOIT (MUST) donner le nom de l'espace au destinataire d'une invitation en attente et non expirée, et NE DOIT PAS (MUST NOT) le donner à une autre personne étrangère à l'espace.
Source : porteur, 2026-12-12 ; ACC-04 ; ACC-05. Statut : [EXIGENCE].

#### Scenario: ACC-22-S1 Invitation reçue
- **GIVEN** une invitation en attente de l'espace « Atelier » adressée à `bea@example.org`
- **WHEN** Béa lit ses invitations
- **THEN** l'invitation porte le nom « Atelier »

#### Scenario: ACC-22-S2 Invitation révoquée ou expirée
- **GIVEN** une invitation révoquée, ou expirée, adressée à Béa
- **WHEN** une requête en base demande sous son compte le nom de l'espace
- **THEN** aucun nom n'est renvoyé

### Requirement: ACC-23 Écran des espaces
L'IHM DOIT (MUST) offrir, sous l'icône de paramétrage, la création d'un espace, la liste de ses espaces, l'acceptation des invitations reçues et, sur la page d'un espace, ses membres, ses invitations et son départ. Elle NE DOIT PAS (MUST NOT) proposer une commande que le rôle de la personne ne permet pas. Une action qui retire un accès DOIT (MUST) être confirmée.
Source : porteur, 2026-12-12 ; ACC-03 ; ACC-05. Statut : [EXIGENCE].

#### Scenario: ACC-23-S1 Invitation acceptée
- **GIVEN** une personne qui a reçu une invitation de l'espace « Atelier »
- **WHEN** elle ouvre « Espaces » et choisit « Rejoindre »
- **THEN** « Atelier » figure parmi ses espaces, avec son rôle
- **AND** le compteur d'invitations du menu diminue

#### Scenario: ACC-23-S2 Invitation émise
- **GIVEN** l'administrateur sur la page de son espace
- **WHEN** il invite une adresse comme contributeur
- **THEN** l'invitation figure dans la liste avec son rôle et sa date d'expiration
- **AND** la page dit qu'aucun e-mail n'est envoyé

#### Scenario: ACC-23-S3 Lecteur
- **GIVEN** un lecteur sur la page de l'espace
- **THEN** il voit les membres et « Quitter l'espace »
- **AND** ni la partie « Invitations », ni un changement de rôle, ni un retrait ne sont proposés

#### Scenario: ACC-23-S4 Confirmation
- **WHEN** l'administrateur demande le retrait d'un membre
- **THEN** la page demande confirmation en nommant le membre
- **AND** l'annulation ne change rien et rend le focus à la commande

#### Scenario: ACC-23-S5 Refus du serveur
- **WHEN** le serveur refuse une action avec `DERNIER_ADMINISTRATEUR`
- **THEN** la page affiche le motif et garde l'état antérieur
