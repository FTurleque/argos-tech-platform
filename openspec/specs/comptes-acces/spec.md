# comptes-acces Specification

## Purpose
Garantir que seuls des utilisateurs authentifiés accèdent à Argos, chacun dans les espaces dont il est membre et avec le rôle qui lui est attribué. Fiche : [/docs/specifications/comptes-acces.md](/docs/specifications/comptes-acces.md).

## Requirements

### Requirement: ACC-01 Authentification obligatoire
Le système DOIT (MUST) exiger une session authentifiée par OIDC pour toute lecture ou modification de veille, d'impacts, d'abonnements ou de préférences ; seuls l'état de santé, l'identité du serveur et les ressources statiques de l'IHM servie (ACC-12) restent publics.
Source : SEC-0057 ; GEN-0062 (Accepté) ; décision du porteur du projet, 2026-12-24. Statut : [EXIGENCE].

#### Scenario: ACC-01-S1 Accès sans session
- **WHEN** une requête sans session demande la veille d'un utilisateur
- **THEN** la requête est refusée comme non authentifiée
- **AND** aucune donnée de veille n'est renvoyée

#### Scenario: ACC-01-S2 Point technique public
- **WHEN** une requête sans session demande l'identité du serveur
- **THEN** la réponse indique le nom et la version du serveur, sans donnée d'utilisateur

### Requirement: ACC-02 Création du compte à la première connexion
Le système DOIT (MUST) créer le compte d'un utilisateur à sa première connexion OIDC réussie seulement s'il est l'administrateur plateforme initial ou s'il a une invitation en attente et non expirée à son adresse vérifiée, sans lui donner accès à aucun espace existant ; aucun réglage ne dispense d'invitation.
Source : GEN-0062 (Accepté) ; ADR-0016 (remplacé par SEC-0055) ; porteur du projet, 2026-12-05 et 2026-12-19. Statut : [EXIGENCE].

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

### Requirement: ACC-03 Espaces et rôles
Le système DOIT (MUST) permettre à un utilisateur de créer un espace dont il devient administrateur, et n'autoriser la gestion des rôles d'un espace qu'à ses administrateurs.
Source : SEC-0055 ; GEN-0062 (Accepté) ; décision du porteur du projet, 2026-12-24 (ACC-03-S5). Statut : [EXIGENCE].

#### Scenario: ACC-03-S1 Création d'un espace
- **GIVEN** un utilisateur connecté
- **WHEN** il crée l'espace « Atelier »
- **THEN** l'espace est créé
- **AND** l'utilisateur en est administrateur

#### Scenario: ACC-03-S2 Gestion des rôles par un contributeur
- **GIVEN** un contributeur de l'espace « Atelier »
- **WHEN** il tente de nommer un autre membre administrateur
- **THEN** la demande est refusée comme interdite
- **AND** les rôles de l'espace sont inchangés

#### Scenario: ACC-03-S3 Gestion des rôles par un non-membre
- **GIVEN** l'espace E et un compte qui n'en est pas membre, administrateur d'un autre espace F
- **WHEN** ce compte demande, par l'adresse de l'espace E, de changer le rôle d'un membre de E
- **THEN** la réponse est 404, la même que pour un espace inexistant
- **AND** les rôles de E sont inchangés et le refus est journalisé avec le motif `NON_MEMBRE`

#### Scenario: ACC-03-S4 Rôle d'un compte qui n'est pas membre de l'espace
- **GIVEN** un membre de l'espace E et l'administrateur d'un autre espace F
- **WHEN** cet administrateur demande, par l'adresse de son espace F, de changer le rôle du membre de E
- **THEN** la demande est refusée par une réponse 409 `MEMBRE_INCONNU`
- **AND** le rôle du membre dans E est inchangé et il ne devient pas membre de F

#### Scenario: ACC-03-S5 Saisie invalide d'un non-membre
- **GIVEN** l'espace E et un compte qui n'en est pas membre
- **WHEN** ce compte demande, par l'adresse de l'espace E, de changer le rôle d'un membre de E sans donner de rôle
- **THEN** la réponse est 404, la même que pour un espace inexistant, et non 400
- **AND** les rôles de E sont inchangés et le refus est journalisé avec le motif `NON_MEMBRE`

### Requirement: ACC-04 Cloisonnement par espace
Le système NE DOIT PAS (MUST NOT) restituer une donnée d'un espace à un utilisateur qui n'en est pas membre, que la demande passe par l'API, le serveur MCP ou une requête en base sans contexte d'espace.
Source : SEC-0055 ; exigence COR-08 ; risque R-17. Statut : [EXIGENCE].

#### Scenario: ACC-04-S1 Lecture d'un autre espace
- **GIVEN** un utilisateur membre du seul espace A
- **WHEN** il demande un impact de l'espace B
- **THEN** la demande est refusée
- **AND** aucune donnée de l'espace B ne lui est renvoyée

#### Scenario: ACC-04-S2 Requête en base sans contexte
- **GIVEN** une requête sur les impacts exécutée sans espace courant
- **WHEN** la base l'exécute
- **THEN** aucune ligne n'est renvoyée

#### Scenario: ACC-04-S3 Demande par le serveur MCP
- **GIVEN** un utilisateur membre du seul espace A et un projet de l'espace B
- **WHEN** son assistant appelle un outil du serveur MCP en désignant ce projet
- **THEN** l'outil répond par l'erreur `INTROUVABLE`, la même que pour un projet inexistant, sans aucune donnée de l'espace B
- **AND** le refus est journalisé avec le motif `NON_MEMBRE`, et un membre de l'espace B obtient les données par le même appel

### Requirement: ACC-05 Invitations et révocation
Le système DOIT (MUST) permettre à un administrateur d'espace d'inviter un utilisateur avec un rôle et de révoquer son accès, la révocation s'appliquant dès la requête suivante.
Source : SEC-0055 ; décision du porteur du projet, 2026-12-24 (ACC-05-S6). Statut : [EXIGENCE].

#### Scenario: ACC-05-S1 Invitation acceptée
- **GIVEN** un administrateur de l'espace « Atelier »
- **WHEN** il invite un utilisateur comme lecteur et celui-ci accepte
- **THEN** l'utilisateur voit les données de l'espace en lecture seule

#### Scenario: ACC-05-S2 Révocation
- **GIVEN** un lecteur de l'espace « Atelier »
- **WHEN** l'administrateur révoque son accès
- **THEN** sa requête suivante sur l'espace est refusée
- **AND** il ne figure plus parmi les membres

#### Scenario: ACC-05-S3 Invitation ou révocation par un membre non administrateur
- **GIVEN** un lecteur et un contributeur de l'espace « Atelier »
- **WHEN** l'un d'eux invite une adresse, ou demande le retrait d'un autre membre
- **THEN** la réponse est 403
- **AND** aucune invitation n'est créée et aucun membre n'est retiré

#### Scenario: ACC-05-S4 Invitation ou révocation par un non-membre
- **GIVEN** l'espace E et un compte qui n'en est pas membre, administrateur d'un autre espace F
- **WHEN** ce compte, par l'adresse de l'espace E, invite une adresse valide ou demande le retrait d'un membre de E
- **THEN** la réponse est 404, la même que pour un espace inexistant
- **AND** aucune invitation n'est créée, aucun membre n'est retiré et le refus est journalisé avec le motif `NON_MEMBRE`

#### Scenario: ACC-05-S5 Révocation d'un compte qui n'est pas membre de l'espace
- **GIVEN** un membre de l'espace E et l'administrateur d'un autre espace F
- **WHEN** cet administrateur demande, par l'adresse de son espace F, le retrait du membre de E
- **THEN** la demande est refusée par une réponse 409 `MEMBRE_INCONNU`
- **AND** le membre garde son accès à E

#### Scenario: ACC-05-S6 Saisie invalide d'un non-membre
- **GIVEN** l'espace E et un compte qui n'en est pas membre
- **WHEN** ce compte invite, par l'adresse de l'espace E, une adresse mal formée, puis une adresse valide sans rôle
- **THEN** chaque réponse est 404, la même que pour un espace inexistant, et non 400
- **AND** aucune invitation n'est créée et chaque refus est journalisé avec le motif `NON_MEMBRE`

### Requirement: ACC-06 Journal des refus d'accès
Le système DOIT (MUST) journaliser chaque refus d'accès avec l'utilisateur, la ressource demandée et l'horodatage, sans recopier le contenu de la ressource.
Source : SEC-0055 ; arc42 §8.1. Statut : [EXIGENCE].

#### Scenario: ACC-06-S1 Refus journalisé
- **WHEN** un utilisateur se voit refuser l'accès à une ressource d'un autre espace
- **THEN** une entrée de journal enregistre l'utilisateur, la ressource et l'heure
- **AND** l'entrée ne contient aucune donnée de la ressource

### Requirement: ACC-07 Connexion à l'IHM
L'IHM, portail web comme client desktop, DOIT (MUST) exiger une session pour toute vue autre que « À propos » et obtenir cette session auprès du fournisseur d'identité par le flux code d'autorisation avec PKCE S256, en vérifiant le state du retour ; aucun mot de passe n'est saisi dans Argos.
Source : SEC-0057 ; ADR-0022 point 6 (remplacé par ARCH-0061) ; demande du lot 7 (connecter-ihm-oidc) ; porteur du projet, 2026-12-05. Statut : [EXIGENCE].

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

### Requirement: ACC-08 Conservation et cycle de vie des jetons
L'IHM NE DOIT PAS (MUST NOT) conserver les jetons ailleurs qu'en mémoire ni les placer dans une adresse ou un journal ; elle DOIT (MUST) renouveler le jeton d'accès avant son expiration, passer à l'état « session expirée » si le renouvellement échoue et oublier les jetons à la déconnexion.
Source : SEC-0057 ; demande du lot 7 ; décision du porteur du projet (2026-12-05). Statut : [EXIGENCE].

#### Scenario: ACC-08-S1 Jetons hors du stockage du navigateur
- **GIVEN** une session ouverte dans l'IHM
- **WHEN** on inspecte le stockage local, le stockage de session et les cookies lisibles de l'IHM
- **THEN** aucun jeton n'y figure
- **AND** la seule donnée de connexion écrite dans le stockage de session est la demande en cours du portail web, effacée dès le retour

#### Scenario: ACC-08-S2 Renouvellement avant expiration
- **GIVEN** une session ouverte avec un jeton d'accès valable 600 secondes
- **WHEN** 540 secondes se sont écoulées
- **THEN** l'IHM obtient un nouveau jeton d'accès sans interrompre la personne

#### Scenario: ACC-08-S3 Renouvellement refusé
- **GIVEN** une session ouverte
- **WHEN** le fournisseur refuse le renouvellement
- **THEN** l'IHM affiche l'état « session expirée » et propose de se reconnecter
- **AND** les jetons sont oubliés

#### Scenario: ACC-08-S4 Déconnexion
- **GIVEN** une session ouverte
- **WHEN** la personne se déconnecte
- **THEN** les jetons sont oubliés et la fin de session du fournisseur est ouverte
- **AND** l'écran de connexion remplace la vue affichée, publique ou protégée
- **AND** une vue protégée ouverte ensuite affiche l'écran de connexion

### Requirement: ACC-09 Jeton porteur et refus présentés par l'IHM
L'IHM DOIT (MUST) joindre le jeton d'accès en en-tête `Authorization: Bearer` à chaque appel de /api/v1 hormis l'identité du serveur, relancer la connexion sur une réponse 401 et afficher un refus sur une réponse 403, avec un écran dédié quand le compte n'est pas créé faute d'invitation.
Source : ACC-01, ACC-02 ; SEC-0057 ; demande du lot 7. Statut : [EXIGENCE].

#### Scenario: ACC-09-S1 Appel authentifié
- **GIVEN** une session ouverte
- **WHEN** l'IHM appelle une route de /api/v1 autre que l'identité du serveur
- **THEN** la requête porte l'en-tête `Authorization: Bearer` avec le jeton d'accès
- **AND** le jeton ne figure pas dans l'adresse appelée

#### Scenario: ACC-09-S2 Identité du serveur sans jeton
- **GIVEN** une session ouverte
- **WHEN** l'IHM demande l'identité du serveur
- **THEN** la requête ne porte aucun en-tête `Authorization`

#### Scenario: ACC-09-S3 Réponse 401
- **GIVEN** une session ouverte et une vue protégée affichée
- **WHEN** l'API répond 401 à un appel
- **THEN** les jetons sont oubliés et l'écran de connexion s'affiche avec l'état « session expirée »
- **AND** la vue quittée est retenue comme vue de retour

#### Scenario: ACC-09-S4 Compte non créé
- **GIVEN** une personne authentifiée sans compte Argos ni invitation en attente
- **WHEN** l'API répond 403 avec le code `INSCRIPTION_SUR_INVITATION`
- **THEN** l'IHM affiche un écran indiquant que l'accès est refusé faute d'invitation
- **AND** l'écran ne propose aucune invitation et les vues protégées restent inaccessibles

#### Scenario: ACC-09-S5 Autre réponse 403
- **GIVEN** une session ouverte
- **WHEN** l'API répond 403 pour un rôle insuffisant
- **THEN** l'IHM affiche un message de refus sans fermer la session

#### Scenario: ACC-09-S6 Réponse 401 sur une vue publique
- **GIVEN** une session ouverte et « À propos » affichée
- **WHEN** l'API répond 401 à un appel
- **THEN** les jetons sont oubliés et « À propos » reste affichée
- **AND** l'en-tête affiche et annonce « Session expirée » et propose « Se connecter »

#### Scenario: ACC-09-S7 Réponse 401 sur l'écran du compte non créé
- **GIVEN** l'écran de refus du compte non créé affiché
- **WHEN** l'API répond 401 à un appel
- **THEN** l'écran de connexion le remplace avec l'état « session expirée »
- **AND** aucune vue de retour n'est retenue

### Requirement: ACC-10 Connexion du client desktop
Le client desktop DOIT (MUST) mener l'autorisation dans le navigateur du système avec une redirection vers l'interface de bouclage 127.0.0.1 sur un port éphémère, sans afficher la page du fournisseur dans l'application ; sa politique de sécurité du contenu NE DOIT PAS (MUST NOT) autoriser d'autres connexions que le serveur Argos et le fournisseur d'identité configurés.
Source : ADR-0022 points 4 et 6 (remplacé par ARCH-0061) ; RFC 8252 §7.3 et §8.12 ; SEC-0057. Statut : [EXIGENCE].

#### Scenario: ACC-10-S1 Autorisation dans le navigateur du système
- **GIVEN** le client desktop sans session
- **WHEN** la personne lance la connexion
- **THEN** le navigateur du système s'ouvre sur la page d'autorisation, avec une redirection vers 127.0.0.1 et un port choisi par le système
- **AND** aucune page du fournisseur ne s'affiche dans la fenêtre de l'application

#### Scenario: ACC-10-S2 Retour unique sur l'interface de bouclage
- **GIVEN** une autorisation en cours
- **WHEN** le fournisseur redirige vers l'adresse de bouclage
- **THEN** le retour est transmis à la seule fenêtre principale, qui revient au premier plan
- **AND** l'écoute locale est fermée et la page affichée dans le navigateur ne reprend aucun paramètre reçu

#### Scenario: ACC-10-S3 Adresse d'autorisation non conforme
- **GIVEN** une écoute locale préparée
- **WHEN** l'IHM demande d'ouvrir une adresse hors de l'émetteur configuré, sans PKCE S256 ou avec une autre redirection
- **THEN** la demande est refusée
- **AND** aucun navigateur n'est ouvert

#### Scenario: ACC-10-S4 Politique de sécurité du contenu
- **GIVEN** le client desktop configuré avec un serveur Argos et un fournisseur d'identité
- **WHEN** l'IHM est servie par le protocole interne
- **THEN** la politique n'autorise les connexions que vers ces deux origines
- **AND** les scripts restent limités à l'IHM livrée

### Requirement: ACC-11 Connexion au portail servi selon la configuration de l'instance
Le portail web servi par le serveur Argos DOIT (MUST) mener la connexion auprès de l'émetteur OIDC et du client configurés pour l'instance, avec une adresse de retour égale à l'adresse publique configurée d'Argos ; il NE DOIT PAS (MUST NOT) dépendre d'un émetteur ou d'un port figés lors de la construction de l'image.
Source : AUD-DEP-21, AUD-DEP-25, AUD-QUA-38 ; GEN-0026, SEC-0057 (Acceptés) ; ACC-07 ; porteur, 2026-12-05. Statut : [PROPOSITION].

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

### Requirement: ACC-12 Ressources publiques et en-têtes de sécurité de l'IHM servie
Le serveur DOIT (MUST) servir sans session les seules ressources statiques de l'IHM, refuser sans session toute autre route hors santé et identité du serveur, et poser sur l'IHM servie les en-têtes de sécurité : contenu limité à son origine et à l'émetteur configuré, pas d'affichage en cadre, pas de type de contenu deviné, politique de référent.
Source : AUD-SEC-05, AUD-TST-25 (/docs/project/audits/2026-11-21/findings.md) ; SEC-0057 (Accepté) ; ACC-01 ; ACC-10-S4. Statut : [EXIGENCE].

#### Scenario: ACC-12-S1 Ressources de l'IHM sans session
- **GIVEN** un serveur qui sert l'IHM
- **WHEN** une requête sans session demande la page d'accueil, une ressource de build de l'IHM ou l'avis de licence des polices
- **THEN** la ressource est renvoyée sans refus d'authentification
- **AND** elle ne contient aucune donnée de veille, d'espace ni d'utilisateur

#### Scenario: ACC-12-S2 API toujours protégée
- **GIVEN** un serveur qui sert l'IHM
- **WHEN** une requête sans session demande une route de l'API autre que l'identité du serveur, ou une route technique autre que la santé
- **THEN** la requête est refusée comme non authentifiée
- **AND** aucune donnée n'est renvoyée

#### Scenario: ACC-12-S3 En-têtes de sécurité de l'IHM servie
- **GIVEN** une instance configurée avec un émetteur
- **WHEN** un navigateur charge la page de l'IHM servie
- **THEN** la réponse porte une politique de sécurité du contenu dont les connexions sont limitées à l'origine du portail et à celle de cet émetteur, qui interdit l'affichage en cadre et limite les scripts à l'IHM livrée
- **AND** la réponse interdit de deviner le type de contenu et fixe une politique de référent

#### Scenario: ACC-12-S4 Affichage dans un cadre tiers
- **GIVEN** une page d'un autre site qui insère le portail dans un cadre
- **WHEN** le navigateur charge ce cadre
- **THEN** le navigateur refuse d'afficher le portail dans le cadre

### Requirement: ACC-13 Royaume livré durci
Le royaume Keycloak livré pour l'installation DOIT (MUST) activer la protection contre la force brute, imposer une politique de mot de passe, exiger TLS au moins pour les adresses non locales et ne déclarer pour le client du portail que des adresses de retour, origines et adresses de fin de session exactes, sans joker.
Source : AUD-SEC-29, AUD-DEP-25 ; SEC-0057 (Accepté) ; valeurs : décision du porteur, 2026-11-24. Statut : [EXIGENCE].

#### Scenario: ACC-13-S1 Essais répétés de mot de passe
- **GIVEN** le royaume livré importé et le compte de l'administrateur plateforme
- **WHEN** cinq essais de mot de passe erronés se succèdent
- **THEN** le compte est temporairement bloqué, l'attente commençant à 60 secondes et croissant à chaque nouvelle série d'échecs sans dépasser 15 minutes
- **AND** une connexion avec le bon mot de passe pendant le blocage est refusée

#### Scenario: ACC-13-S2 Mot de passe hors politique
- **GIVEN** le compte de l'administrateur plateforme avec son mot de passe provisoire
- **WHEN** il choisit à la première connexion un mot de passe de moins de 12 caractères, égal à son identifiant ou à son adresse e-mail, ou identique à l'un de ses 3 derniers mots de passe
- **THEN** le mot de passe est refusé avec la règle non respectée
- **AND** le mot de passe provisoire reste à changer

#### Scenario: ACC-13-S3 Connexion en clair depuis une adresse non locale
- **GIVEN** le royaume livré importé, qui exige TLS pour les adresses non locales
- **WHEN** une connexion en http sans TLS parvient au royaume depuis une adresse publique
- **THEN** le royaume refuse la connexion en exigeant HTTPS
- **AND** une connexion en http depuis l'hôte local reste acceptée pour l'installation locale

#### Scenario: ACC-13-S4 Contrôle du fichier du royaume livré
- **GIVEN** le fichier du royaume livré dans le dépôt
- **WHEN** le contrôle automatique du royaume s'exécute
- **THEN** il échoue si la protection contre la force brute est absente ou ses seuils différents de 5 échecs, 60 secondes et 15 minutes, si la politique de mot de passe diffère de celle retenue, si l'exigence de TLS ne vaut pas « adresses externes » ou si une adresse du client du portail contient un joker

### Requirement: ACC-14 Écoute de bouclage fermée sur le seul state attendu
L'écoute de bouclage du client desktop DOIT (MUST) comparer le state de chaque retour reçu à celui de la demande d'autorisation en cours et ne transmettre le retour puis se fermer que s'ils sont égaux ; un retour au state absent ou différent NE DOIT PAS (MUST NOT) fermer l'écoute ni être transmis à l'IHM.
Source : AUD-SEC-23 (/docs/project/audits/2026-11-21/findings.md) ; ACC-10 ; SEC-0057 (Accepté) point 5 ; RFC 8252 §7.3. Statut : [EXIGENCE].

#### Scenario: ACC-14-S1 Retour au state étranger
- **GIVEN** une autorisation en cours avec une écoute de bouclage active
- **WHEN** un processus local envoie à l'adresse de retour une requête dont le state est absent ou différent de celui de la demande
- **THEN** la requête reçoit une réponse d'erreur de requête invalide
- **AND** l'écoute reste ouverte, rien n'est transmis à l'IHM et la connexion en cours peut aboutir

#### Scenario: ACC-14-S2 Retour au state attendu après un retour étranger
- **GIVEN** une écoute de bouclage qui a déjà refusé un retour au state étranger
- **WHEN** le fournisseur redirige vers l'adresse de retour avec le state de la demande
- **THEN** le retour est transmis à la fenêtre principale
- **AND** l'écoute est fermée

### Requirement: ACC-15 Journal des refus borné par auteur
Le système DOIT (MUST) limiter à 30, valeur réglable par `argos.audit.refus.par-minute`, le nombre de refus écrits au journal des refus par auteur (compte, ou sujet OIDC sans compte) sur une fenêtre glissante d'une minute. Au-delà de la limite, le refus DOIT (MUST) toujours être appliqué, sans être écrit, et être compté.
Source : /docs/project/audits/2026-11-21/findings.md, AUD-SEC-03 (action) ; ACC-06 ; décision du porteur du projet, 2026-12-24. Statut : [EXIGENCE].

#### Scenario: ACC-15-S1 Sujet sans invitation qui insiste
- **GIVEN** une limite de 30 refus journalisés par minute et par auteur
- **WHEN** un sujet OIDC sans compte Argos envoie 100 requêtes dans la minute
- **THEN** chaque requête est refusée (403 `INSCRIPTION_SUR_INVITATION`)
- **AND** 30 refus au plus sont écrits pour ce sujet ; les autres sont comptés comme refus non journalisés

#### Scenario: ACC-15-S2 Auteurs indépendants
- **GIVEN** un sujet qui a atteint la limite
- **WHEN** un autre compte reçoit un refus dans la même minute
- **THEN** le refus de cet autre compte est écrit au journal

#### Scenario: ACC-15-S3 Trentième et trente et unième refus
- **GIVEN** une instance au réglage par défaut et un auteur dont 29 refus sont écrits dans la minute
- **WHEN** il reçoit un trentième refus, puis un trente et unième
- **THEN** le trentième est écrit au journal
- **AND** le trente et unième est appliqué sans être écrit, et compté comme refus non journalisé

#### Scenario: ACC-15-S4 Limite réglée par l'exploitant
- **GIVEN** une instance où l'exploitant a posé `argos.audit.refus.par-minute=5`
- **WHEN** un même auteur reçoit 6 refus dans la minute
- **THEN** 5 refus sont écrits au journal et le sixième est compté comme refus non journalisé

### Requirement: ACC-16 Contexte non sécurisé signalé avant la connexion du portail
Le portail web ouvert dans un contexte que le navigateur ne tient pas pour sécurisé (adresse HTTP autre que l'hôte local) NE DOIT PAS (MUST NOT) lancer la connexion ; il DOIT (MUST) afficher un message qui nomme une adresse non sécurisée comme cause et invite à ouvrir le portail en HTTPS, distinct du message d'indisponibilité du fournisseur d'identité.
Source : /docs/project/audits/2026-12-05/README.md (AUD-QUA-38) ; décision du porteur du projet, 2026-12-05 ; ACC-07. Statut : [PROPOSITION].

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

### Requirement: ACC-19 Lecture des invitations réservée en base
La base DOIT (MUST) ne rendre les invitations d'un espace, et par elles le compte de leur auteur, qu'aux administrateurs de cet espace et au destinataire de chaque invitation, même pour une requête qui contourne le service ; un membre lecteur ou contributeur NE DOIT PAS (MUST NOT) les lire.
Source : AUD-DOC-41 (audit du 2026-12-05) ; décisions du porteur du projet, 2026-12-05 (Q-1 ; Q-2) ; SEC-0055 ; ACC-04, ACC-05. Statut : [EXIGENCE].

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

### Requirement: ACC-20 Quitter un espace
Le système DOIT (MUST) permettre à tout membre de quitter un espace, sans l'accord d'un administrateur, avec effet dès sa requête suivante. Il NE DOIT PAS (MUST NOT) laisser un espace sans administrateur, même quand deux demandes se croisent.
Source : porteur, 2026-12-12 ; SEC-0055. Statut : [EXIGENCE].

#### Scenario: ACC-20-S1 Départ d'un lecteur
- **GIVEN** un lecteur de l'espace « Atelier »
- **WHEN** il quitte l'espace
- **THEN** il ne figure plus parmi les membres
- **AND** sa requête suivante sur l'espace reçoit 404

#### Scenario: ACC-20-S2 Dernier administrateur
- **GIVEN** le seul administrateur de l'espace « Atelier »
- **WHEN** il quitte l'espace
- **THEN** la demande est refusée par une réponse 409 avec le code `DERNIER_ADMINISTRATEUR`
- **AND** il reste administrateur

#### Scenario: ACC-20-S3 Départ d'un tiers
- **GIVEN** un contributeur de l'espace « Atelier »
- **WHEN** il supprime en base l'appartenance d'un autre membre
- **THEN** aucune ligne n'est supprimée

#### Scenario: ACC-20-S4 Non-membre
- **WHEN** un compte qui n'est pas membre demande à quitter l'espace
- **THEN** la réponse est 404

#### Scenario: ACC-20-S5 Dernier administrateur rétrogradé ou retiré
- **GIVEN** le seul administrateur de l'espace « Atelier »
- **WHEN** il demande pour lui-même un rôle inférieur, ou son propre retrait
- **THEN** la demande est refusée par une réponse 409 avec le code `DERNIER_ADMINISTRATEUR`
- **AND** il reste administrateur

#### Scenario: ACC-20-S6 Départ croisé avec un changement de rôle
- **GIVEN** un lecteur de l'espace « Atelier » qui demande à le quitter
- **WHEN** il en devient le seul administrateur pendant sa demande
- **THEN** la demande est refusée par une réponse 409 avec le code `DEPART_A_REFAIRE`
- **AND** il reste membre et l'espace garde un administrateur

#### Scenario: ACC-20-S7 Départs simultanés des deux administrateurs
- **GIVEN** un espace qui a deux administrateurs
- **WHEN** leurs deux demandes de départ se croisent
- **THEN** un seul départ est appliqué
- **AND** l'autre demande est refusée par une réponse 409 avec le code `DERNIER_ADMINISTRATEUR`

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

#### Scenario: ACC-21-S4 Nom d'un caractère et nom de 120 caractères
- **GIVEN** un administrateur de l'espace « Atelier »
- **WHEN** il le renomme d'un nom d'un seul caractère, puis d'un nom de 120 caractères
- **THEN** chaque demande est acceptée et chaque membre lit le nom envoyé

#### Scenario: ACC-21-S5 Nom de 121 caractères
- **GIVEN** un administrateur de l'espace « Atelier »
- **WHEN** il le renomme d'un nom de 121 caractères
- **THEN** la demande est refusée par une réponse 400 `DONNEE_INVALIDE`
- **AND** le nom reste « Atelier »

#### Scenario: ACC-21-S6 Non-membre
- **GIVEN** l'espace E et un compte qui n'en est pas membre, administrateur d'un autre espace F
- **WHEN** ce compte renomme l'espace E, d'un nom valide ou non
- **THEN** la réponse est 404
- **AND** le nom de E est inchangé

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
- **WHEN** un lecteur ouvre la page de l'espace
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
- **THEN** la demande est refusée par une réponse 409 avec le code `INVITATION_DEJA_EMISE`
- **AND** après révocation de la première, une nouvelle invitation est admise

#### Scenario: ACC-24-S2 Invitation expirée
- **GIVEN** une invitation expirée pour `bea@example.org`
- **WHEN** l'administrateur invite de nouveau cette adresse
- **THEN** l'invitation est créée

#### Scenario: ACC-24-S3 Personne déjà membre
- **WHEN** l'administrateur invite l'adresse vérifiée d'un membre de l'espace
- **THEN** la demande est refusée par une réponse 409 avec le code `DEJA_MEMBRE`, sans invitation créée

#### Scenario: ACC-24-S4 Nombre maximal
- **GIVEN** un espace qui a 50 invitations en attente et non expirées
- **WHEN** l'administrateur invite une autre adresse
- **THEN** la demande est refusée par une réponse 409 avec le code `INVITATIONS_TROP_NOMBREUSES`

#### Scenario: ACC-24-S5 Demandes simultanées
- **WHEN** plusieurs demandes invitent en même temps la même adresse dans le même espace
- **THEN** une seule invitation est créée

#### Scenario: ACC-24-S6 Cinquantième invitation
- **GIVEN** un espace qui a 49 invitations en attente et non expirées, une invitation expirée et une invitation révoquée
- **WHEN** l'administrateur invite une autre adresse
- **THEN** l'invitation est créée et l'espace a 50 invitations en attente

#### Scenario: ACC-24-S7 Non-membre
- **GIVEN** l'espace E et un compte qui n'en est pas membre, administrateur d'un autre espace F
- **WHEN** ce compte invite, par l'adresse de l'espace E, l'adresse d'un membre de E ou une adresse déjà invitée
- **THEN** la réponse est 404, sans le code `DEJA_MEMBRE` ni `INVITATION_DEJA_EMISE`
- **AND** aucune invitation n'est créée

### Requirement: ACC-25 Invitations reçues par pages
Le système DOIT (MUST) rendre les invitations reçues par pages `{items, page, size, total}`, de la plus ancienne à la plus récente, et l'IHM DOIT (MUST) donner accès à chaque page et afficher leur nombre total dans le menu.
Source : porteur, 2026-12-13 ; ARCH-0059. Statut : [EXIGENCE].

#### Scenario: ACC-25-S1 Page demandée
- **GIVEN** une personne qui a reçu deux invitations
- **WHEN** elle lit la seconde page de ses invitations reçues, avec une taille de page d'une invitation
- **THEN** la réponse porte la seule invitation la plus récente et un total de deux

#### Scenario: ACC-25-S2 Navigation
- **GIVEN** 60 invitations reçues
- **WHEN** la personne ouvre « Espaces »
- **THEN** le menu affiche 60 et la page suivante est accessible

#### Scenario: ACC-25-S3 Page devenue vide
- **GIVEN** la seule invitation de la dernière page
- **WHEN** la personne l'accepte
- **THEN** la page précédente s'affiche

### Requirement: ACC-26 Cache des fichiers de l'IHM servie
Le serveur DOIT (MUST) faire revalider la page de l'IHM et ses fichiers sans empreinte à chaque ouverture, et laisser garder un an, sans revalidation, les fichiers nommés d'après leur contenu. Il NE DOIT PAS (MUST NOT) laisser garder ainsi l'absence d'un fichier.
Source : décision du porteur, 2026-12-16 ; ACC-12. Statut : [EXIGENCE].

#### Scenario: ACC-26-S1 Page revalidée
- **GIVEN** un serveur qui sert l'IHM
- **WHEN** un navigateur demande la page, par `/` ou `/index.html`, y compris par une requête conditionnelle
- **THEN** la réponse porte `Cache-Control: no-cache`
- **AND** une page inchangée est confirmée sans être renvoyée

#### Scenario: ACC-26-S2 Fichier de build gardé un an
- **GIVEN** un serveur qui sert l'IHM
- **WHEN** un navigateur demande un fichier de `/assets/` qui existe
- **THEN** la réponse porte `Cache-Control: public, max-age=31536000, immutable`

#### Scenario: ACC-26-S3 Fichier disparu
- **GIVEN** un serveur mis à jour, qui n'a plus un fichier de l'ancienne version
- **WHEN** un navigateur le demande
- **THEN** la réponse est 404
- **AND** elle ne porte pas la conservation d'un an

#### Scenario: ACC-26-S4 Fichier sans empreinte revalidé
- **GIVEN** un serveur qui sert l'IHM
- **WHEN** un navigateur demande `theme-initial.js` ou `licences-polices.txt`, dont le nom ne change pas avec le contenu
- **THEN** la réponse porte `Cache-Control: no-cache`

### Requirement: ACC-27 Un compte par sujet OIDC
Le système NE DOIT PAS (MUST NOT) créer un second compte pour un sujet OIDC qui en a déjà un : une personne authentifiée n'a qu'un compte, retrouvé à chacune de ses connexions.
Source : décision du porteur du projet, 2026-12-19 ; `compte.sujet_oidc` unique (`V2__comptes_et_acces.sql`). Statut : [EXIGENCE].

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

### Requirement: ACC-28 Acceptation réservée au destinataire d'une invitation en attente
Le système DOIT (MUST) n'admettre l'acceptation d'une invitation que par le titulaire de l'adresse vérifiée à laquelle elle est adressée, tant qu'elle est en attente et non expirée. Une invitation acceptée, révoquée ou expirée NE DOIT PAS (MUST NOT) donner d'appartenance.
Source : ACC-05 ; fiche `comptes-acces`, DF-ACC-5 et DF-ACC-6 ; revue du 2026-12-24. Statut : [EXIGENCE].

#### Scenario: ACC-28-S1 Invitation révoquée
- **GIVEN** une invitation de l'espace « Atelier » adressée à l'adresse vérifiée d'une personne, puis révoquée par l'administrateur
- **WHEN** cette personne accepte l'invitation
- **THEN** la demande est refusée par une réponse 409 `INVITATION_INACTIVE`
- **AND** la personne n'est pas membre de « Atelier » et sa lecture de l'espace reçoit 404

#### Scenario: ACC-28-S2 Invitation déjà acceptée
- **GIVEN** une personne devenue lectrice de « Atelier » en acceptant son invitation
- **WHEN** elle accepte de nouveau la même invitation
- **THEN** la demande est refusée par une réponse 409 `INVITATION_INACTIVE`
- **AND** elle reste lectrice et l'invitation reste acceptée

#### Scenario: ACC-28-S3 Invitation adressée à une autre personne
- **GIVEN** un lecteur de « Atelier » et une invitation de « Atelier » adressée, avec le rôle administrateur, à l'adresse d'une autre personne
- **WHEN** le lecteur accepte cette invitation
- **THEN** la réponse est 404, la même que pour un identifiant d'invitation inconnu
- **AND** il reste lecteur, l'invitation reste en attente et aucun refus d'accès n'est journalisé

#### Scenario: ACC-28-S4 Appelant d'un autre espace
- **GIVEN** une invitation en attente de l'espace E et l'administrateur d'un autre espace F, qui n'en est pas le destinataire
- **WHEN** cet administrateur accepte l'invitation
- **THEN** la réponse est 404
- **AND** il n'est pas membre de E et l'invitation reste en attente

#### Scenario: ACC-28-S5 Adresse non vérifiée
- **GIVEN** une invitation en attente adressée à une adresse que le fournisseur d'identité ne déclare pas vérifiée pour la personne connectée
- **WHEN** cette personne accepte l'invitation
- **THEN** la réponse est 404
- **AND** aucune appartenance n'est créée

#### Scenario: ACC-28-S6 Personne déjà membre
- **GIVEN** un lecteur de « Atelier » et une invitation en attente de « Atelier », au rôle contributeur, adressée à son adresse vérifiée
- **WHEN** il accepte l'invitation
- **THEN** la demande est refusée par une réponse 409 `DEJA_MEMBRE`
- **AND** il reste lecteur et l'invitation reste en attente

#### Scenario: ACC-28-S7 Acceptations simultanées
- **GIVEN** une invitation en attente adressée à l'adresse vérifiée d'une personne
- **WHEN** deux demandes d'acceptation de cette invitation se croisent
- **THEN** une seule appartenance est créée
- **AND** l'autre demande est refusée par une réponse 409 `INVITATION_INACTIVE`

### Requirement: ACC-29 Durée de validité d'une invitation
Une invitation DOIT (MUST) expirer 14 jours après son émission, durée réglable par `argos.invitations.validite-jours`. À l'instant de son expiration et au-delà, elle NE DOIT PAS (MUST NOT) être acceptée ni paraître parmi les invitations reçues.
Source : décision du porteur du projet, 2026-12-24 (durée validée à sa valeur) ; fiche `comptes-acces` (« Entrées, sorties et validations », DF-ACC-4). Statut : [EXIGENCE].

#### Scenario: ACC-29-S1 Échéance d'une invitation émise
- **GIVEN** une instance au réglage par défaut et un administrateur de « Atelier »
- **WHEN** il invite une adresse
- **THEN** l'invitation rendue porte une date d'expiration postérieure de 14 jours à sa date de création

#### Scenario: ACC-29-S2 Acceptation à l'instant de l'expiration
- **GIVEN** une invitation en attente dont la date d'expiration est l'instant courant
- **WHEN** son destinataire l'accepte
- **THEN** la demande est refusée par une réponse 409 `INVITATION_EXPIREE`
- **AND** il n'est pas membre de l'espace et l'invitation ne paraît pas parmi ses invitations reçues

#### Scenario: ACC-29-S3 Acceptation une seconde avant l'expiration
- **GIVEN** une invitation en attente, au rôle lecteur, dont la date d'expiration suit d'une seconde l'instant courant
- **WHEN** son destinataire l'accepte
- **THEN** la demande est acceptée et il devient lecteur de l'espace

#### Scenario: ACC-29-S4 Durée réglée par l'exploitant
- **GIVEN** une instance où l'exploitant a posé `argos.invitations.validite-jours=7`
- **WHEN** un administrateur invite une adresse
- **THEN** l'invitation rendue porte une date d'expiration postérieure de 7 jours à sa date de création

### Requirement: ACC-30 Révocation d'une invitation
Le système DOIT (MUST) permettre au seul administrateur d'un espace de révoquer une invitation en attente de cet espace, expirée ou non. Il NE DOIT PAS (MUST NOT) révoquer une invitation acceptée, déjà révoquée ou émise par un autre espace.
Source : ACC-05 ; ACC-24-S1 ; fiche `comptes-acces`, DF-ACC-6 ; revue du 2026-12-24 ; décision du porteur du projet, 2026-12-24 (ACC-30-S6). Statut : [EXIGENCE].

#### Scenario: ACC-30-S1 Invitation en attente révoquée
- **GIVEN** un administrateur de « Atelier » et une invitation en attente de cet espace
- **WHEN** il révoque l'invitation
- **THEN** la réponse est 204 et l'invitation figure révoquée dans la liste de l'espace
- **AND** elle ne paraît plus parmi les invitations reçues de son destinataire

#### Scenario: ACC-30-S2 Invitation expirée révoquée
- **GIVEN** une invitation en attente de « Atelier » dont la date d'expiration est passée
- **WHEN** l'administrateur la révoque
- **THEN** la réponse est 204 et l'invitation figure révoquée dans la liste de l'espace

#### Scenario: ACC-30-S3 Invitation déjà close
- **GIVEN** une invitation de « Atelier » déjà acceptée, ou déjà révoquée
- **WHEN** l'administrateur la révoque
- **THEN** la demande est refusée par une réponse 409 `INVITATION_INACTIVE`
- **AND** l'état de l'invitation est inchangé, et le membre qui l'avait acceptée reste membre

#### Scenario: ACC-30-S4 Lecteur ou contributeur
- **GIVEN** un contributeur de « Atelier » et une invitation en attente de cet espace
- **WHEN** il révoque l'invitation
- **THEN** la réponse est 403
- **AND** l'invitation reste en attente

#### Scenario: ACC-30-S5 Non-membre
- **GIVEN** une invitation en attente de l'espace E et un compte qui n'est pas membre de E
- **WHEN** ce compte révoque l'invitation par l'adresse de l'espace E
- **THEN** la réponse est 404
- **AND** l'invitation reste en attente

#### Scenario: ACC-30-S6 Invitation d'un autre espace
- **GIVEN** une invitation en attente de l'espace E et l'administrateur d'un autre espace F
- **WHEN** il révoque cette invitation par l'adresse de son espace F
- **THEN** la demande est refusée par une réponse 409 `INVITATION_INACTIVE`
- **AND** l'invitation de E reste en attente
