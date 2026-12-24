# correlation-impact Specification

## Purpose
Relier de façon déterministe, explicable et traçable un signal de sécurité aux seuls projets dont l'inventaire contient un composant affecté, sans dépendre d'un fournisseur d'IA. Fiche : [/docs/specifications/correlation-impact.md](/docs/specifications/correlation-impact.md).

## Requirements

### Requirement: COR-01 Rapprochement par PURL et plage de versions
Le système DOIT (MUST) créer un impact projet lorsqu'un composant de l'inventaire d'un projet a le même PURL qu'un paquet affecté par un signal de sécurité et une version comprise dans la plage affectée, et NE DOIT PAS (MUST NOT) en créer pour les autres projets. Toute comparaison de versions Maven suit `ComparableVersion` (`maven-artifact`).
Source : BE-0058 ; baseline v2.3 §4 ; décision D5 du 2026-11-18 (Q-COR-3) ; décision E3 du 2026-11-19. Statut : [EXIGENCE].

#### Scenario: COR-01-S1 Version dans la plage affectée
- **GIVEN** un projet dont l'inventaire contient `pkg:maven/org.exemple/lib@1.2.0`
- **AND** un signal qui affecte `pkg:maven/org.exemple/lib` pour les versions inférieures à 1.3.0
- **WHEN** la corrélation de ce signal s'exécute
- **THEN** un impact relie le signal à ce projet et au composant concerné

#### Scenario: COR-01-S2 Version hors plage
- **GIVEN** un projet dont l'inventaire contient `pkg:maven/org.exemple/lib@1.3.0`
- **AND** un signal qui affecte ce paquet pour les versions inférieures à 1.3.0
- **WHEN** la corrélation de ce signal s'exécute
- **THEN** aucun impact n'est créé pour ce projet

#### Scenario: COR-01-S3 Dépendance transitive affectée
- **GIVEN** un projet dont le composant affecté n'est qu'une dépendance transitive
- **WHEN** la corrélation du signal s'exécute
- **THEN** un impact est créé pour ce projet
- **AND** l'impact indique que le composant est une dépendance transitive

#### Scenario: COR-01-S4 Projet sans le paquet
- **GIVEN** un projet dont l'inventaire ne contient aucun composant du paquet affecté
- **WHEN** la corrélation du signal s'exécute
- **THEN** aucun impact n'est créé pour ce projet

#### Scenario: COR-01-S5 Qualificatifs inconnus d'une version Maven
- **GIVEN** un projet dont l'inventaire contient `pkg:maven/com.google.guava/guava@32.0.0-jre`
- **AND** un signal qui affecte ce paquet pour les versions inférieures à `32.0.0-android`
- **WHEN** la corrélation de ce signal s'exécute
- **THEN** aucun impact n'est créé pour ce composant, `32.0.0-jre` suivant `32.0.0-android` dans l'ordre des versions Maven
- **AND** un composant `31.1-jre` du même paquet reçoit un impact

### Requirement: COR-02 Niveau de chaque impact
Le système DOIT (MUST) attribuer à chaque impact exactement un niveau, affiché avec l'impact : `exact` (PURL déclaré et version dans la plage, SBOM non obsolète), `probable` (même correspondance, inventaire de repli ou SBOM obsolète) ou `à vérifier` (correspondance sans PURL, version inconnue ou plage non interprétable).
Source : ADR-0013 (remplacé par BE-0058) ; décision du porteur du projet du 2026-11-16 (question Q-2). Statut : [EXIGENCE].

#### Scenario: COR-02-S1 Correspondance PURL et version établie
- **GIVEN** un impact créé selon COR-01 à partir d'une SBOM CycloneDX non obsolète
- **WHEN** un utilisateur autorisé consulte l'impact
- **THEN** l'impact porte le niveau `exact`

#### Scenario: COR-02-S2 Correspondance sur un inventaire de repli ou une SBOM obsolète
- **GIVEN** un projet dont l'inventaire provient des manifestes ou d'une SBOM générée il y a plus de 30 jours
- **AND** un signal dont le PURL et la plage correspondent à un composant de cet inventaire
- **WHEN** la corrélation de ce signal s'exécute
- **THEN** l'impact porte le niveau `probable`

#### Scenario: COR-02-S3 Correspondance sans PURL ou version inconnue
- **GIVEN** un signal dont le paquet affecté n'est identifié que par son nom, ou un composant dont la version est inconnue
- **WHEN** la corrélation de ce signal s'exécute
- **THEN** l'impact porte le niveau `à vérifier`

### Requirement: COR-03 Provenance de chaque impact
Le système DOIT (MUST) associer à chaque impact le signal source, le projet, le composant rapproché, l'inventaire utilisé avec sa date, la méthode d'analyse et sa provenance ; aucun impact NE DOIT (MUST NOT) exister sans cette provenance.
Source : arc42 §10.2 Q-01 ; QS-01 ; arc42 §1.4. Statut : [EXIGENCE].

#### Scenario: COR-03-S1 Consultation d'un impact
- **GIVEN** un impact créé par la corrélation
- **WHEN** un utilisateur autorisé ouvre cet impact
- **THEN** le signal source et sa provenance, le projet, le composant, l'inventaire utilisé et la méthode d'analyse sont affichés

#### Scenario: COR-03-S2 Contrôle d'intégrité
- **GIVEN** l'ensemble des impacts enregistrés
- **WHEN** le contrôle d'intégrité des impacts s'exécute
- **THEN** il ne trouve aucun impact sans signal source, sans projet ou sans méthode d'analyse

### Requirement: COR-04 Aucune alerte critique sur la seule suggestion de l'IA
Le système NE DOIT PAS (MUST NOT) déclencher une alerte critique à partir d'une suggestion produite par un modèle d'IA en l'absence de rapprochement déterministe.
Source : BE-0058 ; arc42 §4.2 (P4). Statut : [EXIGENCE].

#### Scenario: COR-04-S1 Suggestion IA sans correspondance déterministe
- **GIVEN** une analyse IA qui suggère qu'un projet est concerné par un signal
- **AND** aucun composant de l'inventaire de ce projet ne satisfait COR-01
- **WHEN** les règles d'alerte sont évaluées pour ce projet
- **THEN** aucune alerte critique n'est émise pour ce projet

### Requirement: COR-05 Corrélation sans fournisseur d'IA
Le système DOIT (MUST) calculer et enregistrer les impacts déterministes lorsque le fournisseur d'IA est indisponible ou que le plafond budgétaire d'IA est atteint.
Source : baseline v2.3 §6 critère 6 ; QS-10 ; BE-0058. Statut : [EXIGENCE].

#### Scenario: COR-05-S1 Fournisseur d'IA indisponible
- **GIVEN** un signal qui satisfait COR-01 pour un projet et le fournisseur d'IA indisponible
- **WHEN** la corrélation de ce signal s'exécute
- **THEN** l'impact est créé et consultable avec sa provenance

#### Scenario: COR-05-S2 Plafond budgétaire d'IA atteint
- **GIVEN** un signal qui satisfait COR-01 pour un projet et le plafond budgétaire d'IA atteint
- **WHEN** la corrélation de ce signal s'exécute
- **THEN** l'impact est créé et consultable avec sa provenance
- **AND** aucun appel au fournisseur d'IA n'est effectué

### Requirement: COR-06 Confiance réduite sans SBOM à jour
Le système DOIT (MUST) attribuer un niveau autre que `exact` à un impact calculé à partir d'un inventaire de repli ou d'une SBOM obsolète. Une SBOM est obsolète 30 jours après sa date de génération.
Source : BE-0058 (décision 3) ; décision du 2026-11-16 (question Q-3). Statut : [EXIGENCE].

#### Scenario: COR-06-S1 Inventaire issu des manifestes
- **GIVEN** un projet dont l'inventaire provient du repli sur les manifestes
- **AND** un signal dont le paquet et la plage correspondent à une dépendance déclarée
- **WHEN** la corrélation de ce signal s'exécute
- **THEN** l'impact est créé avec un niveau autre que `exact`

### Requirement: COR-07 Idempotence de la corrélation
Le système DOIT (MUST) garantir qu'une nouvelle exécution de la corrélation pour un même signal, un même projet et un même composant ne crée pas de second impact, et NE DOIT PAS (MUST NOT) modifier un impact existant, ni sa date de mise à jour, lorsque aucune de ses valeurs ne change.
Source : arc42 §6.1 (invariants) ; QS-04 ; AUD-PER-25. Statut : [EXIGENCE].

#### Scenario: COR-07-S1 Corrélation rejouée
- **GIVEN** un impact existant pour un signal, un projet et un composant
- **WHEN** la corrélation de ce signal est exécutée de nouveau sans changement d'inventaire
- **THEN** un seul impact existe pour ce triplet

#### Scenario: COR-07-S2 Recorrélation sans changement
- **GIVEN** un impact ouvert dont le niveau, la version de l'avis, la provenance et le composant n'ont pas changé depuis sa dernière corrélation
- **WHEN** l'import quotidien recorrèle son projet
- **THEN** l'impact garde sa date de mise à jour
- **AND** aucune valeur de l'impact n'est modifiée

#### Scenario: COR-07-S3 Recorrélation avec changement
- **GIVEN** un impact ouvert dont l'avis a reçu une nouvelle version
- **WHEN** la corrélation du signal s'exécute
- **THEN** l'impact porte la nouvelle version de l'avis
- **AND** sa date de mise à jour est celle de cette corrélation

### Requirement: COR-08 Visibilité des impacts limitée au périmètre autorisé
Le système DOIT (MUST) ne restituer à un utilisateur que les impacts des projets de son périmètre autorisé, et journaliser toute tentative d'accès à un impact hors de ce périmètre.
Source : SEC-0055 ; arc42 §6.1 ; arc42 §8.1. Statut : [EXIGENCE].

#### Scenario: COR-08-S1 Liste des impacts filtrée
- **GIVEN** un signal qui impacte un projet de l'espace A et un projet de l'espace B
- **AND** un utilisateur autorisé uniquement sur l'espace A
- **WHEN** cet utilisateur consulte les impacts du signal
- **THEN** seul l'impact du projet de l'espace A est restitué

#### Scenario: COR-08-S2 Accès direct à un impact d'un autre espace
- **GIVEN** un utilisateur autorisé uniquement sur l'espace A
- **WHEN** il demande directement un impact d'un projet de l'espace B
- **THEN** la demande est refusée sans révéler le contenu de l'impact
- **AND** le refus est journalisé avec l'utilisateur, la ressource demandée et la date

### Requirement: COR-09 Niveau de confiance et état de traitement distincts
Le système DOIT (MUST) porter pour chaque impact, d'une part son niveau de confiance (`exact`, `probable`, `à vérifier`, COR-02), d'autre part son état de traitement (`ouvert`, `confirmé`, `écarté`, `résolu`) ; un impact créé DOIT (MUST) être `ouvert`, et un changement de l'un des deux axes NE DOIT PAS (MUST NOT) modifier l'autre.
Source : décision J5 du porteur du projet (2026-11-19, Q-COR-2) ; BE-0058. Statut : [EXIGENCE].

#### Scenario: COR-09-S1 Impact créé
- **GIVEN** un signal qui satisfait COR-01 pour un composant d'un projet
- **WHEN** la corrélation crée l'impact
- **THEN** l'impact porte son niveau selon COR-02 et l'état `ouvert`
- **AND** les deux valeurs sont restituées séparément à la consultation

#### Scenario: COR-09-S2 Niveau recalculé sans effet sur l'état
- **GIVEN** un impact `confirmé` au niveau `exact`
- **WHEN** une nouvelle corrélation lui attribue le niveau `probable` (SBOM devenue obsolète)
- **THEN** l'impact porte le niveau `probable` et reste `confirmé`

#### Scenario: COR-09-S3 État changé sans effet sur le niveau
- **GIVEN** un impact `ouvert` au niveau `à vérifier`
- **WHEN** un utilisateur autorisé le confirme
- **THEN** l'impact est `confirmé` et garde le niveau `à vérifier`

### Requirement: COR-10 Transitions d'état par un utilisateur autorisé
Le système DOIT (MUST) n'accepter que les transitions `ouvert`→`confirmé`, `ouvert`→`écarté`, `ouvert`→`résolu`, `confirmé`→`résolu`, `confirmé`→`écarté`, `écarté`→`ouvert` et `résolu`→`ouvert`, demandées par un membre `CONTRIBUTEUR` ou `ADMINISTRATEUR` de l'espace du projet ; passer à `écarté` DOIT (MUST) être motivé. Toute autre demande est refusée sans effet.
Source : décision J5 du porteur du projet (2026-11-19) ; SEC-0055 ; rôles de `comptes-acces`. Statut : [EXIGENCE].

#### Scenario: COR-10-S1 Confirmation par un contributeur
- **GIVEN** un impact `ouvert` d'un projet de l'espace A et un membre `CONTRIBUTEUR` de l'espace A
- **WHEN** ce membre demande la transition vers `confirmé` avec un commentaire
- **THEN** l'impact est `confirmé`
- **AND** la transition est historisée avec l'auteur, la date, l'état de départ, l'état d'arrivée et le commentaire

#### Scenario: COR-10-S2 Lecteur refusé
- **GIVEN** un impact `ouvert` d'un projet de l'espace A et un membre `LECTEUR` de l'espace A
- **WHEN** ce membre demande la transition vers `écarté`
- **THEN** la demande est refusée par une réponse 403
- **AND** l'impact reste `ouvert` et le refus est journalisé avec le compte, la ressource et le motif `ROLE_INSUFFISANT`

#### Scenario: COR-10-S3 Transition non prévue
- **GIVEN** un impact `écarté`
- **WHEN** un membre autorisé demande la transition vers `confirmé`
- **THEN** la demande est refusée par une réponse 409 qui nomme les transitions possibles
- **AND** l'impact reste `écarté` et aucune transition n'est historisée

#### Scenario: COR-10-S4 Écarter sans motif
- **GIVEN** un impact `ouvert` et un membre autorisé
- **WHEN** ce membre demande la transition vers `écarté` sans motif
- **THEN** la demande est refusée par une réponse 400 `DONNEE_INVALIDE`
- **AND** l'impact reste `ouvert`

#### Scenario: COR-10-S5 Impact d'un autre espace
- **GIVEN** un membre `ADMINISTRATEUR` de l'espace A seulement
- **WHEN** il demande une transition sur un impact d'un projet de l'espace B
- **THEN** la demande est refusée par une réponse 404 sans révéler l'impact
- **AND** le refus est journalisé avec le motif `NON_MEMBRE`

### Requirement: COR-11 Résolution automatique d'un impact devenu sans objet
Le système DOIT (MUST) passer à `résolu`, avec l'auteur « système » et un motif, un impact `ouvert` ou `confirmé` qu'une nouvelle corrélation ne vérifie plus, et le conserver consultable pendant la durée de conservation des impacts résolus (EXP-26) ; il NE DOIT PAS (MUST NOT) modifier l'état d'un impact `écarté`. Un impact `résolu` de nouveau vérifié DOIT (MUST) repasser `ouvert`.
Source : J4, J5 ; arc42 §4.2 ; AUD-PER-35 ; Q-3 (porteur, 2026-11-29). Statut : [EXIGENCE].

#### Scenario: COR-11-S1 Composant retiré de l'inventaire
- **GIVEN** un impact `confirmé` sur `pkg:npm/exemple@1.5.0` d'un projet
- **WHEN** un import retire ce composant de l'inventaire du projet et que la recorrélation s'exécute
- **THEN** l'impact est `résolu` avec le motif `COMPOSANT_RETIRE` et l'auteur « système »
- **AND** l'impact, sa provenance et son historique restent consultables pendant 365 jours après cette résolution, durée par défaut de `argos.conservation.impacts-resolus=P365D`

#### Scenario: COR-11-S2 Composant mis à jour hors plage
- **GIVEN** un impact `ouvert` sur `pkg:npm/exemple@1.5.0` pour un signal qui affecte les versions inférieures à 2.0.0
- **WHEN** un import remplace ce composant par `pkg:npm/exemple@2.1.0` et que la recorrélation s'exécute
- **THEN** l'impact est `résolu` avec le motif `VERSION_HORS_PLAGE`
- **AND** aucun impact n'est créé pour `pkg:npm/exemple@2.1.0`

#### Scenario: COR-11-S3 Avis modifié ou retiré par sa source
- **GIVEN** un impact `ouvert` pour un signal
- **WHEN** la source modifie l'avis de sorte que le composant n'est plus affecté, ou retire l'avis, et que la corrélation du signal s'exécute
- **THEN** l'impact est `résolu` avec le motif `AVIS_MODIFIE` ou `AVIS_RETIRE`
- **AND** il n'est pas supprimé

#### Scenario: COR-11-S4 Impact écarté
- **GIVEN** un impact `écarté` dont le composant est ensuite retiré de l'inventaire
- **WHEN** la recorrélation du projet s'exécute
- **THEN** l'impact reste `écarté`

#### Scenario: COR-11-S5 Impact résolu de nouveau vérifié
- **GIVEN** un impact `résolu` avec le motif `AVIS_MODIFIE`
- **WHEN** la source republie l'avis avec une plage qui couvre de nouveau le composant et que la corrélation s'exécute
- **THEN** l'impact repasse `ouvert`, avec l'auteur « système » et le motif `DE_NOUVEAU_VERIFIE` dans son historique
- **AND** un seul impact existe pour ce signal, ce projet et ce composant (COR-07)

### Requirement: COR-12 Historique et filtre par état
Le système DOIT (MUST) restituer avec un impact son état courant et l'historique complet de ses transitions, et permettre de filtrer les impacts consultables par état, dans le périmètre autorisé de l'utilisateur (COR-08).
Source : décision J5 du porteur du projet (2026-11-19) ; arc42 §10.2 Q-01. Statut : [EXIGENCE].

#### Scenario: COR-12-S1 Historique consulté
- **GIVEN** un impact créé `ouvert`, confirmé par un contributeur puis résolu par le système
- **WHEN** un membre `LECTEUR` de l'espace consulte l'impact
- **THEN** l'état `résolu` et les deux transitions sont affichés dans l'ordre, avec auteur, date, états et motif ou commentaire

#### Scenario: COR-12-S2 Liste filtrée par état
- **GIVEN** trois impacts d'un projet, `ouvert`, `écarté` et `résolu`
- **WHEN** un utilisateur autorisé demande les impacts du projet à l'état `ouvert`
- **THEN** seul l'impact `ouvert` est restitué
- **AND** sans filtre, la liste par défaut restitue les impacts `ouvert` et `confirmé`

### Requirement: COR-13 Corrélation en un nombre fixe d'instructions par lot
Le système DOIT (MUST) corréler un projet par lots de signaux, chaque lot s'exécutant en un nombre d'instructions SQL indépendant du nombre de signaux du lot et du nombre de composants correspondants, sans changer les impacts obtenus (COR-01 à COR-11).
Source : AUD-PER-03 ; critère de sortie du sprint 10 (`/docs/project/audits/2026-11-21/sprints.md`). Statut : [EXIGENCE].

#### Scenario: COR-13-S1 Nombre d'instructions constant
- **GIVEN** deux projets dont l'un a dix fois plus de signaux et de composants correspondants que l'autre, chacun tenant en un lot
- **WHEN** chaque projet est recorrélé
- **THEN** les deux recorrélations exécutent le même nombre d'instructions SQL

#### Scenario: COR-13-S2 Résultat inchangé
- **GIVEN** un projet dont des impacts sont à créer, à mettre à jour, à rouvrir et à résoudre
- **WHEN** le projet est recorrélé par lots
- **THEN** les impacts créés, mis à jour, rouverts et résolus, leurs états, motifs et historiques sont ceux qu'exigent COR-07 et COR-11

### Requirement: COR-15 Contrôle d'intégrité des impacts à l'écran
L'IHM DOIT (MUST) présenter à l'administrateur plateforme le résultat du contrôle d'intégrité des impacts : nombre d'impacts contrôlés, verdict, et nombre d'impacts par anomalie. Elle NE DOIT PAS (MUST NOT) proposer cet écran aux autres comptes ; le serveur reste seul juge du droit.
Source : DÉCISION — porteur du projet, 2026-12-01. Statut : [EXIGENCE].

#### Scenario: COR-15-S1 Données intactes
- **GIVEN** un administrateur plateforme et des impacts sans anomalie
- **WHEN** il ouvre l'écran d'intégrité
- **THEN** le nombre d'impacts contrôlés et le verdict « aucune anomalie » sont affichés

#### Scenario: COR-15-S2 Anomalie
- **GIVEN** des impacts dont certains n'ont plus de composant
- **WHEN** l'administrateur plateforme relance le contrôle
- **THEN** le verdict signale une anomalie et le nombre d'impacts sans composant est affiché

#### Scenario: COR-15-S3 Autre compte
- **GIVEN** un compte qui n'est pas administrateur plateforme
- **WHEN** il ouvre l'adresse de l'écran
- **THEN** la navigation ne propose pas l'écran et le refus du serveur est affiché, sans aucun chiffre

### Requirement: COR-14 Corrélation hors du fil de synchronisation
La synchronisation d'une source d'avis NE DOIT PAS (MUST NOT) attendre la corrélation des signaux qu'elle enregistre ou modifie ; chacun DOIT (MUST) entrer dans une file persistante avec son enregistrement, et être corrélé par une tâche planifiée toutes les 30 s, par lots de `argos.correlation.taille-lot`, même après un échec ou un redémarrage.
Source : AUD-PER-02 ; ARCH-0053 ; porteur, 2026-11-29, Q-4 ; AUD-QUA-31 ; porteur, 2026-12-05. Statut : [EXIGENCE] ; mécanisme : [DÉCISION].

#### Scenario: COR-14-S1 Synchronisation sans attente de la corrélation
- **GIVEN** une corrélation qui tarde à se terminer
- **WHEN** la synchronisation de la source OSV enregistre un nouvel avis
- **THEN** la synchronisation se poursuit avec l'avis suivant sans attendre la corrélation de cet avis
- **AND** l'avis est ensuite corrélé et ses impacts sont publiés au plus tard au passage suivant de la corrélation différée (30 secondes), hors arriéré de plus d'un lot

#### Scenario: COR-14-S2 Échec de corrélation repris
- **GIVEN** un signal enregistré dont la corrélation échoue sur une panne d'accès aux données
- **WHEN** la base redevient accessible et que la corrélation différée s'exécute de nouveau
- **THEN** le signal est corrélé et ses impacts sont publiés, sans action de l'exploitant

#### Scenario: COR-14-S3 Redémarrage avant la corrélation
- **GIVEN** des signaux enregistrés mais pas encore corrélés
- **WHEN** le serveur redémarre
- **THEN** ces signaux sont corrélés après le redémarrage
- **AND** une même corrélation exécutée deux fois ne crée aucun impact en double (COR-07)

#### Scenario: COR-14-S4 Mise en file impossible
- **GIVEN** une base qui refuse l'inscription d'un signal dans la file de corrélation
- **WHEN** la synchronisation enregistre ou modifie cet avis
- **THEN** l'enregistrement ou la modification de l'avis échoue avec la mise en file
- **AND** aucun signal n'est enregistré ou modifié sans être inscrit dans la file, et l'avis est repris par la synchronisation suivante

### Requirement: COR-16 Corrélation abandonnée signalée et reprise
Le système DOIT (MUST) garder en file, marqué « corrélation abandonnée », compté et visible de l'exploitant, un signal qui épuise ses tentatives, sans le corréler de nouveau avant une nouvelle demande. Une nouvelle demande DOIT (MUST) le rendre échu, tentatives à zéro, même pendant un traitement en échec.
Source : AUD-QUA-31 ; COR-14 ; porteur, 2026-12-05. Statut : [EXIGENCE] ; sort de l'abandon : [DÉCISION].

#### Scenario: COR-16-S1 Tentatives épuisées
- **GIVEN** un signal dont la corrélation a échoué sept fois, avec le nombre maximal de tentatives par défaut (8)
- **WHEN** sa corrélation échoue une huitième fois
- **THEN** le signal reste dans la file, marqué « corrélation abandonnée » avec le motif de son dernier échec
- **AND** l'abandon est journalisé au niveau erreur, le compteur des abandons augmente de un et le nombre de signaux abandonnés de la file, publié aux métriques de l'exploitant, en tient compte

#### Scenario: COR-16-S2 Signal abandonné hors des passages
- **GIVEN** un signal marqué « corrélation abandonnée »
- **WHEN** la corrélation différée s'exécute plusieurs fois sans nouvelle demande pour ce signal
- **THEN** le signal n'est pas corrélé et ne compte aucune nouvelle tentative
- **AND** il reste marqué « corrélation abandonnée »

#### Scenario: COR-16-S3 Signal abandonné modifié
- **GIVEN** un signal marqué « corrélation abandonnée » après huit tentatives
- **WHEN** la source modifie l'avis et que la corrélation différée s'exécute
- **THEN** le signal est corrélé et ses impacts sont publiés
- **AND** s'il échoue de nouveau, il compte une tentative sur un compteur remis à zéro, et n'est pas marqué abandonné

#### Scenario: COR-16-S4 Nouvelle demande d'un signal en attente
- **GIVEN** un signal reporté après sept tentatives
- **WHEN** la source modifie l'avis
- **THEN** le signal est échu au passage suivant avec un compteur de tentatives remis à zéro
- **AND** un échec suivant le reporte au délai de la première tentative, sans l'abandonner

#### Scenario: COR-16-S5 Demande pendant un traitement en échec
- **GIVEN** un signal lu par un passage de la corrélation différée
- **WHEN** la source modifie l'avis pendant ce passage et que la corrélation de la version lue échoue
- **THEN** le signal n'est ni reporté ni abandonné
- **AND** il est échu au passage suivant, tentatives remises à zéro
