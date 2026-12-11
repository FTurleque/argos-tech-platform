# Delta de spécification : profils-veille

## ADDED Requirements

### Requirement: PRF-23 Page « Actualités » filtrée par thème
Le système DOIT (MUST) présenter dans une page « Actualités », ouverte par un lien simple, les éléments informatifs visibles (PRF-21), paginés par date décroissante, avec source, date, lien, motifs et faits (PRF-11), un élément reçu plusieurs fois paraissant une fois. La page DOIT (MUST) offrir un filtre : « Tous », puis les seuls thèmes non vides avec leur nombre dans la fenêtre de veille.
Source : porteur, 2026-12-07 et 2026-12-11 ; PRF-12, PRF-13 ; SUJ-10. Statut : [EXIGENCE].

#### Scenario: PRF-23-S1 Thèmes du filtre
- **GIVEN** un utilisateur dont les sources suivies ont publié des articles rangés dans « IA » et « Java », et aucun dans « Cinéma »
- **WHEN** il ouvre « Actualités »
- **THEN** le filtre propose « Tous », « IA » et « Java » avec leurs nombres, « Tous » étant choisi
- **AND** « Cinéma » n'y figure pas

#### Scenario: PRF-23-S2 Page d'un thème
- **WHEN** l'utilisateur choisit « Java » dans le filtre
- **THEN** la page « Actualités » n'affiche que les éléments de ce thème, du plus récent au plus ancien
- **AND** un élément reçu par plusieurs sources ou retenu par plusieurs sujets n'y paraît qu'une fois
- **AND** l'adresse `#/actualites?theme=Java` mène à ce même filtre

#### Scenario: PRF-23-S3 Rien à lire
- **GIVEN** un utilisateur qui ne suit aucune source ni aucun sujet
- **WHEN** il ouvre « Actualités »
- **THEN** la page l'invite à choisir des sujets et propose un lien vers « Gérer l'actualité »

## MODIFIED Requirements

### Requirement: PRF-16 Profil culture
Le système DOIT (MUST) publier au catalogue un profil `culture` et la page « Actualités » (PRF-23) DOIT (MUST) y restituer, dans le thème « Cinéma et séries », les éléments retenus par les entités que l'utilisateur suit.
Source : D-6 de l'étude des vignettes, 2026-11-29 ; étude « Entités suivies » ; ADR-0024 (Accepté) ; ENT-03, ENT-05, ENT-06, ENT-08 ; porteur, 2026-12-07 et 2026-12-11 (PRF-21, PRF-23, SUJ-13). Statut : [EXIGENCE].

#### Scenario: PRF-16-S1 Rubriques du profil
- **GIVEN** `bea`, de profil `developpeur`, qui suit un film pour la première fois
- **WHEN** elle ouvre « Actualités »
- **THEN** les rubriques « Actualités », « Sorties » et « Disponibilités » du profil `culture` s'ajoutent aux siennes, les deux profils se cumulant (PRF-01, PRF-04)

#### Scenario: PRF-16-S2 Aucune entité suivie
- **GIVEN** `paul`, de profil `culture`, qui ne suit aucune entité
- **WHEN** il ouvre « Actualités »
- **THEN** les trois rubriques sont vides et proposent d'ouvrir la page « Gérer l'actualité » (SUJ-13)

#### Scenario: PRF-16-S3 Contenu d'un élément
- **GIVEN** `bea` qui suit un film dont un article, une sortie et une disponibilité sont retenus
- **WHEN** elle ouvre « Actualités »
- **THEN** chaque élément porte sa source et ses motifs, et la disponibilité porte en plus l'attribution JustWatch

#### Scenario: PRF-16-S4 Contenu des rubriques
- **GIVEN** `bea` qui suit un film dont un article, une sortie et une disponibilité sont retenus
- **WHEN** elle ouvre « Actualités »
- **THEN** « Actualités » restitue les articles des médias, « Sorties » les événements datés annoncés et « Disponibilités » les disponibilités observées

#### Scenario: PRF-16-S5 Absents de « Ma veille »
- **GIVEN** `bea` qui suit un film dont une sortie est retenue
- **WHEN** elle ouvre « Ma veille »
- **THEN** aucun élément du thème « Cinéma et séries » n'y paraît (PRF-21)

### Requirement: PRF-12 Actualités des sources web suivies
Le système DOIT (MUST) inclure dans la page « Actualités » (PRF-23), et non dans « Ma veille », les actualités des sources web que l'utilisateur suit : ses sources personnelles et celles des espaces dont il est membre.
Source : demande du porteur (2026-12-03) ; WEB-01-S1 ; PRF-02 ; PRF-10 ; porteur, 2026-12-07 et 2026-12-11 (PRF-21, PRF-23). Statut : [EXIGENCE].

#### Scenario: PRF-12-S1 Source suivie
- **GIVEN** un utilisateur qui suit un flux personnel ayant publié un article
- **WHEN** il consulte « Actualités »
- **THEN** l'article paraît comme actualité, avec sa source, sa date et son lien

#### Scenario: PRF-12-S2 Source d'autrui
- **GIVEN** un article reçu seulement par la source personnelle d'un autre compte
- **WHEN** l'utilisateur consulte « Actualités »
- **THEN** l'article n'est ni affiché ni compté

#### Scenario: PRF-12-S3 Même article par deux sources
- **WHEN** un article arrive par deux sources suivies
- **THEN** il paraît une seule fois et cite les deux sources (WEB-05)
- **AND** il compte une seule fois dans le total exact (PRF-10)

### Requirement: PRF-13 Présentation par thèmes
Le système DOIT (MUST) présenter la page « Actualités » (PRF-23) par thème, avec un filtre dans la page donnant le nombre d'éléments de chaque thème, chaque thème paginé au format commun, par date décroissante. Une actualité relève du thème de sa source, ou « Sans thème ».
Source : demande du porteur (2026-12-03) ; PRF-09 ; porteur, 2026-12-07 et 2026-12-11 (PRF-21, PRF-23). Statut : [EXIGENCE].

#### Scenario: PRF-13-S1 Menu des thèmes
- **GIVEN** des actualités de sources rangées dans « IA » et « Java »
- **WHEN** l'utilisateur ouvre « Actualités »
- **THEN** le filtre de la page propose « IA » et « Java » avec leurs totaux
- **AND** choisir « IA » n'affiche que les actualités de ce thème

#### Scenario: PRF-13-S2 Thème vide ou disparu
- **WHEN** l'utilisateur demande un thème qui n'a plus aucun élément
- **THEN** la page est vide avec un message, et le filtre de la page reste utilisable

#### Scenario: PRF-13-S3 Article reçu par deux thèmes
- **GIVEN** un article reçu par deux sources de thèmes différents
- **WHEN** l'utilisateur parcourt les thèmes
- **THEN** il paraît dans le seul thème de la source qui l'a reçu la première

#### Scenario: PRF-13-S4 Thèmes propres à certains éléments
- **GIVEN** des sorties, disponibilités et parutions, et des baromètres d'emploi
- **WHEN** l'utilisateur ouvre « Actualités »
- **THEN** le filtre de la page range les sorties, disponibilités et parutions dans les thèmes « Cinéma et séries » et « Musique »
- **AND** il range les baromètres dans le thème « Emploi »

#### Scenario: PRF-13-S5 Actualités sans thème
- **GIVEN** des actualités de sources sans thème et d'une source rangée dans « IA »
- **WHEN** l'utilisateur ouvre « Actualités »
- **THEN** le filtre de la page propose « Sans thème » en dernier, après « IA », avec le total des actualités des sources sans thème
- **AND** choisir « Sans thème » n'affiche que ces actualités
- **AND** le nom « Sans thème » est refusé à une source (décision du porteur du 2026-12-09)

## REMOVED Requirements

### Requirement: PRF-20 Page « Actualités »
**Reason**: « Actualités » devient un lien simple de la navigation ; les thèmes passent d'un sous-menu à un filtre dans la page (décision du porteur, 2026-12-11).
**Migration**: PRF-23 reprend la page, son contenu et l'adresse `#/actualites?theme=` ; « Gérer mes sujets » devient « Gérer l'actualité » dans « S'abonner » (SUJ-13).
