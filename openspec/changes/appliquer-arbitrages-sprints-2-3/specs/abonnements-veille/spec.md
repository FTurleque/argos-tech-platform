# Delta de spécification : abonnements-veille

## ADDED Requirements

### Requirement: ABO-09 Création d'un abonnement d'équipe refusée au non-membre
Le système DOIT (MUST) répondre 404 à la création d'un abonnement `TEAM` demandée par un compte qui n'est pas membre de l'espace, que l'espace existe ou non, et 403 à un membre non administrateur ; chaque refus est journalisé et aucun abonnement n'est créé.
Source : convention des refus (`comptes-acces`) ; DÉCISION — porteur du projet, 2026-12-01.

#### Scenario: ABO-09-S1 Non-membre
- **GIVEN** un compte qui n'est pas membre de l'espace E
- **WHEN** il demande un abonnement `TEAM` pour E, ou pour un identifiant d'espace inconnu
- **THEN** la réponse est 404 et aucun abonnement n'est créé

#### Scenario: ABO-09-S2 Membre non administrateur
- **GIVEN** un lecteur de l'espace E
- **WHEN** il demande un abonnement `TEAM` pour E
- **THEN** la réponse est 403 et aucun abonnement n'est créé
