# Delta de spécification : correlation-impact

## ADDED Requirements

### Requirement: COR-14 Corrélation hors du fil de synchronisation
La synchronisation d'une source d'avis NE DOIT PAS (MUST NOT) attendre la corrélation des signaux qu'elle enregistre ou modifie ; chacun DOIT (MUST) être gardé dans une file persistante et corrélé par une tâche planifiée toutes les 30 s, par lots de `argos.correlation.taille-lot`, même après un échec ou un redémarrage (COR-01 à COR-11).
Source : AUD-PER-02 ; ADR-0039 ; porteur, 2026-11-29, Q-4. Statut : [PROPOSITION] ; mécanisme, cadence, lot : [DÉCISION].

#### Scenario: COR-14-S1 Synchronisation sans attente de la corrélation
- **GIVEN** une corrélation qui tarde à se terminer
- **WHEN** la synchronisation de la source OSV enregistre un nouvel avis
- **THEN** la synchronisation se poursuit avec l'avis suivant sans attendre la corrélation de cet avis
- **AND** l'avis est ensuite corrélé et ses impacts sont publiés au plus tard au passage suivant de la corrélation différée (30 secondes), hors arriéré de plus d'un lot

#### Scenario: COR-14-S2 Échec de corrélation repris
- **GIVEN** un signal enregistré dont la corrélation échoue sur une panne d'accès aux données
- **WHEN** la base redevient accessible et que la corrélation différée s'exécute de nouveau
- **THEN** le signal est corrélé et ses impacts sont publiés, sans action de l'exploitant

#### Scenario: COR-14-S3 Redémarrage avant la corrélation
- **GIVEN** des signaux enregistrés mais pas encore corrélés
- **WHEN** le serveur redémarre
- **THEN** ces signaux sont corrélés après le redémarrage
- **AND** une même corrélation exécutée deux fois ne crée aucun impact en double (COR-07)
