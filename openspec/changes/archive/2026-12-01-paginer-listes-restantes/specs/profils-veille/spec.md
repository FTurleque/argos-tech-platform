# Delta de spécification : profils-veille

## ADDED Requirements

### Requirement: PRF-10 Total exact de « Ma veille », sans troncature silencieuse
Le système DOIT (MUST) rendre dans `total` de « Ma veille » le nombre exact d'éléments de l'union (PRF-02, abonnements `PERSONAL`) et rendre chacun atteignable par pagination ; il NE DOIT PAS (MUST NOT) omettre un avis au-delà d'un nombre fixe d'impacts lus.
Source : AUD-PER-37 (/docs/audit/2026-11-28/findings.md) ; sprint 4 ; PRF-09 ; ADR-0040 (Proposé) ; absence de profondeur maximale : DÉCISION — porteur du projet, 2026-11-29, Q-3. Statut : [PROPOSITION].

#### Scenario: PRF-10-S1 Plus de 200 impacts actifs
- **GIVEN** un utilisateur au profil actif `developpeur`, membre d'un espace dont 260 avis distincts impactent des projets par 450 impacts `ouvert` ou `confirmé`
- **WHEN** il appelle `GET /api/v1/me/veille` sans paramètre de page
- **THEN** `total` vaut 260
- **AND** la lecture des pages 0 à 5 de taille 50 restitue les 260 avis, chacun une seule fois, dans l'ordre de PRF-09

#### Scenario: PRF-10-S2 Avis retenu à la fois par un profil et par un abonnement
- **GIVEN** un avis qui impacte un projet de l'utilisateur et qu'un de ses abonnements `PERSONAL` retient aussi
- **WHEN** il consulte « Ma veille »
- **THEN** l'avis est restitué une seule fois, avec ses rubriques et l'abonnement qui l'a retenu
- **AND** il n'est compté qu'une fois dans `total`

#### Scenario: PRF-10-S3 Dernière page
- **GIVEN** une veille de 260 éléments
- **WHEN** l'utilisateur demande la page 5 de taille 50, puis la page 6
- **THEN** la page 5 contient les 10 derniers éléments et la page 6 n'en contient aucun
- **AND** `total` vaut 260 dans les deux réponses
- **AND** la page 100 de taille 50 est acceptée (aucune profondeur maximale) et ne contient aucun élément

#### Scenario: PRF-10-S4 Impacts hors périmètre exclus du total
- **GIVEN** un avis qui n'impacte qu'un projet d'un espace dont l'utilisateur n'est pas membre, ou seulement par des impacts `résolu` ou `écarté`
- **WHEN** l'utilisateur consulte « Ma veille »
- **THEN** cet avis n'est ni restitué ni compté dans `total`, sauf s'il est retenu par un de ses abonnements `PERSONAL`
