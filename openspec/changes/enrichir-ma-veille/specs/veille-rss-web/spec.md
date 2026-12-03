# Delta de spécification : veille-rss-web

## ADDED Requirements

### Requirement: WEB-08 Thème d'une source
Le système DOIT (MUST) permettre de ranger une source web dans un thème nommé librement, et de le changer ou de l'enlever. Seul le propriétaire d'une source personnelle, ou un administrateur de l'espace d'une source d'espace, le peut. Un thème n'accorde aucun droit.
Source : décision du porteur (2026-12-03) ; ADR-0016. Statut : [PROPOSITION].

#### Scenario: WEB-08-S1 Ranger une source
- **GIVEN** une source personnelle sans thème
- **WHEN** son propriétaire la range dans « IA »
- **THEN** ses actualités, anciennes comme nouvelles, relèvent du thème « IA »

#### Scenario: WEB-08-S2 Rôle insuffisant
- **GIVEN** une source d'espace
- **WHEN** un membre non administrateur tente d'en changer le thème
- **THEN** la demande est refusée (403)
- **AND** le thème est inchangé

#### Scenario: WEB-08-S3 Source hors de portée
- **WHEN** un utilisateur vise la source personnelle d'un autre compte
- **THEN** la réponse est 404 et rien n'est modifié

#### Scenario: WEB-08-S4 Nom refusé
- **WHEN** le nom proposé est vide ou dépasse la longueur admise
- **THEN** la réponse est 400 avec le code `DONNEE_INVALIDE`
- **AND** le thème est inchangé
