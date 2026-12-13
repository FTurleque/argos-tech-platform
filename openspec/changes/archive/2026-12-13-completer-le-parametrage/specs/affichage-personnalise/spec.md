# Delta de spécification : affichage-personnalise

## MODIFIED Requirements

### Requirement: AFF-10 Navigation regroupée
La navigation DOIT (MUST) présenter dans cet ordre « Ma veille », « Actualités », « S'abonner », « Inventaire », « Alertes » (desktop), « À propos », puis à droite l'icône de paramétrage, le nom et « Se déconnecter » (sous-menus : S2). Un sous-menu DOIT (MUST) s'ouvrir par un bouton `aria-expanded`. Repère sur l'entrée de la page courante ; navigation identique dans les quatre mises en page.
Source : porteur, 2026-12-07, 2026-12-11 et 2026-12-12 ; AFF-05 ; ADR-0023. Statut : [EXIGENCE].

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
