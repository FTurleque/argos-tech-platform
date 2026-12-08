# Delta de spécification : a-propos-aide

## MODIFIED Requirements

### Requirement: APR-02 Guide d'utilisation dans l'application
Le système DOIT (MUST) présenter dans « À propos » un guide en français qui décrit, pour chaque page de la navigation principale et de ses sous-menus, à quoi elle sert, ses actions principales et le menu qui y mène. Le guide DOIT (MUST) décrire l'ouverture et la fermeture des sous-menus et la règle qui répartit les éléments entre « Ma veille » et « Actualités ». Le guide DOIT (MUST) être livré avec l'application et NE DOIT PAS (MUST NOT) demander une ressource extérieure.
Source : porteur du projet, 2026-12-05 ; porteur du projet, 2026-12-07 (navigation regroupée) ; arc42 §5.4.1 ; AFF-10 ; PRF-21. Statut : [PROPOSITION].

#### Scenario: APR-02-S1 Chaque menu est décrit
- **WHEN** le guide est affiché
- **THEN** chaque page de la navigation principale et de ses sous-menus y a sa rubrique, avec le sous-menu qui y mène
- **AND** les entrées propres au desktop ou à l'administrateur de la plateforme sont signalées comme telles

#### Scenario: APR-02-S2 Lecture hors ligne
- **GIVEN** un client desktop sans accès au serveur
- **WHEN** l'utilisateur ouvre le guide
- **THEN** le guide s'affiche en entier

#### Scenario: APR-02-S3 Répartition entre « Ma veille » et « Actualités » décrite
- **WHEN** le guide est affiché
- **THEN** la rubrique « Actualités » dit quels éléments paraissent dans « Ma veille » et lesquels dans « Actualités », et qu'un élément ne paraît jamais dans les deux
