# Delta de spécification : radar-standards

## ADDED Requirements

### Requirement: RAD-11 Réglage des rappels dans l'IHM
L'IHM DOIT (MUST) afficher les jours de rappel du radar d'un espace à ses membres et permettre à son administrateur de les remplacer, de 1 à 10 jours distincts entre 0 et 365.
Source : porteur, 2026-12-12 ; RAD-04. Statut : [EXIGENCE].

#### Scenario: RAD-11-S1 Réglage par l'administrateur
- **GIVEN** un administrateur d'espace dont les rappels sont à J-30, J-7 et J0
- **WHEN** il enregistre 60 et 15
- **THEN** la page affiche J-60 et J-15 et annonce l'enregistrement

#### Scenario: RAD-11-S2 Saisie refusée
- **WHEN** il enregistre 400
- **THEN** la page affiche le refus et garde la saisie
- **AND** les rappels enregistrés sont inchangés

#### Scenario: RAD-11-S3 Membre non administrateur
- **GIVEN** un contributeur de l'espace
- **THEN** il lit les jours de rappel, sans commande de modification
