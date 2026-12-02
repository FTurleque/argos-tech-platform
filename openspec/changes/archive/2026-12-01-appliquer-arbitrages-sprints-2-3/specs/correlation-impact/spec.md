# Delta de spécification : correlation-impact

## ADDED Requirements

### Requirement: COR-15 Contrôle d'intégrité des impacts à l'écran
L'IHM DOIT (MUST) présenter à l'administrateur plateforme le résultat du contrôle d'intégrité des impacts : nombre d'impacts contrôlés, verdict, et nombre d'impacts par anomalie. Elle NE DOIT PAS (MUST NOT) proposer cet écran aux autres comptes ; le serveur reste seul juge du droit.
Source : DÉCISION — porteur du projet, 2026-12-01.

#### Scenario: COR-15-S1 Données intactes
- **GIVEN** un administrateur plateforme et des impacts sans anomalie
- **WHEN** il ouvre l'écran d'intégrité
- **THEN** le nombre d'impacts contrôlés et le verdict « aucune anomalie » sont affichés

#### Scenario: COR-15-S2 Anomalie
- **GIVEN** des impacts dont certains n'ont plus de composant
- **WHEN** l'administrateur plateforme relance le contrôle
- **THEN** le verdict signale une anomalie et le nombre d'impacts sans composant est affiché

#### Scenario: COR-15-S3 Autre compte
- **GIVEN** un compte qui n'est pas administrateur plateforme
- **WHEN** il ouvre l'adresse de l'écran
- **THEN** la navigation ne propose pas l'écran et le refus du serveur est affiché, sans aucun chiffre
