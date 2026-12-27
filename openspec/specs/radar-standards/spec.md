# radar-standards Specification

## Purpose
Dire pour chaque espace quelles technologies et versions sont recommandées et ce qui arrive bientôt (sorties, fins de support), pour préparer les montées de version. Fiche : [/docs/specifications/radar-standards.md](/docs/specifications/radar-standards.md).

## Requirements

### Requirement: RAD-01 Entrée du référentiel
Le système DOIT (MUST) enregistrer pour chaque technologie d'un espace un statut parmi ADOPT, TRIAL, ASSESS, HOLD, une version recommandée pour ADOPT, un responsable, une justification et une date de revue.
Source : dossier v2.4 §8.3 ; arc42 §8.15 ; GEN-0062 (Accepté). Statut : [EXIGENCE].

#### Scenario: RAD-01-S1 Standard complet
- **GIVEN** un administrateur de l'espace E, dont le référentiel ne porte pas Spring Boot
- **WHEN** il enregistre Spring Boot en ADOPT, version 3.5, avec responsable, justification et date de revue
- **THEN** l'entrée est créée dans le référentiel de E avec ces valeurs

#### Scenario: RAD-01-S2 Justification manquante
- **GIVEN** un administrateur de l'espace E
- **WHEN** il enregistre une technologie en HOLD sans justification
- **THEN** l'enregistrement est refusé par une réponse 400 qui nomme le champ `justification`
- **AND** le référentiel est inchangé

#### Scenario: RAD-01-S3 ADOPT sans version recommandée
- **GIVEN** un administrateur de l'espace E
- **WHEN** il enregistre une technologie en ADOPT sans version recommandée
- **THEN** l'enregistrement est refusé par une réponse 400 qui nomme le champ `versionRecommandee`
- **AND** le référentiel est inchangé

### Requirement: RAD-02 Gouvernance du référentiel
Le système DOIT (MUST) réserver la modification du référentiel aux administrateurs de l'espace et NE DOIT PAS (MUST NOT) laisser l'IA le modifier ; une suggestion de l'IA reste en attente de décision.
Source : dossier v2.4 §8.3 ; arc42 §8.15 ; BE-0058 ; SEC-0055 (Accepté). Statut : [EXIGENCE].

#### Scenario: RAD-02-S1 Lecteur
- **GIVEN** un lecteur de l'espace E, dont le référentiel porte Spring Boot en ADOPT
- **WHEN** il enregistre Spring Boot en HOLD
- **THEN** la demande est refusée par une réponse 403 de code `INTERDIT`, et le refus est journalisé
- **AND** Spring Boot reste en ADOPT dans le référentiel de E

#### Scenario: RAD-02-S2 Suggestion de l'IA
- **WHEN** l'IA suggère de passer une version en fin de support à HOLD
- **THEN** la suggestion est enregistrée en attente
- **AND** le statut est inchangé

#### Scenario: RAD-02-S3 Lecture par l'appelant d'un autre espace
- **GIVEN** un compte authentifié qui n'est pas membre de l'espace E, dont le référentiel porte Spring Boot
- **WHEN** il lit le référentiel de E
- **THEN** la demande est refusée par une réponse 404, et le refus est journalisé
- **AND** aucune entrée du référentiel de E ne lui est rendue

#### Scenario: RAD-02-S4 Modification par l'appelant d'un autre espace
- **GIVEN** un compte authentifié qui n'est pas membre de l'espace E, dont le référentiel porte Spring Boot en ADOPT
- **WHEN** il enregistre Spring Boot en HOLD dans le référentiel de E
- **THEN** la demande est refusée par une réponse 404, et le refus est journalisé
- **AND** Spring Boot reste en ADOPT dans le référentiel de E

### Requirement: RAD-03 Radar par horizon
Le système DOIT (MUST) présenter à tout membre d'un espace les sorties, fins de support et correctifs des technologies de cet espace datés du jour courant au terme de l'horizon demandé, bornes incluses : 30 jours (`30j`), 6 mois (`6m`) ou 1 an (`1a`) calendaires ; il DOIT (MUST) refuser tout autre horizon par une réponse 400 sur le champ `horizon`.
Source : baseline v2.3 §4 ; maquette « Radar des sorties » ; arc42 §8.15 ; revue du 2026-12-24. Statut : [EXIGENCE].

#### Scenario: RAD-03-S1 Horizon 30 jours
- **GIVEN** une sortie dans 10 jours et une fin de support dans 166 jours
- **WHEN** l'utilisateur choisit l'horizon 30 jours
- **THEN** seule la sortie dans 10 jours est présentée

#### Scenario: RAD-03-S2 Échéance au terme de l'horizon 30 jours
- **GIVEN** une sortie d'une technologie de l'espace E datée du jour courant plus 30 jours
- **WHEN** un membre de E demande l'horizon `30j`
- **THEN** la sortie est présentée

#### Scenario: RAD-03-S3 Échéance un jour après le terme de l'horizon 30 jours
- **GIVEN** une sortie d'une technologie de l'espace E datée du jour courant plus 31 jours
- **WHEN** un membre de E demande l'horizon `30j`
- **THEN** la sortie n'est pas présentée

#### Scenario: RAD-03-S4 Échéance au terme de l'horizon 6 mois
- **GIVEN** le jour courant au 1er mars 2027 et une fin de support d'une technologie de l'espace E au 1er septembre 2027
- **WHEN** un membre de E demande l'horizon `6m`
- **THEN** la fin de support est présentée

#### Scenario: RAD-03-S5 Échéance un jour après le terme de l'horizon 6 mois
- **GIVEN** le jour courant au 1er mars 2027 et une fin de support d'une technologie de l'espace E au 2 septembre 2027
- **WHEN** un membre de E demande l'horizon `6m`
- **THEN** la fin de support n'est pas présentée

#### Scenario: RAD-03-S6 Échéance au terme de l'horizon 1 an
- **GIVEN** le jour courant au 1er mars 2027 et une fin de support d'une technologie de l'espace E au 1er mars 2028
- **WHEN** un membre de E demande l'horizon `1a`
- **THEN** la fin de support est présentée

#### Scenario: RAD-03-S7 Échéance un jour après le terme de l'horizon 1 an
- **GIVEN** le jour courant au 1er mars 2027 et une fin de support d'une technologie de l'espace E au 2 mars 2028
- **WHEN** un membre de E demande l'horizon `1a`
- **THEN** la fin de support n'est pas présentée

#### Scenario: RAD-03-S8 Échéance du jour courant
- **GIVEN** une sortie d'une technologie de l'espace E datée du jour courant
- **WHEN** un membre de E demande l'horizon `30j`
- **THEN** la sortie est présentée

#### Scenario: RAD-03-S9 Échéance de la veille
- **GIVEN** une sortie d'une technologie de l'espace E datée de la veille du jour courant
- **WHEN** un membre de E demande l'horizon `30j`
- **THEN** la sortie n'est pas présentée

#### Scenario: RAD-03-S10 Horizon inconnu
- **GIVEN** un membre de l'espace E
- **WHEN** il demande l'horizon `10ans`
- **THEN** la demande est refusée par une réponse 400 qui nomme le champ `horizon`
- **AND** aucune échéance n'est rendue

#### Scenario: RAD-03-S11 Appelant d'un autre espace
- **GIVEN** un compte authentifié qui n'est pas membre de l'espace E, dont une technologie a une sortie dans 10 jours
- **WHEN** il demande le radar de E
- **THEN** la demande est refusée par une réponse 404, et le refus est journalisé
- **AND** aucune échéance de E ne lui est rendue

### Requirement: RAD-04 Rappels d'échéance
Le système DOIT (MUST) rappeler une sortie ou une fin de support du radar aux utilisateurs des projets concernés, une seule fois, chacun des jours de rappel de leur espace avant l'échéance ; ces jours se règlent par espace (RAD-12) et valent J-30, J-7 et J0 sans réglage enregistré.
Source : dossier v2.4 §6.4 ; arc42 §8.15 ; décisions du porteur du projet, 2026-11-16 (Q-1 de la fiche) et 2026-12-24 (jours réglables, natures rappelées). Statut : [EXIGENCE].

#### Scenario: RAD-04-S1 Rappel à J-30
- **GIVEN** une fin de support d'une technologie utilisée par un projet suivi, dans 30 jours
- **WHEN** la tâche quotidienne s'exécute
- **THEN** les utilisateurs du projet reçoivent un rappel

#### Scenario: RAD-04-S2 Jour qui n'est pas un jour de rappel
- **GIVEN** un espace sans réglage de rappels et une fin de support d'une technologie utilisée par un de ses projets, dans 29 jours
- **WHEN** la tâche quotidienne s'exécute
- **THEN** aucun rappel n'est créé

#### Scenario: RAD-04-S3 Rappels à J-7 et à J0 par défaut
- **GIVEN** un espace sans réglage de rappels et une fin de support d'une technologie utilisée par un de ses projets
- **WHEN** la tâche quotidienne s'exécute 7 jours avant la fin de support, puis le jour de la fin de support
- **THEN** les utilisateurs du projet reçoivent un rappel à chacune des deux exécutions

#### Scenario: RAD-04-S4 Jours réglés par l'espace
- **GIVEN** un espace dont les jours de rappel enregistrés sont 15 et 2, et une fin de support d'une technologie utilisée par un de ses projets
- **WHEN** la tâche quotidienne s'exécute 30 jours avant la fin de support, puis 15 jours avant
- **THEN** aucun rappel n'est créé à la première exécution
- **AND** les utilisateurs du projet reçoivent un rappel à la seconde

#### Scenario: RAD-04-S5 Tâche rejouée le même jour
- **GIVEN** un rappel à J-30 déjà créé pour une fin de support
- **WHEN** la tâche quotidienne s'exécute à nouveau le même jour
- **THEN** aucun second rappel n'est créé

#### Scenario: RAD-04-S6 Membre d'un autre espace
- **GIVEN** une fin de support dans 30 jours d'une technologie utilisée par un projet de l'espace E, et un compte membre du seul espace F
- **WHEN** la tâche quotidienne s'exécute
- **THEN** les membres de E reçoivent le rappel
- **AND** le compte membre du seul espace F n'en reçoit aucun

#### Scenario: RAD-04-S7 Correctif non rappelé
- **GIVEN** un espace sans réglage de rappels et un correctif, daté du jour courant, d'une technologie utilisée par un de ses projets
- **WHEN** la tâche quotidienne s'exécute
- **THEN** aucun rappel n'est créé pour ce correctif
- **AND** le correctif figure au radar de l'espace (RAD-03)

### Requirement: RAD-05 Dette de version
Le système DOIT (MUST) créer un impact « dette de version » lorsqu'une version présente dans l'inventaire d'un projet a atteint sa fin de support, c'est-à-dire à compter du jour de cette fin de support, et une seule fois par projet et composant.
Source : dossier v2.4 §6.4 ; arc42 §8.15 ; BE-0058 ; revue du 2026-12-24. Statut : [EXIGENCE].

#### Scenario: RAD-05-S1 Version plus maintenue
- **GIVEN** le projet Portail agent utilisant PostgreSQL 14
- **WHEN** la fin de support de PostgreSQL 14 est atteinte
- **THEN** un impact « dette de version » est créé pour Portail agent avec la version standard de l'espace

#### Scenario: RAD-05-S2 Veille de la fin de support
- **GIVEN** le projet Portail agent utilisant PostgreSQL 14.10, dont la branche 14 atteint sa fin de support le 12 novembre 2026
- **WHEN** le radar est actualisé le 11 novembre 2026
- **THEN** aucune dette de version n'est créée

#### Scenario: RAD-05-S3 Jour de la fin de support
- **GIVEN** le projet Portail agent utilisant PostgreSQL 14.10, dont la branche 14 atteint sa fin de support le 12 novembre 2026
- **WHEN** le radar est actualisé le 12 novembre 2026
- **THEN** une dette de version est créée pour Portail agent, avec la fin de support au 12 novembre 2026

#### Scenario: RAD-05-S4 Dette déjà créée
- **GIVEN** la dette de version de Portail agent pour PostgreSQL 14.10, créée le 12 novembre 2026
- **WHEN** le radar est actualisé le 13 novembre 2026
- **THEN** aucune seconde dette n'est créée pour ce projet et ce composant

#### Scenario: RAD-05-S5 Version encore supportée
- **GIVEN** le projet Back-office utilisant PostgreSQL 17.2, dont la branche 17 atteint sa fin de support le 8 novembre 2029
- **WHEN** le radar est actualisé le 12 novembre 2026
- **THEN** aucune dette de version n'est créée pour Back-office

#### Scenario: RAD-05-S6 Appelant d'un autre espace
- **GIVEN** une dette de version d'un projet de l'espace E, et un compte authentifié qui n'est pas membre de E
- **WHEN** il demande les dettes de version de E
- **THEN** la demande est refusée par une réponse 404
- **AND** aucune dette de E ne lui est rendue

### Requirement: RAD-06 Annonce d'un changement de standard
Le système DOIT (MUST) annoncer aux utilisateurs des projets concernés tout changement de statut ou de version recommandée d'une technologie qu'ils utilisent.
Source : dossier v2.4 §8.2 (type STANDARD) ; arc42 §8.15. Statut : [EXIGENCE].

#### Scenario: RAD-06-S1 Passage en HOLD
- **GIVEN** une bibliothèque utilisée par deux projets de l'espace
- **WHEN** l'administrateur la passe en HOLD
- **THEN** les utilisateurs des deux projets reçoivent l'annonce avec la justification

#### Scenario: RAD-06-S2 Création d'une entrée
- **GIVEN** une bibliothèque utilisée par un projet de l'espace E et absente du référentiel de E
- **WHEN** l'administrateur de E l'enregistre en ADOPT
- **THEN** l'entrée est créée
- **AND** aucune annonce n'est créée

#### Scenario: RAD-06-S3 Membre d'un autre espace
- **GIVEN** une bibliothèque utilisée par un projet de l'espace E et par un projet de l'espace F
- **WHEN** l'administrateur de E la passe en HOLD dans le référentiel de E
- **THEN** les membres de E reçoivent l'annonce, qui ne cite aucun projet de F
- **AND** un compte membre du seul espace F ne reçoit aucune annonce

#### Scenario: RAD-06-S4 Technologie utilisée par aucun projet
- **GIVEN** une bibliothèque du référentiel de l'espace E qu'aucun projet de E n'utilise
- **WHEN** l'administrateur de E la passe en HOLD
- **THEN** la modification est enregistrée
- **AND** aucune annonce n'est créée

#### Scenario: RAD-06-S5 Changement sans statut ni version
- **GIVEN** une bibliothèque en ADOPT, version 2.4, utilisée par un projet de l'espace E
- **WHEN** l'administrateur de E la réenregistre en ADOPT, version 2.4, avec une autre justification
- **THEN** la modification est enregistrée
- **AND** aucune annonce n'est créée

### Requirement: RAD-07 Enregistrement d'un standard sans erreur différée
Le système DOIT (MUST) refuser par une erreur de saisie (400) une clé de technologie mal encodée, sans rien modifier, et DOIT (MUST) confirmer une modification enregistrée du référentiel sans attendre son annonce (RAD-06) ; un échec de l'annonce NE DOIT PAS (MUST NOT) changer la réponse et est journalisé avec sa cause.
Source : AUD-QUA-20 ; AUD-ARC-09 ; RAD-01-S2 ; RAD-06 ; arc42 §8.5 ; ARCH-0053 (Accepté). Statut : [EXIGENCE].

#### Scenario: RAD-07-S1 Clé mal encodée
- **GIVEN** un administrateur de l'espace
- **WHEN** il enregistre un standard de clé `pkg:maven/%zz/x`
- **THEN** l'enregistrement est refusé par une réponse 400 qui indique le champ `cle`
- **AND** le référentiel et son historique sont inchangés

#### Scenario: RAD-07-S2 Annonce en échec après l'enregistrement
- **GIVEN** une bibliothèque utilisée par un projet de l'espace, et l'annonce du changement de standard qui échoue sur une panne d'accès aux données
- **WHEN** l'administrateur la passe en HOLD avec une justification
- **THEN** la modification est confirmée à l'administrateur avec l'entrée enregistrée
- **AND** l'entrée et sa ligne d'historique sont persistées, et l'échec de l'annonce est journalisé avec sa cause

#### Scenario: RAD-07-S3 Erreur imprévue de l'annonce
- **GIVEN** une bibliothèque utilisée par un projet de l'espace, et l'annonce du changement de standard qui échoue sur une erreur imprévue
- **WHEN** l'administrateur la passe en HOLD avec une justification
- **THEN** la modification est confirmée à l'administrateur avec l'entrée enregistrée
- **AND** l'erreur est journalisée avec sa cause et comptée parmi les échecs de traitement asynchrone exposés à l'exploitant

#### Scenario: RAD-07-S4 Annonce sans attente
- **GIVEN** une bibliothèque utilisée par un projet de l'espace, et l'annonce du changement de standard qui tarde
- **WHEN** l'administrateur la passe en HOLD avec une justification
- **THEN** la modification est confirmée sans attendre la fin de l'annonce
- **AND** les utilisateurs du projet reçoivent ensuite l'annonce (RAD-06-S1)

### Requirement: RAD-08 Suggestions de l'IA produites après la synchronisation des cycles de vie
Le système DOIT (MUST), après chaque synchronisation des cycles de vie, demander à la passerelle IA une suggestion de passage à `HOLD` pour chaque standard d'espace dont la version recommandée a atteint sa fin de support, et l'enregistrer en attente sans modifier le référentiel ; il NE DOIT PAS (MUST NOT) dupliquer une suggestion encore en attente.
Source : AUD-QUA-17 ; RAD-02-S2 ; BE-0029 ; décision du porteur du projet, 2026-11-26. Statut : [EXIGENCE].

#### Scenario: RAD-08-S1 Version recommandée en fin de support
- **GIVEN** l'espace E recommande PostgreSQL 14 dans son référentiel et le cycle de vie de PostgreSQL 14 est échu
- **WHEN** la tâche des suggestions s'exécute avec la passerelle IA disponible
- **THEN** une suggestion `HOLD` en attente, avec la justification produite par l'IA et son origine, apparaît dans les suggestions de E
- **AND** le statut de PostgreSQL dans le référentiel de E est inchangé

#### Scenario: RAD-08-S2 Suggestion déjà en attente
- **GIVEN** une suggestion en attente pour PostgreSQL dans E
- **WHEN** la tâche s'exécute à nouveau
- **THEN** aucune nouvelle suggestion n'est enregistrée pour PostgreSQL dans E

#### Scenario: RAD-08-S3 Passerelle IA indisponible ou sortie refusée
- **GIVEN** une version recommandée échue et la passerelle IA indisponible, ou une sortie de l'IA refusée par la validation
- **WHEN** la tâche s'exécute
- **THEN** aucune suggestion n'est enregistrée, l'absence est journalisée et les autres espaces sont traités

#### Scenario: RAD-08-S4 Version encore supportée
- **GIVEN** une version recommandée dont le cycle de vie n'est pas échu
- **WHEN** la tâche s'exécute
- **THEN** aucune demande n'est adressée à l'IA pour ce standard

### Requirement: RAD-09 Vue radar de l'espace
Le système DOIT (MUST) offrir dans l'IHM, à tout membre d'un espace, une vue radar de cet espace : échéances par horizon, dettes de version, référentiel et suggestions en attente, la décision sur une suggestion étant proposée au seul administrateur de l'espace.
Source : AUD-QUA-17 ; AUD-ARC-22 ; RAD-02, RAD-03 ; SEC-0055 (Accepté). Statut : [EXIGENCE].

#### Scenario: RAD-09-S1 Consultation par un membre
- **GIVEN** un lecteur de l'espace E
- **WHEN** il ouvre la vue radar de E
- **THEN** il voit les échéances à 30 jours, les dettes de version, le référentiel et les suggestions en attente, sans commande de décision

#### Scenario: RAD-09-S2 Décision par l'administrateur
- **GIVEN** l'administrateur de E et une suggestion en attente
- **WHEN** il l'accepte depuis la vue radar
- **THEN** la suggestion quitte la liste des suggestions en attente et le référentiel affiche le statut suggéré

#### Scenario: RAD-09-S3 Refus d'une suggestion par l'administrateur
- **GIVEN** l'administrateur de E et une suggestion en attente de passer PostgreSQL en HOLD, PostgreSQL étant en ADOPT
- **WHEN** il la refuse depuis la vue radar
- **THEN** la suggestion quitte la liste des suggestions en attente et la page annonce qu'elle est refusée
- **AND** le référentiel affiche toujours PostgreSQL en ADOPT

#### Scenario: RAD-09-S4 Décision refusée par le serveur
- **GIVEN** l'administrateur de E et une suggestion affichée en attente, déjà décidée entre-temps
- **WHEN** il l'accepte depuis la vue radar
- **THEN** la page affiche le refus rendu par le serveur (RAD-14)
- **AND** le référentiel affiché est inchangé

#### Scenario: RAD-09-S5 Appelant d'un autre espace
- **GIVEN** un utilisateur qui n'est pas membre de l'espace E
- **WHEN** il ouvre la vue radar de E
- **THEN** la page affiche que l'espace est introuvable
- **AND** aucune échéance, dette, entrée du référentiel ni suggestion de E n'est affichée

### Requirement: RAD-10 Radar en un nombre fixe de requêtes par espace
Le système DOIT (MUST) calculer les dettes de version et les échéances de rappel d'un espace en un nombre de requêtes indépendant du nombre de composants de ses projets, des composants des autres espaces et du nombre de jours de rappel, sans changer les dettes ni les rappels produits (RAD-04, RAD-05).
Source : AUD-PER-05 ; critère de sortie du sprint 10. Statut : [EXIGENCE].

#### Scenario: RAD-10-S1 Composants d'autres espaces ignorés en base
- **GIVEN** deux espaces qui suivent la même technologie, l'un avec 3 composants concernés, l'autre avec 30
- **WHEN** les dettes de version du premier espace sont calculées
- **THEN** seuls ses 3 composants sont lus
- **AND** le calcul exécute le même nombre de requêtes que pour l'espace de 30 composants concernés

#### Scenario: RAD-10-S2 Rappels sur plusieurs jours
- **GIVEN** un espace avec des rappels à 30, 7 et 1 jour
- **WHEN** les rappels du jour sont calculés
- **THEN** les échéances des trois jours sont trouvées en une seule lecture du calendrier et des composants de l'espace

### Requirement: RAD-11 Réglage des rappels dans l'IHM
L'IHM DOIT (MUST) afficher les jours de rappel du radar d'un espace à ses membres et permettre à son seul administrateur de les remplacer, de 1 à 10 jours entre 0 et 365, les doublons saisis étant retirés sans refus (RAD-12) ; elle DOIT (MUST) afficher le refus d'une saisie en gardant la saisie.
Source : porteur, 2026-12-12 ; RAD-04 ; RAD-12 ; décision du porteur du projet, 2026-12-24. Statut : [EXIGENCE].

#### Scenario: RAD-11-S1 Réglage par l'administrateur
- **GIVEN** un administrateur d'espace dont les rappels sont à J-30, J-7 et J0
- **WHEN** il enregistre 60 et 15
- **THEN** la page affiche J-60 et J-15 et annonce l'enregistrement

#### Scenario: RAD-11-S2 Saisie refusée
- **GIVEN** un administrateur d'espace dont les rappels sont à J-30, J-7 et J0
- **WHEN** il enregistre 400
- **THEN** la page affiche le refus et garde la saisie
- **AND** les rappels enregistrés sont inchangés

#### Scenario: RAD-11-S3 Membre non administrateur
- **GIVEN** un contributeur de l'espace
- **WHEN** il ouvre la partie « Radar » de la page de l'espace
- **THEN** il lit les jours de rappel, sans commande de modification

#### Scenario: RAD-11-S4 Doublons saisis
- **GIVEN** un administrateur d'espace dont les rappels sont à J-30, J-7 et J0
- **WHEN** il enregistre 15, 2 et 15
- **THEN** la page affiche J-15 et J-2 et annonce l'enregistrement, sans refus

#### Scenario: RAD-11-S5 Saisie qui n'est pas une suite d'entiers
- **GIVEN** un administrateur d'espace dont les rappels sont à J-30, J-7 et J0
- **WHEN** il enregistre « sept »
- **THEN** la page demande des nombres de jours entiers et garde la saisie, sans rien envoyer au serveur
- **AND** les rappels enregistrés sont inchangés

### Requirement: RAD-12 Jours de rappel acceptés
Le système DOIT (MUST) enregistrer comme jours de rappel du radar d'un espace une liste de 1 à 10 valeurs entières de 0 à 365, comptées avant le retrait des doublons, retirés sans refus, et la rendre du plus lointain au plus proche ; il DOIT (MUST) refuser toute autre liste par une réponse 400 sur le champ `rappelsJours`, sans modifier les jours enregistrés.
Source : décisions du porteur du projet, 2026-11-16 (Q-1 de la fiche), 2026-12-12 (RAD-11) et 2026-12-24 (bornes). Statut : [EXIGENCE].

#### Scenario: RAD-12-S1 Doublons retirés
- **GIVEN** l'administrateur de l'espace E
- **WHEN** il enregistre les jours 2, 15 et 15
- **THEN** l'enregistrement est confirmé avec les jours 15 et 2, sans refus
- **AND** les jours de rappel de E sont 15 et 2

#### Scenario: RAD-12-S2 Dix valeurs
- **GIVEN** l'administrateur de l'espace E
- **WHEN** il enregistre dix jours distincts
- **THEN** l'enregistrement est confirmé avec ces dix jours

#### Scenario: RAD-12-S3 Onze valeurs
- **GIVEN** l'administrateur de l'espace E, dont les jours de rappel sont 30, 7 et 0
- **WHEN** il enregistre onze jours distincts
- **THEN** l'enregistrement est refusé par une réponse 400 qui nomme le champ `rappelsJours`
- **AND** les jours de rappel de E restent 30, 7 et 0

#### Scenario: RAD-12-S4 Liste vide
- **GIVEN** l'administrateur de l'espace E, dont les jours de rappel sont 30, 7 et 0
- **WHEN** il enregistre une liste vide
- **THEN** l'enregistrement est refusé par une réponse 400 qui nomme le champ `rappelsJours`
- **AND** les jours de rappel de E restent 30, 7 et 0

#### Scenario: RAD-12-S5 Jour 365
- **GIVEN** l'administrateur de l'espace E
- **WHEN** il enregistre le jour 365
- **THEN** l'enregistrement est confirmé avec le jour 365

#### Scenario: RAD-12-S6 Jour 366
- **GIVEN** l'administrateur de l'espace E, dont les jours de rappel sont 30, 7 et 0
- **WHEN** il enregistre le jour 366
- **THEN** l'enregistrement est refusé par une réponse 400 qui nomme le champ `rappelsJours`
- **AND** les jours de rappel de E restent 30, 7 et 0

#### Scenario: RAD-12-S7 Jour 0
- **GIVEN** l'administrateur de l'espace E
- **WHEN** il enregistre le jour 0
- **THEN** l'enregistrement est confirmé avec le jour 0

#### Scenario: RAD-12-S8 Jour négatif
- **GIVEN** l'administrateur de l'espace E, dont les jours de rappel sont 30, 7 et 0
- **WHEN** il enregistre le jour -1
- **THEN** l'enregistrement est refusé par une réponse 400 qui nomme le champ `rappelsJours`
- **AND** les jours de rappel de E restent 30, 7 et 0

#### Scenario: RAD-12-S9 Onze valeurs dont un doublon
- **GIVEN** l'administrateur de l'espace E, dont les jours de rappel sont 30, 7 et 0
- **WHEN** il enregistre onze valeurs dont dix distinctes, le jour 15 étant saisi deux fois
- **THEN** l'enregistrement est refusé par une réponse 400 qui nomme le champ `rappelsJours`
- **AND** les jours de rappel de E restent 30, 7 et 0

### Requirement: RAD-13 Accès aux jours de rappel
Le système DOIT (MUST) rendre les jours de rappel du radar d'un espace (RAD-04) à tout membre de cet espace et réserver leur remplacement à son administrateur ; il DOIT (MUST) refuser sans rien modifier le remplacement par un membre d'un autre rôle (403), et toute demande d'un appelant qui n'est pas membre de l'espace (404).
Source : SEC-0055 (Accepté) ; RAD-02 ; porteur, 2026-12-12 (RAD-11) ; revue du 2026-12-24. Statut : [EXIGENCE].

#### Scenario: RAD-13-S1 Lecture par un lecteur
- **GIVEN** un lecteur de l'espace E, pour lequel aucun réglage de rappels n'est enregistré
- **WHEN** il lit les jours de rappel de E
- **THEN** les jours 30, 7 et 0 lui sont rendus

#### Scenario: RAD-13-S2 Remplacement par un lecteur
- **GIVEN** un lecteur de l'espace E, dont les jours de rappel sont 30, 7 et 0
- **WHEN** il enregistre le jour 3
- **THEN** la demande est refusée par une réponse 403, et le refus est journalisé
- **AND** les jours de rappel de E restent 30, 7 et 0

#### Scenario: RAD-13-S3 Lecture par l'appelant d'un autre espace
- **GIVEN** un compte authentifié qui n'est pas membre de l'espace E
- **WHEN** il lit les jours de rappel de E
- **THEN** la demande est refusée par une réponse 404, et le refus est journalisé
- **AND** aucun jour de rappel de E ne lui est rendu

#### Scenario: RAD-13-S4 Remplacement par l'appelant d'un autre espace
- **GIVEN** un compte authentifié qui n'est pas membre de l'espace E, dont les jours de rappel sont 30, 7 et 0
- **WHEN** il enregistre le jour 3 pour E
- **THEN** la demande est refusée par une réponse 404, et le refus est journalisé
- **AND** les jours de rappel de E restent 30, 7 et 0

### Requirement: RAD-14 Décision sur une suggestion
Le système DOIT (MUST) appliquer au référentiel, avec l'origine `SUGGESTION`, une suggestion en attente que l'administrateur de l'espace accepte, et laisser le référentiel inchangé s'il la rejette ; il DOIT (MUST) refuser sans rien modifier une suggestion déjà décidée (409 `SUGGESTION_DECIDEE`), une décision inconnue (400), un membre non administrateur (403) et un non-membre (404).
Source : RAD-02 ; BE-0058 ; SEC-0055 (Accepté) ; revue du 2026-12-24. Statut : [EXIGENCE].

#### Scenario: RAD-14-S1 Acceptation
- **GIVEN** l'administrateur de l'espace E, PostgreSQL en ADOPT dans le référentiel de E et une suggestion en attente de le passer en HOLD
- **WHEN** il accepte la suggestion
- **THEN** la suggestion est acceptée et PostgreSQL est en HOLD dans le référentiel de E
- **AND** l'historique de PostgreSQL porte une ligne d'origine `SUGGESTION`

#### Scenario: RAD-14-S2 Rejet
- **GIVEN** l'administrateur de l'espace E, PostgreSQL en ADOPT dans le référentiel de E et une suggestion en attente de le passer en HOLD
- **WHEN** il rejette la suggestion
- **THEN** la suggestion est rejetée et n'est plus en attente
- **AND** PostgreSQL reste en ADOPT dans le référentiel de E, sans nouvelle ligne d'historique

#### Scenario: RAD-14-S3 Suggestion déjà décidée
- **GIVEN** l'administrateur de l'espace E et une suggestion de E déjà acceptée
- **WHEN** il la rejette
- **THEN** la demande est refusée par une réponse 409 de code `SUGGESTION_DECIDEE`
- **AND** la suggestion reste acceptée et le référentiel est inchangé

#### Scenario: RAD-14-S4 Décision inconnue
- **GIVEN** l'administrateur de l'espace E et une suggestion en attente
- **WHEN** il envoie la décision `REPORTER`
- **THEN** la demande est refusée par une réponse 400 qui nomme le champ `decision`
- **AND** la suggestion reste en attente et le référentiel est inchangé

#### Scenario: RAD-14-S5 Membre non administrateur
- **GIVEN** un lecteur de l'espace E et une suggestion en attente
- **WHEN** il accepte la suggestion
- **THEN** la demande est refusée par une réponse 403
- **AND** la suggestion reste en attente et le référentiel est inchangé

#### Scenario: RAD-14-S6 Appelant d'un autre espace
- **GIVEN** un compte authentifié qui n'est pas membre de l'espace E, et une suggestion en attente de E
- **WHEN** il accepte la suggestion
- **THEN** la demande est refusée par une réponse 404, et le refus est journalisé
- **AND** la suggestion reste en attente et le référentiel de E est inchangé

#### Scenario: RAD-14-S7 Suggestion d'un autre espace
- **GIVEN** l'administrateur de l'espace E et une suggestion en attente de l'espace F, dont il n'est pas membre
- **WHEN** il accepte cette suggestion par la route de l'espace E
- **THEN** la demande est refusée par une réponse 404
- **AND** la suggestion de F reste en attente et les référentiels de E et de F sont inchangés
