# Delta de spécification : abonnements-veille

## ADDED Requirements

### Requirement: ABO-12 Filtre baromètre
Le système DOIT (MUST) accepter dans un abonnement personnel un filtre `BAROMETRE` de valeur `<code ROME>:<territoire>`, DOIT (MUST) l'interpréter à chaque restitution comme les indicateurs publiés pour ce couple (EMP-05), et DOIT (MUST) le refuser dans un abonnement d'équipe ou pour un métier ou un territoire inconnu.
Source : étude « Profil emploi » du 2026-11-29 ; EMP-03, EMP-09 ; ABO-04 ; ARCH-0046 (Accepté). Statut : [PROPOSITION].

#### Scenario: ABO-12-S1 Métier inconnu
- **WHEN** un utilisateur crée un abonnement au filtre `BAROMETRE=Z9999:FR`
- **THEN** la création est refusée par une réponse 400 nommant le filtre

#### Scenario: ABO-12-S2 Abonnement d'équipe
- **WHEN** un administrateur d'espace crée un abonnement d'équipe au filtre `BAROMETRE`
- **THEN** la création est refusée par une réponse 400 nommant le filtre

#### Scenario: ABO-12-S3 Niveaux de territoire
- **GIVEN** un métier connu du référentiel des métiers
- **WHEN** un utilisateur crée des abonnements personnels au filtre `BAROMETRE` pour ce métier avec les territoires `FR` (France entière), `REG-<code>` d'une région connue et `DEP-<code>` d'un département connu
- **THEN** chaque création est acceptée

#### Scenario: ABO-12-S4 Territoire inconnu
- **GIVEN** un métier connu du référentiel des métiers
- **WHEN** un utilisateur crée un abonnement au filtre `BAROMETRE` pour ce métier et le territoire inconnu `DEP-999`
- **THEN** la création est refusée par une réponse 400 nommant le filtre
