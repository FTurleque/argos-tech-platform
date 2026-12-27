# performance-api-mcp Specification

## Purpose
Garantir et prouver que les consultations de l'API REST et les outils du serveur MCP répondent dans la cible de latence d'arc42, hors appels externes et IA, par une mesure automatisée, gratuite et reproductible. Fiche : [/docs/specifications/performance-api-mcp.md](/docs/specifications/performance-api-mcp.md).

## Requirements

### Requirement: PERF-01 Latence p95 des consultations API et MCP
Le système DOIT (MUST) répondre aux opérations de consultation de l'API REST et aux appels des outils du serveur MCP avec un 95e centile de latence inférieur à 500 ms, mesuré sur la pile de test locale avec le jeu de données de référence de la campagne, hors opérations qui appellent une source externe ou un modèle d'IA.
Source : décision J8 du porteur du projet (2026-11-19) ; arc42 §8 (cibles initiales) ; arc42 §10.2 Q-05 ; QS-06, QS-13. Statut : [EXIGENCE].

#### Scenario: PERF-01-S1 Campagne dans la cible
- **GIVEN** la pile de test locale démarrée avec le jeu de données de référence de la campagne
- **WHEN** la campagne de mesure appelle chaque opération de consultation retenue de l'API et chaque outil MCP
- **THEN** le rapport indique pour chaque opération un p95 inférieur à 500 ms
- **AND** la campagne se termine avec le code de sortie 0

#### Scenario: PERF-01-S2 Opération hors cible
- **GIVEN** une opération dont le p95 mesuré atteint ou dépasse 500 ms
- **WHEN** la campagne se termine
- **THEN** le rapport marque cette opération « hors cible » avec ses mesures
- **AND** la campagne se termine avec un code de sortie non nul

#### Scenario: PERF-01-S3 Opérations exclues
- **GIVEN** une opération qui appelle un modèle d'IA ou une source externe (résumé IA, synchronisation d'une source)
- **WHEN** la campagne s'exécute
- **THEN** cette opération n'est pas mesurée
- **AND** le rapport la liste parmi les opérations exclues avec le motif de l'exclusion

### Requirement: PERF-02 Campagne de mesure automatisée, gratuite et versionnée
Le dépôt DOIT (MUST) fournir une commande dédiée, hors build par défaut, qui exécute la campagne de PERF-01 avec des outils gratuits sous licence permissive, sans requête hors du poste, sur un jeu à plusieurs espaces de tailles différentes (PERF-02-S4), et produit un rapport daté (révision, environnement, jeu de données, concurrence, mesures par opération).
Source : décision J8 du porteur du projet (2026-11-19) ; GEN-0062 ; critère de sortie du sprint 10. Statut : [EXIGENCE].

#### Scenario: PERF-02-S1 Rapport produit
- **GIVEN** la pile de test locale disponible
- **WHEN** un développeur exécute la commande dédiée de la campagne
- **THEN** un rapport JSON et un rapport Markdown sont écrits, datés, avec la révision Git, l'environnement, le volume de données, la concurrence et les mesures par opération

#### Scenario: PERF-02-S2 Hors build par défaut
- **GIVEN** le dépôt dans son état courant
- **WHEN** `mvn -B -f argos-server/pom.xml verify`, `npm --prefix argos-ui test` ou `npm --prefix e2e test` s'exécute
- **THEN** la campagne de performance n'est pas lancée

#### Scenario: PERF-02-S3 Aucune requête hors du poste
- **GIVEN** la campagne en cours
- **WHEN** une requête vise un hôte hors de la boucle locale
- **THEN** la campagne échoue avec un message qui nomme l'hôte
- **AND** aucun rapport n'est présenté comme valide

#### Scenario: PERF-02-S4 Jeu de données à plusieurs espaces
- **GIVEN** la campagne lancée avec ses paramètres par défaut
- **WHEN** le jeu de données est chargé
- **THEN** il compte plusieurs espaces de tailles différentes, des abonnements `PERSONAL` par paquet et par technologie, et au moins 500 000 impacts dont une majorité résolus
- **AND** le rapport décrit chaque espace et le nombre d'impacts par état

### Requirement: PERF-03 Listes paginées au format commun
Le système DOIT (MUST) renvoyer toute liste de l'API REST dont la taille croît avec les données collectées, importées ou journalisées sous forme de page : paramètres `page` (à partir de 0) et `size` (50 par défaut, de 1 à 200), réponse portant `items`, `page`, `size` et `total`, avec un tri stable. Exceptées : recherche, alertes, fiches réglementaires, actualités web.
Source : /docs/project/audits/2026-11-21/sprints.md « Sprint 9 » (AUD-PER-10) ; arc42 §8.10 ; ARCH-0059. Statut : [EXIGENCE].

#### Scenario: PERF-03-S1 Page par défaut
- **GIVEN** 120 événements d'exploitation pour une source
- **WHEN** un exploitant demande les événements de la source sans paramètre de page
- **THEN** la réponse contient les 50 événements les plus récents, `page` = 0, `size` = 50 et `total` = 120

#### Scenario: PERF-03-S2 Taille hors bornes ramenée
- **GIVEN** une liste paginée
- **WHEN** l'appelant demande `size=1000` puis `size=0`, et `page=-3`
- **THEN** la taille appliquée vaut 200 puis 1, la page appliquée vaut 0
- **AND** la réponse indique la taille et la page appliquées

#### Scenario: PERF-03-S3 Paramètre non entier refusé
- **GIVEN** une liste paginée
- **WHEN** l'appelant demande `size=abc`
- **THEN** la réponse est 400 avec le code `DONNEE_INVALIDE` et l'attribut `size`

#### Scenario: PERF-03-S4 Pages disjointes et stables
- **GIVEN** 60 impacts d'un projet, dont plusieurs créés au même instant
- **WHEN** l'appelant lit la page 0 puis la page 1 de taille 50
- **THEN** les deux pages ne partagent aucun impact et réunissent les 60 impacts

#### Scenario: PERF-03-S5 Listes d'exploitation et d'import paginées
- **WHEN** un exploitant lit les avis mis à l'écart ou les événements d'une source, ou un membre lit les échecs d'import, les impacts ou l'inventaire d'un projet, ou les opportunités du profil artiste
- **THEN** chaque réponse est une page au format commun

#### Scenario: PERF-03-S6 Liste exceptée
- **WHEN** un utilisateur lit ses alertes avec le paramètre `limite`
- **THEN** la réponse est un tableau d'au plus `limite` alertes, sans `items`, `page`, `size` ni `total`

### Requirement: PERF-04 Dettes de version et veille par abonnements paginées
Le système DOIT (MUST) restituer les dettes de version d'un espace et la veille par abonnements de l'appelant (`GET /api/v1/me/watch`) par pages au format commun (PERF-03), triées de façon stable, sans changer les éléments restitués.
Source : AUD-PER-33 (/docs/project/audits/2026-11-28/findings.md) ; sprint 4 ; ARCH-0059 ; pagination et rupture de contrat : DÉCISION — porteur du projet, 2026-11-29, Q-1. Statut : [EXIGENCE].

#### Scenario: PERF-04-S1 Dettes d'un espace par pages
- **GIVEN** un espace dont les projets portent 70 dettes de version
- **WHEN** un membre de l'espace demande les dettes sans paramètre de page, puis la page 1
- **THEN** la première réponse contient 50 dettes, `page` = 0, `size` = 50 et `total` = 70
- **AND** la page 1 contient les 20 autres dettes, sans aucune dette commune avec la page 0

#### Scenario: PERF-04-S2 Veille par abonnements par pages
- **GIVEN** un utilisateur dont les abonnements actifs retiennent 60 avis
- **WHEN** il appelle `GET /api/v1/me/watch?size=50` puis `GET /api/v1/me/watch?page=1&size=50`
- **THEN** les deux pages ne partagent aucun avis et réunissent les 60 avis, chacun avec les abonnements qui l'ont retenu et ses impacts visibles
- **AND** `total` vaut 60 dans les deux réponses

#### Scenario: PERF-04-S3 Paramètre non entier refusé
- **WHEN** un membre appelle l'une de ces deux opérations avec `page=abc`
- **THEN** la réponse est 400 avec le code `DONNEE_INVALIDE` et l'attribut `page`

#### Scenario: PERF-04-S4 Espace d'un autre utilisateur
- **GIVEN** un utilisateur qui n'est pas membre de l'espace E
- **WHEN** il demande les dettes de E
- **THEN** la réponse est 404
- **AND** aucune dette de E n'est restituée

#### Scenario: PERF-04-S5 Réponse au format page, sans tableau
- **GIVEN** un client qui lit comme un tableau la réponse de `GET /api/v1/me/watch` ou des dettes d'un espace
- **WHEN** il appelle l'une de ces opérations
- **THEN** la réponse est un objet `{items, page, size, total}` et non un tableau
- **AND** la vue radar de l'IHM affiche les dettes par pages avec leur total

### Requirement: PERF-05 Lectures d'impacts par projet bornées
Le système DOIT (MUST) produire le décompte par niveau et les alertes MCP d'un projet sans lire plus de lignes d'impact que le résultat restitué ; un filtre `PROJECT` d'abonnement NE DOIT PAS (MUST NOT) retenir plus de signaux que les autres critères.
Source : AUD-PER-33, réserve d'AUD-PER-10 (/docs/project/audits/2026-11-28/findings.md) ; sprint 4 ; ordre des alertes d'un projet : DÉCISION — porteur du projet, 2026-11-29, Q-2. Statut : [EXIGENCE].

#### Scenario: PERF-05-S1 Décompte par niveau inchangé
- **GIVEN** un projet visible de l'appelant avec 1 000 impacts actifs répartis entre les niveaux `EXACT`, `PROBABLE` et `A_VERIFIER`, et des impacts `résolu` et `écarté`
- **WHEN** son assistant appelle `get_project_context` pour ce projet
- **THEN** le décompte par niveau est celui des seuls impacts `ouvert` et `confirmé` du projet
- **AND** la base ne transmet au serveur qu'une ligne par niveau présent

#### Scenario: PERF-05-S2 Alertes d'un projet limitées à la lecture
- **GIVEN** un projet visible de l'appelant avec 1 000 impacts actifs
- **WHEN** son assistant appelle `get_security_alerts` avec ce projet et `limit` = 5
- **THEN** la réponse contient les 5 impacts actifs du projet les plus récemment mis à jour, par date de mise à jour décroissante puis identifiant, comme `get_security_alerts` sans projet
- **AND** la base ne transmet au serveur que ces 5 impacts

#### Scenario: PERF-05-S3 Filtre PROJECT borné
- **GIVEN** un abonnement dont le seul filtre est `PROJECT` sur un projet visible impacté par 150 signaux distincts
- **WHEN** l'utilisateur consulte `GET /api/v1/me/watch` ou, pour un abonnement `PERSONAL`, « Ma veille »
- **THEN** l'abonnement retient au plus 100 signaux, les plus récemment modifiés parmi ceux qui impactent le projet
- **AND** un projet hors des espaces de l'appelant ne retient aucun signal

#### Scenario: PERF-05-S4 Projet hors périmètre
- **GIVEN** un projet d'un espace dont l'appelant n'est pas membre
- **WHEN** son assistant appelle `get_project_context` ou `get_security_alerts` pour ce projet
- **THEN** le projet est signalé comme introuvable
- **AND** aucun décompte ni aucun impact n'est restitué

### Requirement: PERF-06 Historique des standards et suggestions paginés
Le système DOIT (MUST) restituer l'historique d'une technologie du référentiel et les suggestions de l'IA d'un espace par pages au format commun (PERF-03), triées de façon stable, sans changer les éléments restitués. La page des suggestions DOIT (MUST) porter le nombre de suggestions en attente de l'espace.
Source : ARCH-0059 (Accepté ; remplace ADR-0040) ; DÉCISION — porteur du projet, 2026-12-01. Statut : [EXIGENCE].

#### Scenario: PERF-06-S1 Historique par pages
- **GIVEN** une technologie du référentiel qui porte trois valeurs successives
- **WHEN** un membre demande son historique avec `size=2`, puis la page 1
- **THEN** la première page contient les deux valeurs les plus récentes et `total` = 3
- **AND** la page 1 contient la valeur la plus ancienne

#### Scenario: PERF-06-S2 Suggestions par pages, en attente d'abord
- **GIVEN** un espace qui porte une suggestion décidée et deux suggestions en attente
- **WHEN** un membre demande les suggestions avec `size=2`
- **THEN** la page contient les deux suggestions en attente, `total` = 3 et `enAttente` = 2

#### Scenario: PERF-06-S3 Réponse d'une décision
- **WHEN** un administrateur accepte ou rejette une suggestion en attente
- **THEN** la réponse est la page des suggestions au même format, `enAttente` diminué de 1

#### Scenario: PERF-06-S4 Paramètre non entier refusé
- **WHEN** un membre appelle l'une de ces deux listes avec `page=abc`
- **THEN** la réponse est 400 avec le code `DONNEE_INVALIDE` et l'attribut `page`

### Requirement: PERF-07 Invitations d'un espace paginées
Le système DOIT (MUST) restituer les invitations d'un espace, lues par son administrateur, par pages au format commun (PERF-03), triées par date de création puis identifiant, sans changer les invitations restituées ni leurs états.
Source : AUD-PER-41 (/docs/project/audits/2026-12-05/findings.md) ; ARCH-0059 (Accepté) ; ACC-05. Statut : [EXIGENCE].

#### Scenario: PERF-07-S1 Invitations par pages
- **GIVEN** un espace qui porte 60 invitations, en attente, acceptées, révoquées ou expirées
- **WHEN** son administrateur demande les invitations sans paramètre de page, puis la page 1
- **THEN** la première réponse contient 50 invitations, `page` = 0, `size` = 50 et `total` = 60
- **AND** la page 1 contient les 10 autres, sans invitation commune avec la page 0

#### Scenario: PERF-07-S2 Paramètre non entier refusé
- **WHEN** l'administrateur demande les invitations avec `size=abc`
- **THEN** la réponse est 400 avec le code `DONNEE_INVALIDE` et l'attribut `size`

#### Scenario: PERF-07-S3 Non-administrateur refusé
- **GIVEN** un contributeur de l'espace
- **WHEN** il demande les invitations de l'espace
- **THEN** l'accès est refusé comme avant la pagination
- **AND** aucune invitation n'est restituée

#### Scenario: PERF-07-S4 Réponse au format page, sans tableau
- **GIVEN** un client qui lisait un tableau d'invitations
- **WHEN** il appelle la liste après ce changement
- **THEN** la réponse est un objet `{items, page, size, total}` et non un tableau

### Requirement: PERF-08 Lectures de check_dependency indépendantes du nombre d'avis
Le système DOIT (MUST) produire la réponse de `check_dependency` par un nombre de lectures de la base qui ne dépend pas du nombre d'avis touchant le paquet, enrichissements et indicateur d'exploitation compris.
Source : AUD-PER-40 (/docs/project/audits/2026-12-05/findings.md) ; PERF-05 (même famille de règles). Statut : [EXIGENCE].

#### Scenario: PERF-08-S1 Paquet très touché
- **GIVEN** un paquet touché par 5 avis, puis par 50 avis, chacun avec des enrichissements
- **WHEN** l'assistant appelle `check_dependency` pour ce paquet dans chaque situation
- **THEN** le nombre de requêtes exécutées est le même dans les deux situations
- **AND** les failles rendues, leurs références et leur indicateur d'exploitation sont ceux d'avant ce changement, dans la limite de MCP-09
