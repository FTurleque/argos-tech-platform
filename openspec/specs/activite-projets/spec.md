# activite-projets Specification

## Purpose
Donner une vue factuelle de l'activité des projets, chiffrée seulement quand un dénominateur existe, sans jamais mesurer les personnes. Fiche : [/docs/specifications/activite-projets.md](/docs/specifications/activite-projets.md).

## Requirements

### Requirement: PIN-01 Indicateurs factuels par projet
Le système DOIT (MUST) présenter pour un projet relié à un dépôt le nombre de tickets ouverts et fermés, de demandes de fusion ouvertes et fusionnées, l'état des jalons, les résultats des pipelines et les versions publiées sur une période.
Source : baseline v2.3 §2.4 ; arc42 §6.2. Statut : [EXIGENCE].

#### Scenario: PIN-01-S1 Projet relié
- **GIVEN** un projet relié à un dépôt GitHub
- **WHEN** l'utilisateur consulte son activité sur 30 jours
- **THEN** les compteurs de tickets, demandes de fusion, jalons, pipelines et versions sont affichés avec leur période

#### Scenario: PIN-01-S2 Appelant d'un autre espace
- **GIVEN** un projet de l'espace A dont l'activité a été collectée, et un utilisateur membre de l'espace B seulement
- **WHEN** cet utilisateur consulte l'activité du projet
- **THEN** la réponse est 404 et ne contient aucun indicateur
- **AND** le refus est journalisé avec le motif `NON_MEMBRE`

#### Scenario: PIN-01-S3 Période aux bornes
- **GIVEN** un projet dont l'activité a été collectée
- **WHEN** un membre de son espace consulte l'activité avec `jours=1`, puis avec `jours=397`
- **THEN** chaque réponse est 200 et porte une période de 1 jour, puis de 397 jours

#### Scenario: PIN-01-S4 Période hors bornes
- **GIVEN** un projet dont l'activité a été collectée
- **WHEN** un membre de son espace consulte l'activité avec `jours=0`, ou avec `jours=398`
- **THEN** la réponse est 400 `PERIODE_INVALIDE` et ne contient aucun indicateur

### Requirement: PIN-02 Pourcentage avec dénominateur explicite
Le système NE DOIT PAS (MUST NOT) afficher de pourcentage d'avancement sans dénominateur explicite, et NE DOIT PAS (MUST NOT) laisser l'IA calculer un indicateur.
Source : risque R-02 ; baseline v2.3 §2.4. Statut : [EXIGENCE].

#### Scenario: PIN-02-S1 Jalon avec total connu
- **WHEN** un jalon compte 27 tickets fermés sur 30
- **THEN** l'avancement est affiché « 27 sur 30 (90 %) »

#### Scenario: PIN-02-S2 Pas de dénominateur
- **WHEN** un projet n'a pas de jalon
- **THEN** aucun pourcentage d'avancement n'est affiché

### Requirement: PIN-03 Aucune mesure individuelle
Le système NE DOIT PAS (MUST NOT) produire, afficher ou exporter d'indicateur par personne ni de classement de personnes.
Source : risque R-09. Statut : [EXIGENCE].

#### Scenario: PIN-03-S1 Demande par personne
- **WHEN** un utilisateur cherche les indicateurs d'un contributeur précis
- **THEN** aucun indicateur par personne n'est disponible

### Requirement: PIN-04 Synthèse IA marquée
Le système DOIT (MUST) marquer comme produite par l'IA toute synthèse de l'activité et la fonder uniquement sur les indicateurs factuels affichés.
Source : IAG-05 ; baseline v2.3 §2.4. Statut : [EXIGENCE].

#### Scenario: PIN-04-S1 Synthèse affichée
- **WHEN** une synthèse de l'activité d'un projet est affichée
- **THEN** elle porte la mention « produite par l'IA » et renvoie aux indicateurs dont elle découle

#### Scenario: PIN-04-S2 Aucune collecte réussie
- **GIVEN** un projet dont aucune collecte d'activité n'a réussi
- **WHEN** un membre de son espace demande la synthèse
- **THEN** la réponse est 200 avec l'état `SANS_DONNEES`, sans texte, et la mention « produite par l'IA »
- **AND** le modèle d'IA ne reçoit aucun appel

#### Scenario: PIN-04-S3 Texte fondé sur un chiffre absent
- **GIVEN** un projet dont l'activité a été collectée, et un modèle d'IA qui rend un texte citant un nombre absent des indicateurs affichés
- **WHEN** un membre de l'espace demande la synthèse
- **THEN** la réponse est 200 avec l'état `REFUSEE`, sans texte

#### Scenario: PIN-04-S4 Modèle d'IA indisponible
- **GIVEN** un projet dont l'activité a été collectée, et un modèle d'IA absent, en erreur ou plus lent que le délai configuré
- **WHEN** un membre de l'espace demande la synthèse
- **THEN** la réponse est 200 avec l'état `INDISPONIBLE`, sans texte
- **AND** les indicateurs du projet restent consultables

#### Scenario: PIN-04-S5 Plafond d'appels à l'IA atteint
- **GIVEN** un projet dont l'activité a été collectée, et un plafond d'appels à l'IA atteint
- **WHEN** un membre de l'espace demande la synthèse
- **THEN** la réponse est 200 avec l'état `PLAFOND_ATTEINT`, sans texte
- **AND** le modèle d'IA ne reçoit aucun appel

#### Scenario: PIN-04-S6 Appelant d'un autre espace
- **GIVEN** un projet de l'espace A dont l'activité a été collectée, et un utilisateur membre de l'espace B seulement
- **WHEN** cet utilisateur demande la synthèse du projet
- **THEN** la réponse est 404, sans synthèse ni indicateur
- **AND** le modèle d'IA ne reçoit aucun appel

### Requirement: PIN-05 Connexion en lecture seule et quotas
Le système DOIT (MUST) se connecter aux dépôts avec un jeton en lecture seule et, en cas de quota d'API épuisé, reporter la collecte en indiquant l'âge des données affichées.
Source : risque R-14 ; arc42 §6.3. Statut : [EXIGENCE].

#### Scenario: PIN-05-S1 Quota épuisé
- **GIVEN** le quota d'API GitHub épuisé
- **WHEN** la collecte d'activité s'exécute
- **THEN** elle est reportée après la réinitialisation du quota
- **AND** les indicateurs affichés indiquent la date de leur dernière mise à jour

### Requirement: PIN-06 Collecte immédiate de l'activité d'un projet
Le système DOIT (MUST) permettre à un contributeur ou à un administrateur de l'espace d'un projet de lancer, par l'API et l'IHM, la collecte immédiate de l'activité de ce projet, avec les mêmes règles de lecture seule et de quotas que la collecte planifiée (PIN-05).
Source : AUD-QUA-17 ; PIN-05. Statut : [EXIGENCE].

#### Scenario: PIN-06-S1 Collecte d'un projet doté d'un dépôt
- **GIVEN** un projet rattaché à un dépôt dont la forge répond
- **WHEN** un contributeur de l'espace lance la collecte immédiate
- **THEN** la réponse donne l'issue `A_JOUR` et les indicateurs d'activité du projet sont mis à jour

#### Scenario: PIN-06-S2 Projet sans dépôt ou quota épuisé
- **GIVEN** un projet sans dépôt, ou une forge dont le quota est épuisé
- **WHEN** un contributeur lance la collecte immédiate
- **THEN** la réponse donne l'issue `SANS_DEPOT` ou `REPORTEE_QUOTA` et les indicateurs existants sont conservés

#### Scenario: PIN-06-S3 Lecteur ou non-membre
- **GIVEN** un lecteur de l'espace du projet, ou un utilisateur non membre
- **WHEN** il lance la collecte immédiate
- **THEN** la réponse est 403 pour le lecteur et 404 pour le non-membre, refus journalisés

#### Scenario: PIN-06-S4 Quota épuisé à la demande
- **GIVEN** un projet dont l'activité a déjà été collectée, et une forge dont le quota est épuisé
- **WHEN** un contributeur de l'espace lance la collecte immédiate
- **THEN** la réponse est 200 avec l'issue `REPORTEE_QUOTA`
- **AND** la consultation de l'activité donne l'état `REPORTEE_QUOTA`, les compteurs d'avant la demande et une date de dernière mise à jour inchangée

#### Scenario: PIN-06-S5 Erreur de la forge à la demande
- **GIVEN** un projet dont l'activité a déjà été collectée, et une forge qui répond par une erreur autre qu'un quota épuisé
- **WHEN** un contributeur de l'espace lance la collecte immédiate
- **THEN** la réponse est 200 avec l'issue `ECHEC`
- **AND** la consultation de l'activité donne l'état `ECHEC`, un motif sans jeton, les compteurs d'avant la demande et une date de dernière mise à jour inchangée

#### Scenario: PIN-06-S6 Projet inexistant
- **GIVEN** un identifiant qui ne désigne aucun projet
- **WHEN** un utilisateur authentifié lance la collecte immédiate de ce projet
- **THEN** la réponse est 404 et aucune forge ne reçoit de requête

### Requirement: PIN-07 Activité lue pour les seuls propriétaires admis
Le système NE DOIT PAS (MUST NOT) interroger une forge dotée d'un jeton du serveur pour collecter, en planifié ou immédiatement, l'activité d'un dépôt dont le propriétaire n'est pas admis par l'exploitant pour cette forge ; il DOIT (MUST) alors conserver les indicateurs existants du projet.
Source : AUD-SEC-34 (/docs/project/audits/2026-11-28/findings.md) ; PIN-05 ; INV-15 ; porteur du projet, 2026-11-29, Q-1 à Q-3. Statut : [EXIGENCE].

#### Scenario: PIN-07-S1 Collecte immédiate d'un dépôt non admis
- **GIVEN** un projet dont le dépôt principal a un propriétaire absent des propriétaires admis d'une forge dotée d'un jeton
- **WHEN** un contributeur de l'espace lance la collecte immédiate
- **THEN** la réponse donne l'issue `NON_ADMIS`
- **AND** la forge ne reçoit aucune requête et les indicateurs existants sont conservés

#### Scenario: PIN-07-S2 Collecte planifiée
- **GIVEN** deux projets, l'un rattaché à un dépôt admis, l'autre à un dépôt non admis, sur une forge dotée d'un jeton
- **WHEN** la collecte planifiée s'exécute
- **THEN** l'activité du premier projet est mise à jour
- **AND** aucune requête n'est émise pour le dépôt non admis et le refus est journalisé sans le jeton

### Requirement: PIN-08 Débit des collectes immédiates limité par compte
Le système DOIT (MUST) limiter à 6 par compte, valeur par défaut du débit configuré, sur une fenêtre glissante d'une minute, les demandes de collecte immédiate de l'activité, tous projets confondus ; au-delà, il DOIT (MUST) répondre 429 `LIMITE_DEBIT` sans interroger la forge.
Source : décision du porteur du projet, 2026-12-24 (/docs/specifications/revue-2026-12-24.md, « Décisions du porteur ») ; PIN-06. Statut : [EXIGENCE].

#### Scenario: PIN-08-S1 Sixième collecte de la minute
- **GIVEN** un débit réglé à 6 par minute (`argos.forges.debit.requetes-par-minute`)
- **AND** un contributeur qui a lancé 5 collectes immédiates depuis moins d'une minute, quelle qu'en soit l'issue
- **WHEN** il lance une sixième collecte immédiate
- **THEN** la réponse est 200 avec l'issue de la collecte

#### Scenario: PIN-08-S2 Septième collecte de la minute
- **GIVEN** un débit réglé à 6 par minute et un contributeur qui a lancé 6 collectes immédiates depuis moins d'une minute
- **WHEN** il lance une septième collecte immédiate
- **THEN** la réponse est 429 `LIMITE_DEBIT` avec l'en-tête `Retry-After: 60`
- **AND** la forge ne reçoit aucune requête, l'état de collecte et les indicateurs du projet sont inchangés
- **AND** le refus est journalisé avec le motif `LIMITE_DEBIT`

#### Scenario: PIN-08-S3 Débit par compte
- **GIVEN** un premier contributeur qui a atteint le débit configuré
- **WHEN** un second contributeur du même espace lance la collecte immédiate du même projet
- **THEN** la collecte du second contributeur est traitée et sa réponse est 200

#### Scenario: PIN-08-S4 Projets confondus
- **GIVEN** un débit réglé à 6 par minute et un contributeur qui a lancé dans la minute 6 collectes immédiates réparties sur plusieurs projets
- **WHEN** il lance la collecte immédiate d'un projet qu'il n'a pas encore collecté
- **THEN** la réponse est 429 `LIMITE_DEBIT`

#### Scenario: PIN-08-S5 Débit retrouvé
- **GIVEN** un contributeur refusé pour débit atteint
- **WHEN** il lance une collecte immédiate une minute ou plus après la plus ancienne de ses 6 collectes comptées
- **THEN** la collecte est traitée et sa réponse est 200

#### Scenario: PIN-08-S6 Lecteur ou appelant d'un autre espace
- **GIVEN** un débit réglé à 6 par minute
- **AND** un lecteur de l'espace du projet, ou un utilisateur membre d'un autre espace seulement, dont 6 demandes de collecte immédiate viennent d'être refusées
- **WHEN** il lance une septième demande dans la minute
- **THEN** la réponse reste 403 pour le lecteur et 404 pour l'utilisateur de l'autre espace, jamais 429
- **AND** aucune de ces demandes n'est comptée dans le débit

#### Scenario: PIN-08-S7 Compteur distinct de celui des imports d'inventaire
- **GIVEN** un débit réglé à 6 par minute et un contributeur qui a fait 6 imports manuels d'inventaire dans la minute (INV-16)
- **WHEN** il lance une collecte immédiate de l'activité
- **THEN** la collecte est traitée et sa réponse est 200

### Requirement: PIN-09 Historique de l'activité conservé 13 mois
Le système DOIT (MUST) supprimer chaque jour les compteurs d'activité dont le jour précède de plus de 13 mois le jour courant, et les jalons relevés avant cette limite ; il NE DOIT PAS (MUST NOT) supprimer un compteur daté de 13 mois exactement ou plus récent.
Source : décision du porteur du projet, 2026-11-16, Q-2 (/docs/specifications/activite-projets.md, « Questions ouvertes ») ; revue du 2026-12-24. Statut : [EXIGENCE].

#### Scenario: PIN-09-S1 Compteur de 13 mois exactement
- **GIVEN** une conservation réglée à 13 mois (`argos.activite.conservation-mois`) et un compteur daté du 16 octobre 2025
- **WHEN** la suppression quotidienne s'exécute le 16 novembre 2026
- **THEN** le compteur du 16 octobre 2025 est conservé

#### Scenario: PIN-09-S2 Compteur de 13 mois et un jour
- **GIVEN** une conservation réglée à 13 mois et un compteur daté du 15 octobre 2025
- **WHEN** la suppression quotidienne s'exécute le 16 novembre 2026
- **THEN** le compteur du 15 octobre 2025 est supprimé
- **AND** le premier jour couvert affiché pour le projet devient le 16 octobre 2025

#### Scenario: PIN-09-S3 Jalons anciens et récents
- **GIVEN** un jalon relevé en septembre 2025 et un jalon relevé le 15 novembre 2026
- **WHEN** la suppression quotidienne s'exécute le 16 novembre 2026
- **THEN** le jalon relevé en septembre 2025 est supprimé et le jalon relevé le 15 novembre 2026 est conservé

#### Scenario: PIN-09-S4 Suppression rejouée
- **GIVEN** une suppression quotidienne déjà exécutée le 16 novembre 2026
- **WHEN** elle s'exécute de nouveau le même jour
- **THEN** aucune ligne de plus n'est supprimée

### Requirement: PIN-10 Débit des demandes de synthèse limité par compte
Le système DOIT (MUST) limiter à 10 par compte, valeur par défaut du débit configuré, sur une fenêtre glissante d'une minute, les demandes de synthèse de l'activité, tous projets confondus ; au-delà, il DOIT (MUST) répondre 429 `LIMITE_DEBIT` sans appeler le modèle d'IA.
Source : décision du porteur du projet, 2026-12-24 (/docs/specifications/revue-2026-12-24.md, « Décisions du porteur ») ; PIN-04. Statut : [EXIGENCE].

#### Scenario: PIN-10-S1 Dixième synthèse de la minute
- **GIVEN** un débit réglé à 10 par minute (`argos.activite.synthese.debit.requetes-par-minute`)
- **AND** un membre qui a demandé 9 synthèses depuis moins d'une minute, quel qu'en soit l'état
- **WHEN** il demande une dixième synthèse
- **THEN** la réponse est 200 avec la synthèse et son état

#### Scenario: PIN-10-S2 Onzième synthèse de la minute
- **GIVEN** un débit réglé à 10 par minute et un membre qui a demandé 10 synthèses depuis moins d'une minute
- **WHEN** il demande une onzième synthèse
- **THEN** la réponse est 429 `LIMITE_DEBIT` avec l'en-tête `Retry-After: 60`
- **AND** le modèle d'IA ne reçoit aucun appel
- **AND** le refus est journalisé avec le motif `LIMITE_DEBIT`

#### Scenario: PIN-10-S3 Débit par compte
- **GIVEN** un premier membre qui a atteint le débit configuré
- **WHEN** un second membre du même espace demande la synthèse du même projet
- **THEN** la demande du second membre est traitée et sa réponse est 200

#### Scenario: PIN-10-S4 Projets confondus
- **GIVEN** un débit réglé à 10 par minute et un membre qui a demandé dans la minute 10 synthèses réparties sur plusieurs projets
- **WHEN** il demande la synthèse d'un projet qu'il n'a pas encore consulté
- **THEN** la réponse est 429 `LIMITE_DEBIT`

#### Scenario: PIN-10-S5 Débit retrouvé
- **GIVEN** un membre refusé pour débit atteint
- **WHEN** il demande une synthèse une minute ou plus après la plus ancienne de ses 10 demandes comptées
- **THEN** la demande est traitée et sa réponse est 200

#### Scenario: PIN-10-S6 Appelant d'un autre espace ou période hors bornes
- **GIVEN** un débit réglé à 10 par minute
- **AND** un utilisateur membre d'un autre espace seulement, ou un membre qui demande `jours=0`, dont 10 demandes de synthèse viennent d'être refusées
- **WHEN** il fait une onzième demande dans la minute
- **THEN** la réponse reste 404 pour l'utilisateur de l'autre espace et 400 `PERIODE_INVALIDE` pour la période hors bornes, jamais 429
- **AND** aucune de ces demandes n'est comptée dans le débit

#### Scenario: PIN-10-S7 Compteur distinct de celui des collectes immédiates
- **GIVEN** un contributeur qui a atteint le débit des synthèses
- **WHEN** il lance une collecte immédiate de l'activité (PIN-08)
- **THEN** la collecte est traitée et sa réponse est 200

### Requirement: PIN-11 Reprise de la collecte planifiée après une panne
Le système DOIT (MUST), quand la collecte planifiée d'un projet échoue sur une panne d'accès aux données ou une erreur imprévue, compter un échec, collecter les autres projets échus du passage et laisser ce projet échu, sans état `ECHEC` ni échéance reportée : le passage suivant, une heure plus tard à la cadence par défaut, le reprend.
Source : décision du porteur du projet, 2026-12-24 ; arc42 §8.5 ; PIN-05. Statut : [EXIGENCE].

#### Scenario: PIN-11-S1 Erreur imprévue pour un projet
- **GIVEN** deux projets échus d'une même forge, la lecture du dépôt du premier levant une erreur imprévue
- **WHEN** un passage planifié s'exécute
- **THEN** le second projet est collecté, le passage compte un échec et relance l'erreur à sa fin
- **AND** l'état de collecte et l'échéance du premier projet sont inchangés

#### Scenario: PIN-11-S2 Reprise au passage suivant
- **GIVEN** le premier projet du scénario précédent, la lecture de son dépôt ne levant plus d'erreur
- **WHEN** le passage suivant s'exécute, une heure plus tard (`argos.activite.cadence=1h`)
- **THEN** ce projet est collecté et son état de collecte est `A_JOUR`

#### Scenario: PIN-11-S3 Panne d'accès aux données
- **GIVEN** un projet échu dont la collecte échoue sur une panne d'accès aux données
- **WHEN** un passage planifié s'exécute
- **THEN** le passage compte un échec, sans relancer d'erreur, et n'enregistre pour ce projet ni état `ECHEC` ni échéance reportée
- **AND** chaque passage suivant reprend ce projet tant que la panne dure
