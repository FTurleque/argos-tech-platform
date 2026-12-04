# Delta de spécification : abonnements-veille

## ADDED Requirements

### Requirement: ABO-11 Filtre entité
Le système DOIT (MUST) accepter dans un abonnement personnel un filtre `ENTITE` dont la valeur est un identifiant `<source>:<identifiant>` (ENT-01) et dont les options sont les types d'événements, le territoire (code pays ISO 3166-1) et, pour une personne, les fonctions, DOIT (MUST) l'interpréter à chaque restitution comme les événements et articles rattachés à l'entité qui respectent ses options, et DOIT (MUST) refuser un filtre `ENTITE` dans un abonnement d'équipe.
Source : catalogue étendu du 2026-11-29 ; ENT-03 ; ABO-04 ; ADR-0045 (Proposé). Statut : [PROPOSITION].

#### Scenario: ABO-11-S1 Options appliquées
- **GIVEN** un abonnement `ENTITE=tmdb-film:348` avec le territoire `FR` et le seul type « Sorties »
- **WHEN** l'abonnement est restitué
- **THEN** seules les sorties en France de ce film sont retenues

#### Scenario: ABO-11-S2 Abonnement d'équipe
- **WHEN** un administrateur d'espace crée un abonnement d'équipe au filtre `ENTITE`
- **THEN** la création est refusée par une réponse 400 nommant le filtre

#### Scenario: ABO-11-S3 Identifiant mal formé
- **WHEN** un utilisateur crée un abonnement au filtre `ENTITE=star-wars`
- **THEN** la création est refusée par une réponse 400 nommant le filtre
