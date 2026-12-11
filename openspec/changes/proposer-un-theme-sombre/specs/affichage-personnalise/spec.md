# Delta de spécification : affichage-personnalise

## ADDED Requirements

### Requirement: AFF-12 Thème clair ou sombre
Le système DOIT (MUST) offrir les thèmes « Système » (défaut), « Clair » et « Sombre », choisis par un bouton de la barre et dans « Mise en page », mémorisés sur le compte pour le portail web et le desktop. Le thème DOIT (MUST) s'appliquer au cadre et aux quatre mises en page, contrastes conformes au référentiel retenu. Sans session ou avant la lecture de la préférence, l'IHM DOIT (MUST) suivre le système.
Source : porteur, 2026-12-11 ; AFF-03 ; AFF-05 ; ADR-0023. Statut : [EXIGENCE].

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
