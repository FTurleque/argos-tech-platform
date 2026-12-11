# affichage-personnalise Specification

## Purpose
Permettre à chaque utilisateur de choisir la mise en page d'Argos parmi un catalogue, sans que ce choix change le contenu, les droits ou les mentions affichées. Fiche : [/docs/specifications/affichage-personnalise.md](/docs/specifications/affichage-personnalise.md).

## Requirements

### Requirement: AFF-01 Choix de la mise en page dans le catalogue
Le système DOIT (MUST) permettre à un utilisateur authentifié de choisir sa mise en page parmi celles publiées au catalogue ; le catalogue initial comprend `classique`, `journal`, `fantaisie` et `gazette`.
Source : demande du porteur (2026-11-15) ; ADR-0023 (Accepté). Statut : [EXIGENCE].

#### Scenario: AFF-01-S1 Choix d'une mise en page publiée
- **GIVEN** un utilisateur authentifié dont la mise en page est `classique`
- **WHEN** il choisit la mise en page `gazette`
- **THEN** Argos s'affiche avec la mise en page `gazette`
- **AND** sa préférence de mise en page vaut `gazette`

#### Scenario: AFF-01-S2 Mise en page absente du catalogue
- **GIVEN** un utilisateur authentifié
- **WHEN** il demande une mise en page dont l'identifiant n'est pas publié au catalogue
- **THEN** la demande est refusée avec un message indiquant que la mise en page n'existe pas
- **AND** sa préférence de mise en page est inchangée

### Requirement: AFF-02 Contenu et mentions identiques dans toute mise en page
Le système DOIT (MUST) restituer, pour un même utilisateur et un même instant, les mêmes éléments de veille, les mêmes impacts et les mêmes mentions obligatoires (source, date, niveau de confiance, résumé produit par l'IA) quelle que soit la mise en page choisie.
Source : ADR-0023 (Accepté) ; dossier v2.4 §A.3 ; ADR-0013. Statut : [EXIGENCE].

#### Scenario: AFF-02-S1 Changement de mise en page
- **GIVEN** un utilisateur dont la veille comporte trois éléments, dont une alerte avec un résumé produit par l'IA
- **WHEN** il passe de la mise en page `classique` à la mise en page `journal`
- **THEN** les trois mêmes éléments sont restitués
- **AND** l'alerte porte toujours la mention indiquant que son résumé est produit par l'IA

#### Scenario: AFF-02-S2 Élément non autorisé
- **GIVEN** un impact sur un projet que l'utilisateur n'a pas le droit de voir
- **WHEN** l'utilisateur consulte sa veille dans n'importe quelle mise en page du catalogue
- **THEN** cet impact n'est restitué dans aucune d'elles

### Requirement: AFF-03 Préférence partagée entre le portail web et le desktop
Le système DOIT (MUST) enregistrer la mise en page choisie comme préférence de l'utilisateur côté serveur, et l'appliquer dans le portail web comme dans le client desktop.
Source : ADR-0023 (Accepté) ; ADR-0022. Statut : [EXIGENCE].

#### Scenario: AFF-03-S1 Choix fait sur le web, retrouvé sur le desktop
- **GIVEN** un utilisateur qui choisit la mise en page `fantaisie` dans le portail web
- **WHEN** il ouvre ensuite le client desktop avec le même compte
- **THEN** le client desktop s'affiche avec la mise en page `fantaisie`

### Requirement: AFF-04 Mise en page par défaut
Le système DOIT (MUST) appliquer la mise en page `classique` à un utilisateur qui n'a fait aucun choix, ou dont la mise en page choisie a été retirée du catalogue.
Source : ADR-0023 (Accepté). Statut : [EXIGENCE].

#### Scenario: AFF-04-S1 Premier accès
- **GIVEN** un utilisateur qui n'a jamais choisi de mise en page
- **WHEN** il ouvre Argos
- **THEN** Argos s'affiche avec la mise en page `classique`

#### Scenario: AFF-04-S2 Mise en page retirée
- **GIVEN** un utilisateur dont la préférence vaut `fantaisie`
- **AND** la mise en page `fantaisie` est retirée du catalogue
- **WHEN** il ouvre Argos
- **THEN** Argos s'affiche avec la mise en page `classique`
- **AND** un message l'informe que sa mise en page n'est plus disponible

### Requirement: AFF-05 Accessibilité de chaque mise en page
Le système DOIT (MUST) n'inscrire au catalogue qu'une mise en page conforme au référentiel d'accessibilité retenu pour Argos, vérifiée sur les mêmes écrans de référence que les autres mises en page.
Source : ADR-0023 (Accepté) point 6 ; référentiel RGAA 4.1.2 (décision Q-4 du 2026-11-16). Statut : [EXIGENCE].
[DÉCISION — porteur du projet, 2026-11-19] Aucun contrôle côté serveur : tests de l'IHM et audit vérifient la conformité ; AFF-05 est partiellement implémentée.

#### Scenario: AFF-05-S1 Mise en page non conforme
- **GIVEN** une nouvelle mise en page dont un texte n'atteint pas le contraste minimal du référentiel retenu
- **WHEN** l'administrateur plateforme demande sa publication au catalogue
- **THEN** la publication est refusée tant que l'écart n'est pas corrigé
- **AND** le catalogue est inchangé

### Requirement: AFF-08 Trois éléments par ligne au plus
Chaque mise en page DOIT (MUST) ranger au plus trois éléments de veille par ligne, quelle que soit la largeur de la fenêtre, et NE DOIT PAS (MUST NOT) provoquer de défilement horizontal sur un écran étroit.
Source : porteur du projet, 2026-12-05 ; AFF-05. Statut : [EXIGENCE].

#### Scenario: AFF-08-S1 Grand écran
- **GIVEN** une veille de plus de sept éléments
- **WHEN** elle est affichée à 1920 px puis à 2560 px de large, dans chacune des quatre mises en page
- **THEN** aucune ligne ne porte plus de trois éléments

#### Scenario: AFF-08-S2 Téléphone
- **WHEN** la veille est affichée à 320 px de large
- **THEN** les éléments s'empilent, sans défilement horizontal

### Requirement: AFF-09 Extrait de la source replié
Chaque mise en page DOIT (MUST) montrer l'extrait de la source sur quatre lignes au plus et, quand il en dépasse, offrir « Lire la suite » pour l'afficher en entier puis le replier. L'extrait reste entier dans le document, et les paquets, versions, geste à faire et mentions NE DOIVENT PAS (MUST NOT) être repliés.
Source : porteur du projet, 2026-12-05 ; AFF-02 ; AFF-05. Statut : [EXIGENCE].

#### Scenario: AFF-09-S1 Extrait long
- **GIVEN** un élément dont l'extrait dépasse quatre lignes
- **WHEN** l'utilisateur active « Lire la suite » au clavier ou au pointeur
- **THEN** l'extrait s'affiche en entier et le bouton propose de le réduire
- **AND** l'état déplié ou replié est annoncé aux aides techniques

#### Scenario: AFF-09-S2 Extrait court
- **GIVEN** un élément dont l'extrait tient en quatre lignes
- **THEN** aucun bouton n'est affiché

### Requirement: AFF-10 Navigation regroupée
La navigation principale DOIT (MUST) présenter dans cet ordre « Ma veille », « Actualités » et « Suivre » (sous-menus), « Inventaire », « Alertes » (desktop) et l'icône de paramètres (sous-menu). Un sous-menu DOIT (MUST) s'ouvrir par un bouton `aria-expanded`. L'entrée qui contient la page courante DOIT (MUST) porter un repère. La navigation DOIT (MUST) être identique dans les quatre mises en page.
Source : porteur du projet, 2026-12-07 ; AFF-05 ; ADR-0023. Statut : [EXIGENCE].

#### Scenario: AFF-10-S1 Ordre et regroupement
- **GIVEN** un utilisateur connecté sur le portail web, sans rôle d'administration
- **WHEN** il affiche n'importe quelle page
- **THEN** la navigation montre « Ma veille », « Actualités », « Suivre », « Inventaire » et l'icône de paramètres
- **AND** l'icône de paramètres porte un nom accessible
- **AND** ni « Alertes », ni « Poste », ni « Intégrité » n'y figurent
- **AND** à 320 px de large, la navigation tient sans défilement horizontal dans les quatre mises en page

#### Scenario: AFF-10-S2 Entrées conditionnelles
- **GIVEN** un administrateur plateforme sur le client desktop
- **WHEN** il ouvre le sous-menu des paramètres
- **THEN** il y trouve Profil, Mise en page, Poste, Intégrité et À propos
- **AND** « Suivre » contient Abonnements et Recherche, auxquels s'ajoute Découvrir quand sa page existe
- **AND** « Alertes » est visible au premier niveau avec le nombre d'alertes ouvertes

#### Scenario: AFF-10-S3 Clavier
- **WHEN** l'utilisateur atteint « Suivre » par Tab et appuie sur Entrée
- **THEN** le bouton annonce `aria-expanded="true"` et Tab parcourt les liens du sous-menu
- **AND** Échap referme le sous-menu et rend le focus au bouton « Suivre »
- **AND** le choix d'une entrée ou un clic ailleurs referme aussi le sous-menu

#### Scenario: AFF-10-S4 Repère de page
- **WHEN** l'utilisateur ouvre « Abonnements » depuis « Suivre »
- **THEN** « Suivre » porte le repère de la page courante et le lien « Abonnements » porte `aria-current="page"`

#### Scenario: AFF-10-S5 Anciennes adresses
- **WHEN** l'utilisateur ouvre `#/abonnements`, `#/profil`, `#/affichage` ou `#/a-propos` depuis un favori
- **THEN** la vue s'affiche sans redirection

### Requirement: AFF-06 Décor propre à la nature d'un élément
Le système DOIT (MUST) réserver le décor d'avis de recherche, d'alerte ou de signalement aux avis de sécurité. Une fiche réglementaire dans « Ma veille » et une actualité dans « Actualités » portent un décor et des intertitres qui nomment leur nature.
Source : demande du porteur (2026-12-03) ; ADR-0023. Statut : [EXIGENCE].

#### Scenario: AFF-06-S1 Actualité
- **GIVEN** un avis de sécurité dans « Ma veille » et une actualité dans « Actualités »
- **WHEN** l'utilisateur ouvre « Actualités »
- **THEN** l'actualité ne porte ni « Avis de recherche », ni « Signalement », ni « Alerte »

### Requirement: AFF-07 Composition de la gazette
Le système DOIT (MUST) composer la mise en page `gazette` comme une page de journal : un titre de journal, une une, des colonnes de largeurs inégales, des encadrés, une lettrine à la une et un sommaire par thème. Elle ne reprend ni image ni nom d'un journal de fiction, garde l'ordre de lecture reçu et tient sur une colonne sur un téléphone.
Source : demande et décision du porteur (2026-12-03) ; AFF-02 ; AFF-05 ; ADR-0023. Statut : [EXIGENCE].

#### Scenario: AFF-07-S1 Grand écran
- **WHEN** la veille est affichée en `gazette` à 1920 px de large
- **THEN** la une occupe plusieurs colonnes et les éléments suivants se répartissent en colonnes de largeurs inégales
- **AND** l'ordre de tabulation suit l'ordre des éléments reçus

#### Scenario: AFF-07-S2 Téléphone
- **WHEN** la veille est affichée à 320 px de large
- **THEN** les éléments s'empilent, sans défilement horizontal ni texte hors de son cadre

#### Scenario: AFF-07-S3 Mêmes faits
- **WHEN** l'utilisateur passe de `classique` à `gazette`
- **THEN** les mêmes éléments, faits, résumés et mentions sont restitués (AFF-02)
