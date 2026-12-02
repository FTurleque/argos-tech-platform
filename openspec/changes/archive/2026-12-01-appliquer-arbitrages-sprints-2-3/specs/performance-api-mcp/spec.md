# Delta de spécification : performance-api-mcp

## ADDED Requirements

### Requirement: PERF-06 Historique des standards et suggestions paginés
Le système DOIT (MUST) restituer l'historique d'une technologie du référentiel et les suggestions de l'IA d'un espace par pages au format commun (PERF-03), triées de façon stable, sans changer les éléments restitués. La page des suggestions DOIT (MUST) porter le nombre de suggestions en attente de l'espace.
Source : ADR-0040 ; DÉCISION — porteur du projet, 2026-12-01.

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
