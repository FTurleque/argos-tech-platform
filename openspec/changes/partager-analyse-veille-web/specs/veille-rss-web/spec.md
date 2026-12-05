# Delta de spécification : veille-rss-web

## ADDED Requirements

### Requirement: WEB-09 Capacité d'analyse partagée entre les comptes
Le système DOIT (MUST) admettre au plus une demande d'ajout de source ou de collecte à la demande en attente ou en cours par compte, et refuser sans attente toute autre demande de ce compte. La récupération réseau d'un contenu NE DOIT PAS (MUST NOT) occuper la capacité d'analyse : seule l'analyse du contenu reçu l'occupe.
Source : AUD-SEC-41 (/docs/audit/2026-12-05/README.md) ; risque R-19 ; décision du porteur du projet, 2026-12-05. Statut : [PROPOSITION] ; règle : [DÉCISION].

#### Scenario: WEB-09-S1 Compte aux sources lentes
- **GIVEN** une source personnelle du compte A dont le serveur distille son contenu jusqu'à l'échéance de la récupération (10 s), et une collecte à la demande de cette source en cours
- **WHEN** le compte B ajoute pendant cette récupération l'adresse d'un flux valide servi sans délai
- **THEN** la source de B est créée et sa première collecte intégrée, sans attendre la fin de la récupération de A
- **AND** B ne reçoit pas le refus `ANALYSES_OCCUPEES`

#### Scenario: WEB-09-S2 Seconde demande simultanée du même compte
- **GIVEN** une collecte à la demande du compte A en cours, ou en attente de la capacité d'analyse
- **WHEN** le compte A demande l'ajout d'une source ou la collecte d'une autre de ses sources
- **THEN** la demande est refusée aussitôt par un 409 de code `ANALYSE_EN_COURS`, sans en-tête `Retry-After`, sans requête vers l'adresse
- **AND** aucune source n'est créée ni modifiée, et la première demande se poursuit

#### Scenario: WEB-09-S3 Demande admise après la fin de la précédente
- **GIVEN** une demande du compte A terminée, en succès ou en échec
- **WHEN** le compte A fait une nouvelle demande dans sa limite de débit
- **THEN** la demande est admise

#### Scenario: WEB-09-S4 Passage planifié pendant une récupération lente
- **GIVEN** une collecte à la demande du compte A en cours de récupération auprès d'un serveur lent, et des sources échues servies sans délai
- **WHEN** le passage planifié de la veille web s'exécute
- **THEN** ces sources sont collectées sans être remises faute de capacité d'analyse
- **AND** aucune n'est collectée deux fois en même temps qu'une collecte à la demande de la même source

### Requirement: WEB-10 Contenu transmis trop volumineux
Le système DOIT (MUST) refuser avec le motif `CONTENU_TROP_VOLUMINEUX` un contenu dont le corps transmis, compressé ou non, ou la forme décompressée dépasse la taille maximale d'une récupération ; il NE DOIT PAS (MUST NOT) le signaler comme une erreur réseau.
Source : AUD-QUA-41 (/docs/audit/2026-12-05/README.md) ; WEB-03 ; /docs/audit/2026-12-05/sprints.md « Sprint 3 ». Statut : [PROPOSITION].

#### Scenario: WEB-10-S1 Contenu gzip peu compressible au-delà de la borne
- **GIVEN** une source dont le serveur répond par un contenu gzip de données peu compressibles dont la forme compressée dépasse 8 Mio (`argos.veille-web.taille-max-octets=8388608`)
- **WHEN** la source est collectée
- **THEN** la récupération est refusée avec le motif `CONTENU_TROP_VOLUMINEUX`
- **AND** la source passe `EN_ERREUR` avec ce motif, et non `ERREUR_RESEAU`

#### Scenario: WEB-10-S2 Ajout d'une adresse au contenu compressé trop volumineux
- **WHEN** un utilisateur ajoute l'adresse d'un tel contenu
- **THEN** l'ajout est refusé avec le code `CONTENU_TROP_VOLUMINEUX`
- **AND** aucune source n'est créée

#### Scenario: WEB-10-S3 Interruption réseau sous la borne
- **GIVEN** une source dont le serveur coupe la connexion au milieu d'un contenu de moins de 8 Mio, avant l'échéance
- **WHEN** la source est collectée
- **THEN** la récupération est refusée avec le motif `ERREUR_RESEAU`
