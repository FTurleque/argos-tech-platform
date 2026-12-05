# Delta de spécification : abonnements-veille

## ADDED Requirements

### Requirement: ABO-13 Vue « Abonnements »
L'IHM DOIT (MUST) offrir un menu « Abonnements » qui liste les abonnements de l'utilisateur avec leur état et les actions permises (ABO-07, ABO-08). « Ma veille » NE DOIT PAS (MUST NOT) les lister.
Source : porteur du projet, 2026-12-05 ; ABO-07 ; ABO-08. Statut : [PROPOSITION].

#### Scenario: ABO-13-S1 Liste et actions
- **GIVEN** un utilisateur avec un abonnement actif et un abonnement suspendu
- **WHEN** il ouvre « Abonnements »
- **THEN** les deux sont listés avec leur état et leurs actions
- **AND** « Ma veille » n'en montre aucune liste

#### Scenario: ABO-13-S2 Suppression confirmée
- **WHEN** l'utilisateur demande la suppression d'un abonnement personnel puis la confirme dans la page
- **THEN** l'abonnement disparaît de la liste et la suppression est annoncée

#### Scenario: ABO-13-S3 Aucun abonnement
- **GIVEN** un utilisateur sans abonnement
- **WHEN** il ouvre « Abonnements »
- **THEN** la page indique qu'il n'a aucun abonnement

#### Scenario: ABO-13-S4 Lecture en échec
- **GIVEN** une lecture des abonnements refusée par le serveur
- **WHEN** l'utilisateur ouvre « Abonnements »
- **THEN** la page affiche l'échec et propose de réessayer, sans annoncer une liste vide
