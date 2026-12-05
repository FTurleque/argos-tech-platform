# Delta de spécification : affichage-personnalise

## ADDED Requirements

### Requirement: AFF-08 Trois éléments par ligne au plus
Chaque mise en page DOIT (MUST) ranger au plus trois éléments de veille par ligne, quelle que soit la largeur de la fenêtre, et NE DOIT PAS (MUST NOT) provoquer de défilement horizontal sur un écran étroit.
Source : porteur du projet, 2026-12-05 ; AFF-05. Statut : [PROPOSITION].

#### Scenario: AFF-08-S1 Grand écran
- **GIVEN** une veille de plus de sept éléments
- **WHEN** elle est affichée à 1920 px puis à 2560 px de large, dans chacune des quatre mises en page
- **THEN** aucune ligne ne porte plus de trois éléments

#### Scenario: AFF-08-S2 Téléphone
- **WHEN** la veille est affichée à 320 px de large
- **THEN** les éléments s'empilent, sans défilement horizontal

### Requirement: AFF-09 Extrait de la source replié
Chaque mise en page DOIT (MUST) montrer l'extrait de la source sur quatre lignes au plus et, quand il en dépasse, offrir « Lire la suite » pour l'afficher en entier puis le replier. L'extrait reste entier dans le document, et les paquets, versions, geste à faire et mentions NE DOIVENT PAS (MUST NOT) être repliés.
Source : porteur du projet, 2026-12-05 ; AFF-02 ; AFF-05. Statut : [PROPOSITION].

#### Scenario: AFF-09-S1 Extrait long
- **GIVEN** un élément dont l'extrait dépasse quatre lignes
- **WHEN** l'utilisateur active « Lire la suite » au clavier ou au pointeur
- **THEN** l'extrait s'affiche en entier et le bouton propose de le réduire
- **AND** l'état déplié ou replié est annoncé aux aides techniques

#### Scenario: AFF-09-S2 Extrait court
- **GIVEN** un élément dont l'extrait tient en quatre lignes
- **THEN** aucun bouton n'est affiché
