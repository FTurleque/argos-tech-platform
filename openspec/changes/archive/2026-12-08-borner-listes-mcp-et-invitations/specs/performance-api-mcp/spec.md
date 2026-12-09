# Delta de spécification : performance-api-mcp

## ADDED Requirements

### Requirement: PERF-07 Invitations d'un espace paginées
Le système DOIT (MUST) restituer les invitations d'un espace, lues par son administrateur, par pages au format commun (PERF-03), triées par date de création puis identifiant, sans changer les invitations restituées ni leurs états.
Source : AUD-PER-41 (/docs/audit/2026-12-05/findings.md) ; ADR-0040 (Accepté) ; ACC-05. Statut : [PROPOSITION].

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
Source : AUD-PER-40 (/docs/audit/2026-12-05/findings.md) ; PERF-05 (même famille de règles). Statut : [PROPOSITION].

#### Scenario: PERF-08-S1 Paquet très touché
- **GIVEN** un paquet touché par 5 avis, puis par 50 avis, chacun avec des enrichissements
- **WHEN** l'assistant appelle `check_dependency` pour ce paquet dans chaque situation
- **THEN** le nombre de requêtes exécutées est le même dans les deux situations
- **AND** les failles rendues, leurs références et leur indicateur d'exploitation sont ceux d'avant ce changement, dans la limite de MCP-09
