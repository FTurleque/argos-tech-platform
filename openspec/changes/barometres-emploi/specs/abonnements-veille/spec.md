# Delta de spécification : abonnements-veille

## ADDED Requirements

### Requirement: ABO-12 Filtre baromètre
Le système DOIT (MUST) accepter dans un abonnement personnel un filtre `BAROMETRE` dont la valeur est `<code ROME>:<territoire>`, le territoire valant `FR` pour la France entière, `REG-<code>` pour une région ou `DEP-<code>` pour un département, DOIT (MUST) l'interpréter à chaque restitution comme les indicateurs publiés pour ce couple (EMP-05), et DOIT (MUST) refuser un filtre `BAROMETRE` dans un abonnement d'équipe ou pour un métier ou un territoire inconnu.
Source : étude « Profil emploi » du 2026-11-29 ; EMP-03, EMP-09 ; ABO-04 ; ADR-0046 (Proposé). Statut : [PROPOSITION].

#### Scenario: ABO-12-S1 Métier inconnu
- **WHEN** un utilisateur crée un abonnement au filtre `BAROMETRE=Z9999:FR`
- **THEN** la création est refusée par une réponse 400 nommant le filtre

#### Scenario: ABO-12-S2 Abonnement d'équipe
- **WHEN** un administrateur d'espace crée un abonnement d'équipe au filtre `BAROMETRE`
- **THEN** la création est refusée par une réponse 400 nommant le filtre
