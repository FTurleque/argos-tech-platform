## RENAMED Requirements

- FROM: `### Requirement: PRF-19 Page « Profil »`
- TO: `### Requirement: PRF-19 Page « Profils »`

## MODIFIED Requirements

### Requirement: PRF-19 Page « Profils »
L'IHM DOIT (MUST) offrir un menu « Profils » où l'utilisateur choisit ses profils actifs ; les sections du profil artiste n'y paraissent que lorsque ce profil est actif ou qu'une adresse d'opportunité est ouverte. Les adresses `#/veille/profils` et `#/profils/artiste` DOIVENT (MUST) mener à cette page.
Source : porteur du projet, 2026-12-05 et 2026-12-25 ; PRF-01 ; ART-07. Statut : [EXIGENCE].

#### Scenario: PRF-19-S1 Profil artiste inactif
- **GIVEN** un utilisateur dont seul le profil « Développeur » est actif
- **WHEN** il ouvre « Profils »
- **THEN** il voit le choix des profils sans section artiste
- **AND** aucune donnée du profil artiste n'est demandée à l'API

#### Scenario: PRF-19-S2 Activation du profil artiste
- **GIVEN** la page « Profils » ouverte, profil artiste inactif
- **WHEN** l'utilisateur active le profil artiste
- **THEN** les sections artiste apparaissent sans rechargement de la page

#### Scenario: PRF-19-S3 Anciennes adresses
- **WHEN** l'utilisateur ouvre `#/veille/profils` ou `#/profils/artiste`
- **THEN** la page « Profils » s'affiche

#### Scenario: PRF-19-S4 Lien d'un rappel, profil devenu inactif
- **GIVEN** un utilisateur dont le profil artiste n'est plus actif
- **WHEN** il ouvre l'adresse d'une opportunité reçue dans un rappel
- **THEN** la page présente la réponse du serveur sur cette opportunité
- **AND** le choix des profils reste proposé
