# Delta de spécification : profil-emploi

## ADDED Requirements

### Requirement: EMP-01 Profil emploi au catalogue
Le système DOIT (MUST) publier au catalogue un profil `emploi`, cumulable avec les autres (PRF-01, PRF-04), dont la rubrique « Marché du travail » restitue les baromètres suivis par l'utilisateur.
Source : étude « Profil emploi » du 2026-11-29 ; décision DM-1 ; ADR-0024 (Accepté) ; ADR-0046 (Proposé). Statut : [PROPOSITION].

#### Scenario: EMP-01-S1 Activation au premier suivi
- **GIVEN** `bea`, de profil `developpeur`, qui suit un baromètre pour la première fois
- **WHEN** elle ouvre « Ma veille »
- **THEN** la rubrique « Marché du travail » s'ajoute aux siennes

### Requirement: EMP-02 Référentiel des métiers
Le système DOIT (MUST) tenir une copie versionnée du Répertoire opérationnel des métiers et des emplois (ROME) publié par France Travail, avec ses codes, intitulés et appellations, et DOIT (MUST) permettre de chercher un métier par intitulé ou appellation.
Source : étude « Profil emploi ». Statut : [PROPOSITION].

#### Scenario: EMP-02-S1 Recherche par appellation
- **WHEN** l'utilisateur cherche « développeur Java »
- **THEN** le métier ROME correspondant est restitué avec son code et son intitulé

### Requirement: EMP-03 Suivre un baromètre
Le système DOIT (MUST) permettre à un utilisateur de suivre un baromètre, c'est-à-dire un métier ROME et un territoire de France (France entière, une région ou un département), en créant un abonnement personnel au filtre `BAROMETRE` (ABO-12), DOIT (MUST) activer le profil `emploi` s'il ne l'est pas, DOIT (MUST) supprimer l'abonnement quand il ne le suit plus, et DOIT (MUST) refuser un territoire hors de France.
Source : étude « Profil emploi » ; décision DM-2 du 2026-11-29 ; D-4 de l'étude des vignettes. Statut : [PROPOSITION].

#### Scenario: EMP-03-S1 Suivi
- **WHEN** `bea` suit le baromètre « développeur, Rhône »
- **THEN** un abonnement personnel `BAROMETRE` est créé pour ce métier et ce département, et son profil `emploi` est actif

#### Scenario: EMP-03-S2 Territoire étranger
- **WHEN** un utilisateur demande un baromètre pour un canton suisse
- **THEN** la demande est refusée par une réponse 400 indiquant que seuls les territoires de France sont disponibles

### Requirement: EMP-04 Collecte des indicateurs du marché du travail
Le système DOIT (MUST) collecter auprès de l'API Marché du travail de France Travail, pour chaque couple métier-territoire suivi sur l'instance et une seule fois quel que soit le nombre d'abonnés, les indicateurs publiés : demandeurs d'emploi inscrits, nouveaux demandeurs, offres enregistrées, embauches, dynamique de l'emploi, difficultés de recrutement et salaire proposé, avec leur période et leur date de publication, en respectant la limite d'appels de l'API.
Source : fiche de l'API Marché du travail sur data.gouv.fr (sept ressources, mise à jour trimestrielle, 10 appels par seconde) ; étude « Profil emploi ». Statut : [PROPOSITION].

#### Scenario: EMP-04-S1 Deux abonnés au même baromètre
- **GIVEN** `bea` et `paul` qui suivent « développeur, Rhône »
- **WHEN** la collecte planifiée s'exécute
- **THEN** les indicateurs de ce couple sont demandés une seule fois

#### Scenario: EMP-04-S2 Nouvelle publication
- **GIVEN** des indicateurs connus pour le 2e trimestre
- **WHEN** l'API publie ceux du 3e trimestre
- **THEN** ils sont enregistrés sans effacer ceux du 2e trimestre

### Requirement: EMP-05 Restitution d'un baromètre
« Ma veille » DOIT (MUST) restituer, pour chaque baromètre suivi, un élément à chaque nouvelle publication, avec la dernière valeur de chaque indicateur, la valeur de la période précédente comparable, le métier, le territoire, la période, la date de publication et la mention « Source : France Travail », et NE DOIT PAS (MUST NOT) comparer deux périodes de durée ou de territoire différents.
Source : étude « Profil emploi » (lire les chiffres sans les tordre). Statut : [PROPOSITION].

#### Scenario: EMP-05-S1 Comparaison
- **GIVEN** les difficultés de recrutement « fortes » au 2e trimestre et « très fortes » au 3e pour « développeur, Rhône »
- **WHEN** `bea` ouvre « Ma veille » après la publication du 3e trimestre
- **THEN** l'élément indique « très fortes (2e trimestre : fortes) », le territoire, la période et la source

#### Scenario: EMP-05-S2 Période précédente absente
- **WHEN** seul le 3e trimestre est connu
- **THEN** l'élément restitue la valeur du 3e trimestre sans comparaison

### Requirement: EMP-06 Indicateurs officiels seulement
Le système NE DOIT PAS (MUST NOT) présenter comme statistique du marché du travail un chiffre calculé par Argos ; ce changement ne restitue que les indicateurs publiés par France Travail, et un salaire restitué précise son unité (brut annuel, mensuel ou horaire) telle que publiée.
Source : étude « Profil emploi ». Statut : [PROPOSITION].

#### Scenario: EMP-06-S1 Salaire
- **WHEN** l'API publie un salaire proposé en brut mensuel
- **THEN** l'élément indique « brut mensuel » à côté de la valeur

### Requirement: EMP-07 Nombre de personnes sur une vignette de baromètre
Le système DOIT (MUST) afficher sur la vignette d'un baromètre le nombre de personnes qui le suivent à partir de 5, calculé en base sans exposer aucun compte.
Source : décision DM-4 du 2026-11-29 ; D-3 de l'étude des vignettes ; SUJ-06. Statut : [PROPOSITION].

#### Scenario: EMP-07-S1 Sous le seuil
- **GIVEN** un baromètre suivi par 3 comptes
- **WHEN** un utilisateur ouvre sa vignette
- **THEN** aucun nombre n'est affiché

### Requirement: EMP-08 Restitution dans l'application seulement
Le système DOIT (MUST) restituer les éléments du profil `emploi` uniquement dans « Ma veille », et NE DOIT PAS (MUST NOT) les inclure dans un courriel, un digest ou une notification du poste.
Source : décision DM-5 du 2026-11-29. Statut : [PROPOSITION].

#### Scenario: EMP-08-S1 Digest
- **GIVEN** `bea` qui reçoit un digest hebdomadaire par courriel et suit un baromètre publié dans la semaine
- **WHEN** son digest est produit
- **THEN** il ne contient aucun élément du profil `emploi`

### Requirement: EMP-09 Aucune donnée personnelle liée à l'emploi
Le système NE DOIT PAS (MUST NOT) demander de CV, d'identité France Travail ou de position de l'appareil pour le profil `emploi`, NE DOIT PAS (MUST NOT) écrire de métier ou de territoire suivi dans un journal, et DOIT (MUST) créer les suivis de baromètres comme abonnements `PERSONAL`, invisibles des administrateurs d'espace.
Source : étude « Profil emploi » (vie privée et sécurité) ; ABO-01. Statut : [PROPOSITION].

#### Scenario: EMP-09-S1 Administrateur d'espace
- **GIVEN** `bea`, membre d'un espace administré par `paul`, qui suit un baromètre
- **WHEN** `paul` consulte les abonnements de l'espace
- **THEN** le baromètre de `bea` n'y figure pas

#### Scenario: EMP-09-S2 Journal
- **WHEN** `bea` suit le baromètre « développeur, Rhône »
- **THEN** aucune ligne de journal ne contient le code du métier ni celui du département
