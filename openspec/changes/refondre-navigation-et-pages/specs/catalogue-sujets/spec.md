# Delta de spécification : catalogue-sujets

## ADDED Requirements

### Requirement: SUJ-13 « Gérer ma veille » et « Gérer l'actualité »
L'IHM DOIT (MUST) répartir les vignettes selon ce qu'apporte leur suivi : « Gérer ma veille » présente le catalogue des sujets, qui alimente « Ma veille » ; « Gérer l'actualité » présente ce qui n'alimente qu'« Actualités » : thèmes des sources web, entités du cinéma et des séries, puis musique et baromètres de l'emploi une fois livrés. Une vignette NE DOIT PAS (MUST NOT) paraître dans les deux pages.
Source : porteur, 2026-12-11 (Q-24) ; PRF-21 ; SUJ-12. Statut : [EXIGENCE].

#### Scenario: SUJ-13-S1 Sujet technique
- **GIVEN** le sujet `docker`, qui apporte des versions et des articles
- **WHEN** l'utilisateur ouvre « Gérer ma veille » puis « Gérer l'actualité »
- **THEN** la vignette `docker` paraît dans « Gérer ma veille » seulement
- **AND** la page indique, une fois pour tous ses sujets, que le suivi d'un sujet apporte aussi les articles de ses sources éditoriales dans « Actualités »

#### Scenario: SUJ-13-S2 Entité du cinéma
- **WHEN** l'utilisateur ouvre « Gérer l'actualité »
- **THEN** il y trouve la recherche des entités du cinéma et des séries et les thèmes de ses sources web
- **AND** ni l'une ni les autres ne paraissent dans « Gérer ma veille »

#### Scenario: SUJ-13-S3 Thème d'une source
- **GIVEN** deux sources web rangées dans « IA »
- **WHEN** l'utilisateur ouvre « Gérer l'actualité »
- **THEN** une vignette « IA » indique deux sources et mène à « Sources », restreinte à ce thème

## MODIFIED Requirements

### Requirement: SUJ-02 Catalogue consultable en vignettes
Le système DOIT (MUST) restituer à tout utilisateur connecté le catalogue des sujets, paginé au format commun, filtrable par catégorie, par texte et par sujets suivis, chaque sujet portant l'état de suivi de l'appelant, et l'IHM DOIT (MUST) présenter chaque sujet en vignette dans « Gérer ma veille », avec les mêmes informations dans toutes les mises en page.
Source : porteur, 2026-11-29 et 2026-12-11 ; ADR-0040 (Accepté) ; AFF-02. Statut : [EXIGENCE].

#### Scenario: SUJ-02-S1 Onglet d'une catégorie
- **GIVEN** le catalogue des dix sujets de départ
- **WHEN** l'utilisateur ouvre l'onglet « Développement » de la page « Gérer ma veille »
- **THEN** les dix sujets s'affichent en vignettes, triés par libellé
- **AND** chaque vignette indique s'il les suit, si son équipe les suit ou non

#### Scenario: SUJ-02-S2 Recherche
- **WHEN** l'utilisateur cherche « jvm »
- **THEN** les sujets dont le libellé, la description ou les mots-clés contiennent « jvm » sont restitués, et eux seuls

#### Scenario: SUJ-02-S3 Mise en page
- **GIVEN** un utilisateur qui a choisi la mise en page « gazette »
- **WHEN** il ouvre la page « Gérer ma veille »
- **THEN** chaque vignette porte les mêmes informations et le même bouton que dans la mise en page « classique »

#### Scenario: SUJ-02-S4 Sujets suivis seulement
- **GIVEN** `bea`, qui suit `python` personnellement, dont l'équipe suit `docker` par un abonnement d'équipe, et qui ne suit pas `kotlin`
- **WHEN** elle restreint le catalogue aux sujets suivis
- **THEN** `python` et `docker` sont restitués, et `kotlin` ne l'est pas

#### Scenario: SUJ-02-S5 Contenu d'une vignette
- **GIVEN** les sujets `python`, suivi personnellement par `bea`, `docker`, inclus par un abonnement d'équipe, et `kotlin`, non suivi
- **WHEN** `bea` ouvre la page « Gérer ma veille »
- **THEN** chaque vignette affiche l'icône, le libellé et les indicateurs du sujet
- **AND** elle reflète l'état de suivi de `bea` : bouton « Suivi » pour `python`, bouton « Suivre » pour `kotlin`, mention « Inclus » sans bouton pour `docker` (SUJ-05)

### Requirement: SUJ-05 Sujet inclus par l'équipe
Le système DOIT (MUST) indiquer comme « inclus » un sujet couvert par un abonnement d'équipe actif auquel l'utilisateur n'a pas renoncé, et NE DOIT PAS (MUST NOT) lui proposer de bouton de suivi ou de fin de suivi pour ce sujet.
Source : ABO-03, ABO-06 ; étude du 2026-11-29 ; SUJ-13. Statut : [EXIGENCE].

#### Scenario: SUJ-05-S1 Abonnement d'équipe obligatoire
- **GIVEN** un abonnement d'équipe obligatoire au filtre `SUJET=docker` dans l'espace de `bea`
- **WHEN** `bea` ouvre la page « Gérer ma veille »
- **THEN** la vignette `docker` indique « Inclus », sans bouton

### Requirement: SUJ-07 Icônes servies par Argos
L'IHM DOIT (MUST) dessiner l'icône d'un sujet à partir du jeu d'icônes neutres embarqué dans Argos et NE DOIT PAS (MUST NOT) afficher de logo de marque ni charger d'image externe pour une vignette.
Source : étude du 2026-11-29 (droits des marques) ; politique de sécurité du contenu du portail ; SUJ-13. Statut : [EXIGENCE].

#### Scenario: SUJ-07-S1 Aucune image externe
- **WHEN** la page « Gérer ma veille » est affichée
- **THEN** aucune requête d'image ne part vers une autre origine que celle d'Argos
