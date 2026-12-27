# entites-suivies Specification

## Purpose

Permettre à une personne de suivre des entités désignées par leur identifiant dans une source externe (personnes, films, collections, séries, sociétés, plateformes, univers et médias du cinéma et des séries ; artistes et labels de MusicBrainz) et d'en restituer les nouveautés dans la page « Actualités ». Fiche : [/docs/specifications/entites-suivies.md](/docs/specifications/entites-suivies.md).

## Requirements

### Requirement: ENT-01 Fiche locale d'une entité
Le système DOIT (MUST) désigner chaque entité par un identifiant `<source>:<identifiant>` unique, où la source est une source ouverte ou une fiche locale de l'exploitant, deux entités homonymes ayant toujours deux identifiants distincts, et DOIT (MUST) conserver de chaque entité suivie une copie minimale : nom, type, identifiants externes, alias et date de mise à jour.
Source : étude « Entités suivies » du 2026-11-29 ; ADR-0045 (Accepté) ; décision du porteur, 2026-12-24. Statut : [EXIGENCE].

#### Scenario: ENT-01-S1 Homonymes
- **GIVEN** deux personnes de même nom, d'identifiants TMDB 101 et 202
- **WHEN** `bea` suit la première
- **THEN** son abonnement désigne `tmdb-personne:101`
- **AND** aucun élément n'est retenu pour `tmdb-personne:202`

#### Scenario: ENT-01-S2 Copie minimale
- **WHEN** une personne est suivie pour la première fois sur l'instance
- **THEN** sa copie locale contient son nom, son type, son identifiant TMDB, ses alias et la date de mise à jour, et aucune autre donnée personnelle

#### Scenario: ENT-01-S3 Sources d'identifiant
- **WHEN** une entité est désignée
- **THEN** sa source est `tmdb-personne`, `tmdb-film`, `tmdb-collection`, `tmdb-serie`, `tmdb-societe`, `tmdb-fournisseur`, `mb-artiste` ou `mb-label` pour une source ouverte, ou `univers` ou `media` pour une fiche locale de l'exploitant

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
Source : catalogue étendu du 2026-11-29 ; D-4 et D-6 de l'étude des vignettes ; ABO-11 ; porteur, 2026-12-24. Statut : [EXIGENCE].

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
- **THEN** le territoire vaut `FR` et les types d'événements cochés par défaut du type d'entité sont cochés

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

#### Scenario: ENT-03-S8 Options par défaut d'un artiste et d'un label
- **GIVEN** un artiste et un label que `paul` ne suit pas
- **WHEN** `paul` suit l'un, puis l'autre, sans changer les options
- **THEN** chaque abonnement porte le territoire `FR` et les types d'événements `ACTUALITES` et `PARUTIONS`
- **AND** ni `REEDITIONS`, ni `PARTICIPATIONS`, ni aucun format n'y est coché

### Requirement: ENT-04 Univers tenus par l'exploitant
Le système DOIT (MUST) charger au démarrage les listes éditoriales d'univers de l'exploitant, portant chacune identifiant, libellé, alias et au moins une œuvre, collection, série ou société TMDB, et DOIT (MUST) refuser de démarrer sur une liste invalide en nommant le fichier et le champ fautifs. Suivre un univers retient les événements de toutes les entités de la liste courante.
Source : décision DE-2 du 2026-11-29 ; étude « Entités suivies ». Statut : [EXIGENCE].

#### Scenario: ENT-04-S1 Œuvre ajoutée à la liste
- **GIVEN** `bea` qui suit `univers:alien`, puis une version de la liste qui ajoute un nouveau film
- **WHEN** une date de sortie de ce film est collectée
- **THEN** elle est restituée à `bea` avec le motif « Alien »

#### Scenario: ENT-04-S2 Liste sans œuvre
- **GIVEN** une liste d'univers sans aucune entité TMDB
- **WHEN** Argos démarre
- **THEN** le démarrage échoue avec un message nommant le fichier et le champ manquant

#### Scenario: ENT-04-S3 Univers de départ
- **WHEN** Argos démarre avec les listes d'univers livrées
- **THEN** les univers Marvel (MCU), Marvel (toutes adaptations), DC, Star Wars, Star Trek, Alien et Le Seigneur des anneaux peuvent être suivis

### Requirement: ENT-05 Événements de sortie par pays et par type
Le système DOIT (MUST) enregistrer chaque date de sortie comme un événement rattaché à une œuvre, un pays et un type de sortie TMDB (avant-première, salle limitée, salle, numérique, physique, télévision), et NE DOIT PAS (MUST NOT) compter une sortie numérique ou télévisée comme une sortie en salle.
Source : documentation TMDB (dates de sortie d'un film) ; étude « Entités suivies ». Statut : [EXIGENCE].

#### Scenario: ENT-05-S1 Report
- **GIVEN** un événement « sortie en salle, FR, 12 mars »
- **WHEN** la collecte suivante indique le 16 avril
- **THEN** l'événement porte le 16 avril, son historique garde le 12 mars, et la restitution indique « reportée »

#### Scenario: ENT-05-S2 Sortie numérique
- **GIVEN** `bea` qui suit un film avec le seul type « Sorties en salle »
- **WHEN** seule une sortie numérique en France est collectée
- **THEN** aucune sortie en salle ne lui est restituée

#### Scenario: ENT-05-S3 Sorties en salle du territoire
- **GIVEN** `bea` qui suit un film avec le territoire `FR` et le seul type « Sorties en salle »
- **WHEN** une sortie en salle limitée et une sortie en salle en France, puis une sortie en salle aux États-Unis, sont collectées
- **THEN** seules les deux sorties en France lui sont restituées, « Sorties en salle » désignant les types salle limitée et salle du territoire choisi

### Requirement: ENT-06 Disponibilité observée sur les plateformes
Le système DOIT (MUST) restituer la disponibilité d'une œuvre sur une plateforme du territoire choisi avec la mention « repéré le » suivie de la date d'observation et la mention « Données de disponibilité : JustWatch », et DOIT (MUST) réserver la mention « sort le » aux dates annoncées par la source.
Source : décision DE-4 du 2026-11-29 ; conditions de l'API TMDB (fournisseurs de visionnage). Statut : [EXIGENCE].

#### Scenario: ENT-06-S1 Disponibilité repérée
- **WHEN** une collecte du 3 décembre observe un film suivi disponible sur une plateforme en France
- **THEN** l'élément indique « repéré le 3 décembre » et cite JustWatch

### Requirement: ENT-07 Fonction d'une personne suivie
Le système DOIT (MUST) restituer les crédits d'une personne suivie uniquement pour les fonctions cochées dans les options (interprétation, réalisation, scénario, composition, doublage), toutes cochées par défaut.
Source : catalogue étendu du 2026-11-29 ; étude « Entités suivies ». Statut : [EXIGENCE].

#### Scenario: ENT-07-S1 Réalisations seules
- **GIVEN** `bea` qui suit une actrice-réalisatrice avec la seule fonction « réalisation »
- **WHEN** un nouveau rôle et une nouvelle réalisation de cette personne sont collectés
- **THEN** seule la réalisation lui est restituée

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

### Requirement: ENT-09 Rattachement d'un article à une entité
Le système DOIT (MUST) rattacher un article à une entité suivie seulement si le titre ou l'extrait contient au moins deux indices parmi le nom ou un alias de l'entité, une œuvre de l'entité et une fonction de la personne, DOIT (MUST) citer dans le motif les indices retenus, et DOIT (MUST) restituer une fois un article rattaché à plusieurs entités suivies, avec tous ses motifs (SUJ-10).
Source : étude « Entités suivies » ; décision DE-6 du 2026-11-29. Statut : [EXIGENCE].

#### Scenario: ENT-09-S1 Trois motifs
- **GIVEN** `bea` qui suit `univers:alien`, la personne Sigourney Weaver et le média Mad Movies
- **WHEN** Mad Movies publie un entretien avec Sigourney Weaver sur Alien
- **THEN** l'article est restitué une fois, avec trois motifs, celui de la personne citant « Sigourney Weaver » et « Alien »

#### Scenario: ENT-09-S2 Un seul indice
- **GIVEN** `bea` qui suit une personne nommée « Chris Evans »
- **WHEN** un article cite « Chris Evans » sans aucune de ses œuvres ni fonction
- **THEN** l'article ne lui est pas restitué au titre de cette personne

#### Scenario: ENT-09-S3 Signalement réservé
- **WHEN** un utilisateur sans rôle d'exploitant signale un élément hors sujet
- **THEN** la demande est refusée par une réponse 403

#### Scenario: ENT-09-S4 Signalement de l'exploitant
- **WHEN** l'exploitant signale hors sujet le rattachement d'un article à une entité
- **THEN** le signalement est accepté et complète les exemples hors sujet de la règle de sélection du média (SUJ-09)

### Requirement: ENT-10 Collecte mutualisée et attribution des sources
Le système DOIT (MUST) collecter une entité une seule fois pour toute l'instance, quel que soit le nombre de personnes qui la suivent, DOIT (MUST) afficher la mention et le logo de TMDB dans la page « Gérer l'actualité » et dans « Actualités », et NE DOIT PAS (MUST NOT) charger d'image externe (affiche, photo de personne, logo de plateforme).
Source : conditions de l'API TMDB ; D-6 de l'étude des vignettes ; CSP `img-src 'self' data:` ; PRF-21 ; SUJ-13. Statut : [EXIGENCE].

#### Scenario: ENT-10-S1 Deux abonnés
- **GIVEN** `bea` et `paul` qui suivent le même film
- **WHEN** la collecte planifiée s'exécute
- **THEN** une seule requête de détail est adressée à TMDB pour ce film

#### Scenario: ENT-10-S2 Aucune image externe
- **WHEN** l'utilisateur ouvre la vignette d'une personne
- **THEN** aucune requête n'est adressée à un domaine autre qu'Argos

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

### Requirement: ENT-13 Nouvelles parutions d'un artiste
Le système DOIT (MUST) restituer comme nouvelle parution d'un artiste suivi l'apparition d'un nouveau groupe de parutions MusicBrainz dont il est l'artiste principal, avec son type (album, EP, single) et sa première date de parution, et NE DOIT PAS (MUST NOT) restituer comme nouvelle parution une nouvelle édition d'un groupe de parutions déjà connu (ENT-14).
Source : étude « Entités suivies » ; documentation de l'API MusicBrainz. Statut : [EXIGENCE].

#### Scenario: ENT-13-S1 Nouvel album
- **GIVEN** `bea` qui suit un artiste
- **WHEN** un nouveau groupe de parutions de type album apparaît pour cet artiste
- **THEN** il lui est restitué dans la rubrique « Parutions » avec sa date

#### Scenario: ENT-13-S2 Nouvelle édition seulement
- **GIVEN** `bea` qui suit le même artiste avec les options par défaut
- **WHEN** seule une édition vinyle d'un album déjà connu apparaît
- **THEN** rien ne lui est restitué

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

### Requirement: ENT-16 Parutions d'un label
Le système DOIT (MUST) restituer à qui suit un label les nouvelles parutions publiées sous ce label, et NE DOIT PAS (MUST NOT) déduire les parutions d'un label de celles de sa maison mère ou de ses sous-labels sans rattachement daté documenté par MusicBrainz.
Source : étude « Entités suivies ». Statut : [EXIGENCE].

#### Scenario: ENT-16-S1 Sous-label
- **GIVEN** `bea` qui suit un label dont un sous-label publie un album
- **WHEN** aucune relation datée ne rattache ce sous-label au label suivi
- **THEN** l'album ne lui est pas restitué au titre du label

### Requirement: ENT-17 Débit MusicBrainz
Le système DOIT (MUST) adresser à MusicBrainz au plus une requête par seconde pour toute l'instance, avec un User-Agent qui nomme Argos, sa version et un contact, et DOIT (MUST) ralentir puis reprendre sans perte quand MusicBrainz répond 503.
Source : documentation MusicBrainz (limitation de débit) ; décision du porteur du projet, 2026-12-24 (cache : ENT-25 ; collecte unique : ENT-26). Statut : [EXIGENCE].

#### Scenario: ENT-17-S1 Débit respecté
- **GIVEN** 120 artistes à collecter
- **WHEN** la collecte planifiée s'exécute
- **THEN** deux requêtes successives à MusicBrainz sont toujours espacées d'au moins une seconde

#### Scenario: ENT-17-S2 Réponse 503
- **WHEN** MusicBrainz répond 503 pendant une collecte
- **THEN** la collecte attend, reprend à l'entité interrompue et n'en saute aucune

### Requirement: ENT-18 Rubrique Parutions et presse musicale
Le profil `culture` DOIT (MUST) comporter une rubrique « Parutions » où la page « Actualités » (PRF-23) restitue, dans le thème « Musique », les parutions retenues par les artistes et labels suivis, et les médias musicaux DOIVENT (MUST) être lus par flux RSS seulement, selon ENT-08 et ENT-09.
Source : PRF-16 ; décision DE-3 du 2026-11-29 ; ENT-08 ; porteur, 2026-12-07 et 2026-12-11 (PRF-21, PRF-23). Statut : [EXIGENCE].

#### Scenario: ENT-18-S1 Rubrique ajoutée
- **GIVEN** `bea`, de profil `culture`, qui suit un artiste
- **WHEN** elle ouvre « Actualités »
- **THEN** la rubrique « Parutions » figure avec « Actualités », « Sorties » et « Disponibilités »

#### Scenario: ENT-18-S2 Mention de MusicBrainz
- **GIVEN** une parution restituée dans la rubrique « Parutions »
- **WHEN** `bea` la lit dans « Actualités »
- **THEN** la mention de MusicBrainz l’accompagne, en texte

### Requirement: ENT-19 Adresses des sources TMDB et MusicBrainz en https
Le système DOIT (MUST) refuser de démarrer quand l'adresse configurée de TMDB (`argos.entites.tmdb.url`) ou de MusicBrainz (`argos.entites.musicbrainz.url`) n'est pas en https, http n'étant admis que vers `localhost`, `127.0.0.1` ou `[::1]`, avec un message qui nomme la propriété sans reprendre l'adresse.
Source : AUD-SEC-44 (audit du 2026-12-14) ; E-Q43 ; règle de `ParametresMarcheTravail` (EMP-04). Statut : [EXIGENCE].

#### Scenario: ENT-19-S1 Adresse TMDB en http vers un hôte distant
- **GIVEN** `argos.entites.tmdb.url` réglée à `http://api.themoviedb.org/3`, avec ou sans clé d'API
- **WHEN** Argos démarre
- **THEN** le démarrage échoue avec un message qui nomme `argos.entites.tmdb.url` et ne contient pas l'adresse
- **AND** aucune requête n'est envoyée à TMDB

#### Scenario: ENT-19-S2 Adresse MusicBrainz en http vers un hôte distant
- **GIVEN** `argos.entites.musicbrainz.url` réglée à `http://10.0.0.5/ws/2`, puis à `http://localhost.exemple.test/ws/2`
- **WHEN** Argos démarre
- **THEN** le démarrage échoue avec un message qui nomme `argos.entites.musicbrainz.url`
- **AND** aucune requête n'est envoyée à MusicBrainz

#### Scenario: ENT-19-S3 Adresse sans schéma web ou sans hôte
- **GIVEN** l'une des deux adresses réglée à `ftp://exemple.test/x`, `file:///etc/passwd` ou `musicbrainz.org/ws/2`
- **WHEN** Argos démarre
- **THEN** le démarrage échoue avec un message qui nomme la propriété

#### Scenario: ENT-19-S4 Adresse http vers la machine locale
- **GIVEN** les adresses réglées à `http://localhost:8080/3`, `http://127.0.0.1:9000/ws/2` ou `http://[::1]:9000/ws/2`
- **WHEN** Argos démarre puis une recherche d'entités interroge la source
- **THEN** le démarrage réussit et la requête part vers cette adresse

#### Scenario: ENT-19-S5 Adresses livrées
- **GIVEN** la configuration livrée (`https://api.themoviedb.org/3`, `https://musicbrainz.org/ws/2`)
- **WHEN** Argos démarre
- **THEN** le démarrage réussit

### Requirement: ENT-20 Durée maximale d'un passage de collecte MusicBrainz
Le système NE DOIT PAS (MUST NOT) commencer un artiste ou un label après la durée `argos.entites.musicbrainz.duree-max-passage` (`PT1H`) depuis le début du passage ; les restants vont aux passages suivants, moins récemment lus d'abord, et une jauge DOIT (MUST) donner leur nombre.
Source : AUD-PER-44 (audit du 2026-12-14) ; porteur du projet, 2026-12-15 (`PT1H` ; jauge, Q-1) ; ENT-17. Statut : [EXIGENCE].

#### Scenario: ENT-20-S1 Passage arrêté à l'échéance
- **GIVEN** trois artistes suivis jamais collectés, la durée maximale réglée à `PT1H`, et une heure écoulée depuis le début du passage à la fin de la collecte du premier
- **WHEN** le passage planifié s'exécute
- **THEN** le premier artiste est collecté et les deux autres ne sont pas commencés : aucune requête MusicBrainz ne les concerne
- **AND** le rapport du passage dit l'arrêt pour durée maximale et la jauge vaut 2

#### Scenario: ENT-20-S2 Reprise au passage suivant
- **GIVEN** le passage de ENT-20-S1 arrêté avec deux artistes restants
- **WHEN** le passage suivant s'exécute sans atteindre son échéance
- **THEN** les deux artistes restants sont collectés avant le premier, lu au passage précédent
- **AND** la jauge vaut 0

#### Scenario: ENT-20-S3 Entité commencée avant l'échéance
- **GIVEN** un label commencé 59 minutes après le début du passage, dont la collecte dure 3 minutes, suivi d'un autre label
- **WHEN** l'échéance passe pendant sa collecte
- **THEN** la collecte du label commencé va au bout et est enregistrée
- **AND** le label suivant n'est pas commencé

#### Scenario: ENT-20-S4 Passage sans échéance atteinte
- **GIVEN** deux artistes suivis et un passage qui se termine avant son échéance
- **WHEN** le passage s'exécute
- **THEN** les deux artistes sont collectés, le rapport ne dit aucune interruption et la jauge vaut 0

### Requirement: ENT-21 Recherche des copies locales filtrée en base
La recherche DOIT (MUST) trouver toute copie locale dont le nom ou un alias contient le texte, sans casse ni accent, quel que soit leur nombre, par un filtre en base sur des noms normalisés par le serveur, sans extension PostgreSQL. Au-delà de 200 copies correspondantes, elle DOIT (MUST) rendre les 200 premières par nom et signaler la liste locale incomplète.
Source : AUD-PER-45 (/docs/project/audits/2026-12-14/findings.md) ; décision du porteur, 2026-12-15 (Q-1, Q-2). Statut : [EXIGENCE].

#### Scenario: ENT-21-S1 Copie au-delà des 5 000 premières par nom
- **GIVEN** 5 001 copies locales, dont « Zinedine Zidane » est la dernière dans l'ordre des noms, et aucune source externe branchée
- **WHEN** un utilisateur connecté cherche « zidane »
- **THEN** la copie « Zinedine Zidane » est restituée
- **AND** aucune donnée n'est créée ni modifiée

#### Scenario: ENT-21-S2 Casse, accents et alias
- **GIVEN** une copie locale nommée « Björk » d'alias « Björk Guðmundsdóttir »
- **WHEN** un utilisateur cherche « BJORK », puis « MUNDSDOTTIR »
- **THEN** la copie est restituée les deux fois, une seule fois par recherche

#### Scenario: ENT-21-S3 Nom changé par une collecte
- **GIVEN** une copie locale d'artiste nommée « Prince » sans alias, que la collecte des parutions renomme « The Artist »
- **WHEN** un utilisateur cherche « artist », puis « prince »
- **THEN** la copie est restituée pour « artist » et ne l'est pas pour « prince »

#### Scenario: ENT-21-S4 Copie enregistrée avant la normalisation
- **GIVEN** une copie locale « Sigourney Weaver » écrite avant la migration qui ajoute les noms normalisés, pas encore reprise
- **WHEN** un utilisateur cherche « weaver »
- **THEN** la copie est restituée
- **AND** après le passage de la reprise, ses nom et alias normalisés sont enregistrés et la copie est toujours restituée

#### Scenario: ENT-21-S5 Plus de copies correspondantes que la borne
- **GIVEN** 250 copies locales dont le nom contient « star », et aucune source externe branchée
- **WHEN** un utilisateur cherche « star »
- **THEN** les 200 premières copies dans l'ordre des noms normalisés sont restituées, au format paginé commun, avec les fiches publiées qui correspondent
- **AND** chaque résultat porte l'indication que la liste locale est incomplète, et l'IHM affiche un message invitant à préciser la recherche

#### Scenario: ENT-21-S6 Borne non atteinte
- **GIVEN** 200 copies locales exactement dont le nom contient « star »
- **WHEN** un utilisateur cherche « star »
- **THEN** les 200 copies sont restituées sans l'indication de liste locale incomplète

#### Scenario: ENT-21-S7 Caractères de motif pris à la lettre
- **GIVEN** une copie locale « 100% Rock » et une copie « Rock Band »
- **WHEN** un utilisateur cherche « 0% »
- **THEN** seule « 100% Rock » est restituée

#### Scenario: ENT-21-S8 Fiches de médias et d'univers
- **GIVEN** la fiche publiée de l'univers `univers:star-wars`, d'alias « La Guerre des étoiles », sans copie locale, et 250 copies locales dont le nom contient « guerre »
- **WHEN** un utilisateur cherche « guerre »
- **THEN** l'univers `univers:star-wars` est restitué en plus des 200 premières copies locales, la borne ne s'appliquant pas aux fiches publiées
- **AND** chaque résultat porte l'indication que la liste locale est incomplète

### Requirement: ENT-22 Texte cherché compté sans accents
La recherche d’entités DOIT (MUST) refuser (400, paramètre `q`) un texte qui compte moins de deux caractères une fois sans accents, avant toute recherche ; les signes combinants non latins (thaï, devanagari) sont retirés comme des accents.
Source : décision du porteur, 2026-12-16 ; décision du porteur du projet, 2026-12-24 (ENT-22-S2). Statut : [EXIGENCE].

#### Scenario: ENT-22-S1 Texte trop court une fois sans accents
- **WHEN** un utilisateur cherche un texte fait seulement d’accents détachés, ou une lettre suivie d’un accent détaché
- **THEN** la recherche est refusée en 400, le paramètre `q` nommé
- **AND** aucune base ni source externe n’est interrogée

#### Scenario: ENT-22-S2 Signes combinants non latins
- **WHEN** un utilisateur cherche « का » (dévanagari), dont le signe de voyelle est retiré comme un accent, ou un texte fait seulement de signes combinants thaï
- **THEN** la recherche est refusée en 400, le paramètre `q` nommé
- **AND** aucune base ni source externe n’est interrogée

### Requirement: ENT-23 Longueur maximale et caractères du texte cherché
La recherche d'entités DOIT (MUST) refuser avant toute recherche, par une réponse 400 `DONNEE_INVALIDE` qui nomme le paramètre `q`, un texte absent, de plus de 100 caractères, espaces de début et de fin non comptés, ou qui porte un caractère de contrôle ; à 100 caractères, le texte est accepté.
Source : décision du porteur du projet, 2026-12-24 (borne validée à sa valeur) ; contrat de `GET /api/v1/entites` (`argos-ui/src/api/openapi.json`) ; fiche, DF-ENT-5. Statut : [EXIGENCE].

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
Source : fiche, sections « Entrées, sorties et validations » et « Musique » ; ENT-12 ; revue du 2026-12-24. Statut : [EXIGENCE].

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

### Requirement: ENT-25 Cache des réponses MusicBrainz qui ne changent pas
Le système DOIT (MUST) garder en cache, par MBID, les réponses de MusicBrainz qui ne changent pas, l'identité d'un artiste ou d'un label et le groupe de parutions d'une édition, et NE DOIT PAS (MUST NOT) garder les pages de groupes de parutions ou d'éditions, les crédits ni les sous-labels, relus à chaque passage.
Source : décision du porteur du projet, 2026-12-24 ; ENT-17. Statut : [EXIGENCE].

#### Scenario: ENT-25-S1 Identité relue depuis le cache
- **GIVEN** l'identité d'un artiste déjà lue auprès de MusicBrainz
- **WHEN** elle est demandée une seconde fois
- **THEN** la même identité est rendue
- **AND** MusicBrainz n'a reçu qu'une requête pour cet artiste

#### Scenario: ENT-25-S2 Groupe d'une édition relu depuis le cache
- **GIVEN** le groupe de parutions d'une édition déjà lu auprès de MusicBrainz
- **WHEN** il est demandé une seconde fois
- **THEN** le même groupe est rendu
- **AND** MusicBrainz n'a reçu qu'une requête pour cette édition

#### Scenario: ENT-25-S3 Page de groupes de parutions relue à la source
- **GIVEN** la première page des groupes de parutions d'un artiste déjà lue auprès de MusicBrainz
- **WHEN** elle est demandée une seconde fois
- **THEN** MusicBrainz reçoit une seconde requête, et un groupe paru entre les deux lectures est rendu
- **AND** aucune réponse de cette page n'est gardée en cache

### Requirement: ENT-26 Collecte unique d'un artiste ou d'un label par passage
Le système DOIT (MUST) collecter un artiste ou un label une seule fois par passage de collecte MusicBrainz, quel que soit le nombre de personnes qui le suivent.
Source : ENT-17 (comportement séparé de son énoncé) ; ENT-10 ; décision du porteur du projet, 2026-12-24. Statut : [EXIGENCE].

#### Scenario: ENT-26-S1 Artiste suivi par deux comptes
- **GIVEN** un artiste suivi par `bea` et par `paul`
- **WHEN** un passage de collecte MusicBrainz s'exécute
- **THEN** MusicBrainz reçoit une seule lecture des groupes de parutions de cet artiste et une seule de ses éditions

#### Scenario: ENT-26-S2 Artiste que personne ne suit
- **GIVEN** un artiste connu par sa copie locale, qu'aucun abonnement ne désigne
- **WHEN** un passage de collecte MusicBrainz s'exécute
- **THEN** MusicBrainz ne reçoit aucune requête pour cet artiste
