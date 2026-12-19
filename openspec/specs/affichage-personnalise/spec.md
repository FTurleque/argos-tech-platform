# affichage-personnalise Specification

## Purpose
Permettre à chaque utilisateur de choisir la mise en page d'Argos parmi un catalogue, sans que ce choix change le contenu, les droits ou les mentions affichées. Fiche : [/docs/specifications/affichage-personnalise.md](/docs/specifications/affichage-personnalise.md).

## Requirements

### Requirement: AFF-01 Choix de la mise en page dans le catalogue
Le système DOIT (MUST) permettre à un utilisateur authentifié de choisir sa mise en page parmi celles publiées au catalogue ; le catalogue initial comprend `classique`, `journal`, `fantaisie` et `gazette`.
Source : demande du porteur (2026-11-15) ; ARCH-0023 (Accepté). Statut : [EXIGENCE].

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
Source : ARCH-0023 (Accepté) ; dossier v2.4 §A.3 ; BE-0058. Statut : [EXIGENCE].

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
Source : ARCH-0023 (Accepté) ; ARCH-0061. Statut : [EXIGENCE].

#### Scenario: AFF-03-S1 Choix fait sur le web, retrouvé sur le desktop
- **GIVEN** un utilisateur qui choisit la mise en page `fantaisie` dans le portail web
- **WHEN** il ouvre ensuite le client desktop avec le même compte
- **THEN** le client desktop s'affiche avec la mise en page `fantaisie`

### Requirement: AFF-04 Mise en page par défaut
Le système DOIT (MUST) appliquer la mise en page `classique` à un utilisateur qui n'a fait aucun choix, ou dont la mise en page choisie a été retirée du catalogue.
Source : ARCH-0023 (Accepté). Statut : [EXIGENCE].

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
Source : ARCH-0023 (Accepté) point 6 ; référentiel RGAA 4.1.2 (décision Q-4 du 2026-11-16). Statut : [EXIGENCE].
[DÉCISION — porteur du projet, 2026-11-19] Aucun contrôle côté serveur : tests de l'IHM et audit vérifient la conformité ; AFF-05 est partiellement implémentée.

#### Scenario: AFF-05-S1 Mise en page non conforme
- **GIVEN** une nouvelle mise en page dont un texte n'atteint pas le contraste minimal du référentiel retenu
- **WHEN** l'administrateur plateforme demande sa publication au catalogue
- **THEN** la publication est refusée tant que l'écart n'est pas corrigé
- **AND** le catalogue est inchangé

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
La navigation DOIT (MUST) présenter dans cet ordre « Ma veille », « Actualités », « S'abonner », « Inventaire », « Alertes » (desktop), « À propos », puis à droite l'icône de paramétrage, le nom et « Se déconnecter » (sous-menus : S2). Un sous-menu DOIT (MUST) s'ouvrir par un bouton `aria-expanded`. Repère sur l'entrée de la page courante ; navigation identique dans les quatre mises en page.
Source : porteur, 2026-12-07, 2026-12-11 et 2026-12-12 ; AFF-05 ; ARCH-0023. Statut : [EXIGENCE].

#### Scenario: AFF-10-S1 Ordre et regroupement
- **GIVEN** un utilisateur connecté sur le portail web, sans rôle d'administration
- **WHEN** il affiche n'importe quelle page
- **THEN** la navigation montre « Ma veille », « Actualités », « S'abonner », « Inventaire » et « À propos », puis à droite l'icône de paramétrage, son nom et « Se déconnecter »
- **AND** l'icône de paramétrage porte un nom accessible
- **AND** l'icône de paramétrage contient Profils, Mise en page et Espaces
- **AND** ni « Alertes », ni « Poste », ni « Sources officielles », ni « Intégrité » n'y figurent
- **AND** à 320 px de large, la navigation tient sans défilement horizontal dans les quatre mises en page

#### Scenario: AFF-10-S2 Entrées conditionnelles
- **GIVEN** un administrateur plateforme sur le client desktop
- **WHEN** il ouvre chacun des sous-menus
- **THEN** « S'abonner » contient Recherche, Gérer l'actualité, Gérer ma veille, Mes abonnements et Sources
- **AND** « À propos » contient ARGOS en bref et Guide utilisateur
- **AND** l'icône de paramétrage contient Profils, Mise en page, Espaces, Poste, Sources officielles et Intégrité
- **AND** « Espaces » porte le nombre d'invitations reçues quand il y en a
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

### Requirement: AFF-06 Décor propre à la nature d'un élément
Le système DOIT (MUST) réserver le décor d'avis de recherche, d'alerte ou de signalement aux avis de sécurité. Une fiche réglementaire dans « Ma veille » et une actualité dans « Actualités » portent un décor et des intertitres qui nomment leur nature.
Source : demande du porteur (2026-12-03) ; ARCH-0023. Statut : [EXIGENCE].

#### Scenario: AFF-06-S1 Actualité
- **GIVEN** un avis de sécurité dans « Ma veille » et une actualité dans « Actualités »
- **WHEN** l'utilisateur ouvre « Actualités »
- **THEN** l'actualité ne porte ni « Avis de recherche », ni « Signalement », ni « Alerte »

### Requirement: AFF-07 Composition de la gazette
Le système DOIT (MUST) composer la mise en page `gazette` comme une page de journal : un titre de journal, une une, des colonnes de largeurs inégales, des encadrés, une lettrine à la une et un sommaire par thème. Elle ne reprend ni image ni nom d'un journal de fiction, garde l'ordre de lecture reçu et tient sur une colonne sur un téléphone.
Source : demande et décision du porteur (2026-12-03) ; AFF-02 ; AFF-05 ; ARCH-0023. Statut : [EXIGENCE].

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

### Requirement: AFF-11 Largeur des pages et barre fixe
Chaque page DOIT (MUST) occuper 80 % de la largeur de la fenêtre, centrée, et toute la largeur, marges comprises, sous 48rem. La barre de navigation DOIT (MUST) rester visible en haut de la fenêtre pendant le défilement, sans masquer le titre d'une page ni l'élément qui reçoit le focus. La règle vaut dans les quatre mises en page.
Source : porteur du projet, captures annotées du 2026-12-11 ; AFF-05 ; ARCH-0023. Statut : [EXIGENCE].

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

### Requirement: AFF-12 Thème clair ou sombre
Le système DOIT (MUST) offrir les thèmes « Système » (défaut), « Clair » et « Sombre », choisis par un bouton de la barre et dans « Mise en page », mémorisés sur le compte pour le portail web et le desktop. Le thème DOIT (MUST) s'appliquer au cadre et aux quatre mises en page, contrastes conformes au référentiel retenu.
Source : porteur, 2026-12-11 et 2026-12-12 ; AFF-03 ; AFF-05 ; ARCH-0023. Statut : [EXIGENCE].

#### Scenario: AFF-12-S1 Choix partagé
- **GIVEN** `bea` connectée au portail web, thème « Système »
- **WHEN** elle choisit « Sombre » par le bouton de la barre
- **THEN** le cadre et la mise en page passent en sombre sans rechargement
- **AND** son client desktop s'ouvre en sombre à la connexion suivante

#### Scenario: AFF-12-S2 Système
- **GIVEN** un poste réglé en sombre et le thème « Système »
- **WHEN** le poste passe en clair
- **THEN** l'IHM passe en clair sans rechargement

#### Scenario: AFF-12-S3 Contrastes
- **WHEN** chacune des quatre mises en page est vérifiée en thème sombre sur les écrans de référence
- **THEN** chaque texte et chaque composant d'interface atteint le contraste minimal du référentiel retenu

#### Scenario: AFF-12-S4 Clavier et nom accessible
- **WHEN** l'utilisateur atteint le bouton de thème par Tab
- **THEN** le bouton porte un nom accessible qui dit le thème appliqué et s'ouvre au clavier

#### Scenario: AFF-12-S5 Valeur refusée
- **WHEN** un client envoie un thème autre que `SYSTEME`, `CLAIR` ou `SOMBRE`
- **THEN** la réponse est 400 avec le code `DONNEE_INVALIDE`
- **AND** la préférence est inchangée

#### Scenario: AFF-12-S6 Desktop sans session
- **GIVEN** un poste réglé en clair et le client desktop dont le dernier compte connecté a choisi « Sombre »
- **WHEN** le client desktop s'ouvre sans session
- **THEN** sa fenêtre et l'écran de connexion s'affichent en sombre
- **AND** le portail web ouvert sans session sur ce poste s'affiche en clair, comme le système

### Requirement: AFF-13 Navigateurs du portail web
Le portail web DOIT (MUST) fonctionner dans les navigateurs de 2024 et après (Chrome et Edge 123, Firefox 120, Safari 17.5 et versions ultérieures).
Source : porteur, 2026-12-11 et 2026-12-12 ; AFF-03 ; AFF-05 ; ARCH-0023. Statut : [EXIGENCE].

#### Scenario: AFF-13-S1 Navigateur pris en charge
- **WHEN** le portail web est ouvert dans Chrome ou Edge 123, Firefox 120, Safari 17.5 ou une version ultérieure de l'un d'eux
- **THEN** il fonctionne

### Requirement: AFF-14 Thème sans session
Sur le portail web, sans session ou avant la lecture de la préférence, l'IHM DOIT (MUST) suivre le système. Le client desktop sans session DOIT (MUST) suivre le dernier thème du compte connu du poste.
Source : porteur, 2026-12-11 et 2026-12-12 ; AFF-03 ; AFF-05 ; ARCH-0023. Statut : [EXIGENCE].

#### Scenario: AFF-14-S1 Portail web sans session
- **GIVEN** un poste réglé en sombre et aucune session ouverte
- **WHEN** le portail web s'ouvre
- **THEN** il s'affiche en sombre, comme le système
