# Delta de spécification : affichage-personnalise

## ADDED Requirements

### Requirement: AFF-11 Largeur des pages et barre fixe
Chaque page DOIT (MUST) occuper 80 % de la largeur de la fenêtre, centrée, et toute la largeur, marges comprises, sous 48rem. La barre de navigation DOIT (MUST) rester visible en haut de la fenêtre pendant le défilement, sans masquer le titre d'une page ni l'élément qui reçoit le focus. La règle vaut dans les quatre mises en page.
Source : porteur du projet, captures annotées du 2026-12-11 ; AFF-05 ; ADR-0023. Statut : [EXIGENCE].

#### Scenario: AFF-11-S1 Grand écran
- **GIVEN** une fenêtre de 1920 px de large
- **WHEN** l'utilisateur ouvre « Actualités », « Gérer ma veille », « Sources » ou « Ma veille »
- **THEN** le contenu de la page mesure 1536 px de large, centré

#### Scenario: AFF-11-S2 Défilement
- **GIVEN** « Ma veille » plus haute que la fenêtre
- **WHEN** l'utilisateur fait défiler la page jusqu'en bas
- **THEN** la barre de navigation reste affichée en haut de la fenêtre et ses menus s'ouvrent

#### Scenario: AFF-11-S3 Focus sous la barre
- **WHEN** l'utilisateur parcourt la page par Tab
- **THEN** l'élément qui reçoit le focus n'est jamais caché sous la barre

#### Scenario: AFF-11-S4 Écran étroit
- **WHEN** une page est affichée à 320 px de large
- **THEN** elle occupe toute la largeur, sans défilement horizontal, barre comprise

## MODIFIED Requirements

### Requirement: AFF-08 Trois éléments par ligne au plus
Chaque mise en page DOIT (MUST) ranger au plus trois éléments ou vignettes par ligne, puis moins jusqu'à un seul quand la largeur diminue, sans défilement horizontal. « Ma veille » et « Actualités » DOIVENT (MUST) ranger leurs éléments en maçonnerie : chacun sous la colonne la plus courte, sans espace vide dans une colonne, l'ordre du document restant celui de restitution.
Source : porteur, 2026-12-05 et 2026-12-11 ; AFF-05. Statut : [EXIGENCE].

#### Scenario: AFF-08-S1 Grand écran
- **GIVEN** une veille de plus de sept éléments
- **WHEN** elle est affichée à 1920 px puis à 2560 px de large, dans chacune des quatre mises en page
- **THEN** aucune ligne ne porte plus de trois éléments

#### Scenario: AFF-08-S2 Téléphone
- **WHEN** la veille est affichée à 320 px de large
- **THEN** les éléments s'empilent, sans défilement horizontal

#### Scenario: AFF-08-S3 Éléments de hauteurs différentes
- **GIVEN** une veille dont le premier élément est deux fois plus haut que les deux suivants
- **WHEN** elle est affichée sur trois colonnes
- **THEN** le quatrième élément se place sous le deuxième, sans espace vide au-dessus de lui
- **AND** Tab parcourt les éléments dans leur ordre de restitution

#### Scenario: AFF-08-S4 Vignettes
- **WHEN** « Gérer ma veille » est affichée à 1920 px, puis à une largeur où trois vignettes ne tiennent plus, puis à 320 px
- **THEN** elle range trois vignettes par ligne, puis deux, puis une

#### Scenario: AFF-08-S5 Agrandissement du texte
- **GIVEN** un élément de « Ma veille » placé en maçonnerie
- **WHEN** l'utilisateur déplie son extrait par « Lire la suite » ou agrandit le texte à 200 %
- **THEN** les éléments placés sous lui se décalent sans se chevaucher

### Requirement: AFF-10 Navigation regroupée
La navigation DOIT (MUST) présenter dans cet ordre « Ma veille », « Actualités », « S'abonner », « Inventaire », « Alertes » (desktop), « À propos », puis à droite l'icône de paramétrage, le nom et « Se déconnecter » (sous-menus : S2). Un sous-menu DOIT (MUST) s'ouvrir par un bouton `aria-expanded`. Repère sur l'entrée de la page courante ; navigation identique dans les quatre mises en page.
Source : porteur, 2026-12-07 et 2026-12-11 ; AFF-05 ; ADR-0023. Statut : [EXIGENCE].

#### Scenario: AFF-10-S1 Ordre et regroupement
- **GIVEN** un utilisateur connecté sur le portail web, sans rôle d'administration
- **WHEN** il affiche n'importe quelle page
- **THEN** la navigation montre « Ma veille », « Actualités », « S'abonner », « Inventaire » et « À propos », puis à droite l'icône de paramétrage, son nom et « Se déconnecter »
- **AND** l'icône de paramétrage porte un nom accessible
- **AND** ni « Alertes », ni « Poste », ni « Intégrité » n'y figurent
- **AND** à 320 px de large, la navigation tient sans défilement horizontal dans les quatre mises en page

#### Scenario: AFF-10-S2 Entrées conditionnelles
- **GIVEN** un administrateur plateforme sur le client desktop
- **WHEN** il ouvre chacun des sous-menus
- **THEN** « S'abonner » contient Recherche, Gérer l'actualité, Gérer ma veille, Mes abonnements et Sources
- **AND** « À propos » contient ARGOS en bref et Guide utilisateur
- **AND** l'icône de paramétrage contient Profils, Mise en page, Poste et Intégrité
- **AND** « Alertes » est visible au premier niveau avec le nombre d'alertes ouvertes

#### Scenario: AFF-10-S3 Clavier
- **WHEN** l'utilisateur atteint « S'abonner » par Tab et appuie sur Entrée
- **THEN** le bouton annonce `aria-expanded="true"` et Tab parcourt les liens du sous-menu
- **AND** Échap referme le sous-menu et rend le focus au bouton « S'abonner »
- **AND** le choix d'une entrée ou un clic ailleurs referme aussi le sous-menu

#### Scenario: AFF-10-S4 Repère de page
- **WHEN** l'utilisateur ouvre « Mes abonnements » depuis « S'abonner »
- **THEN** « S'abonner » porte le repère de la page courante et le lien « Mes abonnements » porte `aria-current="page"`

#### Scenario: AFF-10-S5 Anciennes adresses
- **WHEN** l'utilisateur ouvre `#/abonnements`, `#/profil`, `#/affichage`, `#/sources`, `#/recherche` ou `#/a-propos` depuis un favori
- **THEN** la vue s'affiche sans redirection
- **AND** `#/decouvrir` mène à « Gérer ma veille »

#### Scenario: AFF-10-S6 Sans session
- **GIVEN** une personne sans session
- **WHEN** elle affiche « À propos »
- **THEN** le menu « À propos » et ses deux pages sont accessibles, et le lien « Se connecter » remplace le nom et « Se déconnecter »
