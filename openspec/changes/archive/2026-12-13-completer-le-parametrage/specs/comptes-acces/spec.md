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
L'IHM DOIT (MUST) offrir, sous l'icône de paramétrage, la création d'un espace, la liste de ses espaces, l'acceptation des invitations reçues et, sur la page d'un espace, ses membres, ses invitations et son départ. Elle NE DOIT PAS (MUST NOT) proposer une commande que le rôle de la personne ne permet pas. Une action qui retire un accès, ou qui baisse le rôle de la personne elle-même, DOIT (MUST) être confirmée.
Source : porteur, 2026-12-12 et 2026-12-13 ; ACC-03 ; ACC-05. Statut : [EXIGENCE].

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

#### Scenario: ACC-23-S6 Baisse de son propre rôle
- **WHEN** l'administrateur choisit pour lui-même un rôle inférieur et l'enregistre
- **THEN** la page demande confirmation en disant qu'il ne pourra plus gérer l'espace
- **AND** l'annulation n'envoie rien et rend le focus à la commande

### Requirement: ACC-24 Émission encadrée des invitations
Le système DOIT (MUST) refuser une invitation adressée à un membre de l'espace, à une adresse qu'une invitation de cet espace attend déjà, ou qui porterait l'espace au-delà de 50 invitations en attente. Une invitation expirée, acceptée ou révoquée NE DOIT PAS (MUST NOT) compter.
Source : porteur, 2026-12-13 ; ACC-05. Statut : [EXIGENCE].

#### Scenario: ACC-24-S1 Adresse déjà invitée
- **GIVEN** une invitation en attente de l'espace « Atelier » pour `bea@example.org`
- **WHEN** l'administrateur invite de nouveau cette adresse, quelle que soit sa casse
- **THEN** la demande est refusée avec le code `INVITATION_DEJA_EMISE`
- **AND** après révocation de la première, une nouvelle invitation est admise

#### Scenario: ACC-24-S2 Invitation expirée
- **GIVEN** une invitation expirée pour `bea@example.org`
- **WHEN** l'administrateur invite de nouveau cette adresse
- **THEN** l'invitation est créée

#### Scenario: ACC-24-S3 Personne déjà membre
- **WHEN** l'administrateur invite l'adresse vérifiée d'un membre de l'espace
- **THEN** la demande est refusée avec le code `DEJA_MEMBRE`, sans invitation créée

#### Scenario: ACC-24-S4 Nombre maximal
- **GIVEN** un espace qui a 50 invitations en attente et non expirées
- **WHEN** l'administrateur invite une autre adresse
- **THEN** la demande est refusée avec le code `INVITATIONS_TROP_NOMBREUSES`

#### Scenario: ACC-24-S5 Demandes simultanées
- **WHEN** plusieurs demandes invitent en même temps la même adresse dans le même espace
- **THEN** une seule invitation est créée

### Requirement: ACC-25 Invitations reçues par pages
Le système DOIT (MUST) rendre les invitations reçues par pages `{items, page, size, total}`, de la plus ancienne à la plus récente, et l'IHM DOIT (MUST) donner accès à chaque page et afficher leur nombre total dans le menu.
Source : porteur, 2026-12-13 ; ADR-0040. Statut : [EXIGENCE].

#### Scenario: ACC-25-S1 Page demandée
- **GIVEN** deux invitations reçues
- **WHEN** la personne lit la seconde page d'une invitation
- **THEN** la réponse porte la seconde invitation et un total de deux

#### Scenario: ACC-25-S2 Navigation
- **GIVEN** 60 invitations reçues
- **WHEN** la personne ouvre « Espaces »
- **THEN** le menu affiche 60 et la page suivante est accessible

#### Scenario: ACC-25-S3 Page devenue vide
- **GIVEN** la seule invitation de la dernière page
- **WHEN** la personne l'accepte
- **THEN** la page précédente s'affiche
