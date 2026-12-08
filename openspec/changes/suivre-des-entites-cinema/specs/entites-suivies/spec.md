# Delta de spécification : entites-suivies

## ADDED Requirements

### Requirement: ENT-01 Fiche locale d'une entité
Le système DOIT (MUST) désigner chaque entité par un identifiant `<source>:<identifiant>` unique, où la source est une source ouverte ou une fiche locale de l'exploitant, deux entités homonymes ayant toujours deux identifiants distincts, et DOIT (MUST) conserver de chaque entité suivie une copie minimale : nom, type, identifiants externes, alias et date de mise à jour.
Source : étude « Entités suivies » du 2026-11-29 ; ADR-0045 (Proposé). Statut : [PROPOSITION].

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
- **THEN** sa source est `tmdb-personne`, `tmdb-film`, `tmdb-collection`, `tmdb-serie`, `tmdb-societe` ou `tmdb-fournisseur` pour une source ouverte, ou `univers` ou `media` pour une fiche locale de l'exploitant

### Requirement: ENT-02 Recherche d'entités
Le système DOIT (MUST) restituer à tout utilisateur connecté, pour un texte d'au moins deux caractères, les entités correspondantes des fiches locales et de TMDB, chacune avec son type et un indice de désambiguïsation, au format paginé commun, et DOIT (MUST) restituer les fiches locales seules, avec la mention « recherche externe indisponible », si TMDB ne répond pas.
Source : étude « Entités suivies » ; ADR-0040 (Accepté). Statut : [PROPOSITION].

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

### Requirement: ENT-03 Suivre une entité avec des options
Le système DOIT (MUST) permettre à un utilisateur de suivre une entité en créant un abonnement personnel au filtre `ENTITE` et à ses options (types d'événements parmi ceux du type d'entité, territoire, fonction pour une personne), DOIT (MUST) activer le profil `culture` s'il ne l'est pas, et DOIT (MUST) supprimer l'abonnement quand l'utilisateur ne la suit plus.
Source : catalogue étendu du 2026-11-29 ; D-4 et D-6 de l'étude des vignettes ; ABO-11. Statut : [PROPOSITION].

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

### Requirement: ENT-04 Univers tenus par l'exploitant
Le système DOIT (MUST) charger au démarrage les listes éditoriales d'univers de l'exploitant, portant chacune identifiant, libellé, alias et au moins une œuvre, collection, série ou société TMDB, et DOIT (MUST) refuser de démarrer sur une liste invalide en nommant le fichier et le champ fautifs. Suivre un univers retient les événements de toutes les entités de la liste courante.
Source : décision DE-2 du 2026-11-29 ; étude « Entités suivies ». Statut : [PROPOSITION].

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
Source : documentation TMDB (dates de sortie d'un film) ; étude « Entités suivies ». Statut : [PROPOSITION].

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
Source : décision DE-4 du 2026-11-29 ; conditions de l'API TMDB (fournisseurs de visionnage). Statut : [PROPOSITION].

#### Scenario: ENT-06-S1 Disponibilité repérée
- **WHEN** une collecte du 3 décembre observe un film suivi disponible sur une plateforme en France
- **THEN** l'élément indique « repéré le 3 décembre » et cite JustWatch

### Requirement: ENT-07 Fonction d'une personne suivie
Le système DOIT (MUST) restituer les crédits d'une personne suivie uniquement pour les fonctions cochées dans les options (interprétation, réalisation, scénario, composition, doublage), toutes cochées par défaut.
Source : catalogue étendu du 2026-11-29 ; étude « Entités suivies ». Statut : [PROPOSITION].

#### Scenario: ENT-07-S1 Réalisations seules
- **GIVEN** `bea` qui suit une actrice-réalisatrice avec la seule fonction « réalisation »
- **WHEN** un nouveau rôle et une nouvelle réalisation de cette personne sont collectés
- **THEN** seule la réalisation lui est restituée

### Requirement: ENT-08 Presse lue par flux RSS seulement
Le système DOIT (MUST) collecter un média spécialisé uniquement par le flux RSS ou Atom déclaré dans sa fiche locale, et NE DOIT PAS (MUST NOT) lire les pages d'un site sans flux. Un article qui rapporte une information non confirmée par la source de référence (TMDB, studio) garde la mention « rapporté par » suivie du nom du média.
Source : décision DE-3 du 2026-11-29 ; catalogue étendu ; WEB-04. Statut : [PROPOSITION].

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

### Requirement: ENT-09 Rattachement d'un article à une entité
Le système DOIT (MUST) rattacher un article à une entité suivie seulement si le titre ou l'extrait contient au moins deux indices parmi le nom ou un alias de l'entité, une œuvre de l'entité et une fonction de la personne, DOIT (MUST) citer dans le motif les indices retenus, et DOIT (MUST) restituer une fois un article rattaché à plusieurs entités suivies, avec tous ses motifs (SUJ-10).
Source : étude « Entités suivies » ; décision DE-6 du 2026-11-29. Statut : [PROPOSITION].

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
Le système DOIT (MUST) collecter une entité une seule fois pour toute l'instance, quel que soit le nombre de personnes qui la suivent, DOIT (MUST) afficher la mention et le logo de TMDB dans la page « Découvrir » et dans « Actualités », et NE DOIT PAS (MUST NOT) charger d'image externe (affiche, photo de personne, logo de plateforme).
Source : conditions de l'API TMDB ; D-6 de l'étude des vignettes ; CSP `img-src 'self' data:` ; PRF-21. Statut : [PROPOSITION].

#### Scenario: ENT-10-S1 Deux abonnés
- **GIVEN** `bea` et `paul` qui suivent le même film
- **WHEN** la collecte planifiée s'exécute
- **THEN** une seule requête de détail est adressée à TMDB pour ce film

#### Scenario: ENT-10-S2 Aucune image externe
- **WHEN** l'utilisateur ouvre la vignette d'une personne
- **THEN** aucune requête n'est adressée à un domaine autre qu'Argos

### Requirement: ENT-11 Confidentialité des entités suivies
Le système DOIT (MUST) créer les suivis d'entités comme abonnements `PERSONAL`, invisibles des autres comptes, et NE DOIT (MUST NOT) afficher le nombre de personnes qui suivent une entité que sur la vignette d'un univers ou d'un média, à partir de 5, jamais sur celle d'une personne, d'une œuvre ou d'une société.
Source : étude « Entités suivies » ; D-3 de l'étude des vignettes ; ABO-01. Statut : [PROPOSITION].

#### Scenario: ENT-11-S1 Personne suivie par beaucoup
- **GIVEN** une personne suivie par 40 comptes
- **WHEN** un utilisateur ouvre sa vignette
- **THEN** aucun nombre de personnes n'est affiché

#### Scenario: ENT-11-S2 Univers
- **GIVEN** `univers:star-wars` suivi par 12 comptes
- **WHEN** un utilisateur ouvre sa vignette
- **THEN** la vignette indique « 12 personnes suivent »
