# Delta de spécification : passerelle-ia

## ADDED Requirements

### Requirement: IAG-09 Motif de rejet d'une sortie observable
Le système DOIT (MUST) compter chaque sortie de modèle rejetée par tâche et par motif, et journaliser ce motif. Il NE DOIT PAS (MUST NOT) écrire le texte du modèle ni les entrées dans la métrique ou le journal.
Source : recette R-10 du 2026-12-13 ; IAG-01, IAG-04 ; ADR-0036 (Accepté). Statut : [PROPOSITION].

#### Scenario: IAG-09-S1 Rejets comptés par motif
- **WHEN** la passerelle rejette une sortie illisible en JSON, hors du schéma, hors borne, qui n'est pas du français ou qui recopie une entrée
- **THEN** le compteur de sa tâche et de son motif augmente d'un
- **AND** une sortie conforme n'est comptée sous aucun motif

#### Scenario: IAG-09-S2 Motif journalisé sans contenu
- **WHEN** la passerelle rejette une sortie
- **THEN** le journal du serveur nomme la tâche, le motif, les jetons de sortie et leur borne
- **AND** il ne contient ni le texte du modèle ni les entrées
