# Delta de spécification : correlation-impact

## ADDED Requirements

### Requirement: COR-17 Longueur du motif et du commentaire d'une transition
Le système DOIT (MUST) refuser sans effet, par une réponse 400 `DONNEE_INVALIDE` qui nomme le champ, une demande de transition dont le motif ou le commentaire dépasse 1 000 caractères, espaces de début et de fin non comptés ; à 1 000 caractères, le texte est accepté.
Source : conception du changement archivé `2026-11-20-automatiser-chaine-veille` (« Sécurité et isolation ») ; revue du 2026-12-24. Statut : [PROPOSITION].

#### Scenario: COR-17-S1 Motif et commentaire de 1 000 caractères
- **GIVEN** un impact `ouvert` d'un projet de l'espace A et un membre `CONTRIBUTEUR` de l'espace A
- **WHEN** ce membre demande la transition vers `écarté` avec un motif de 1 000 caractères et un commentaire de 1 000 caractères
- **THEN** la demande est acceptée et l'impact est `écarté`
- **AND** la transition est historisée avec le motif et le commentaire entiers

#### Scenario: COR-17-S2 Motif de 1 001 caractères
- **GIVEN** un impact `ouvert` et un membre `CONTRIBUTEUR` de l'espace du projet
- **WHEN** ce membre demande la transition vers `écarté` avec un motif de 1 001 caractères
- **THEN** la demande est refusée par une réponse 400 `DONNEE_INVALIDE` qui nomme le champ `motif`
- **AND** l'impact reste `ouvert` et aucune transition n'est historisée

#### Scenario: COR-17-S3 Commentaire de 1 001 caractères
- **GIVEN** un impact `ouvert` et un membre `CONTRIBUTEUR` de l'espace du projet
- **WHEN** ce membre demande la transition vers `confirmé` avec un commentaire de 1 001 caractères
- **THEN** la demande est refusée par une réponse 400 `DONNEE_INVALIDE` qui nomme le champ `commentaire`
- **AND** l'impact reste `ouvert` et aucune transition n'est historisée

#### Scenario: COR-17-S4 Espaces de début et de fin non comptés
- **GIVEN** un impact `ouvert` et un membre `CONTRIBUTEUR` de l'espace du projet
- **WHEN** ce membre demande la transition vers `écarté` avec un motif de 1 000 caractères précédé et suivi d'espaces
- **THEN** la demande est acceptée et l'impact est `écarté`
- **AND** le motif est historisé sans ces espaces

#### Scenario: COR-17-S5 Appelant d'un autre espace
- **GIVEN** un membre `ADMINISTRATEUR` de l'espace A seulement et un impact `ouvert` d'un projet de l'espace B
- **WHEN** il demande la transition de cet impact vers `écarté` avec un motif de 1 001 caractères
- **THEN** la demande est refusée par une réponse 404, et non 400, sans révéler l'impact
- **AND** l'impact reste `ouvert` et le refus est journalisé avec le motif `NON_MEMBRE`

### Requirement: COR-18 Impact sans composant jamais réactivé par un utilisateur
Le système DOIT (MUST) refuser sans effet, par une réponse 409 `TRANSITION_INTERDITE`, la demande d'un utilisateur de passer à `ouvert` ou à `confirmé` un impact dont le composant a quitté l'inventaire, et NE DOIT PAS (MUST NOT) proposer ces transitions à la consultation de cet impact.
Source : décision K1 du porteur du projet, 2026-11-19 (P-13, PI-3) ; invariant INV-C3 de la conception du changement archivé `2026-11-20-automatiser-chaine-veille`. Statut : [PROPOSITION].

#### Scenario: COR-18-S1 Impact résolu sans composant
- **GIVEN** un impact `résolu` par le système avec le motif `COMPOSANT_RETIRE` et un membre `CONTRIBUTEUR` de l'espace du projet
- **WHEN** ce membre demande la transition vers `ouvert`
- **THEN** la demande est refusée par une réponse 409 `TRANSITION_INTERDITE`
- **AND** l'impact reste `résolu` et aucune transition n'est historisée

#### Scenario: COR-18-S2 Aucune transition proposée
- **GIVEN** un impact `résolu` dont le composant a quitté l'inventaire et un membre `CONTRIBUTEUR` de l'espace du projet
- **WHEN** ce membre consulte l'impact
- **THEN** l'impact est restitué avec une liste de transitions possibles vide

#### Scenario: COR-18-S3 Impact écarté sans composant
- **GIVEN** un impact `écarté` dont le composant a ensuite quitté l'inventaire et un membre `CONTRIBUTEUR` de l'espace du projet
- **WHEN** ce membre demande la transition vers `ouvert`
- **THEN** la demande est refusée par une réponse 409 `TRANSITION_INTERDITE`
- **AND** l'impact reste `écarté` et aucune transition n'est historisée

#### Scenario: COR-18-S4 Impact ouvert sans composant, avant sa résolution
- **GIVEN** un impact `ouvert` dont le composant vient de quitter l'inventaire et que la recorrélation n'a pas encore résolu
- **WHEN** un membre `CONTRIBUTEUR` de l'espace du projet demande la transition vers `confirmé`
- **THEN** la demande est refusée par une réponse 409 `TRANSITION_INTERDITE` qui nomme `ECARTE` et `RESOLU` comme transitions possibles
- **AND** l'impact reste `ouvert` et aucune transition n'est historisée

#### Scenario: COR-18-S5 Composant présent
- **GIVEN** un impact `écarté` dont le composant est dans l'inventaire et un membre `CONTRIBUTEUR` de l'espace du projet
- **WHEN** ce membre demande la transition vers `ouvert`
- **THEN** la demande est acceptée et l'impact est `ouvert`
- **AND** la transition est historisée

#### Scenario: COR-18-S6 Appelant d'un autre espace
- **GIVEN** un membre `ADMINISTRATEUR` de l'espace A seulement et un impact `résolu` sans composant d'un projet de l'espace B
- **WHEN** il demande la transition de cet impact vers `ouvert`
- **THEN** la demande est refusée par une réponse 404, et non 409, sans révéler l'impact
- **AND** l'impact reste `résolu` et le refus est journalisé avec le motif `NON_MEMBRE`

### Requirement: COR-19 Une seule transition appliquée depuis un même état
Le système DOIT (MUST) n'appliquer qu'une seule de deux demandes de transition concurrentes qui portent sur le même impact lu dans le même état, et refuser l'autre par une réponse 409 `TRANSITION_INTERDITE` qui nomme les transitions possibles depuis l'état atteint ; il NE DOIT PAS (MUST NOT) historiser la demande refusée.
Source : conception du changement archivé `2026-11-20-automatiser-chaine-veille` (« Transactions, concurrence et idempotence ») ; revue du 2026-12-24. Statut : [PROPOSITION].

#### Scenario: COR-19-S1 Deux confirmations simultanées
- **GIVEN** un impact `ouvert` et deux membres `CONTRIBUTEUR` de l'espace du projet
- **WHEN** les deux membres demandent en même temps la transition vers `confirmé`
- **THEN** une demande est acceptée et l'autre est refusée par une réponse 409 `TRANSITION_INTERDITE` qui nomme `ECARTE` et `RESOLU`
- **AND** l'impact est `confirmé` et une seule transition est historisée

#### Scenario: COR-19-S2 Demandes simultanées vers deux états
- **GIVEN** un impact `ouvert` et deux membres `CONTRIBUTEUR` de l'espace du projet
- **WHEN** l'un demande la transition vers `confirmé` et l'autre, en même temps, la transition vers `écarté` avec un motif
- **THEN** une seule demande est acceptée et l'autre est refusée par une réponse 409 `TRANSITION_INTERDITE`
- **AND** l'impact porte l'état de la demande acceptée et une seule transition est historisée

#### Scenario: COR-19-S3 Demande répétée vers l'état courant
- **GIVEN** un impact `écarté` par un membre autorisé
- **WHEN** un membre autorisé demande de nouveau la transition vers `écarté` avec un motif
- **THEN** la demande est refusée par une réponse 409 `TRANSITION_INTERDITE`
- **AND** l'impact reste `écarté` et aucune transition supplémentaire n'est historisée

## MODIFIED Requirements

### Requirement: COR-06 Confiance réduite sans SBOM à jour
Le système DOIT (MUST) attribuer un niveau autre que `exact` à un impact calculé à partir d'un inventaire de repli ou d'une SBOM obsolète. Une SBOM est obsolète quand sa date de génération est absente ou remonte à strictement plus de 30 jours ; à 30 jours exacts, elle ne l'est pas.
Source : BE-0058 (décision 3) ; décision du 2026-11-16 (question Q-3) ; décision du porteur du projet, 2026-12-24 ; INV-03 (même règle). Statut : [EXIGENCE].

#### Scenario: COR-06-S1 Inventaire issu des manifestes
- **GIVEN** un projet dont l'inventaire provient du repli sur les manifestes
- **AND** un signal dont le paquet et la plage correspondent à une dépendance déclarée
- **WHEN** la corrélation de ce signal s'exécute
- **THEN** l'impact est créé avec un niveau autre que `exact`

#### Scenario: COR-06-S2 SBOM de 30 jours exacts
- **GIVEN** un projet dont l'inventaire provient d'une SBOM générée 30 jours exactement avant la corrélation, avec le seuil par défaut (`argos.inventory.sbom-max-age=P30D`)
- **AND** un signal dont le PURL et la plage correspondent à un composant de cet inventaire
- **WHEN** la corrélation de ce signal s'exécute
- **THEN** l'impact porte le niveau `exact`

#### Scenario: COR-06-S3 SBOM de 30 jours et une seconde
- **GIVEN** un projet dont l'inventaire provient d'une SBOM générée 30 jours et une seconde avant la corrélation, avec le seuil par défaut (`argos.inventory.sbom-max-age=P30D`)
- **AND** un signal dont le PURL et la plage correspondent à un composant de cet inventaire
- **WHEN** la corrélation de ce signal s'exécute
- **THEN** l'impact porte le niveau `probable`

#### Scenario: COR-06-S4 SBOM sans date de génération
- **GIVEN** un projet dont l'inventaire provient d'une SBOM importée la veille de la corrélation, qui ne déclare aucune date de génération (`metadata.timestamp` absent)
- **AND** un signal dont le PURL et la plage correspondent à un composant de cet inventaire
- **WHEN** la corrélation de ce signal s'exécute
- **THEN** l'impact porte le niveau `probable`

### Requirement: COR-08 Visibilité des impacts limitée au périmètre autorisé
Le système DOIT (MUST) ne restituer à un utilisateur que les impacts des projets de son périmètre autorisé, et journaliser toute tentative d'accès à un impact hors de ce périmètre.
Source : SEC-0055 ; arc42 §6.1 ; arc42 §8.1. Statut : [EXIGENCE].

#### Scenario: COR-08-S1 Liste des impacts filtrée
- **GIVEN** un signal qui impacte un projet de l'espace A et un projet de l'espace B
- **AND** un utilisateur autorisé uniquement sur l'espace A
- **WHEN** cet utilisateur consulte les impacts du signal
- **THEN** seul l'impact du projet de l'espace A est restitué

#### Scenario: COR-08-S2 Accès direct à un impact d'un autre espace
- **GIVEN** un utilisateur autorisé uniquement sur l'espace A
- **WHEN** il demande directement un impact d'un projet de l'espace B
- **THEN** la demande est refusée par une réponse 404, sans révéler le contenu de l'impact
- **AND** le refus est journalisé avec l'utilisateur, la ressource demandée, la date et le motif `NON_MEMBRE`

#### Scenario: COR-08-S3 Impact inexistant
- **GIVEN** un utilisateur authentifié
- **WHEN** il demande un impact par un identifiant qu'aucun impact ne porte
- **THEN** la demande est refusée par une réponse 404
- **AND** aucun refus n'est journalisé

### Requirement: COR-11 Résolution automatique d'un impact devenu sans objet
Le système DOIT (MUST) passer à `résolu`, avec l'auteur « système » et un motif, un impact `ouvert` ou `confirmé` qu'une nouvelle corrélation ne vérifie plus, et le conserver consultable pendant la durée de conservation des impacts résolus (EXP-26) ; il NE DOIT PAS (MUST NOT) modifier l'état d'un impact `écarté`. Un impact `résolu` de nouveau vérifié DOIT (MUST) repasser `ouvert`.
Source : J4, J5 ; arc42 §4.2 ; AUD-PER-35 ; Q-3 (porteur, 2026-11-29). Statut : [EXIGENCE].

#### Scenario: COR-11-S1 Composant retiré de l'inventaire
- **GIVEN** un impact `confirmé` sur `pkg:npm/exemple@1.5.0` d'un projet
- **WHEN** un import retire ce composant de l'inventaire du projet et que la recorrélation s'exécute
- **THEN** l'impact est `résolu` avec le motif `COMPOSANT_RETIRE` et l'auteur « système »
- **AND** l'impact, sa provenance et son historique restent consultables pendant la durée de conservation des impacts résolus, fixée par EXP-26

#### Scenario: COR-11-S2 Composant mis à jour hors plage
- **GIVEN** un impact `ouvert` sur `pkg:npm/exemple@1.5.0` pour un signal qui affecte les versions inférieures à 2.0.0
- **WHEN** un import remplace ce composant par `pkg:npm/exemple@2.1.0` et que la recorrélation s'exécute
- **THEN** l'impact est `résolu` avec le motif `VERSION_HORS_PLAGE`
- **AND** aucun impact n'est créé pour `pkg:npm/exemple@2.1.0`

#### Scenario: COR-11-S3 Avis modifié ou retiré par sa source
- **GIVEN** un impact `ouvert` pour un signal
- **WHEN** la source modifie l'avis de sorte que le composant n'est plus affecté, ou retire l'avis, et que la corrélation du signal s'exécute
- **THEN** l'impact est `résolu` avec le motif `AVIS_MODIFIE` ou `AVIS_RETIRE`
- **AND** il n'est pas supprimé

#### Scenario: COR-11-S4 Impact écarté
- **GIVEN** un impact `écarté` dont le composant est ensuite retiré de l'inventaire
- **WHEN** la recorrélation du projet s'exécute
- **THEN** l'impact reste `écarté`

#### Scenario: COR-11-S5 Impact résolu de nouveau vérifié
- **GIVEN** un impact `résolu` avec le motif `AVIS_MODIFIE`
- **WHEN** la source republie l'avis avec une plage qui couvre de nouveau le composant et que la corrélation s'exécute
- **THEN** l'impact repasse `ouvert`, avec l'auteur « système » et le motif `DE_NOUVEAU_VERIFIE` dans son historique
- **AND** un seul impact existe pour ce signal, ce projet et ce composant (COR-07)

### Requirement: COR-12 Historique et filtre par état
Le système DOIT (MUST) restituer avec un impact son état courant et l'historique complet de ses transitions, et permettre de filtrer les impacts consultables par état, dans le périmètre autorisé de l'utilisateur (COR-08).
Source : décision J5 du porteur du projet (2026-11-19) ; arc42 §10.2 Q-01. Statut : [EXIGENCE].

#### Scenario: COR-12-S1 Historique consulté
- **GIVEN** un impact créé `ouvert`, confirmé par un contributeur puis résolu par le système
- **WHEN** un membre `LECTEUR` de l'espace consulte l'impact
- **THEN** l'état `résolu` et les deux transitions sont affichés dans l'ordre, avec auteur, date, états et motif ou commentaire

#### Scenario: COR-12-S2 Liste filtrée par état
- **GIVEN** trois impacts d'un projet, `ouvert`, `écarté` et `résolu`
- **WHEN** un utilisateur autorisé demande les impacts du projet à l'état `ouvert`
- **THEN** seul l'impact `ouvert` est restitué
- **AND** sans filtre, la liste par défaut restitue les impacts `ouvert` et `confirmé`

#### Scenario: COR-12-S3 État de filtre inconnu
- **GIVEN** un membre de l'espace d'un projet qui porte des impacts
- **WHEN** il demande les impacts de ce projet, ou ceux d'un signal, avec le filtre `etat=INCONNU`
- **THEN** la demande est refusée par une réponse 400 `DONNEE_INVALIDE` qui nomme le paramètre `etat`
- **AND** aucun impact n'est restitué

#### Scenario: COR-12-S4 Impacts du projet d'un autre espace
- **GIVEN** un projet de l'espace A qui porte des impacts et un utilisateur membre de l'espace B seulement
- **WHEN** cet utilisateur demande les impacts de ce projet, avec ou sans filtre par état
- **THEN** la demande est refusée par une réponse 404, sans révéler aucun impact
- **AND** le refus est journalisé avec le motif `NON_MEMBRE`
