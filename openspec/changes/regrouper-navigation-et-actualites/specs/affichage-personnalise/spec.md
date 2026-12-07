# Delta de spécification : affichage-personnalise

## ADDED Requirements

### Requirement: AFF-10 Navigation regroupée
La navigation principale DOIT (MUST) présenter, dans cet ordre : « Ma veille », « Actualités » (sous-menu), « Suivre » (sous-menu : Découvrir quand la page existe, Abonnements, Recherche), « Inventaire », « Alertes » sur le client desktop, puis une icône de paramètres (sous-menu : Profil, Mise en page, Poste sur le client desktop, Intégrité pour un administrateur plateforme, À propos). Un sous-menu DOIT (MUST) s'ouvrir et se fermer au clic ou au clavier sur un bouton qui annonce son état (`aria-expanded`), se fermer par Échap en rendant le focus au bouton, et se fermer quand on choisit une entrée ou qu'on clique ailleurs. L'icône de paramètres DOIT (MUST) porter un nom accessible. L'entrée de premier niveau qui contient la page courante DOIT (MUST) en porter le repère. La navigation DOIT (MUST) être la même dans les quatre mises en page et rester utilisable sans défilement horizontal à 320 px.
Source : porteur du projet, 2026-12-07, sur maquette ; AFF-02 ; AFF-05 ; ADR-0023 (Accepté). Statut : [PROPOSITION].

#### Scenario: AFF-10-S1 Ordre et regroupement
- **GIVEN** un utilisateur connecté sur le portail web, sans rôle d'administration
- **WHEN** il affiche n'importe quelle page
- **THEN** la navigation montre « Ma veille », « Actualités », « Suivre », « Inventaire » et l'icône de paramètres
- **AND** ni « Alertes », ni « Poste », ni « Intégrité » n'y figurent

#### Scenario: AFF-10-S2 Entrées conditionnelles
- **GIVEN** un administrateur plateforme sur le client desktop
- **WHEN** il ouvre le sous-menu des paramètres
- **THEN** il y trouve Profil, Mise en page, Poste, Intégrité et À propos
- **AND** « Alertes » est visible au premier niveau avec le nombre d'alertes ouvertes

#### Scenario: AFF-10-S3 Clavier
- **WHEN** l'utilisateur atteint « Suivre » par Tab et appuie sur Entrée
- **THEN** le bouton annonce `aria-expanded="true"` et Tab parcourt les liens du sous-menu
- **AND** Échap referme le sous-menu et rend le focus au bouton « Suivre »

#### Scenario: AFF-10-S4 Repère de page
- **WHEN** l'utilisateur ouvre « Abonnements » depuis « Suivre »
- **THEN** « Suivre » porte le repère de la page courante et le lien « Abonnements » porte `aria-current="page"`

#### Scenario: AFF-10-S5 Anciennes adresses
- **WHEN** l'utilisateur ouvre `#/abonnements`, `#/profil`, `#/affichage` ou `#/a-propos` depuis un favori
- **THEN** la vue s'affiche sans redirection
