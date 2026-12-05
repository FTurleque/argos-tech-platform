# Delta de spécification : profils-veille

## ADDED Requirements

### Requirement: PRF-18 En-tête de « Ma veille » réduit
L'IHM DOIT (MUST) montrer en tête de « Ma veille » les profils actifs et le nombre d'éléments, sans titre visible, texte de présentation ni lien ; le titre « Ma veille » reste annoncé aux aides techniques. Les messages de chargement, d'échec, de veille vide et de mise en page indisponible DOIVENT (MUST) rester affichés.
Source : porteur du projet, 2026-12-05 ; PRF-09 ; AFF-04. Statut : [PROPOSITION].

#### Scenario: PRF-18-S1 Veille affichée
- **GIVEN** un utilisateur du profil « Développeur » dont la veille compte 393 éléments
- **WHEN** il ouvre « Ma veille »
- **THEN** l'en-tête indique ses profils actifs et « 393 éléments dans votre veille »
- **AND** il ne porte aucun lien

#### Scenario: PRF-18-S2 Échec de lecture
- **GIVEN** une lecture de la veille refusée par le serveur
- **WHEN** l'utilisateur ouvre « Ma veille »
- **THEN** le message d'échec et le bouton « Réessayer » s'affichent

### Requirement: PRF-19 Page « Profil »
L'IHM DOIT (MUST) offrir un menu « Profil » où l'utilisateur choisit ses profils actifs ; les sections du profil artiste n'y paraissent que lorsque ce profil est actif ou qu'une adresse d'opportunité est ouverte. Les adresses `#/veille/profils` et `#/profils/artiste` DOIVENT (MUST) mener à cette page.
Source : porteur du projet, 2026-12-05 ; PRF-01 ; ART-07. Statut : [PROPOSITION].

#### Scenario: PRF-19-S1 Profil artiste inactif
- **GIVEN** un utilisateur dont seul le profil « Développeur » est actif
- **WHEN** il ouvre « Profil »
- **THEN** il voit le choix des profils sans section artiste
- **AND** aucune donnée du profil artiste n'est demandée à l'API

#### Scenario: PRF-19-S2 Activation du profil artiste
- **GIVEN** la page « Profil » ouverte, profil artiste inactif
- **WHEN** l'utilisateur active le profil artiste
- **THEN** les sections artiste apparaissent sans rechargement de la page

#### Scenario: PRF-19-S3 Anciennes adresses
- **WHEN** l'utilisateur ouvre `#/veille/profils` ou `#/profils/artiste`
- **THEN** la page « Profil » s'affiche

#### Scenario: PRF-19-S4 Lien d'un rappel, profil devenu inactif
- **GIVEN** un utilisateur dont le profil artiste n'est plus actif
- **WHEN** il ouvre l'adresse d'une opportunité reçue dans un rappel
- **THEN** la page présente la réponse du serveur sur cette opportunité
- **AND** le choix des profils reste proposé
