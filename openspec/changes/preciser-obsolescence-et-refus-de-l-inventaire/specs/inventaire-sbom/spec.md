## MODIFIED Requirements

### Requirement: INV-03 Âge de l'inventaire visible
Le système DOIT (MUST) afficher pour chaque projet l'âge de la SBOM à l'origine de son inventaire, signaler une SBOM obsolète et signaler un projet suivi sans SBOM. Une SBOM est obsolète quand sa date de génération est absente ou remonte à strictement plus de 30 jours ; à 30 jours exacts, elle ne l'est pas.
Source : BE-0058 (décision 3) ; baseline v2.3 §6 critère 2 ; décision du 2026-11-16 (Q-3) ; décision du porteur du projet, 2026-12-24 ; COR-06 (même règle). Statut : [EXIGENCE].

#### Scenario: INV-03-S1 Projet avec SBOM
- **GIVEN** un projet dont l'inventaire provient d'une SBOM produite à une date connue
- **WHEN** un utilisateur autorisé consulte le projet
- **THEN** l'âge de cette SBOM est affiché

#### Scenario: INV-03-S2 Projet sans SBOM
- **GIVEN** un projet suivi pour lequel aucune SBOM n'a été importée
- **WHEN** un utilisateur autorisé consulte le projet
- **THEN** l'absence de SBOM est signalée

#### Scenario: INV-03-S3 SBOM obsolète
- **GIVEN** un projet dont l'inventaire provient d'une SBOM générée il y a 31 jours
- **WHEN** un utilisateur autorisé consulte le projet
- **THEN** l'âge de la SBOM est affiché et la SBOM est signalée obsolète

#### Scenario: INV-03-S4 SBOM de 30 jours exacts
- **GIVEN** un projet dont l'inventaire provient d'une SBOM générée 30 jours exactement avant la consultation, avec le seuil par défaut (`argos.inventory.sbom-max-age=P30D`)
- **WHEN** un utilisateur autorisé consulte le projet
- **THEN** un âge de 30 jours est affiché et la SBOM n'est pas signalée obsolète

#### Scenario: INV-03-S5 SBOM de 30 jours et une seconde
- **GIVEN** un projet dont l'inventaire provient d'une SBOM générée 30 jours et une seconde avant la consultation, avec le seuil par défaut (`argos.inventory.sbom-max-age=P30D`)
- **WHEN** un utilisateur autorisé consulte le projet
- **THEN** un âge de 30 jours est affiché et la SBOM est signalée obsolète

#### Scenario: INV-03-S6 SBOM sans date de génération
- **GIVEN** un projet dont l'inventaire provient d'une SBOM importée la veille de la consultation, qui ne déclare aucune date de génération (`metadata.timestamp` absent)
- **WHEN** un utilisateur autorisé consulte le projet
- **THEN** la SBOM est signalée obsolète
- **AND** aucun âge n'est affiché
### Requirement: INV-05 Rejet d'une SBOM non conforme
Le système DOIT (MUST) refuser l'import d'une SBOM qui n'est pas un document CycloneDX exploitable et rendre l'échec visible avec son motif.
Source : arc42 §8.3 (validation des entrées externes) ; arc42 §11.2 (pas de suppression silencieuse d'erreur). Statut : [EXIGENCE].

#### Scenario: INV-05-S1 Fichier non conforme
- **GIVEN** un projet suivi et un fichier SBOM qui n'est pas un document CycloneDX valide
- **WHEN** le système tente de l'importer
- **THEN** l'import est refusé et son motif est enregistré et consultable
- **AND** aucun composant issu de ce fichier n'est ajouté à l'inventaire

#### Scenario: INV-05-S2 Version de schéma non acceptée
- **GIVEN** un projet doté d'un inventaire et un document JSON dont `bomFormat` vaut `CycloneDX` et `specVersion` vaut `1.4`
- **WHEN** le système tente de l'importer
- **THEN** l'import est refusé et son motif, consultable parmi les imports refusés du projet, cite la version `1.4` et les versions acceptées 1.5 et 1.6
- **AND** l'inventaire en place est conservé

### Requirement: INV-06 Consultation de l'inventaire par projet
Le système DOIT (MUST) proposer le choix du projet parmi ceux des espaces de l'utilisateur, fournir la synthèse de l'inventaire de référence sans la liste des composants et lister les composants inventoriés du projet par pages de 1 à 200, 50 par défaut, une taille hors bornes étant ramenée à la borne la plus proche, dans un ordre stable par nom puis version.
Source : décisions du porteur du projet, 2026-11-19 (F1, F5, G5) et 2026-12-24 (bornes) ; SEC-0055 ; arc42 §8.10. Statut : [EXIGENCE].

#### Scenario: INV-06-S1 Projets visibles limités aux espaces de l'utilisateur
- **GIVEN** un utilisateur membre de l'espace A, des projets dans l'espace A et un projet dans l'espace B dont il n'est pas membre
- **WHEN** l'utilisateur ouvre la vue d'inventaire
- **THEN** la liste de choix propose chaque projet de l'espace A avec le nom de son espace, triés par nom
- **AND** le projet de l'espace B n'y figure pas

#### Scenario: INV-06-S2 Composants inventoriés par pages
- **GIVEN** un projet visible de l'utilisateur dont l'inventaire de référence compte 25 composants
- **WHEN** l'utilisateur consulte la seconde page de 20 composants
- **THEN** les 5 derniers composants sont listés par nom puis version, chacun avec sa version, son PURL et son caractère direct ou transitif
- **AND** le nombre total de 25 composants et la position « page 2 sur 2 » sont affichés

#### Scenario: INV-06-S3 Projet inconnu ou d'un autre espace
- **GIVEN** un utilisateur membre de l'espace A seulement
- **WHEN** il demande les composants d'un projet inconnu ou d'un projet de l'espace B
- **THEN** la réponse est identique à celle d'un projet inexistant et ne révèle aucun composant
- **AND** le refus portant sur le projet de l'espace B est journalisé

#### Scenario: INV-06-S4 Synthèse de l'inventaire sans la liste des composants
- **GIVEN** un projet visible de l'utilisateur dont l'inventaire de référence compte 25 composants et 3 composants écartés faute de PURL
- **WHEN** l'utilisateur ouvre la vue d'inventaire de ce projet
- **THEN** la synthèse affiche l'origine, la date de la source, le nombre de 25 composants inventoriés et les composants écartés
- **AND** seule la page de composants affichée est transférée, jamais la liste complète des composants

#### Scenario: INV-06-S5 Taille de page à la borne haute
- **GIVEN** un projet visible de l'utilisateur dont l'inventaire de référence compte 201 composants
- **WHEN** l'utilisateur demande la première page des composants avec une taille de 200
- **THEN** la page porte la taille 200 et liste 200 composants

#### Scenario: INV-06-S6 Taille de page au-delà de la borne haute
- **GIVEN** un projet visible de l'utilisateur dont l'inventaire de référence compte 201 composants
- **WHEN** l'utilisateur demande la première page des composants avec une taille de 201
- **THEN** la demande est acceptée, la taille est ramenée à 200 et la page liste 200 composants
- **AND** le nombre total de 201 composants est restitué

#### Scenario: INV-06-S7 Taille de page sous la borne basse
- **GIVEN** un projet visible de l'utilisateur dont l'inventaire de référence compte 201 composants
- **WHEN** l'utilisateur demande la première page des composants avec une taille de 0
- **THEN** la demande est acceptée, la taille est ramenée à 1 et la page liste un seul composant

#### Scenario: INV-06-S8 Taille de page non précisée
- **GIVEN** un projet visible de l'utilisateur dont l'inventaire de référence compte 201 composants
- **WHEN** l'utilisateur demande la première page des composants sans préciser de taille
- **THEN** la page porte la taille 50 et liste 50 composants

### Requirement: INV-12 Administration des projets et de leurs dépôts
Le système DOIT (MUST) permettre à l'administrateur d'un espace, par l'API et l'IHM, de créer un projet dans cet espace, de lui rattacher un dépôt GitHub ou GitLab et de détacher un dépôt ; il NE DOIT PAS (MUST NOT) l'autoriser à un autre rôle ni hors de l'espace de l'appelant.
Source : AUD-QUA-01 ; INV-10 ; SEC-0055 (Accepté) ; décision du porteur du projet, 2026-11-26. Statut : [EXIGENCE].

#### Scenario: INV-12-S1 Création d'un projet avec son premier dépôt
- **GIVEN** un administrateur de l'espace E
- **WHEN** il crée le projet « portail » dans E en indiquant le dépôt GitHub `org/portail`, branche `main`
- **THEN** la réponse est 201 avec l'identifiant du projet
- **AND** le projet apparaît dans la liste des projets de l'appelant et la synthèse de son inventaire liste `org/portail` comme dépôt principal, sans import

#### Scenario: INV-12-S2 Rattachement d'un second dépôt
- **GIVEN** un projet de l'espace E qui a déjà un dépôt principal
- **WHEN** l'administrateur de E lui rattache le dépôt GitLab `groupe/api`
- **THEN** la réponse est 201 et la synthèse liste deux dépôts, `groupe/api` non principal

#### Scenario: INV-12-S3 Détachement d'un dépôt
- **GIVEN** un projet à deux dépôts importés
- **WHEN** l'administrateur détache le second dépôt
- **THEN** la réponse est 204, la synthèse ne liste plus ce dépôt et l'inventaire du projet ne contient plus les composants de ce seul dépôt

#### Scenario: INV-12-S4 Rôle insuffisant
- **GIVEN** un contributeur de l'espace E
- **WHEN** il tente de créer un projet dans E ou d'y rattacher un dépôt
- **THEN** la réponse est 403 et le refus est journalisé (motif `ROLE_INSUFFISANT`)
- **AND** aucun projet ni dépôt n'est enregistré

#### Scenario: INV-12-S5 Espace étranger
- **GIVEN** un utilisateur qui n'est pas membre de l'espace F
- **WHEN** il tente de créer un projet dans F ou de rattacher un dépôt à un projet de F
- **THEN** la réponse est 404 et le refus est journalisé (motif `NON_MEMBRE`)

#### Scenario: INV-12-S6 Saisie invalide
- **GIVEN** un administrateur de l'espace E
- **WHEN** il crée un projet sans nom, ou rattache un dépôt d'une forge autre que GitHub ou GitLab, ou sans identifiant de dépôt
- **THEN** la réponse est 400 `DONNEE_INVALIDE` avec l'attribut en cause et rien n'est enregistré

#### Scenario: INV-12-S7 Détachement d'un dépôt inconnu
- **GIVEN** un administrateur de l'espace E et un projet de E dont le seul dépôt est importé
- **WHEN** il demande le détachement par un identifiant qu'aucun dépôt de ce projet ne porte
- **THEN** la réponse est 404
- **AND** le dépôt du projet reste rattaché et l'inventaire du projet est inchangé

### Requirement: INV-13 Import manuel par l'API et l'IHM
Le système DOIT (MUST) permettre à un contributeur ou à un administrateur de l'espace d'un projet d'importer une SBOM CycloneDX JSON, d'importer des manifestes de dépendances et de relancer l'import depuis les dépôts du projet, par l'API et l'IHM, avec les mêmes règles que l'import planifié (INV-01, INV-04, INV-05, INV-08, INV-09).
Source : AUD-QUA-01 ; INV-08 ; décisions du porteur du projet, 2026-11-26 et 2026-12-24 (manifestes refusés sur un inventaire issu d'une SBOM). Statut : [EXIGENCE].

#### Scenario: INV-13-S1 Import d'une SBOM conforme
- **GIVEN** un projet de l'espace E et un contributeur de E
- **WHEN** il envoie une SBOM CycloneDX 1.6 JSON de trois composants dotés d'un PURL
- **THEN** la réponse est 200 avec le statut `IMPORTED`, l'origine `SBOM` et trois composants
- **AND** la page des composants du projet liste les trois composants et les avis connus sont recorrélés pour le projet

#### Scenario: INV-13-S2 SBOM non conforme
- **GIVEN** un projet doté d'un inventaire
- **WHEN** un contributeur envoie un document qui n'est pas une SBOM CycloneDX exploitable
- **THEN** la réponse est 200 avec le statut `REJECTED` et le motif
- **AND** l'inventaire en place est conservé et l'échec apparaît dans les imports refusés du projet

#### Scenario: INV-13-S3 Document trop volumineux
- **GIVEN** la taille maximale configurée des documents importés
- **WHEN** un contributeur envoie une SBOM plus grande que cette taille
- **THEN** l'import est refusé avec le statut `REJECTED` et l'inventaire en place est conservé

#### Scenario: INV-13-S4 Import de manifestes
- **GIVEN** un projet sans SBOM
- **WHEN** un contributeur envoie un `package.json` lisible
- **THEN** la réponse est 200 avec le statut `IMPORTED` et l'origine `MANIFEST`

#### Scenario: INV-13-S5 Relance depuis les dépôts
- **GIVEN** un projet rattaché à un dépôt dont la forge publie une SBOM
- **WHEN** un contributeur relance l'import du projet
- **THEN** la réponse donne l'issue de chaque dépôt et l'inventaire du dépôt importé est remplacé
- **AND** un projet sans dépôt reçoit 409 sans modification

#### Scenario: INV-13-S6 Lecteur
- **GIVEN** un lecteur de l'espace du projet
- **WHEN** il tente un import ou une relance
- **THEN** la réponse est 403 et le refus est journalisé

#### Scenario: INV-13-S7 Appelant d'un autre espace
- **GIVEN** un projet de l'espace E doté d'un inventaire et un utilisateur qui n'est pas membre de E
- **WHEN** il envoie une SBOM, envoie des manifestes ou relance l'import de ce projet
- **THEN** la réponse est 404 et le refus est journalisé (motif `NON_MEMBRE`)
- **AND** l'inventaire en place est conservé et aucun échec d'import n'est enregistré pour le projet

#### Scenario: INV-13-S8 Projet inconnu
- **GIVEN** un utilisateur authentifié
- **WHEN** il envoie une SBOM, envoie des manifestes ou relance l'import pour un identifiant qu'aucun projet ne porte
- **THEN** la réponse est 404
- **AND** aucun refus n'est journalisé

#### Scenario: INV-13-S9 Document à la taille maximale
- **GIVEN** la taille maximale par défaut des documents importés (`argos.inventory.max-document-bytes=20971520`)
- **WHEN** un contributeur envoie une SBOM CycloneDX conforme de 20 971 520 octets exactement
- **THEN** la réponse est 200 avec le statut `IMPORTED`

#### Scenario: INV-13-S10 Document d'un octet au-delà de la taille maximale
- **GIVEN** un projet doté d'un inventaire et la taille maximale par défaut des documents importés (`argos.inventory.max-document-bytes=20971520`)
- **WHEN** un contributeur envoie une SBOM de 20 971 521 octets
- **THEN** la réponse est 200 avec le statut `REJECTED` et un motif qui cite la taille du document
- **AND** l'inventaire en place est conservé et l'échec apparaît dans les imports refusés du projet

#### Scenario: INV-13-S11 Manifestes refusés sur un inventaire issu d'une SBOM
- **GIVEN** un projet dont l'inventaire du dépôt principal provient d'une SBOM ([DÉCISION] du porteur du projet, 2026-12-24)
- **WHEN** un contributeur envoie un `package.json` lisible
- **THEN** la réponse est 200 avec le statut `REJECTED` et un motif qui dit que l'inventaire provient d'une SBOM
- **AND** l'inventaire issu de la SBOM reste en place, avec l'origine `SBOM`, et l'échec apparaît dans les imports refusés du projet

#### Scenario: INV-13-S12 Corps HTTP au-delà de la limite du serveur
- **GIVEN** un projet doté d'un inventaire et la limite configurée du corps d'une requête HTTP (`quarkus.http.limits.max-body-size`)
- **WHEN** un contributeur envoie une SBOM dont le corps dépasse cette limite
- **THEN** la réponse est 413
- **AND** l'inventaire en place est conservé et aucun échec d'import n'est enregistré pour le projet

### Requirement: INV-17 Plafond de composants et de profondeur des documents importés
Le système DOIT (MUST) refuser, pour tout import manuel ou depuis une forge, un document dont le nombre de composants ou la profondeur d'imbrication dépasse le plafond configuré ; l'import est `REJECTED` avec son motif et l'inventaire en place est conservé.
Source : AUD-SEC-35 (/docs/project/audits/2026-11-28/findings.md) ; INV-05 ; INV-11 ; porteur du projet, 2026-11-29, Q-2 et Q-3. Statut : [EXIGENCE].

#### Scenario: INV-17-S1 SBOM au-delà du plafond de composants
- **GIVEN** un projet doté d'un inventaire et un plafond de 10 000 composants
- **WHEN** un contributeur importe une SBOM qui déclare 10 001 composants
- **THEN** la réponse est 200 avec le statut `REJECTED` et un motif qui cite le plafond
- **AND** l'inventaire en place est conservé, aucun composant n'est écrit et aucune recorrélation n'est lancée

#### Scenario: INV-17-S2 Manifestes au-delà du plafond
- **GIVEN** un projet sans SBOM et un plafond de 10 000 composants
- **WHEN** un contributeur importe des manifestes dont l'ensemble déclare plus de 10 000 dépendances
- **THEN** le statut est `REJECTED` avec son motif et l'inventaire en place est conservé

#### Scenario: INV-17-S3 Imbrication excessive
- **GIVEN** une profondeur d'imbrication maximale de 64
- **WHEN** un contributeur importe un document JSON imbriqué sur 65 niveaux
- **THEN** le statut est `REJECTED` avec son motif, sans que le document entier soit analysé

#### Scenario: INV-17-S4 Import planifié d'un dépôt au-delà du plafond
- **GIVEN** un projet à deux dépôts, dont l'un publie une SBOM de plus de 10 000 composants
- **WHEN** le passage quotidien importe ce projet
- **THEN** l'issue de ce dépôt est `REJECTED` avec son motif et son inventaire est conservé
- **AND** l'autre dépôt est importé et les projets suivants du passage sont traités

#### Scenario: INV-17-S5 Document au plafond
- **GIVEN** un plafond de 10 000 composants
- **WHEN** un contributeur importe une SBOM qui déclare exactement 10 000 composants
- **THEN** le statut est `IMPORTED`

#### Scenario: INV-17-S6 Imbrication au plafond
- **GIVEN** une profondeur d'imbrication maximale de 64
- **WHEN** un contributeur importe une SBOM CycloneDX conforme dont le JSON est imbriqué sur 64 niveaux exactement, objet racine compris
- **THEN** le statut est `IMPORTED`
