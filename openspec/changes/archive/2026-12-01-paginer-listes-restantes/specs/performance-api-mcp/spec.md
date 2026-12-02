# Delta de spécification : performance-api-mcp

## ADDED Requirements

### Requirement: PERF-04 Dettes de version et veille par abonnements paginées
Le système DOIT (MUST) restituer les dettes de version d'un espace et la veille par abonnements de l'appelant (`GET /api/v1/me/watch`) par pages au format commun (PERF-03), triées de façon stable, sans changer les éléments restitués.
Source : AUD-PER-33 (/docs/audit/2026-11-28/findings.md) ; sprint 4 ; ADR-0040 (Proposé) ; pagination et rupture de contrat : DÉCISION — porteur du projet, 2026-11-29, Q-1. Statut : [PROPOSITION].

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
- **THEN** la réponse est 404, comme avant la pagination
- **AND** aucune dette de E n'est restituée

#### Scenario: PERF-04-S5 Réponse au format page, sans tableau
- **GIVEN** un client qui appelait `GET /api/v1/me/watch` ou les dettes d'un espace et lisait un tableau
- **WHEN** il appelle l'une de ces opérations après ce changement
- **THEN** la réponse est un objet `{items, page, size, total}` et non un tableau
- **AND** la vue radar de l'IHM affiche les dettes par pages avec leur total

### Requirement: PERF-05 Lectures d'impacts par projet bornées
Le système DOIT (MUST) produire le décompte par niveau et les alertes MCP d'un projet sans lire plus de lignes d'impact que le résultat restitué ; un filtre `PROJECT` d'abonnement NE DOIT PAS (MUST NOT) retenir plus de signaux que les autres critères.
Source : AUD-PER-33, réserve d'AUD-PER-10 (/docs/audit/2026-11-28/findings.md) ; sprint 4 ; ordre des alertes d'un projet : DÉCISION — porteur du projet, 2026-11-29, Q-2. Statut : [PROPOSITION].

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
- **THEN** le projet est signalé comme introuvable, comme avant ce changement
- **AND** aucun décompte ni aucun impact n'est restitué
