# profils-veille Specification

## Purpose
Permettre à chaque utilisateur d'activer un ou plusieurs profils de veille (développeur, expert métier, puis d'autres publics), chacun apportant ses sources, ses rubriques, ses règles de rapprochement et ses garde-fous. Fiche : [/docs/specifications/profils-veille.md](/docs/specifications/profils-veille.md).

## Requirements

### Requirement: PRF-01 Profils actifs d'un utilisateur
Le système DOIT (MUST) permettre à un utilisateur d'activer un ou plusieurs profils publiés au catalogue, et NE DOIT PAS (MUST NOT) le laisser sans aucun profil actif.
Source : demande du porteur (2026-11-15) ; ARCH-0060 (Accepté) point 2. Statut : [EXIGENCE].

#### Scenario: PRF-01-S1 Cumul de deux profils
- **GIVEN** un utilisateur dont le seul profil actif est `developpeur`
- **WHEN** il active le profil `expert-metier`
- **THEN** ses profils actifs sont `developpeur` et `expert-metier`

#### Scenario: PRF-01-S2 Désactivation du dernier profil
- **GIVEN** un utilisateur dont le seul profil actif est `expert-metier`
- **WHEN** il demande à le désactiver
- **THEN** la demande est refusée avec un message indiquant qu'au moins un profil doit rester actif
- **AND** ses profils actifs sont inchangés

#### Scenario: PRF-01-S3 Profil absent du catalogue
- **GIVEN** un utilisateur authentifié
- **WHEN** il demande à activer un profil dont l'identifiant n'est pas publié au catalogue
- **THEN** la demande est refusée avec un message indiquant que le profil n'existe pas
- **AND** ses profils actifs sont inchangés

### Requirement: PRF-02 Veille restituée comme l'union des profils actifs
Le système DOIT (MUST) restituer à un utilisateur, dans la limite de ses droits et sans doublon, les éléments du profil demandé, s'il est actif, et de ses abonnements `PERSONAL` rattachés à ce profil (ABO-14). Sans profil demandé, il DOIT (MUST) restituer l'union de ses profils actifs et de tous ses abonnements `PERSONAL`, avec les rubriques de chaque profil dont l'élément relève.
Source : ADR-0024 point 2 ; ARCH-0060 ; ABO-04 ; porteur, 2026-12-11 et 2026-12-12. Statut : [EXIGENCE].

#### Scenario: PRF-02-S1 Élément commun à deux profils
- **GIVEN** un utilisateur dont les profils actifs sont `developpeur` et `expert-metier`
- **AND** un élément de veille qui relève des deux profils
- **WHEN** l'utilisateur consulte sa veille sans profil demandé
- **THEN** l'élément est restitué une seule fois
- **AND** il porte les rubriques des deux profils

#### Scenario: PRF-02-S2 Élément d'un profil inactif
- **GIVEN** un utilisateur dont le seul profil actif est `developpeur`
- **AND** un élément de veille qui ne relève que du profil `expert-metier`
- **WHEN** l'utilisateur consulte sa veille
- **THEN** l'élément n'est pas restitué

#### Scenario: PRF-02-S3 Source d'un abonnement personnel hors des profils actifs
- **GIVEN** un utilisateur dont le seul profil actif est `expert-metier`
- **AND** un abonnement `PERSONAL` de cet utilisateur, rattaché à `expert-metier`, qui retient un avis de sécurité
- **WHEN** l'utilisateur consulte sa veille
- **THEN** l'avis est restitué une seule fois, avec l'abonnement qui l'a retenu
- **AND** les éléments de son profil actif restent restitués avec leurs rubriques

#### Scenario: PRF-02-S4 Abonnement personnel dans la limite des droits
- **GIVEN** un utilisateur membre du seul espace A
- **AND** un abonnement `PERSONAL` de cet utilisateur qui vise un projet de l'espace B
- **WHEN** l'utilisateur consulte sa veille
- **THEN** aucun élément ni projet de l'espace B n'est restitué

#### Scenario: PRF-02-S5 Profil demandé
- **GIVEN** un utilisateur dont les profils actifs sont `developpeur` et `culture`
- **AND** un abonnement `PERSONAL` rattaché à `culture`
- **WHEN** il consulte sa veille avec le profil `developpeur`
- **THEN** seuls les éléments de `developpeur` et de ses abonnements rattachés à `developpeur` sont restitués
- **AND** l'élément retenu par l'abonnement rattaché à `culture` ne l'est pas

#### Scenario: PRF-02-S6 Profil demandé inactif ou inconnu
- **WHEN** l'utilisateur demande un profil qu'il n'a pas activé ou qui n'existe pas
- **THEN** la réponse est 400 avec le code `DONNEE_INVALIDE`

#### Scenario: PRF-02-S7 Socle commun des actualités
- **GIVEN** un utilisateur dont les profils actifs sont `developpeur` et `culture`, sa source web personnelle et un abonnement `TEAM` de son espace à un sujet
- **WHEN** il consulte « Actualités » avec l'un puis l'autre profil
- **THEN** les articles de sa source et ceux des sources du sujet paraissent avec chacun
- **AND** « Ma veille » ne restitue aucun élément retenu par le seul abonnement `TEAM`, hormis les versions et fins de support de ce sujet avec le profil `developpeur` (PRF-15-S4)

### Requirement: PRF-24 Socle commun des actualités
Dans « Actualités » seulement, le système DOIT (MUST) joindre aux éléments du profil demandé (PRF-02) le socle commun à tous les profils : sources des sujets suivis par un abonnement `TEAM`, sources web personnelles et d'espace.
Source : ARCH-0060 (Accepté) point 7 ; ABO-04 ; porteur, 2026-12-11 et 2026-12-12. Statut : [EXIGENCE].

#### Scenario: PRF-24-S1 Source web d'espace
- **GIVEN** un utilisateur dont les profils actifs sont `developpeur` et `culture`, et une source web de son espace
- **WHEN** il consulte « Actualités » avec l'un puis l'autre profil
- **THEN** les articles de cette source paraissent avec chacun

### Requirement: PRF-03 Profils initiaux
Le système DOIT (MUST) publier au catalogue les profils `developpeur`, qui rapproche les signaux des composants des projets, et `expert-metier`, qui rapproche les textes officiels des domaines et modules produits ; ces profils reprennent les règles de rapprochement proposées par BE-0058 et ADR-0018.
Source : ARCH-0060 (Accepté) point 1 ; BE-0058 ; ADR-0018 (Remplacé par BE-0030). Statut : [EXIGENCE].

#### Scenario: PRF-03-S1 Catalogue initial
- **GIVEN** une installation d'Argos sans profil ajouté
- **WHEN** un utilisateur consulte le catalogue des profils
- **THEN** il voit les profils `developpeur` et `expert-metier`, chacun avec son nom et sa description

#### Scenario: PRF-03-S2 Rapprochement propre au profil
- **GIVEN** un utilisateur dont le seul profil actif est `developpeur`
- **AND** un avis de sécurité visant un composant d'un projet qu'il est autorisé à voir
- **WHEN** l'avis est rapproché des projets
- **THEN** l'impact est restitué avec un niveau de confiance calculé sans IA

### Requirement: PRF-04 Ajout d'un profil sans effet sur les autres
Le système DOIT (MUST) permettre de publier un nouveau profil au catalogue sans modifier la veille restituée aux utilisateurs qui ne l'activent pas.
Source : ARCH-0060 (Accepté) points 1 et 5. Statut : [EXIGENCE].

#### Scenario: PRF-04-S1 Publication d'un profil de démonstration
- **GIVEN** des utilisateurs dont les profils actifs sont `developpeur` ou `expert-metier`
- **WHEN** l'administrateur plateforme publie un profil de démonstration au catalogue
- **THEN** le profil de démonstration apparaît au catalogue
- **AND** la veille restituée à ces utilisateurs est inchangée

### Requirement: PRF-05 Aucun droit accordé par un profil
Le système NE DOIT PAS (MUST NOT) donner accès, au titre d'un profil de veille, à un projet ou à une donnée interne situés hors du périmètre autorisé de l'utilisateur ; l'autorisation reste déterminée uniquement par ses rôles.
Source : ARCH-0060 (Accepté) point 5 ; SEC-0055 ; exigence ABO-05. Statut : [EXIGENCE].

#### Scenario: PRF-05-S1 Activation d'un profil sans droit sur les projets
- **GIVEN** un utilisateur sans droit sur les projets de l'espace B
- **WHEN** il active le profil `developpeur`
- **THEN** aucun impact sur un projet de l'espace B ne lui est restitué
- **AND** ses rôles et autorisations sont inchangés

### Requirement: PRF-06 Garde-fous d'un profil appliqués avant diffusion
Le système DOIT (MUST) appliquer les garde-fous déclarés par un profil, comme une validation humaine obligatoire, avant de restituer un élément relevant de ce profil, dans toutes les mises en page et via le serveur MCP.
Source : ARCH-0060 (Accepté) point 4 ; ADR-0018 (Remplacé par BE-0030). Statut : [EXIGENCE].

#### Scenario: PRF-06-S1 Fiche réglementaire non validée
- **GIVEN** une fiche d'analyse du profil `expert-metier` qui n'a pas encore été validée par un expert métier
- **WHEN** un développeur consulte sa veille ou interroge le serveur MCP
- **THEN** la fiche ne lui est pas restituée

#### Scenario: PRF-06-S2 Fiche validée
- **GIVEN** la même fiche, validée par l'expert métier référent
- **WHEN** un utilisateur dont un profil actif couvre ce domaine consulte sa veille
- **THEN** la fiche lui est restituée avec la mention de sa validation

### Requirement: PRF-07 Restitution de « Ma veille » dans la cible de latence
Le système DOIT (MUST) restituer `GET /api/v1/me/veille` avec un p95 inférieur à 500 ms, mesuré par la campagne de performance, y compris pour le membre d'un petit espace dans une table d'impacts volumineuse et avec des abonnements `PERSONAL`, sans modifier le contenu restitué (PRF-02, PRF-05).
Source : décisions K2 et K3 du porteur du projet (2026-11-19) ; arc42 §10.2 Q-05 ; PERF-01 ; AUD-PER-06, AUD-PER-26, AUD-PER-43 ; porteur, 2026-12-05 (Q-1). Statut : [EXIGENCE].

#### Scenario: PRF-07-S1 Ma veille dans la cible avec le jeu de référence
- **GIVEN** la pile de test locale chargée du jeu de référence : un espace de 20 projets de 100 composants, 1 000 avis et 20 000 impacts
- **AND** un utilisateur membre de cet espace, au profil actif `developpeur`, avec un abonnement `PERSONAL`
- **WHEN** la campagne de performance appelle `GET /api/v1/me/veille` 200 fois avec 4 clients simultanés, après échauffement
- **THEN** le rapport indique pour cette opération un p95 inférieur à 500 ms

#### Scenario: PRF-07-S2 Contenu restitué inchangé
- **GIVEN** des avis aux dates distinctes, dont un sans date de publication, qui impactent plusieurs projets de l'espace d'un utilisateur
- **AND** un impact écarté et un projet d'un espace dont l'utilisateur n'est pas membre
- **WHEN** l'utilisateur consulte sa veille
- **THEN** les éléments restitués, leurs champs et leur ordre sont ceux de l'union de ses profils actifs (PRF-02), du plus récent au plus ancien
- **AND** aucun impact écarté ni aucun projet d'un espace dont il n'est pas membre n'est restitué

#### Scenario: PRF-07-S3 Petit espace dans une grande table
- **GIVEN** une table d'au moins 500 000 impacts, majoritairement résolus, répartis entre plusieurs espaces de tailles différentes
- **AND** un utilisateur membre d'un seul espace qui compte moins de 200 impacts ouverts ou confirmés, avec des abonnements `PERSONAL` par paquet et par technologie
- **WHEN** la campagne de performance appelle `GET /api/v1/me/veille` pour cet utilisateur
- **THEN** le rapport indique pour cette opération un p95 inférieur à 500 ms

#### Scenario: PRF-07-S4 Avis aux textes longs
- **GIVEN** le jeu de référence de PRF-07-S1, dont chaque avis impactant porte un texte de source de plus de 20 000 caractères en Markdown
- **WHEN** la campagne de performance appelle `GET /api/v1/me/veille` en page 0 puis en page profonde, de taille 50 et de taille 200
- **THEN** le rapport indique pour chaque opération un p95 inférieur à 500 ms
- **AND** chaque élément porte l'extrait du début de son texte, identique à celui d'un texte court de même début
- **AND** l'extrait est coupé dans le texte réduit enregistré avec l'avis, sans analyse du texte de la source à la consultation

### Requirement: PRF-08 Limite de débit de « Ma veille »
Le système DOIT (MUST) limiter par compte et par minute le nombre de restitutions de « Ma veille » ; au-delà de la limite configurée, il refuse la demande avec une erreur de limite qui indique quand réessayer, journalise le refus et n'affecte pas les autres comptes.
Source : AUD-SEC-09 (/docs/project/audits/2026-11-21/findings.md) ; ACC-06 ; PRF-07 ; valeur : décision du porteur, 2026-11-24. Statut : [EXIGENCE].

#### Scenario: PRF-08-S1 Limite atteinte
- **GIVEN** un compte qui a consulté « Ma veille » 60 fois dans la dernière minute, avec la limite par défaut
- **WHEN** il consulte sa veille
- **THEN** la demande est refusée avec une erreur de limite de débit et un délai avant nouvel essai
- **AND** le refus est journalisé et aucune donnée de veille n'est renvoyée

#### Scenario: PRF-08-S2 Autres comptes non affectés
- **GIVEN** un compte qui a atteint sa limite de restitutions de « Ma veille »
- **WHEN** un autre compte consulte sa veille dans la même minute
- **THEN** la veille de l'autre compte est restituée normalement

#### Scenario: PRF-08-S3 Compteur distinct de celui de la recherche
- **GIVEN** un compte qui a atteint sa limite de recherches plein texte pour la minute en cours
- **WHEN** il consulte « Ma veille » dans la même minute
- **THEN** sa veille est restituée normalement

### Requirement: PRF-09 Ma veille paginée au format commun
Le système DOIT (MUST) restituer la veille d'un utilisateur (`GET /api/v1/me/veille`) par pages au format commun des listes, découpées dans l'union de PRF-02 triée par date décroissante, puis type et identifiant ; l'interface affiche le total et passe d'une page à l'autre.
Source : AUD-PER-06 ; ARCH-0059 ; PERF-03 ; décisions du porteur du projet (2026-11-27). Statut : [EXIGENCE].

#### Scenario: PRF-09-S1 Première page par défaut
- **GIVEN** un utilisateur dont la veille compte 60 éléments
- **WHEN** il appelle `GET /api/v1/me/veille` sans paramètre de page
- **THEN** la réponse contient les 50 éléments les plus récents, `page` = 0, `size` = 50 et `total` = 60
- **AND** `profilsActifs` liste ses profils actifs

#### Scenario: PRF-09-S2 Pages disjointes et stables
- **GIVEN** une veille de 60 éléments, dont plusieurs à la même date
- **WHEN** l'utilisateur lit la page 0 puis la page 1 de taille 50
- **THEN** les deux pages ne partagent aucun élément et réunissent, dans l'ordre, les éléments de la veille lue en une page de 200

#### Scenario: PRF-09-S3 Paramètre non entier refusé
- **WHEN** l'utilisateur appelle `GET /api/v1/me/veille?size=abc`
- **THEN** la réponse est 400 avec le code `DONNEE_INVALIDE` et l'attribut `size`

#### Scenario: PRF-09-S4 Interface paginée
- **GIVEN** une veille de plus de 50 éléments
- **WHEN** l'utilisateur ouvre « Ma veille » puis demande la page suivante
- **THEN** l'interface indique le nombre total d'éléments et la position de la page, puis affiche les éléments de la page suivante dans sa mise en page

### Requirement: PRF-10 Total exact de « Ma veille », sans troncature silencieuse
Le système DOIT (MUST) rendre dans `total` de « Ma veille » le nombre exact d'éléments de l'union (PRF-02, abonnements `PERSONAL`) et rendre chacun atteignable par pagination ; il NE DOIT PAS (MUST NOT) omettre un avis ou une fiche réglementaire au-delà d'un nombre fixe d'impacts ou de fiches lus.
Source : AUD-PER-37 (audits du 2026-11-28 et du 2026-12-05) ; PRF-09 ; ARCH-0059 ; sans profondeur maximale : porteur, 2026-11-29, Q-3. Statut : [EXIGENCE].

#### Scenario: PRF-10-S1 Plus de 200 impacts actifs
- **GIVEN** un utilisateur au profil actif `developpeur`, membre d'un espace dont 260 avis distincts impactent des projets par 450 impacts `ouvert` ou `confirmé`
- **WHEN** il appelle `GET /api/v1/me/veille` sans paramètre de page
- **THEN** `total` vaut 260
- **AND** la lecture des pages 0 à 5 de taille 50 restitue les 260 avis, chacun une seule fois, dans l'ordre de PRF-09

#### Scenario: PRF-10-S2 Avis retenu à la fois par un profil et par un abonnement
- **GIVEN** un avis qui impacte un projet de l'utilisateur et qu'un de ses abonnements `PERSONAL` retient aussi
- **WHEN** il consulte « Ma veille »
- **THEN** l'avis est restitué une seule fois, avec ses rubriques et l'abonnement qui l'a retenu
- **AND** il n'est compté qu'une fois dans `total`

#### Scenario: PRF-10-S3 Dernière page
- **GIVEN** une veille de 260 éléments
- **WHEN** l'utilisateur demande la page 5 de taille 50, puis la page 6
- **THEN** la page 5 contient les 10 derniers éléments et la page 6 n'en contient aucun
- **AND** `total` vaut 260 dans les deux réponses
- **AND** la page 100 de taille 50 est acceptée (aucune profondeur maximale) et ne contient aucun élément

#### Scenario: PRF-10-S4 Impacts hors périmètre exclus du total
- **GIVEN** un avis qui n'impacte qu'un projet d'un espace dont l'utilisateur n'est pas membre, ou seulement par des impacts `résolu` ou `écarté`
- **WHEN** l'utilisateur consulte « Ma veille »
- **THEN** cet avis n'est ni restitué ni compté dans `total`, sauf s'il est retenu par un de ses abonnements `PERSONAL`

#### Scenario: PRF-10-S5 Plus de 200 fiches réglementaires validées
- **GIVEN** un utilisateur au profil actif `expert-metier`, membre de deux espaces qui comptent ensemble 260 fiches réglementaires validées et 15 fiches en attente de validation
- **WHEN** il lit les pages 0 à 5 de taille 50 de « Ma veille »
- **THEN** `total` vaut 260 dans chaque réponse
- **AND** les 260 fiches validées sont restituées, chacune une seule fois, dans l'ordre de PRF-09, et aucune fiche en attente

### Requirement: PRF-17 Page de « Ma veille » en un nombre fixe de lectures
Le système DOIT (MUST) composer une page de « Ma veille » en un nombre de requêtes à la base qui ne dépend ni du nombre d'avis ni du nombre de fiches réglementaires de la page, ni du nombre d'impacts, de paquets ou de projets de chacun, sans changer les éléments restitués (PRF-02, PRF-10).
Source : AUD-TST-39 (/docs/project/audits/2026-12-05/README.md) ; COR-13 ; PRF-07. Statut : [EXIGENCE].

#### Scenario: PRF-17-S1 Une page d'un élément et une page de plusieurs
- **GIVEN** deux utilisateurs aux profils actifs `developpeur` et `expert-metier`, l'un avec une veille d'un avis impactant et d'une fiche validée, l'autre avec 30 avis impactants touchant chacun plusieurs projets et paquets et 20 fiches validées
- **WHEN** chacun lit la page 0 de taille 50 de « Ma veille »
- **THEN** les deux lectures exécutent le même nombre de requêtes à la base

#### Scenario: PRF-17-S2 Avis retenus par les abonnements
- **GIVEN** un utilisateur dont un abonnement `PERSONAL` retient un avis, puis dix avis, en plus de ses avis impactants
- **WHEN** il lit la page 0 de « Ma veille » dans chacune des deux situations
- **THEN** les deux lectures exécutent le même nombre de requêtes à la base

### Requirement: PRF-18 En-tête de « Ma veille » réduit
L'IHM DOIT (MUST) montrer en tête de « Ma veille » les profils actifs et le nombre d'éléments, sans titre visible, texte de présentation ni lien ; le titre « Ma veille » reste annoncé aux aides techniques. Les messages de chargement, d'échec, de veille vide et de mise en page indisponible DOIVENT (MUST) rester affichés.
Source : porteur du projet, 2026-12-05 ; PRF-09 ; AFF-04. Statut : [EXIGENCE].

#### Scenario: PRF-18-S1 Veille affichée
- **GIVEN** un utilisateur du profil « Développeur » dont la veille compte 393 éléments
- **WHEN** il ouvre « Ma veille »
- **THEN** l'en-tête indique ses profils actifs et « 393 éléments dans votre veille »
- **AND** il ne porte aucun lien

#### Scenario: PRF-18-S2 Échec de lecture
- **GIVEN** une lecture de la veille refusée par le serveur
- **WHEN** l'utilisateur ouvre « Ma veille »
- **THEN** le message d'échec et le bouton « Réessayer » s'affichent

### Requirement: PRF-19 Page « Profils »
L'IHM DOIT (MUST) offrir un menu « Profils » où l'utilisateur choisit ses profils actifs ; les sections du profil artiste n'y paraissent que lorsque ce profil est actif ou qu'une adresse d'opportunité est ouverte. Les adresses `#/veille/profils` et `#/profils/artiste` DOIVENT (MUST) mener à cette page.
Source : porteur du projet, 2026-12-05 et 2026-12-25 ; PRF-01 ; ART-07. Statut : [EXIGENCE].

#### Scenario: PRF-19-S1 Profil artiste inactif
- **GIVEN** un utilisateur dont seul le profil « Développeur » est actif
- **WHEN** il ouvre « Profils »
- **THEN** il voit le choix des profils sans section artiste
- **AND** aucune donnée du profil artiste n'est demandée à l'API

#### Scenario: PRF-19-S2 Activation du profil artiste
- **GIVEN** la page « Profils » ouverte, profil artiste inactif
- **WHEN** l'utilisateur active le profil artiste
- **THEN** les sections artiste apparaissent sans rechargement de la page

#### Scenario: PRF-19-S3 Anciennes adresses
- **WHEN** l'utilisateur ouvre `#/veille/profils` ou `#/profils/artiste`
- **THEN** la page « Profils » s'affiche

#### Scenario: PRF-19-S4 Lien d'un rappel, profil devenu inactif
- **GIVEN** un utilisateur dont le profil artiste n'est plus actif
- **WHEN** il ouvre l'adresse d'une opportunité reçue dans un rappel
- **THEN** la page présente la réponse du serveur sur cette opportunité
- **AND** le choix des profils reste proposé

### Requirement: PRF-21 Répartition entre « Ma veille » et « Actualités »
« Ma veille » DOIT (MUST) restituer ce qui peut demander une action : avis, nouvelles versions, correctifs, fins de support (dont sujets suivis, PRF-15) et fiches réglementaires. « Actualités » DOIT (MUST) restituer ce qui informe : articles web, sorties et disponibilités d'œuvres, parutions musicales, baromètres de l'emploi. Un élément NE DOIT PAS (MUST NOT) paraître dans les deux, sous les mêmes règles de visibilité.
Source : porteur du projet, 2026-12-07. Statut : [EXIGENCE].

#### Scenario: PRF-21-S1 Fin de support d'un sujet suivi
- **GIVEN** `bea`, qui suit `nodejs`, et la fin de support d'une branche de Node.js
- **WHEN** elle consulte « Ma veille » puis « Actualités »
- **THEN** la fin de support paraît dans « Ma veille » et pas dans « Actualités »

#### Scenario: PRF-21-S2 Article sur le même sujet
- **GIVEN** un article d'une source suivie qui commente cette fin de support
- **WHEN** `bea` consulte les deux pages
- **THEN** l'article paraît dans « Actualités » et pas dans « Ma veille »

#### Scenario: PRF-21-S3 Baromètre de l'emploi
- **GIVEN** `bea`, qui suit un baromètre de l'emploi, et une nouvelle publication de ses indicateurs
- **WHEN** elle consulte « Actualités »
- **THEN** la publication paraît dans le thème « Emploi »

### Requirement: PRF-16 Profil culture
Le système DOIT (MUST) publier au catalogue un profil `culture` et la page « Actualités » (PRF-23) DOIT (MUST) y restituer, dans le thème « Cinéma et séries », les éléments retenus par les entités que l'utilisateur suit.
Source : D-6 de l'étude des vignettes, 2026-11-29 ; étude « Entités suivies » ; ARCH-0060 (Accepté) ; ENT-03, ENT-05, ENT-06, ENT-08 ; porteur, 2026-12-07 et 2026-12-11 (PRF-21, PRF-23, SUJ-13). Statut : [EXIGENCE].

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

### Requirement: PRF-15 Versions et fins de support des sujets suivis
« Ma veille » DOIT (MUST) restituer dans les rubriques `versions` et `fins-de-support` du profil `developpeur` les sorties, correctifs et fins de support des produits des sujets suivis, sur sa fenêtre de restitution, chacun citant sa source, son produit et ses sujets (SUJ-10, SUJ-11).
Source : demande du porteur du projet, 2026-11-29 ; manifeste du profil `developpeur` (rubriques `versions` et `fins-de-support`) ; ABO-10 ; décision D-7 du 2026-11-29 ; PRF-21. Statut : [EXIGENCE].

#### Scenario: PRF-15-S1 Fin de support d'un produit suivi
- **GIVEN** `bea`, qui suit `python`, et une fin de support d'une branche de Python dans la fenêtre de « Ma veille »
- **WHEN** elle ouvre « Ma veille »
- **THEN** la rubrique « Fins de support » contient cette échéance, avec la source `endoflife.date` et le sujet `python`

#### Scenario: PRF-15-S2 Produit non suivi
- **GIVEN** `bea`, qui ne suit pas `node-js` et dont aucune équipe ne le suit
- **WHEN** elle ouvre « Ma veille »
- **THEN** aucune échéance de Node.js n'est restituée

#### Scenario: PRF-15-S3 Synchronisation en échec
- **GIVEN** un produit d'un sujet suivi dont la dernière synchronisation a échoué
- **WHEN** « Ma veille » est restituée
- **THEN** les échéances déjà connues de ce produit sont restituées
- **AND** l'état de fraîcheur du produit reste consultable avec celui des autres produits du calendrier

#### Scenario: PRF-15-S4 Correctif d'un sujet suivi par l'équipe
- **GIVEN** `bea`, qui ne suit pas `postgresql` personnellement mais dont l'équipe le suit par un abonnement d'équipe actif, et un correctif de PostgreSQL dans la fenêtre de « Ma veille »
- **WHEN** elle ouvre « Ma veille »
- **THEN** la rubrique « Versions » contient ce correctif, avec sa source, son produit et tous les sujets suivis qui l'ont retenu

### Requirement: PRF-11 Faits d'un élément de veille
Le système DOIT (MUST) rendre avec chaque élément de « Ma veille » et d'« Actualités » les faits de sa source : un extrait en texte brut ; pour un avis, les paquets touchés, leurs versions affectées et la version corrigée connue ; pour une actualité, un extrait. Il NE DOIT PAS (MUST NOT) inventer un fait absent de la source.
Source : demande du porteur (2026-12-03) ; BE-0058 ; bornes et conditions de l'action (PRF-11-S5 à S11) : [DÉCISION] porteur, 2026-12-04. Statut : [EXIGENCE].

#### Scenario: PRF-11-S1 Avis avec version corrigée
- **GIVEN** un avis qui affecte un paquet utilisé par un projet visible, dans une version touchée, avec une version corrigée
- **WHEN** l'utilisateur consulte « Ma veille »
- **THEN** l'élément montre l'extrait de l'avis, le paquet, les versions affectées et la version corrigée
- **AND** l'action indique de mettre ce paquet à cette version

#### Scenario: PRF-11-S2 Avis sans version corrigée
- **GIVEN** un avis qui ne donne aucune version corrigée
- **WHEN** l'utilisateur consulte « Ma veille »
- **THEN** l'élément indique qu'aucune version corrigée n'est connue de la source
- **AND** aucune action de mise à jour n'est proposée

#### Scenario: PRF-11-S3 Source sans texte
- **GIVEN** une actualité dont la source ne donne que le titre
- **WHEN** l'utilisateur ouvre « Actualités »
- **THEN** l'élément indique que la source ne donne que le titre
- **AND** aucun extrait n'est fabriqué

#### Scenario: PRF-11-S4 Texte de source mis en forme
- **GIVEN** un texte de source contenant du balisage ou un script
- **WHEN** l'élément est affiché
- **THEN** l'extrait est du texte, sans balisage interprété
- **AND** aucun script n'est exécuté

#### Scenario: PRF-11-S5 Avis qui touche beaucoup de paquets
- **GIVEN** un avis qui touche sept paquets, dont un seul est utilisé par un projet visible
- **WHEN** l'utilisateur consulte « Ma veille »
- **THEN** l'élément détaille ce seul paquet et annonce six autres paquets touchés
- **AND** sans paquet utilisé, il détaille les cinq premiers de l'avis et annonce les deux autres

#### Scenario: PRF-11-S6 Longue liste de versions
- **GIVEN** un avis qui donne douze versions touchées sans intervalle
- **WHEN** l'utilisateur consulte « Ma veille »
- **THEN** l'élément énumère les dix dernières et annonce deux autres

#### Scenario: PRF-11-S7 Texte long d'une source
- **GIVEN** un avis, ou le texte officiel d'une fiche réglementaire, de plus de 400 caractères
- **WHEN** l'utilisateur consulte « Ma veille »
- **THEN** l'extrait en est le début, en 400 caractères au plus, coupé entre deux mots

#### Scenario: PRF-11-S8 Branche sans version corrigée
- **GIVEN** un avis dont les versions avant 1.5 sont corrigées en 1.5 et dont les versions à partir de 2.0 n'ont aucune version corrigée
- **WHEN** l'utilisateur consulte « Ma veille »
- **THEN** l'élément montre la version corrigée 1.5 et dit qu'aucune version corrigée n'est connue à partir de 2.0
- **AND** aucune action de mise à jour n'est proposée pour ce paquet

#### Scenario: PRF-11-S9 Beaucoup d'intervalles
- **GIVEN** un avis qui donne pour un paquet douze intervalles, chacun avec sa version corrigée
- **WHEN** l'utilisateur consulte « Ma veille »
- **THEN** l'élément montre les dix derniers intervalles et les dix dernières versions corrigées, et annonce deux autres

#### Scenario: PRF-11-S10 Aucun paquet utilisé
- **GIVEN** un avis dont aucun paquet n'est utilisé par un projet visible
- **WHEN** l'utilisateur consulte « Ma veille »
- **THEN** l'élément montre les paquets et leurs versions corrigées
- **AND** aucune action n'est proposée

#### Scenario: PRF-11-S11 Version utilisée inconnue
- **GIVEN** un avis qui donne une version corrigée pour un paquet qu'un projet visible utilise dans une version inconnue ou illisible
- **AND** aucune version utilisée de ce paquet n'est établie comme touchée
- **WHEN** l'utilisateur consulte « Ma veille »
- **THEN** l'action demande de vérifier la version de ce paquet et donne la version corrigée
- **AND** aucune consigne de mise à jour n'est donnée pour ce paquet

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

### Requirement: PRF-14 Présentation par priorité
Le système DOIT (MUST) permettre de présenter « Ma veille » mêlée par priorité, en pages successives : d'abord les avis qui impactent un projet visible, du plus grave au moins grave, puis les fiches réglementaires, puis les autres éléments de « Ma veille » ; à rang égal, le plus récent d'abord. Le choix de présentation est une préférence de l'utilisateur, partagée entre web et desktop.
Source : demande et décision du porteur (2026-12-03) ; AFF-03. Statut : [EXIGENCE].

#### Scenario: PRF-14-S1 Ordre de priorité
- **GIVEN** une nouvelle version du jour, une fiche réglementaire et un avis critique ancien qui impacte un projet visible
- **WHEN** l'utilisateur consulte sa veille par priorité
- **THEN** l'avis précède la fiche, qui précède la nouvelle version

#### Scenario: PRF-14-S2 Pages stables
- **GIVEN** une veille de plus d'une page
- **WHEN** l'utilisateur lit les pages successives
- **THEN** chaque élément paraît une seule fois, dans l'ordre de priorité

#### Scenario: PRF-14-S3 Préférence retrouvée
- **GIVEN** un utilisateur qui choisit la présentation par priorité sur le web
- **WHEN** il ouvre le client desktop
- **THEN** sa veille est présentée par priorité

### Requirement: PRF-22 Profil affiché
L'IHM DOIT (MUST) proposer, à gauche de la barre, une liste des profils actifs qui choisit le profil affiché dans « Ma veille » et « Actualités », et NE DOIT PAS (MUST NOT) l'afficher avec un seul profil actif. Le choix DOIT (MUST) être une préférence du compte, partagée entre portail web et desktop ; sans choix valable, le premier profil actif du catalogue s'applique.
Source : porteur, 2026-12-11 ; PRF-01 ; AFF-03. Statut : [EXIGENCE].

#### Scenario: PRF-22-S1 Deux profils actifs
- **GIVEN** `bea`, dont les profils actifs sont `developpeur` et `culture`, profil affiché `developpeur`
- **WHEN** elle choisit `culture` dans la liste
- **THEN** « Ma veille » et « Actualités » ne restituent que les éléments de `culture` et de ses abonnements rattachés à `culture`
- **AND** le desktop de `bea` affiche `culture` à sa prochaine ouverture

#### Scenario: PRF-22-S2 Un seul profil actif
- **GIVEN** un utilisateur dont le seul profil actif est `developpeur`
- **WHEN** il affiche n'importe quelle page
- **THEN** la barre ne montre aucune liste de profils

#### Scenario: PRF-22-S3 Profil affiché désactivé
- **GIVEN** `bea`, profil affiché `culture`
- **WHEN** elle désactive `culture` dans « Profils »
- **THEN** le profil affiché devient le premier de ses profils actifs restants

#### Scenario: PRF-22-S4 Clavier
- **WHEN** l'utilisateur atteint la liste par Tab et choisit un profil au clavier
- **THEN** la liste porte un nom accessible et la page annonce le profil affiché

### Requirement: PRF-23 Page « Actualités » filtrée par thème
Le système DOIT (MUST) présenter dans une page « Actualités », ouverte par un lien simple, les éléments informatifs visibles (PRF-21), paginés par date décroissante, avec source, date, lien, faits (PRF-11) et motifs éventuels (S4, S5), un élément reçu plusieurs fois paraissant une fois. La page DOIT (MUST) offrir un filtre : « Tous », puis les thèmes non vides et leur nombre dans la fenêtre de veille.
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

#### Scenario: PRF-23-S4 Élément retenu par une entité suivie
- **GIVEN** `bea`, qui suit un film dont une sortie est annoncée
- **WHEN** elle ouvre « Actualités »
- **THEN** la sortie paraît avec son motif, le film suivi, sous « Suivi pour : »

#### Scenario: PRF-23-S5 Actualité d'une source web
- **GIVEN** `bea`, qui suit une source web ayant publié un article
- **WHEN** elle ouvre « Actualités »
- **THEN** l'article paraît avec sa source, sa date, son lien et ses faits, sans motif
