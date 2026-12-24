# Delta de spécification : entites-suivies

## ADDED Requirements

### Requirement: ENT-23 Longueur maximale et caractères du texte cherché
La recherche d'entités DOIT (MUST) refuser avant toute recherche, par une réponse 400 `DONNEE_INVALIDE` qui nomme le paramètre `q`, un texte absent, de plus de 100 caractères, espaces de début et de fin non comptés, ou qui porte un caractère de contrôle ; à 100 caractères, le texte est accepté.
Source : contrat de `GET /api/v1/entites` (`argos-ui/src/api/openapi.json`) ; fiche, DF-ENT-5 ; revue du 2026-12-24. Statut : [PROPOSITION].

#### Scenario: ENT-23-S1 Texte de 100 caractères
- **GIVEN** un utilisateur connecté
- **WHEN** il cherche un texte de 100 lettres
- **THEN** la recherche est acceptée par une réponse 200 au format paginé commun

#### Scenario: ENT-23-S2 Texte de 101 caractères
- **GIVEN** un utilisateur connecté
- **WHEN** il cherche un texte de 101 lettres
- **THEN** la recherche est refusée par une réponse 400 `DONNEE_INVALIDE` qui nomme le paramètre `q`
- **AND** aucune entité n'est restituée

#### Scenario: ENT-23-S3 Texte absent
- **GIVEN** un utilisateur connecté
- **WHEN** il appelle la recherche sans paramètre `q`
- **THEN** la recherche est refusée par une réponse 400 qui nomme le paramètre `q`

#### Scenario: ENT-23-S4 Caractère de contrôle
- **GIVEN** un utilisateur connecté
- **WHEN** il cherche un texte qui porte un caractère nul, puis un texte qui porte une tabulation entre deux lettres
- **THEN** chaque recherche est refusée par une réponse 400 `DONNEE_INVALIDE` qui nomme le paramètre `q`
- **AND** aucune entité n'est restituée

#### Scenario: ENT-23-S5 Espaces de début et de fin non comptés
- **GIVEN** un utilisateur connecté
- **WHEN** il cherche un texte de 100 lettres précédé et suivi d'espaces
- **THEN** la recherche est acceptée par une réponse 200

### Requirement: ENT-24 Filtre de la recherche par type d'entité
La recherche d'entités DOIT (MUST) accepter un paramètre `type` facultatif, lu sans casse, parmi `PERSONNE`, `FILM`, `COLLECTION`, `SERIE`, `SOCIETE`, `PLATEFORME`, `UNIVERS`, `MEDIA`, `ARTISTE` et `LABEL`, ne restituer alors que les entités de ce type, et refuser tout autre type par une réponse 400 `DONNEE_INVALIDE` qui nomme le paramètre `type`.
Source : fiche, sections « Entrées, sorties et validations » et « Musique » ; ENT-12 ; revue du 2026-12-24. Statut : [PROPOSITION].

#### Scenario: ENT-24-S1 Recherche restreinte aux films
- **GIVEN** le film « Alien » et l'univers « Alien », tous deux connus
- **WHEN** un utilisateur connecté cherche « alien » avec le type `FILM`
- **THEN** le film est restitué et l'univers ne l'est pas

#### Scenario: ENT-24-S2 Recherche restreinte aux artistes
- **GIVEN** trois artistes nommés « Nirvana » dans MusicBrainz
- **WHEN** un utilisateur connecté cherche « Nirvana » avec le type `ARTISTE`
- **THEN** les trois artistes sont restitués, chacun avec le type `ARTISTE`
- **AND** aucune entité d'un autre type n'est restituée

#### Scenario: ENT-24-S3 Type écrit en minuscules
- **GIVEN** le film « Alien » connu
- **WHEN** un utilisateur connecté cherche « alien » avec le type `film`
- **THEN** la recherche est acceptée et le film est restitué

#### Scenario: ENT-24-S4 Type inconnu
- **GIVEN** un utilisateur connecté
- **WHEN** il cherche « alien » avec le type `TOURNEE`
- **THEN** la recherche est refusée par une réponse 400 `DONNEE_INVALIDE` qui nomme le paramètre `type`
- **AND** aucune entité n'est restituée

## MODIFIED Requirements

### Requirement: ENT-02 Recherche d'entités
Le système DOIT (MUST) restituer à tout utilisateur connecté, pour un texte d'au moins deux caractères, les entités correspondantes des fiches locales et de TMDB, chacune avec son type et un indice de désambiguïsation, au format paginé commun, et DOIT (MUST) restituer les fiches locales seules, avec la mention « recherche externe indisponible », si TMDB ne répond pas.
Source : étude « Entités suivies » ; ARCH-0059 (Accepté). Statut : [EXIGENCE].

#### Scenario: ENT-02-S1 Recherche d'une personne
- **WHEN** l'utilisateur cherche « Sigourney Weaver »
- **THEN** le résultat contient la personne avec l'indice « interprétation — Alien »

#### Scenario: ENT-02-S2 Source indisponible
- **GIVEN** TMDB qui ne répond pas
- **WHEN** l'utilisateur cherche « Star Wars »
- **THEN** la liste éditoriale `univers:star-wars` est restituée avec la mention « recherche externe indisponible »

#### Scenario: ENT-02-S3 Indice de désambiguïsation
- **WHEN** une recherche restitue des entités
- **THEN** chacune porte son type et un indice de désambiguïsation (métier, œuvre connue, années d'activité ou de sortie)

#### Scenario: ENT-02-S4 Texte de deux caractères
- **GIVEN** un utilisateur connecté et aucune entité dont le nom ou un alias contient « zz »
- **WHEN** il cherche « zz »
- **THEN** la recherche est acceptée par une réponse 200 au format paginé commun, avec un total de 0

#### Scenario: ENT-02-S5 Texte d'un seul caractère
- **GIVEN** un utilisateur connecté
- **WHEN** il cherche « a », puis « a » entouré d'espaces
- **THEN** chaque recherche est refusée par une réponse 400 `DONNEE_INVALIDE` qui nomme le paramètre `q`
- **AND** aucune entité n'est restituée

#### Scenario: ENT-02-S6 Appelant non connecté
- **GIVEN** une demande sans jeton
- **WHEN** elle cherche « alien »
- **THEN** la recherche est refusée par une réponse 401
- **AND** aucune entité n'est restituée

### Requirement: ENT-03 Suivre une entité avec des options
Le système DOIT (MUST) permettre à un utilisateur de suivre une entité en créant un abonnement personnel au filtre `ENTITE` et à ses options (types d'événements parmi ceux du type d'entité, territoire, fonction pour une personne), DOIT (MUST) activer le profil `culture` s'il ne l'est pas, et DOIT (MUST) supprimer l'abonnement quand l'utilisateur ne la suit plus.
Source : catalogue étendu du 2026-11-29 ; D-4 et D-6 de l'étude des vignettes ; ABO-11. Statut : [EXIGENCE].

#### Scenario: ENT-03-S1 Suivi avec options par défaut
- **WHEN** `bea` suit le film `tmdb-film:348` sans changer les options
- **THEN** un abonnement personnel `ENTITE=tmdb-film:348` est créé avec le territoire `FR` et les types Actualités, Bandes-annonces et Sorties
- **AND** le profil `culture` de `bea` est actif

#### Scenario: ENT-03-S2 Ne plus suivre
- **GIVEN** `bea` qui suit `tmdb-film:348`
- **WHEN** elle choisit « Ne plus suivre »
- **THEN** l'abonnement est supprimé et plus aucun élément de ce film ne lui est restitué

#### Scenario: ENT-03-S3 Option inconnue
- **WHEN** un utilisateur suit une série avec le type d'événement « Tournées »
- **THEN** la demande est refusée par une réponse 400 nommant l'option

#### Scenario: ENT-03-S4 Options par défaut
- **WHEN** un utilisateur suit une entité sans changer les options
- **THEN** le territoire vaut `FR` et tous les types d'événements du type d'entité sont cochés

#### Scenario: ENT-03-S5 Entité inconnue
- **GIVEN** un identifiant bien formé, `tmdb-film:999999`, que ni une copie locale ni aucune source ne connaît
- **WHEN** un utilisateur connecté demande à suivre cette entité sans changer les options
- **THEN** la demande est refusée par une réponse 404
- **AND** aucun abonnement n'est créé

#### Scenario: ENT-03-S6 Identifiant mal formé
- **GIVEN** un identifiant qui n'a pas la forme `<source>:<identifiant>`, `film-348`
- **WHEN** un utilisateur connecté consulte cette entité, puis demande à la suivre
- **THEN** chaque demande est refusée par une réponse 404, comme pour une entité inconnue
- **AND** aucun abonnement n'est créé

#### Scenario: ENT-03-S7 Ne plus suivre l'entité que suit un autre compte
- **GIVEN** `bea` qui suit `tmdb-film:348`, et `paul` qui ne le suit pas
- **WHEN** `paul` choisit « Ne plus suivre » pour ce film
- **THEN** la demande de `paul` reçoit une réponse 204 sans effet
- **AND** l'abonnement de `bea` existe toujours et le film reste suivi pour elle

### Requirement: ENT-08 Presse lue par flux RSS seulement
Le système DOIT (MUST) collecter un média spécialisé uniquement par le flux RSS ou Atom déclaré dans sa fiche locale, et NE DOIT PAS (MUST NOT) lire les pages d'un site sans flux. Un article qui rapporte une information non confirmée par la source de référence (TMDB, studio) garde la mention « rapporté par » suivie du nom du média.
Source : décision DE-3 du 2026-11-29 ; catalogue étendu ; WEB-04. Statut : [EXIGENCE].

#### Scenario: ENT-08-S1 Fiche sans flux
- **GIVEN** une fiche de média qui ne déclare aucun flux
- **WHEN** Argos démarre
- **THEN** le démarrage échoue avec un message nommant le fichier et le champ `flux`

#### Scenario: ENT-08-S2 Rumeur
- **WHEN** un média publie qu'un acteur rejoindrait une saga suivie, sans annonce du studio
- **THEN** l'élément est restitué avec la mention « rapporté par » et le nom du média

#### Scenario: ENT-08-S3 Restitution d'un article
- **WHEN** un article d'un média spécialisé est restitué
- **THEN** il l'est par son titre, un extrait d'au plus 300 caractères et le lien vers le média

#### Scenario: ENT-08-S4 Texte de 300 caractères
- **GIVEN** le flux d'un média dont un article porte un texte brut de 300 caractères exactement
- **WHEN** la collecte lit ce flux
- **THEN** l'extrait gardé est le texte entier, de 300 caractères

#### Scenario: ENT-08-S5 Texte de 301 caractères
- **GIVEN** le flux d'un média dont un article porte un texte brut de 301 caractères
- **WHEN** la collecte lit ce flux
- **THEN** l'extrait gardé compte 300 caractères, les 300 premiers du texte
- **AND** l'article est gardé avec son titre et son lien

### Requirement: ENT-11 Confidentialité des entités suivies
Le système DOIT (MUST) créer les suivis d'entités comme abonnements `PERSONAL`, invisibles des autres comptes, et NE DOIT (MUST NOT) afficher le nombre de personnes qui suivent une entité que sur la vignette d'un univers ou d'un média, à partir de 5, jamais sur celle d'une personne, d'une œuvre ou d'une société.
Source : étude « Entités suivies » ; D-3 de l'étude des vignettes ; ABO-01. Statut : [EXIGENCE].

#### Scenario: ENT-11-S1 Personne suivie par beaucoup
- **GIVEN** une personne suivie par 40 comptes
- **WHEN** un utilisateur ouvre sa vignette
- **THEN** aucun nombre de personnes n'est affiché

#### Scenario: ENT-11-S2 Univers
- **GIVEN** `univers:star-wars` suivi par 12 comptes
- **WHEN** un utilisateur ouvre sa vignette
- **THEN** la vignette indique « 12 personnes suivent »

#### Scenario: ENT-11-S3 Média suivi par 5 comptes
- **GIVEN** un média suivi par 5 comptes actifs exactement
- **WHEN** un utilisateur consulte ce média
- **THEN** le nombre 5 lui est restitué

#### Scenario: ENT-11-S4 Univers suivi par 4 comptes
- **GIVEN** un univers suivi par 4 comptes actifs
- **WHEN** un utilisateur cherche cet univers, puis le consulte
- **THEN** l'univers est restitué sans aucun nombre de personnes

#### Scenario: ENT-11-S5 Suivi invisible d'un autre compte
- **GIVEN** `bea` qui suit `tmdb-film:348`, et `paul` qui ne le suit pas
- **WHEN** `paul` cherche ce film, puis le consulte
- **THEN** le film lui est restitué comme non suivi, sans rien qui désigne `bea`
- **AND** le même film est restitué comme suivi à `bea`

### Requirement: ENT-12 Entités musicales
Le système DOIT (MUST) accepter comme entités les artistes (personnes, groupes, orchestres, compositeurs, producteurs) et les labels de MusicBrainz, désignés par `mb-artiste:<MBID>` et `mb-label:<MBID>`, et la recherche d'entités (ENT-02) DOIT (MUST) les restituer avec un indice de désambiguïsation.
Source : catalogue étendu du 2026-11-29 ; étude « Entités suivies » ; ADR-0045 (Accepté). Statut : [EXIGENCE].

#### Scenario: ENT-12-S1 Homonymes musicaux
- **GIVEN** deux groupes nommés « Nirvana » dans MusicBrainz
- **WHEN** l'utilisateur cherche « Nirvana »
- **THEN** les deux sont restitués, chacun avec son pays et ses années d'activité

#### Scenario: ENT-12-S2 Suivi d'un label
- **WHEN** `bea` suit un label
- **THEN** un abonnement personnel `ENTITE=mb-label:<MBID>` est créé et le profil `culture` est actif

#### Scenario: ENT-12-S3 Indice de désambiguïsation musical
- **WHEN** la recherche d'entités restitue un artiste ou un label de MusicBrainz
- **THEN** son indice de désambiguïsation donne le type (personne ou groupe), le pays, les années d'activité et, si MusicBrainz en fournit une, sa mention de désambiguïsation

#### Scenario: ENT-12-S4 Identifiant musical mal formé
- **GIVEN** des identifiants dont la partie droite n'est pas un MBID en minuscules : `mb-artiste:348`, `mb-label:nirvana`, et un MBID écrit en majuscules
- **WHEN** un utilisateur connecté consulte chacune de ces entités, puis demande à la suivre
- **THEN** chaque demande est refusée par une réponse 404
- **AND** aucun abonnement n'est créé et aucune requête n'est adressée à MusicBrainz

### Requirement: ENT-14 Éditions, formats et rééditions
Le système DOIT (MUST) proposer, dans les options du suivi d'un artiste ou d'un label, les types d'événements « Rééditions » et « Formats » (vinyle, CD, cassette, numérique), décochés par défaut, et DOIT (MUST) restituer une nouvelle édition d'un groupe de parutions connu à qui a coché « Rééditions » ou le format de cette édition.
Source : catalogue étendu du 2026-11-29 ; étude « Entités suivies ». Statut : [EXIGENCE].

#### Scenario: ENT-14-S1 Suivi du vinyle
- **GIVEN** `paul` qui suit un artiste avec le format « vinyle »
- **WHEN** une édition vinyle d'un album déjà connu apparaît
- **THEN** elle lui est restituée avec le format et le label de l'édition

#### Scenario: ENT-14-S2 Format inconnu
- **GIVEN** un label que `paul` ne suit pas
- **WHEN** `paul` demande à le suivre avec le format « MINIDISC »
- **THEN** la demande est refusée par une réponse 400 `DONNEE_INVALIDE` qui nomme l'option `formats`
- **AND** aucun abonnement n'est créé

#### Scenario: ENT-14-S3 Format ou rééditions demandés pour un film
- **GIVEN** le film `tmdb-film:348`, que `paul` ne suit pas
- **WHEN** `paul` demande à le suivre avec le format « vinyle », puis avec le type d'événement « Rééditions »
- **THEN** la première demande est refusée par une réponse 400 qui nomme l'option `formats`, la seconde par une réponse 400 qui nomme l'option `evenements`
- **AND** aucun abonnement n'est créé

### Requirement: ENT-15 Participations et crédits
Le système DOIT (MUST) proposer, dans les options du suivi d'un artiste, le type d'événement « Participations et crédits », décoché par défaut, et DOIT (MUST) restituer alors les nouveaux groupes de parutions où l'artiste figure comme artiste invité ou dans un crédit de production, de composition ou d'arrangement, avec son rôle.
Source : catalogue étendu du 2026-11-29 (compositeurs, producteurs) ; étude « Entités suivies ». Statut : [EXIGENCE].

#### Scenario: ENT-15-S1 Crédit de production
- **GIVEN** `paul` qui suit un producteur avec « Participations et crédits »
- **WHEN** un album d'un autre artiste le crédite comme producteur
- **THEN** l'album lui est restitué avec le rôle « production »

#### Scenario: ENT-15-S2 Participations demandées pour un label
- **GIVEN** un label que `paul` ne suit pas
- **WHEN** `paul` demande à le suivre avec le type d'événement « Participations et crédits »
- **THEN** la demande est refusée par une réponse 400 `DONNEE_INVALIDE` qui nomme l'option `evenements`
- **AND** aucun abonnement n'est créé
