# Delta de spécification : profil-emploi

## ADDED Requirements

### Requirement: EMP-01 Profil emploi au catalogue
Le système DOIT (MUST) publier au catalogue un profil `emploi` dont la rubrique « Marché du travail » restitue les baromètres suivis par l'utilisateur dans le thème « Emploi » de la page « Actualités » (PRF-23).
Source : étude « Profil emploi » du 2026-11-29 ; décision DM-1 ; ARCH-0060 (Accepté) ; ARCH-0046 (Accepté). Statut : [PROPOSITION].

#### Scenario: EMP-01-S1 Activation au premier suivi
- **GIVEN** `bea`, de profil `developpeur`, qui suit un baromètre pour la première fois
- **WHEN** elle ouvre la page « Actualités »
- **THEN** le thème « Emploi » s'y ajoute, le profil `emploi` se cumulant à `developpeur` (PRF-01, PRF-04)

#### Scenario: EMP-01-S2 Nom de thème réservé
- **GIVEN** `lina`, propriétaire d'une source web rangée dans le thème « IA »
- **WHEN** elle range cette source dans le thème « emploi »
- **THEN** la demande est refusée par une réponse 400 qui l'invite à choisir un autre nom, « Emploi » étant réservé sans distinction de casse (WEB-08)
- **AND** la source reste dans le thème « IA »

[DÉCISION] porteur du projet, 2026-12-09 (G-Q79) : « Emploi » est un nom de thème réservé.

#### Scenario: EMP-01-S3 Absent de « Ma veille »
- **GIVEN** `bea` qui suit un baromètre dont une publication est connue
- **WHEN** elle ouvre « Ma veille »
- **THEN** aucun élément du thème « Emploi » n'y paraît (PRF-21)

[DÉCISION] porteur du projet, 2026-12-07 (PRF-21, changement `regrouper-navigation-et-actualites`) : les baromètres paraissent dans « Actualités », jamais dans « Ma veille ».

### Requirement: EMP-02 Référentiel des métiers
Le système DOIT (MUST) tenir une copie versionnée du Répertoire opérationnel des métiers et des emplois (ROME) publié par France Travail, avec ses codes, intitulés et appellations, et DOIT (MUST) permettre de chercher un métier par intitulé ou appellation.
Source : étude « Profil emploi ». Statut : [PROPOSITION].

#### Scenario: EMP-02-S1 Recherche par appellation
- **WHEN** l'utilisateur cherche « développeur Java »
- **THEN** le métier ROME correspondant est restitué avec son code et son intitulé

#### Scenario: EMP-02-S2 Texte trop court une fois sans accents
- **WHEN** l'utilisateur cherche une lettre suivie d'un accent détaché
- **THEN** la recherche est refusée par une réponse 400 qui nomme le paramètre `q`, comme pour tout texte de moins de deux caractères une fois sans accents

### Requirement: EMP-03 Suivre un baromètre
Le système DOIT (MUST) permettre à un utilisateur de suivre un baromètre, couple d'un métier ROME et d'un territoire de France, en créant un abonnement personnel au filtre `BAROMETRE` (ABO-12) et en activant son profil `emploi` s'il ne l'est pas, et DOIT (MUST) supprimer l'abonnement quand il ne le suit plus.
Source : étude « Profil emploi » ; décision DM-2 du 2026-11-29 ; D-4 de l'étude des vignettes. Statut : [PROPOSITION].

#### Scenario: EMP-03-S1 Suivi
- **WHEN** `bea` suit le baromètre « développeur, Rhône »
- **THEN** un abonnement personnel `BAROMETRE` est créé pour ce métier et ce département, et son profil `emploi` est actif

#### Scenario: EMP-03-S2 Territoire étranger
- **WHEN** un utilisateur demande un baromètre pour un canton suisse
- **THEN** la demande est refusée par une réponse 400 indiquant que seuls les territoires de France sont disponibles

#### Scenario: EMP-03-S3 Niveaux de territoire
- **WHEN** `bea` suit le baromètre « développeur » pour la France entière, puis pour la région Auvergne-Rhône-Alpes, puis pour le département du Rhône
- **THEN** un abonnement personnel `BAROMETRE` est créé pour chacun de ces trois territoires

#### Scenario: EMP-03-S4 Fin du suivi
- **GIVEN** `bea` qui suit le baromètre « développeur, Rhône »
- **WHEN** elle ne le suit plus
- **THEN** son abonnement `BAROMETRE` à ce métier et ce département est supprimé

#### Scenario: EMP-03-S5 Plafond de baromètres
- **GIVEN** `bea` qui suit 50 baromètres
- **WHEN** elle demande à suivre un 51e baromètre
- **THEN** la demande est refusée par une réponse 400 qui indique le plafond de 50 baromètres
- **AND** aucun abonnement n'est créé

[DÉCISION] porteur du projet, 2026-12-09 (G-Q78) : plafond de 50 baromètres par compte.

#### Scenario: EMP-03-S6 Suivi suspendu listé
- **GIVEN** `bea` qui suit le baromètre « développeur, Rhône » et a suspendu son abonnement
- **WHEN** elle consulte la liste de ses baromètres
- **THEN** le baromètre y figure avec l'état « suspendu », puisqu'il compte dans le plafond de 50 baromètres (EMP-03-S5)
- **AND** il ne donne aucun élément dans le thème « Emploi » d'« Actualités » tant qu'il est suspendu

[DÉCISION] porteur du projet, 2026-12-10 (G-Q82) : la liste des baromètres suivis montre les suivis suspendus avec leur état, pour que la liste et le plafond comptent les mêmes abonnements.

#### Scenario: EMP-03-S7 Code en minuscules
- **WHEN** un utilisateur demande à suivre le baromètre `m1805` pour le territoire `dep-69`
- **THEN** la demande est refusée par une réponse 400, sans conversion en majuscules
- **AND** aucun abonnement n'est créé

#### Scenario: EMP-03-S8 Texte de territoire sans caractère une fois sans accents
- **WHEN** l'utilisateur cherche un territoire avec un texte fait seulement d'accents détachés
- **THEN** la recherche est refusée par une réponse 400 qui nomme le paramètre `q`, au lieu de restituer tous les territoires
- **AND** une recherche sans texte restitue toujours tous les territoires

[DÉCISION] porteur du projet, 2026-12-10 (G-Q83) : un code ROME ou un code de territoire en minuscules reste refusé ; l'IHM transmet les codes du serveur, en majuscules.

### Requirement: EMP-04 Collecte des indicateurs du marché du travail
Le système DOIT (MUST) collecter auprès de l'API Marché du travail de France Travail, une seule fois par couple métier-territoire suivi sur l'instance, les indicateurs publiés avec leur période et leur date de publication, en respectant la limite d'appels de l'API.
Source : fiche de l'API Marché du travail sur data.gouv.fr (sept ressources, mise à jour trimestrielle, 10 appels par seconde) ; étude « Profil emploi ». Statut : [PROPOSITION].

#### Scenario: EMP-04-S1 Deux abonnés au même baromètre
- **GIVEN** `bea` et `paul` qui suivent « développeur, Rhône »
- **WHEN** la collecte planifiée s'exécute
- **THEN** les indicateurs de ce couple sont demandés une seule fois

#### Scenario: EMP-04-S2 Nouvelle publication
- **GIVEN** des indicateurs connus pour le 2e trimestre
- **WHEN** l'API publie ceux du 3e trimestre
- **THEN** ils sont enregistrés sans effacer ceux du 2e trimestre

#### Scenario: EMP-04-S3 Indicateurs collectés
- **GIVEN** `bea` qui suit « développeur, Rhône »
- **WHEN** la collecte planifiée s'exécute
- **THEN** sont enregistrés pour ce couple les demandeurs d'emploi inscrits, les nouveaux demandeurs, les offres enregistrées, les embauches, la dynamique de l'emploi, les difficultés de recrutement et le salaire proposé publiés par l'API
- **AND** chaque indicateur porte sa période et sa date de publication

### Requirement: EMP-05 Restitution d'un baromètre
La page « Actualités » DOIT (MUST) restituer, pour chaque baromètre suivi, un seul élément qui présente sa dernière publication, et NE DOIT PAS (MUST NOT) comparer deux périodes de durée ou de territoire différents.
Source : étude « Profil emploi » (lire les chiffres sans les tordre) ; décision du porteur du projet, 2026-12-07 (PRF-21, changement `regrouper-navigation-et-actualites`) ; décision du porteur du projet, 2026-12-09 (G-Q75, un élément par baromètre). Statut : [PROPOSITION].

#### Scenario: EMP-05-S1 Comparaison
- **GIVEN** les difficultés de recrutement « fortes » au 2e trimestre et « très fortes » au 3e pour « développeur, Rhône »
- **WHEN** `bea` ouvre « Actualités » après la publication du 3e trimestre
- **THEN** l'élément indique « très fortes (2e trimestre : fortes) », le territoire, la période et la source

#### Scenario: EMP-05-S2 Période précédente absente
- **WHEN** seul le 3e trimestre est connu
- **THEN** l'élément restitue la valeur du 3e trimestre sans comparaison

#### Scenario: EMP-05-S3 Contenu et renouvellement de l'élément
- **GIVEN** `bea` qui suit le baromètre « développeur, Rhône », publié pour le 2e trimestre
- **WHEN** France Travail publie le 3e trimestre
- **THEN** « Actualités » restitue toujours un seul élément pour ce baromètre, qui présente le 3e trimestre
- **AND** l'élément donne la dernière valeur de chaque indicateur, la valeur de la période précédente comparable, le métier, le territoire, la période, la date de publication et la mention « Source : France Travail »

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
Le système DOIT (MUST) restituer les éléments du profil `emploi` uniquement dans l'application, dans la page « Actualités », et NE DOIT PAS (MUST NOT) les inclure dans un courriel, un digest ou une notification du poste.
Source : décision DM-5 du 2026-11-29 ; décision du porteur du projet, 2026-12-07 (PRF-21, changement `regrouper-navigation-et-actualites`). Statut : [PROPOSITION].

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
