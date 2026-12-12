# Delta de spécification : recherche-veille

## ADDED Requirements

### Requirement: RCH-08 Sujets à suivre dans la recherche
La page « Recherche » DOIT (MUST) chercher d'un même champ les sujets du catalogue et les éléments de veille, et présenter d'abord une section « Sujets à suivre », avec le bouton de suivi de chaque sujet (SUJ-03), puis une section « Éléments de veille » avec les filtres de RCH-02. Chaque section DOIT (MUST) annoncer son nombre de résultats, et une section vide le dire sans masquer l'autre.
Source : porteur du projet, 2026-12-11 ; SUJ-02-S2 ; RCH-01. Statut : [EXIGENCE].

#### Scenario: RCH-08-S1 Sujet et éléments trouvés
- **GIVEN** le sujet `java` au catalogue et des avis qui mentionnent « java »
- **WHEN** l'utilisateur recherche « java »
- **THEN** la section « Sujets à suivre » montre `java` avec son bouton « Suivre »
- **AND** la section « Éléments de veille » montre les avis, les plus pertinents en premier

#### Scenario: RCH-08-S2 Suivre depuis la recherche
- **WHEN** l'utilisateur active « Suivre » sur `java` dans les résultats
- **THEN** le sujet est suivi (SUJ-03) et son bouton devient « Suivi », sans relancer la recherche

#### Scenario: RCH-08-S3 Aucun sujet
- **WHEN** l'utilisateur recherche « Oracle correctif »
- **THEN** la section « Sujets à suivre » indique qu'aucun sujet ne correspond
- **AND** la section « Éléments de veille » restitue ses résultats
