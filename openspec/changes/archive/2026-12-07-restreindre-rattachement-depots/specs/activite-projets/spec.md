# Delta de spécification : activite-projets

## ADDED Requirements

### Requirement: PIN-07 Activité lue pour les seuls propriétaires admis
Le système NE DOIT PAS (MUST NOT) interroger une forge dotée d'un jeton du serveur pour collecter, en planifié ou immédiatement, l'activité d'un dépôt dont le propriétaire n'est pas admis par l'exploitant pour cette forge ; il DOIT (MUST) alors conserver les indicateurs existants du projet.
Source : AUD-SEC-34 (/docs/audit/2026-11-28/findings.md) ; PIN-05 ; INV-15 ; porteur du projet, 2026-11-29, Q-1 à Q-3. Statut : [PROPOSITION].

#### Scenario: PIN-07-S1 Collecte immédiate d'un dépôt non admis
- **GIVEN** un projet dont le dépôt principal a un propriétaire absent des propriétaires admis d'une forge dotée d'un jeton
- **WHEN** un contributeur de l'espace lance la collecte immédiate
- **THEN** la réponse donne l'issue `NON_ADMIS`
- **AND** la forge ne reçoit aucune requête et les indicateurs existants sont conservés

#### Scenario: PIN-07-S2 Collecte planifiée
- **GIVEN** deux projets, l'un rattaché à un dépôt admis, l'autre à un dépôt non admis, sur une forge dotée d'un jeton
- **WHEN** la collecte planifiée s'exécute
- **THEN** l'activité du premier projet est mise à jour
- **AND** aucune requête n'est émise pour le dépôt non admis et le refus est journalisé sans le jeton
