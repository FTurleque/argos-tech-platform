# catalogue-sujets Specification

## Purpose

Permettre à une personne de suivre une technologie en un clic depuis un catalogue de sujets que tient l'exploitant : suivre un sujet crée un abonnement personnel au filtre `SUJET` et active le profil de veille qui le restitue, ne plus le suivre le retire. Fiche : [/docs/specifications/catalogue-sujets.md](/docs/specifications/catalogue-sujets.md).

## Requirements

### Requirement: SUJ-01 Fiche de sujet au catalogue
Le système DOIT (MUST) charger au démarrage les fiches de sujets publiées par l'exploitant, chacune portant identifiant unique, libellé, description d'une phrase, catégorie, profil qui la restitue, icône et au moins un critère, et DOIT (MUST) refuser de démarrer sur une fiche invalide en nommant fichier et champ fautifs.
Source : décisions D-1 et D-7 du porteur du projet, 2026-11-29 ; étude du 2026-11-29 ; ARCH-0060 (Accepté). Statut : [EXIGENCE].

#### Scenario: SUJ-01-S1 Fiche complète
- **GIVEN** une fiche `openjdk` de catégorie `developpement`, rattachée au profil `developpeur`, avec l'icône `langage` et les produits `eclipse-temurin` et `openjdk-builds-from-oracle`
- **WHEN** Argos démarre
- **THEN** le sujet `openjdk` figure au catalogue

#### Scenario: SUJ-01-S2 Fiche sans critère
- **GIVEN** une fiche sans technologie, paquet, source ni produit
- **WHEN** Argos démarre
- **THEN** le démarrage échoue avec un message nommant le fichier et le champ manquant

#### Scenario: SUJ-01-S3 Profil ou icône inconnus
- **GIVEN** une fiche qui désigne un profil absent du catalogue des profils, ou une icône absente du jeu d'icônes d'Argos
- **WHEN** Argos démarre
- **THEN** le démarrage échoue avec un message nommant le fichier et la valeur inconnue

#### Scenario: SUJ-01-S4 Critères d'une fiche
- **GIVEN** des fiches dont l'unique critère est respectivement une technologie, un paquet, une source propre au sujet ou un produit du calendrier des sorties
- **WHEN** Argos démarre
- **THEN** chacun de ces sujets figure au catalogue

#### Scenario: SUJ-01-S5 Source partagée sans règle de sélection
- **GIVEN** une fiche dont une source alimente aussi un autre sujet et qui ne déclare pas de règle de sélection (SUJ-09)
- **WHEN** Argos démarre
- **THEN** le démarrage échoue avec un message nommant le fichier et le champ manquant

### Requirement: SUJ-02 Catalogue consultable en vignettes
Le système DOIT (MUST) restituer à tout utilisateur connecté le catalogue des sujets, paginé au format commun, filtrable par catégorie, par texte et par sujets suivis, chaque sujet portant l'état de suivi de l'appelant, et l'IHM DOIT (MUST) présenter chaque sujet en vignette dans « Gérer ma veille », avec les mêmes informations dans toutes les mises en page.
Source : porteur, 2026-11-29 et 2026-12-11 ; ARCH-0059 (Accepté) ; AFF-02. Statut : [EXIGENCE].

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

### Requirement: SUJ-03 Suivre un sujet
Le système DOIT (MUST) créer, quand un utilisateur suit un sujet, un abonnement personnel actif dont l'unique critère est le sujet (filtre `SUJET`), avec le canal et la fréquence par défaut, et activer pour lui le profil de veille du sujet s'il ne l'a pas activé. Suivre un sujet déjà suivi NE DOIT PAS (MUST NOT) créer de second abonnement.
Source : demande du porteur du projet, 2026-11-29 ; ABO-04 ; PRF-01. Statut : [EXIGENCE].

#### Scenario: SUJ-03-S1 Premier suivi
- **GIVEN** `bea`, profil `developpeur` inactif, qui ne suit pas `python`
- **WHEN** elle suit `python`
- **THEN** un abonnement personnel actif au filtre `SUJET=python` est créé pour elle
- **AND** son profil `developpeur` est actif
- **AND** la vignette `python` indique « Suivi »

#### Scenario: SUJ-03-S2 Suivi répété
- **GIVEN** `bea` qui suit déjà `python`
- **WHEN** elle demande de nouveau à suivre `python`
- **THEN** la réponse indique le suivi existant
- **AND** elle n'a toujours qu'un abonnement au filtre `SUJET=python`

#### Scenario: SUJ-03-S3 Sujet inconnu
- **WHEN** un utilisateur demande à suivre un sujet absent du catalogue
- **THEN** la demande est refusée par une réponse 404

### Requirement: SUJ-04 Ne plus suivre un sujet
Le système DOIT (MUST) supprimer, quand un utilisateur ne suit plus un sujet, son abonnement personnel au filtre de ce sujet, sans désactiver son profil de veille ni toucher aux abonnements d'équipe.
Source : décision D-4 du porteur du projet, 2026-11-29 ; ABO-08. Statut : [EXIGENCE].

#### Scenario: SUJ-04-S1 Fin du suivi
- **GIVEN** `bea` qui suit `python`
- **WHEN** elle ne le suit plus
- **THEN** son abonnement au filtre `SUJET=python` est supprimé
- **AND** son profil `developpeur` reste actif
- **AND** la vignette `python` indique « Suivre »

#### Scenario: SUJ-04-S2 Sujet non suivi
- **GIVEN** `bea` qui ne suit pas `docker`
- **WHEN** elle demande à ne plus le suivre
- **THEN** la réponse est un succès sans effet

### Requirement: SUJ-05 Sujet inclus par l'équipe
Le système DOIT (MUST) indiquer comme « inclus » un sujet couvert par un abonnement d'équipe actif auquel l'utilisateur n'a pas renoncé, et NE DOIT PAS (MUST NOT) lui proposer de bouton de suivi ou de fin de suivi pour ce sujet.
Source : ABO-03, ABO-06 ; étude du 2026-11-29 ; SUJ-13. Statut : [EXIGENCE].

#### Scenario: SUJ-05-S1 Abonnement d'équipe obligatoire
- **GIVEN** un abonnement d'équipe obligatoire au filtre `SUJET=docker` dans l'espace de `bea`
- **WHEN** `bea` ouvre la page « Gérer ma veille »
- **THEN** la vignette `docker` indique « Inclus », sans bouton

### Requirement: SUJ-06 Indicateurs d'une vignette
Le système DOIT (MUST) donner pour chaque sujet le nombre d'éléments rapprochés sur les 30 derniers jours et le nombre de comptes qui le suivent personnellement sur l'instance, ce dernier seulement s'il atteint 5 ; il NE DOIT PAS (MUST NOT) révéler quels comptes suivent un sujet. Les indicateurs sont recalculés au moins une fois par jour.
Source : décision D-3 du porteur du projet, 2026-11-29. Statut : [EXIGENCE].

#### Scenario: SUJ-06-S1 Seuil atteint
- **GIVEN** 41 comptes qui suivent `python`
- **WHEN** un utilisateur consulte le catalogue après le recalcul
- **THEN** la vignette `python` indique « 41 personnes suivent »

#### Scenario: SUJ-06-S2 Seuil non atteint
- **GIVEN** 4 comptes qui suivent `kotlin`
- **WHEN** un utilisateur consulte le catalogue
- **THEN** la vignette `kotlin` n'affiche aucun nombre de personnes
- **AND** la réponse de l'API ne contient pas ce nombre

### Requirement: SUJ-07 Icônes servies par Argos
L'IHM DOIT (MUST) dessiner l'icône d'un sujet à partir du jeu d'icônes neutres embarqué dans Argos et NE DOIT PAS (MUST NOT) afficher de logo de marque ni charger d'image externe pour une vignette.
Source : étude du 2026-11-29 (droits des marques) ; politique de sécurité du contenu du portail ; SUJ-13. Statut : [EXIGENCE].

#### Scenario: SUJ-07-S1 Aucune image externe
- **WHEN** la page « Gérer ma veille » est affichée
- **THEN** aucune requête d'image ne part vers une autre origine que celle d'Argos

### Requirement: SUJ-08 Sujet retiré du catalogue
Le système DOIT (MUST) conserver l'abonnement d'un utilisateur à un sujet retiré du catalogue, le restituer dans ses abonnements comme portant sur un sujet retiré, et NE DOIT PAS (MUST NOT) en tirer d'élément de veille.
Source : étude du 2026-11-29. Statut : [EXIGENCE].

#### Scenario: SUJ-08-S1 Fiche supprimée
- **GIVEN** `bea` qui suit `kotlin`, puis une version d'Argos dont le catalogue ne contient plus `kotlin`
- **WHEN** `bea` consulte ses abonnements
- **THEN** l'abonnement au filtre `SUJET=kotlin` est listé comme portant sur un sujet retiré
- **AND** ni « Ma veille » ni « Actualités » ne contiennent d'élément issu de ce sujet

### Requirement: SUJ-09 Règle de sélection d'une source partagée
Une fiche dont une source alimente d'autres sujets ou publie sur plusieurs produits DOIT (MUST) déclarer une règle de sélection et des exemples pertinents et hors sujet ; le système NE DOIT PAS (MUST NOT) rattacher au sujet une publication que la règle écarte, et le contrôle du catalogue DOIT (MUST) échouer sur un exemple mal classé.
Source : décision D-7 du porteur du projet, 2026-11-29 (catalogue fourni, « Passer d'une idée à une vignette active »). Statut : [EXIGENCE].

#### Scenario: SUJ-09-S1 Journal des changements partagé
- **GIVEN** les sujets `github-actions` et `github-copilot`, alimentés par le même journal des changements, chacun avec sa règle de sélection
- **WHEN** le journal publie une annonce sur l'assistant Copilot qui mentionne GitHub
- **THEN** l'annonce est rattachée à `github-copilot`
- **AND** elle n'est pas rattachée à `github-actions`

#### Scenario: SUJ-09-S2 Exemple mal classé
- **GIVEN** une fiche dont la règle retient l'un de ses exemples hors sujet
- **WHEN** le contrôle du catalogue s'exécute
- **THEN** il échoue en nommant la fiche et l'exemple

#### Scenario: SUJ-09-S3 Source propre au sujet
- **GIVEN** la fiche `python`, dont le flux du blog officiel ne publie que sur Python
- **WHEN** le catalogue est chargé
- **THEN** la fiche est acceptée sans règle de sélection

#### Scenario: SUJ-09-S4 Contenu d'une règle de sélection
- **GIVEN** la fiche `github-actions`, alimentée par un journal des changements partagé avec `github-copilot`
- **WHEN** le catalogue est chargé
- **THEN** sa règle de sélection déclare les rubriques de la source, les termes à inclure et les termes à exclure
- **AND** la fiche porte au moins deux publications pertinentes et deux publications hors sujet comme exemples

#### Scenario: SUJ-09-S5 Exemple pertinent écarté
- **GIVEN** une fiche dont la règle écarte l'un de ses exemples pertinents
- **WHEN** le contrôle du catalogue s'exécute
- **THEN** il échoue en nommant la fiche et l'exemple

### Requirement: SUJ-10 Un élément, plusieurs motifs
Le système DOIT (MUST) restituer une seule fois, dans « Ma veille » et dans le fil des abonnements, un élément retenu par plusieurs sujets ou abonnements de l'utilisateur, avec la liste de tous les sujets qui l'ont retenu.
Source : décision D-7 du porteur du projet, 2026-11-29 (catalogue fourni : « conserver un seul élément et indiquer les sujets correspondants ») ; décision du porteur du 2026-12-08 (Q-11) : « Actualités » ne porte aucun motif. Statut : [EXIGENCE].

#### Scenario: SUJ-10-S1 Deux sujets pour une même publication
- **GIVEN** `bea`, qui suit `quarkus` et `postgresql`, et une publication retenue par les deux sujets
- **WHEN** elle ouvre « Ma veille »
- **THEN** la publication apparaît une seule fois
- **AND** elle porte les motifs `quarkus` et `postgresql`

### Requirement: SUJ-11 Distributions distinguées
Le système DOIT (MUST) restituer les échéances d'un sujet qui regroupe plusieurs produits du calendrier (par exemple les distributions du JDK pour `openjdk`) produit par produit, chaque échéance nommant son produit, et NE DOIT PAS (MUST NOT) attribuer à l'ensemble du sujet l'échéance d'un seul produit.
Source : décision D-7 du porteur du projet, 2026-11-29 (« fin de support d'une distribution Java attribuée à toutes les JVM », exemple à écarter du catalogue fourni). Statut : [EXIGENCE].

#### Scenario: SUJ-11-S1 Fin de support d'une distribution
- **GIVEN** `bea`, qui suit `openjdk`, dont la fiche regroupe `eclipse-temurin` et `openjdk-builds-from-oracle`, et une fin de support d'une branche d'`openjdk-builds-from-oracle` seulement
- **WHEN** elle ouvre « Ma veille »
- **THEN** l'échéance est restituée avec le nom de la distribution concernée
- **AND** aucune fin de support n'est restituée pour `eclipse-temurin`

### Requirement: SUJ-12 Sources éditoriales d'un sujet
Le système DOIT (MUST) collecter une fois par instance chaque source éditoriale active d'un sujet publié et en restituer les articles dans « Actualités », avec éditeur et licence, aux seuls comptes qu'un abonnement actif fait suivre ce sujet, sans exposer une donnée d'un espace ou d'un compte à un autre.
Source : Q-3 (porteur, 2026-12-10) ; Q-2 ; PRF-21 ; GEN-0062 ; BE-0028 ; ADR-0025 et ADR-0044 (Remplacés) ; ADR-0050 (Accepté, archivé). Statut : [EXIGENCE].

#### Scenario: SUJ-12-S1 Article d'un sujet suivi
- **GIVEN** `bea`, qui suit `quarkus`, dont la fiche désigne la source éditoriale active `quarkus-blog`, et un article publié par ce flux
- **WHEN** la source est collectée puis `bea` ouvre « Actualités »
- **THEN** l'article y paraît une fois, citant la source avec son éditeur et sa licence
- **AND** il ne paraît pas dans « Ma veille »

#### Scenario: SUJ-12-S2 Sujet non suivi
- **GIVEN** `jules`, qui ne suit pas `quarkus` et dont aucune équipe ne le suit, et le même article
- **WHEN** il ouvre « Actualités »
- **THEN** l'article n'y paraît pas

#### Scenario: SUJ-12-S3 Suivi par l'équipe, renoncement et suspension
- **GIVEN** un abonnement d'équipe actif au sujet `quarkus` dans l'espace de `bea`, qu'elle n'a pas quitté
- **WHEN** elle ouvre « Actualités »
- **THEN** l'article y paraît
- **AND** il n'y paraît plus si elle quitte cet abonnement facultatif, ni pour un compte dont le seul abonnement au sujet est suspendu

#### Scenario: SUJ-12-S4 Isolement entre espaces
- **GIVEN** `bea`, membre de l'espace A, et `hugo`, membre de l'espace B, qui suivent tous deux `quarkus`, et une source web propre à l'espace A
- **WHEN** chacun ouvre « Actualités »
- **THEN** tous deux voient l'article de la source éditoriale
- **AND** `hugo` ne voit ni la source de l'espace A ni ses actualités

#### Scenario: SUJ-12-S5 Source retirée ou sujet retiré
- **GIVEN** une source éditoriale que plus aucune fiche publiée ne désigne, parce qu'elle a quitté le catalogue ou que son sujet est retiré
- **WHEN** Argos redémarre
- **THEN** la source n'est plus collectée et ses articles ne sont plus restitués

#### Scenario: SUJ-12-S6 Source réservée à l'exploitant
- **GIVEN** une source éditoriale collectée
- **WHEN** un utilisateur liste ses sources web, ou tente de la créer, de la modifier ou de la supprimer
- **THEN** elle n'apparaît pas dans sa liste et aucune écriture n'est admise

#### Scenario: SUJ-12-S7 Catalogue des sources invalide
- **GIVEN** une fiche qui désigne une source éditoriale absente du catalogue, une source d'adresse non `https`, ou une source désignée par deux fiches
- **WHEN** Argos démarre
- **THEN** le démarrage échoue en nommant le fichier et le champ fautifs

#### Scenario: SUJ-12-S8 Source inactive
- **GIVEN** une source éditoriale déclarée inactive au catalogue, parce que sa licence attend la décision du porteur, et désignée par la fiche `python`
- **WHEN** Argos démarre
- **THEN** la source n'est ni tenue en base ni collectée
- **AND** aucun article n'en paraît pour les comptes qui suivent `python`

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

### Requirement: SUJ-14 Texte cherché compté sans accents
Le catalogue des sujets DOIT (MUST) refuser (400, paramètre `q`) un texte non vide qui ne compte aucun caractère une fois sans accents, avant toute recherche ; un texte d'un caractère reste admis, et un texte absent ou blanc ne restreint pas le catalogue (SUJ-02).
Source : décision du porteur, 2026-12-18 (règle d'ENT-22). Statut : [EXIGENCE].

#### Scenario: SUJ-14-S1 Texte sans caractère une fois sans accents
- **WHEN** un utilisateur cherche un texte fait seulement d'accents détachés
- **THEN** la recherche est refusée en 400, le paramètre `q` nommé
