# Fiche capacité : `correlation-impact`

| Élément | Valeur |
|---|---|
| Préfixe d'exigences | `COR` |
| Spec de référence | [`/openspec/specs/correlation-impact/spec.md`](/openspec/specs/correlation-impact/spec.md) |
| Changements archivés | [`2026-11-20-formaliser-chaine-securite-poc`](/openspec/changes/archive/2026-11-20-formaliser-chaine-securite-poc/specs/correlation-impact/spec.md) (COR-01 à COR-08) ; [`2026-11-20-automatiser-chaine-veille`](/openspec/changes/archive/2026-11-20-automatiser-chaine-veille/specs/correlation-impact/spec.md) (COR-09 à COR-12) |
| Changement du sprint 10 | [`2026-11-27-accelerer-requetes-chaudes`](/openspec/changes/archive/2026-11-27-accelerer-requetes-chaudes/proposal.md) (COR-07 modifiée, COR-13) — archivé |
| Changement archivé du 2026-12-09 | [`garantir-correlation-signaux`](/openspec/changes/archive/2026-12-09-garantir-correlation-signaux/proposal.md) (COR-14 modifiée, COR-16) : le code l'implémente (`io.argos.impact.TraitementCorrelations`, migration V36, `chain/CorrelationDiffereeTest`) [EXISTANT] |
| Changement archivé du 2026-12-27 | [`preciser-obsolescence-et-transitions-des-impacts`](/openspec/changes/archive/2026-12-27-preciser-obsolescence-et-transitions-des-impacts/proposal.md) (COR-06, COR-08, COR-11 et COR-12 modifiées, COR-17 à COR-19) |
| Statut de la capacité | **livrée**, implémentée dans `argos-server` : paquet `io.argos.impact` |
| Composants (arc42 §5) | `impact-engine`, `inventory`, `vuln-intel`, `workspace`, `ai-gateway` (facultatif), `audit` |
| Autres changements archivés | [`2026-12-01-appliquer-arbitrages-sprints-2-3`](/openspec/changes/archive/2026-12-01-appliquer-arbitrages-sprints-2-3/proposal.md) (COR-15, archivé) ; [`2026-12-02-completer-conservation-donnees`](/openspec/changes/archive/2026-12-02-completer-conservation-donnees/proposal.md) (COR-11 modifiée, archivé) ; [`2026-12-02-debloquer-file-enrichissement`](/openspec/changes/archive/2026-12-02-debloquer-file-enrichissement/proposal.md) (COR-14, archivé) |

Les exigences COR-01 à COR-19 de cette fiche viennent des changements listés ci-dessus et portent le statut [EXIGENCE], chacune étant prouvée par un test versionné. La capacité est livrée, et chaque ligne porte son classement et sa preuve.

## Objectif

Désigner automatiquement, et seulement eux, les projets concernés par un signal de sécurité, avec un niveau de confiance et une provenance qui permettent de vérifier chaque impact. Source : BE-0058 ; baseline v2.3 §4 ; arc42 §1.2 objectif 2.

## Acteurs

| Acteur | Interaction | Statut |
|---|---|---|
| Utilisateur, membre d'un espace (arc42 §1.3) | consulte les impacts des projets de ses espaces | [EXIGENCE] — COR-08 |
| Membre `CONTRIBUTEUR` ou `ADMINISTRATEUR` d'un espace | traite les impacts de ses projets (confirme, écarte, résout) | [EXIGENCE] — COR-10 |
| Fournisseur d'IA (via `ai-gateway`) | peut suggérer, jamais décider seul | [EXISTANT] — `io.argos.impact.AnalyseComplementaireIa`, désactivée par défaut (`argos.ia.analyse-correlation.active`) ; une suggestion ne crée aucun impact : `chain/CorrelationTest#cor04S1SuggestionIaSansCorrespondanceDeterministe`, `chain/ParcoursIaTest#analyseDeCorrelationNeTransmetQueLesProjetsDeLEspaceEtNeCreeAucunImpact` (fournisseur simulé) ; les suggestions ne sont restituées ni par l'API ni par l'IHM (fiche [`passerelle-ia`](passerelle-ia.md)) ; BE-0058 (Accepté) ; BE-0029 (Accepté), qui remplace ADR-0004 |

## Périmètre et exclusions

- **Inclus** : rapprochement PURL + plage de versions, niveau d'impact, provenance, garde-fou IA, fonctionnement sans IA, idempotence, cloisonnement de la consultation.
- **Exclu** : émission et routage des alertes (lot 2, `alerting`), corrélation de signaux non techniques (réglementation, releases). Le cycle de vie de traitement d'un impact, exclu du changement `formaliser-chaine-securite-poc`, est spécifié par COR-09 à COR-12 (changement archivé `automatiser-chaine-veille`, décision J5 du 2026-11-19) [EXIGENCE].

## Préconditions et déclencheurs

- Un signal de sécurité est créé ou modifié (`collecte-avis-securite`) ; ou un inventaire est importé : [DÉCISION — porteur du projet, 2026-11-19 ; J4, Q-INV-2] à chaque import d'inventaire d'un projet, les avis connus sont recorrélés pour ce projet (INV-09 et COR-11 [EXIGENCE], changement archivé `automatiser-chaine-veille`).
- Un utilisateur autorisé demande un changement d'état de traitement d'un impact (COR-10) [EXIGENCE].
- Les projets disposent d'un inventaire (`inventaire-sbom`).

## Entrées, sorties et validations

| Entrée / sortie | Contenu | Validation ou contrainte | Statut |
|---|---|---|---|
| Entrée : signal de sécurité | paquets (PURL), plages de versions affectées, provenance | normalisé (COL-01) | [EXIGENCE] — COR-01, COL-01 |
| Entrée : inventaire du projet | PURL, version, direct/transitif, origine, date | INV-01 à INV-04 | [EXIGENCE] — COR-01, INV-01 à INV-04 |
| Sortie : impact projet | signal, projet, composant, niveau, méthode, inventaire et date, provenance | unique par signal + projet + composant (COR-07) | [EXIGENCE] — COR-03, COR-07 |
| Sortie : refus journalisé | utilisateur, ressource, date | SEC-0055 | [EXIGENCE] — COR-08 |

## Règles métier

| Règle | Exigence(s) | Source | Statut |
|---|---|---|---|
| Impact si PURL identique et version dans la plage ; aucun sinon | COR-01 | BE-0058 | [EXIGENCE] — COR-01 |
| Écosystème Maven : toute comparaison de versions suit `ComparableVersion` de la bibliothèque `maven-artifact` : un qualificatif inconnu de Maven suit la version publiée et `sp`, les qualificatifs inconnus s'ordonnent entre eux par ordre lexical (`32.0.0-android` < `32.0.0-jre`). Préfixe `v` et métadonnées `+…` sont retirés avant la comparaison. Autres écosystèmes : ordre générique inchangé ; une plage dont l'ordre dépend d'un qualificatif inconnu n'est pas interprétable et l'impact porte le niveau `à vérifier` | COR-01 (COR-01-S5), COR-02 | décisions du porteur du projet, 2026-11-18 (D5, Q-COR-3) et 2026-11-19 (E3) | [DÉCISION] |
| Écosystème Maven : une version qui ne commence pas par un chiffre ou qui contient un caractère autre qu'un chiffre, une lettre, `.` ou `-` (par exemple `_`) n'est pas interprétable : l'impact éventuel porte le niveau `à vérifier` | COR-02 | décision du porteur du projet, 2026-11-19 (F2) : `_` et `~` ne sont pas des séparateurs pour `ComparableVersion` ; contrôle `VersionComparator.mavenInterpretable` | [DÉCISION] |
| Un niveau parmi `exact`, `probable`, `à vérifier` : `exact` = PURL déclaré et version dans la plage sur SBOM non obsolète ; `probable` = même correspondance sur inventaire de repli ou SBOM obsolète ; `à vérifier` = correspondance sans PURL, version inconnue ou plage non interprétable | COR-02 | ADR-0013 ; décision du 2026-11-16 (Q-2) | [EXIGENCE] — COR-02 |
| Provenance complète, aucun impact orphelin | COR-03 | arc42 §10.2 Q-01 | [EXIGENCE] — COR-03 |
| L'IA ne déclenche jamais seule une alerte critique | COR-04 | BE-0058 | [EXIGENCE] — COR-04 |
| Corrélation déterministe sans IA (panne ou plafond) | COR-05 | baseline v2.3 §6 critère 6 ; QS-10 | [EXIGENCE] — COR-05 |
| Inventaire de repli ou SBOM obsolète → niveau autre que `exact`. Une SBOM est obsolète quand sa date de génération est absente ou remonte à strictement plus de 30 jours (`argos.inventory.sbom-max-age`) ; à 30 jours exacts, elle ne l'est pas. Le délai court depuis la date de génération, non depuis l'import | COR-06 | BE-0058 ; décisions du porteur du projet, 2026-11-16 (Q-3) et 2026-12-24 | [EXIGENCE] — COR-06 |
| Rejeu sans doublon d'impact | COR-07 | arc42 §6.1 | [EXIGENCE] — COR-07 |
| Consultation limitée au périmètre autorisé : l'impact d'un autre espace reçoit 404 et un refus journalisé `NON_MEMBRE` ; un identifiant qu'aucun impact ne porte reçoit 404 sans refus journalisé | COR-08 | SEC-0055 | [EXIGENCE] — COR-08 |
| Deux axes distincts : niveau de confiance (`exact`, `probable`, `à vérifier`) et état de traitement (`ouvert`, `confirmé`, `écarté`, `résolu`) ; un impact créé est `ouvert` | COR-09 | décision J5 du porteur du projet, 2026-11-19 (Q-COR-2) | [DÉCISION] pour les deux axes ; exigence [EXIGENCE] — `automatiser-chaine-veille` (archivé) |
| Transitions permises (DF-COR-4), faites par un membre `CONTRIBUTEUR` ou `ADMINISTRATEUR` de l'espace du projet ; motif obligatoire pour écarter ; `LECTEUR` refusé (403), autre espace refusé (404), refus journalisés | COR-10 | décision J5 (RBAC existant) ; rôles et motif : P-5, repris par COR-10 | [EXIGENCE] — `automatiser-chaine-veille` (archivé) |
| Résolution automatique (auteur « système ») d'un impact `ouvert` ou `confirmé` qui n'est plus vérifié : composant retiré ou mis à jour hors plage (J4) ; avis modifié ou retiré (P-3) ; un impact `écarté` n'est jamais modifié par le système ; un impact `résolu` par le système et de nouveau vérifié repasse `ouvert`, un impact `résolu` par un utilisateur autorisé reste résolu (P-6, J5) ; la corrélation ne supprime aucun impact. Un impact résolu par le système reste consultable 365 jours (`argos.conservation.impacts-resolus`) puis est supprimé avec son historique ; un impact écarté ou résolu par un utilisateur n'est jamais supprimé ; un impact supprimé puis de nouveau vérifié est recréé `ouvert` | COR-11, EXP-26 | décisions J4 et J5 du porteur du projet, 2026-11-19 ; P-3 : décision K4 du porteur du projet, 2026-11-19 ; P-6 : proposition de l'intégration, non confirmée par le porteur ; durée : décision du porteur du projet, 2026-11-29 | [EXIGENCE] — COR-11, EXP-26 ; `automatiser-chaine-veille`, [`completer-conservation-donnees`](/openspec/changes/archive/2026-12-02-completer-conservation-donnees/proposal.md) (archivés ; `impact/ConservationImpactsResolusTest`) ; un impact `résolu` par un utilisateur autorisé reste résolu (P-6) : [EXISTANT] — `impact/CorrelationDeterministe#rouvrir`, `chain/EtatTraitementImpactTest#j5ResolutionHumaineConserveeALaRecorrelation`, hors de COR-11 (écart consigné dans « Écarts constatés ») |
| Historique complet des transitions restitué avec l'impact ; listes filtrables par état, `ouvert` et `confirmé` par défaut ; un état de filtre inconnu reçoit 400 `DONNEE_INVALIDE`, et la liste d'un projet d'un autre espace 404 avec un refus journalisé `NON_MEMBRE` | COR-12 | décision J5 ; arc42 §10.2 Q-01 | [EXIGENCE] — COR-12 |
| Un impact existant n'est réécrit que si l'une de ses valeurs change (version de l'avis, niveau, méthode, transitivité, origine et date d'inventaire, provenance) ou s'il est redevenu actif depuis sa dernière écriture ; sinon il garde sa date de mise à jour | COR-07 | AUD-PER-25 | [EXIGENCE] — `2026-11-27-accelerer-requetes-chaudes` (archivé) |
| La corrélation d'un projet traite ses signaux par lots (`argos.correlation.taille-lot`, 500 par défaut), une transaction par lot, chaque lot en un nombre fixe d'instructions SQL quel que soit le nombre de signaux et de composants ; l'analyse complémentaire n'est demandée que pour les signaux dont un impact est publié | COR-13 | AUD-PER-03 ; critère de sortie du sprint 10 | [EXIGENCE] — `2026-11-27-accelerer-requetes-chaudes` (archivé) |
| La synchronisation d'une source n'attend pas la corrélation des signaux qu'elle enregistre ou modifie : chacun entre dans une file persistante dans la transaction de son enregistrement, qui échoue si l'inscription échoue, puis est corrélé toutes les 30 secondes par lots de `argos.correlation.taille-lot`, après un échec ou un redémarrage compris ; un signal en erreur est reporté avec un délai croissant (8 tentatives, 5 minutes doublées jusqu'à 6 heures) | COR-14 | AUD-PER-02 ; ARCH-0053 (Accepté) ; mécanisme, cadence, lot : décision Q-4 du porteur du projet, 2026-11-29 ; inscription avec l'enregistrement : décision du porteur du projet, 2026-12-05 (AUD-QUA-31) | [EXIGENCE] — COR-14, [`debloquer-file-enrichissement`](/openspec/changes/archive/2026-12-02-debloquer-file-enrichissement/proposal.md) (archivé) ; vérifiée par `chain/CorrelationDiffereeTest` ; inscription avec l'enregistrement (COR-14-S4) : [EXISTANT] — `impact/CorrelationEngine#onSignalChanged` (observateur synchrone), `chain/CorrelationDiffereeTest#cor14S4MiseEnFileImpossible`, exigence [EXIGENCE] — changement archivé [`garantir-correlation-signaux`](/openspec/changes/archive/2026-12-09-garantir-correlation-signaux/proposal.md) |
| Un signal qui épuise ses tentatives reste en file, marqué « corrélation abandonnée » avec le motif de son dernier échec, hors des passages ; l'abandon est journalisé au niveau erreur et compté (`argos_correlation_abandons_total`), et la jauge `argos_correlation_file{etat="abandonnes"}` publie le nombre de signaux abandonnés aux métriques de l'exploitant (`/q/metrics`). Une nouvelle demande (modification de l'avis) rend le signal échu, tentatives remises à zéro, y compris pendant un passage dont la corrélation échoue : ce passage ne le reporte ni ne l'abandonne | COR-16 | AUD-QUA-31 ; COR-14 ; décision du porteur du projet, 2026-12-05 (sort de l'abandon, visibilité par métriques et journal) | [EXISTANT] — `impact/TraitementCorrelations`, `impact/FileCorrelation#demander`, migration `V36__correlation_abandonnee.sql` ; vérifiée par `chain/CorrelationDiffereeTest` (`cor16S1S2AbandonGardeCompteEtHorsDesPassages` à `cor16S5DemandePendantUnTraitementEnEchec`) ; exigence [EXIGENCE] — changement archivé [`garantir-correlation-signaux`](/openspec/changes/archive/2026-12-09-garantir-correlation-signaux/proposal.md) |
| L'IHM présente à l'administrateur plateforme le contrôle d'intégrité des impacts (écran « Intégrité des impacts », `/#/exploitation/integrite`) : impacts contrôlés, verdict, impacts par anomalie ; la navigation ne le propose pas aux autres comptes, et le serveur reste seul juge du droit | COR-15 | [DÉCISION — porteur du projet, 2026-12-01] | [EXIGENCE] — [`appliquer-arbitrages-sprints-2-3`](/openspec/changes/archive/2026-12-01-appliquer-arbitrages-sprints-2-3/proposal.md) |
| Le motif et le commentaire d'une transition comptent chacun 1 000 caractères au plus, espaces de début et de fin non comptés ni historisés ; au-delà, 400 `DONNEE_INVALIDE` qui nomme le champ, sans effet | COR-17 | conception de [`automatiser-chaine-veille`](/openspec/changes/archive/2026-11-20-automatiser-chaine-veille/design.md), « Sécurité et isolation » | [EXIGENCE] — COR-17 |
| Un utilisateur ne rouvre ni ne confirme un impact dont le composant a quitté l'inventaire : 409 `TRANSITION_INTERDITE`, et ces transitions ne sont pas proposées | COR-18 | décision K1 du porteur du projet, 2026-11-19 (P-13, PI-3) | [EXIGENCE] — COR-18 |
| De deux demandes concurrentes lues dans le même état, une seule est appliquée ; l'autre reçoit 409 `TRANSITION_INTERDITE` avec les transitions possibles depuis l'état atteint et n'est pas historisée. Une demande vers l'état courant est refusée de même | COR-19 | conception de [`automatiser-chaine-veille`](/openspec/changes/archive/2026-11-20-automatiser-chaine-veille/design.md), « Transactions, concurrence et idempotence » | [EXIGENCE] — COR-19 |

## Droits d'accès et restrictions

Les signaux sont globaux mais les impacts appartiennent à l'espace du projet (SEC-0055). Un utilisateur ne voit que les impacts des projets de ses espaces ; un accès direct hors périmètre est refusé et journalisé (COR-08). Les abonnements de veille n'élargissent pas ce périmètre (ABO-05).

## Effets de bord observables

- mise en file de corrélation de chaque signal créé ou modifié, dans la transaction de son enregistrement (COR-14) ;
- signal à corrélation abandonnée gardé en file, journalisé et compté aux métriques (COR-16) ;
- création d'impacts avec provenance ;
- évaluation des règles d'alerte pour les impacts créés (arc42 §6.1) — comportement de l'alerte hors lot ;
- journalisation des refus d'accès.

## Qualités mesurables

| Qualité | Cible | Source | Statut |
|---|---|---|---|
| Impacts sans provenance | 0 (100 % traçables) | arc42 §10.2 Q-01 ; QS-01 | [EXIGENCE] — COR-03 |
| Précision de la corrélation | mesurée sur jeu de référence (vrais/faux positifs, faux négatifs) | baseline v2.3 §6 critère 3 ; BE-0058 | [EXISTANT] — mesure du 2026-11-18 sur un jeu composé (avis OSV réels, SBOM de test) : précision 100 %, rappel 98,1 % tous niveaux ; 100 % pour `exact` et `probable` ([rapport](../architecture/quality/mesure-correlation-jeu-reference.md)) ; preuve partielle, le critère 3 se mesure sur les inventaires des projets pilotes ([DÉCISION] du 2026-11-18, voir « Interprétations ») ; seuil « pertinence ≥ 80 % » cité par BE-0058 non validé [QUESTION] |
| Alertes bloquées par l'indisponibilité de l'IA | 0 | baseline v2.3 §6 critère 6 | [EXIGENCE] — COR-05 |
| Données CONFIDENTIAL / RESTRICTED envoyées à l'IA | 0 | baseline v2.3 §6 critère 7 ; QS-02 | [EXIGENCE] — IAG-02, portée par la capacité [`passerelle-ia`](passerelle-ia.md), livrée |

## Diagrammes

### DF-COR-1 — Modèle conceptuel de la corrélation

- **Question** : quels concepts la corrélation relie-t-elle, et avec quelles cardinalités ?
- **Type** : UML classes (modèle conceptuel, pas un schéma de base)
- **Portée** : existant vérifié (tables `project_impact`, `inventory` et `component`, migrations `V4__projets_et_inventaires.sql` et `V20__etat_traitement_impacts.sql` ; `chain/CorrelationTest`)
- **Exigences** : COR-01, COR-02, COR-03, COR-07

```mermaid
classDiagram
    class SecuritySignal {
        source
        identifiantExterne
        paquetsAffectes
        plagesDeVersions
    }
    class Composant {
        purl
        version
        transitif
    }
    class Inventaire {
        origine : SBOM ou manifeste
        dateSource
    }
    class Project
    class ProjectImpact {
        niveau : exact, probable, à vérifier
        methodeAnalyse
        provenance
    }
    class Workspace

    Workspace "1" o-- "0..*" Project : regroupe
    Project "1" -- "0..1" Inventaire : inventaire de référence
    Inventaire "1" *-- "0..*" Composant : contient
    ProjectImpact "0..*" --> "1" SecuritySignal : signal source
    ProjectImpact "0..*" --> "1" Project : projet concerné
    ProjectImpact "0..*" --> "1" Composant : composant rapproché
```

Un impact est identifié par le triplet signal + projet + composant (COR-07). `SecuritySignal`, `ProjectImpact`, `Project` et `Workspace` sont des termes d'arc42 (§4.2, §12) ; `Inventaire` et `Composant` sont les termes de la fiche pour l'inventaire d'un projet et ses composants. Le rattachement d'un projet à un seul espace est porté par `project.workspace_id NOT NULL` [EXISTANT] — migration `V4__projets_et_inventaires.sql`.

### DF-COR-2 — Corrélation d'un signal, avec et sans IA

- **Question** : comment un signal produit-il des impacts, et que devient la chaîne quand l'IA est indisponible ?
- **Type** : UML séquence
- **Portée** : existant vérifié (`io.argos.impact.CorrelationEngine`, `TraitementCorrelations`, `AnalyseComplementaireIa` ; `chain/CorrelationTest`, `chain/CorrelationDiffereeTest`) ; reprend arc42 §6.1 avec les composants de §5
- **Exigences** : COR-01, COR-03, COR-04, COR-05, COR-07, COR-14, COR-16

```mermaid
%%{init: {"sequence": {"wrap": true, "width": 120, "actorMargin": 24}}}%%
sequenceDiagram
    participant Sig as signal
    participant Imp as impact-engine
    participant Inv as inventory
    participant AI as ai-gateway
    participant DB as PostgreSQL
    participant Alert as alerting (lot 2)

    Sig->>Imp: signal créé ou modifié, dans la transaction de son enregistrement
    Imp->>DB: placer le signal dans la file de corrélation, tentatives à zéro
    Note over Sig,DB: inscription refusée, enregistrement de l'avis annulé (COR-14-S4)
    Note over Imp: tâche impact-correlation, toutes les 30 secondes, par lots
    Imp->>DB: lire les signaux échus et non abandonnés de la file
    Imp->>Inv: rechercher les composants de même PURL
    Inv-->>Imp: composants, versions, projets, origine de l'inventaire
    loop pour chaque composant trouvé
        alt version dans la plage affectée
            Imp->>Imp: déterminer le niveau (COR-02, COR-06)
            Imp->>DB: créer l'impact s'il n'existe pas (signal + projet + composant)
            Imp->>DB: enregistrer provenance et méthode d'analyse
        else version hors plage
            Imp->>Imp: aucun impact (COR-01-S2)
        end
    end
    opt analyse IA autorisée et nécessaire
        Imp->>AI: demander une analyse complémentaire
        alt IA disponible et budget disponible
            AI-->>Imp: suggestion structurée
            Note over Imp: une suggestion seule ne déclenche pas d'alerte critique (COR-04)
        else IA indisponible ou plafond atteint
            AI-->>Imp: refus ou indisponibilité
            Note over Imp: impacts déterministes déjà enregistrés (COR-05)
        end
    end
    Imp-)Alert: impacts créés, évaluer les règles d'alerte
    alt signaux corrélés
        Imp->>DB: retirer de la file les signaux non redemandés depuis leur lecture
    else corrélation d'un signal en échec, tentatives restantes
        Imp->>DB: compter une tentative, reporter (délai croissant) si non redemandé depuis sa lecture
    else corrélation en échec à la dernière tentative
        Imp->>DB: marquer « corrélation abandonnée » si non redemandé depuis sa lecture
        Imp->>Imp: journaliser au niveau erreur, compter l'abandon
    end
```

La corrélation d'un signal est différée : la synchronisation n'exécute qu'une insertion dans la file, dans la transaction qui enregistre le signal (COR-14), et un signal à corrélation abandonnée reste en file jusqu'à sa prochaine modification (COR-16), et un lot en échec est repris signal par signal pour qu'un signal fautif ne bloque pas les autres. La recorrélation d'un projet après un import n'emprunte pas la file (COR-13). L'analyse IA intervient après l'enregistrement des impacts déterministes : son échec ne peut donc pas les bloquer (COR-05). L'« analyse IA autorisée et nécessaire » (arc42 §6.1) est ainsi définie dans le code [EXISTANT] : autorisée quand l'exploitant a posé `argos.ia.analyse-correlation.active=true` (désactivée par défaut) et que la passerelle est disponible ; nécessaire pour chaque espace qui a un impact déterministe du signal dans la corrélation en cours et au moins un projet qu'elle ne touche pas (`AnalyseComplementaireIa`) ; lors de la recorrélation d'un projet, qui ne porte que sur lui, ces autres projets peuvent déjà avoir un impact du signal ; la recorrélation d'un projet ne la demande que pour les signaux dont un impact est publié (COR-13).

### DF-COR-3 — Détermination du niveau d'un impact

- **Question** : quel niveau porte un impact selon la qualité de l'inventaire ?
- **Type** : organigramme (flowchart)
- **Portée** : existant vérifié (`io.argos.impact.MatchRules`, `chain/MatchRulesTest`) ; règles décidées le 2026-11-16 (Q-2, Q-3)
- **Exigences** : COR-02, COR-06

```mermaid
flowchart TD
    A["Composant : PURL identique<br/>et version dans la plage"] --> B{"Inventaire issu d'une SBOM<br/>non obsolète ?"}
    B -- oui --> E["Niveau exact (COR-02-S1)"]
    B -- non --> P["Niveau probable (COR-02-S2, COR-06)"]
    V["Correspondance sans PURL, version inconnue<br/>ou plage non interprétable"] --> W["Niveau à vérifier (COR-02-S3)"]
    S["Suggestion IA sans correspondance<br/>déterministe"] --> N["Aucun impact créé,<br/>donc aucune alerte critique (COR-04)"]
```

Une SBOM est obsolète strictement plus de 30 jours après sa date de génération, ou sans date de génération (COR-06). Le niveau le plus fort l'emporte quand plusieurs entrées de l'avis visent le même paquet.

### DF-COR-4 — État de traitement d'un impact

- **Question** : quels états de traitement un impact traverse-t-il, et qui fait chaque transition ?
- **Type** : UML états (stateDiagram-v2)
- **Portée** : existant vérifié (`io.argos.impact.EtatImpact`, `TraitementImpacts`, migration V20 ; `chain/EtatTraitementImpactTest`) ; décision J5 du 2026-11-19 (changement `automatiser-chaine-veille`)
- **Exigences** : COR-09, COR-10, COR-11, COR-12

```mermaid
stateDiagram-v2
    state "ouvert" as Ouvert
    state "confirmé" as Confirme
    state "écarté" as Ecarte
    state "résolu" as Resolu

    [*] --> Ouvert: corrélation crée l'impact
    Ouvert --> Confirme: utilisateur autorisé
    Ouvert --> Ecarte: utilisateur autorisé, motif obligatoire
    Ouvert --> Resolu: utilisateur autorisé, ou système
    Confirme --> Resolu: utilisateur autorisé, ou système
    Confirme --> Ecarte: utilisateur autorisé, motif obligatoire
    Ecarte --> Ouvert: utilisateur autorisé
    Resolu --> Ouvert: utilisateur autorisé, ou système si de nouveau vérifié
```

L'état de traitement est indépendant du niveau de confiance (DF-COR-3) : un impact `à vérifier` peut être confirmé, un impact `exact` écarté (COR-09). « Utilisateur autorisé » désigne un membre `CONTRIBUTEUR` ou `ADMINISTRATEUR` de l'espace du projet (P-5). Le système ne résout qu'un impact `ouvert` ou `confirmé` (J4 : composant retiré ou mis à jour hors plage ; P-3 : avis modifié ou retiré) et ne rouvre qu'un impact qu'il a lui-même résolu, de nouveau vérifié (P-6) : une résolution décidée par un utilisateur autorisé est respectée (J5, vérifié par `chain/EtatTraitementImpactTest#j5ResolutionHumaineConserveeALaRecorrelation`) ; il ne touche jamais un impact `écarté`. La liste des impacts d'un projet (`GET /api/v1/projects/{id}/impacts`) et celle d'un signal acceptent le filtre répétable `etat`, par défaut `ouvert` et `confirmé` (COR-12-S2 [EXIGENCE]). Chaque transition est historisée (COR-12). Seuls les impacts `ouvert` et `confirmé` donnent lieu à une alerte (ALR-07).

### DF-COR-5 — Transition d'état demandée par un utilisateur

- **Question** : que traverse une demande de changement d'état d'un impact, et où chaque refus est-il prononcé ?
- **Type** : UML séquence
- **Portée** : [EXISTANT] — `argos-server/src/main/java/io/argos/api/ImpactResource.java` (`transition`, `visible`), `argos-server/src/main/java/io/argos/impact/TraitementImpacts.java` (`transitionner`), `argos-server/src/main/java/io/argos/impact/EtatImpact.java` (`suivants`), politiques `project_impact_etat` et `project_impact_transition_creation` de la migration `V20__etat_traitement_impacts.sql` ; `chain/EtatTraitementImpactTest`
- **Exigences** : COR-08, COR-09, COR-10, COR-12, COR-17, COR-18, COR-19 ; ALR-07

```mermaid
%%{init: {"sequence": {"wrap": true, "width": 120, "actorMargin": 24}}}%%
sequenceDiagram
    actor Membre as Membre de l'espace
    participant Api as ImpactResource
    participant Lect as ImpactQueries
    participant Trait as TraitementImpacts
    participant DB as PostgreSQL
    participant Alert as alerting

    Membre->>Api: POST /api/v1/impacts/{id}/transitions (vers, motif, commentaire)
    Api->>Lect: find(id, compte, espaces du compte)
    alt impact d'un autre espace
        Api-->>Membre: 404, refus journalisé NON_MEMBRE (COR-10-S5)
    else rôle LECTEUR
        Api-->>Membre: 403, refus journalisé ROLE_INSUFFISANT (COR-10-S2)
    else état inconnu, ECARTE sans motif ou texte trop long
        Api-->>Membre: 400 DONNEE_INVALIDE (COR-10-S4)
    else demande recevable
        Api->>Trait: transitionner(Demande)
        Trait->>DB: lire l'état sous le compte de l'appelant (RLS)
        alt transition hors de EtatImpact.suivants, ou état changé entre-temps
            Trait-->>Api: TransitionInterdite
            Api-->>Membre: 409 TRANSITION_INTERDITE, transitions possibles (COR-10-S3)
        else transition permise
            Trait->>DB: UPDATE project_impact conditionné par l'état lu, INSERT project_impact_transition
            opt état d'arrivée ECARTE ou RESOLU
                Trait-)Alert: ImpactsTraites (signal)
            end
            Api-->>Membre: 200, impact, historique et transitions possibles
        end
    end
```

| Étape | Précision | Preuve |
|---|---|---|
| Ordre des contrôles | visibilité de l'impact, puis rôle, puis saisie, puis transition : un lecteur qui demande un état inconnu reçoit 403, pas 400 | `ImpactResource#transition` |
| 404 sans journal | un identifiant qu'aucun impact ne porte donne 404 sans refus journalisé ; seul l'impact d'un autre espace est journalisé | `ImpactResource#visible` |
| Motif et commentaire | 1 000 caractères au plus chacun, sans les espaces de bord (`TraitementImpacts.LONGUEUR_MAX`), contrôlés par l'API puis par le module (COR-17) | `ImpactResource#longueur`, `TraitementImpacts#validerTextes` |
| Second contrôle du rôle | la base refuse l'écriture d'un lecteur sous `argos_app` ; `ModificationRefusee` devient 403 | `TraitementImpacts#transitionner` |
| Impact sans composant | les états `OUVERT` et `CONFIRME` sortent des transitions possibles : 409 (COR-18, INV-C3) | `EtatImpact#suivants(boolean)` |
| Concurrence | la mise à jour porte `WHERE state = :de` : la seconde de deux demandes simultanées reçoit 409 (COR-19), avec les transitions possibles depuis l'impact relu, composant présent ou non (COR-18) | `TraitementImpacts#refusDuChangement` |

Le rôle est contrôlé deux fois, par la couche API puis par les politiques de la base, parce que `impact` ne dépend pas de `workspace` et ne connaît pas les appartenances. L'événement `ImpactsTraites` part quand l'impact quitte les états actifs : `alerting` annule alors les alertes immédiates en attente qui n'ont plus d'objet (ALR-07-S1).

### DF-COR-6 — Signal dans la file de corrélation

- **Question** : quels états un signal traverse-t-il dans la file de corrélation, échecs et abandon compris ?
- **Type** : UML états (stateDiagram-v2)
- **Portée** : [EXISTANT] — table `correlation_attente` (migrations `V30__files_enrichissement_et_correlation.sql` et `V36__correlation_abandonnee.sql`), `argos-server/src/main/java/io/argos/impact/FileCorrelation.java`, `argos-server/src/main/java/io/argos/signal/FileAttente.java`, `argos-server/src/main/java/io/argos/impact/TraitementCorrelations.java` ; `chain/CorrelationDiffereeTest`
- **Exigences** : COR-14, COR-16

```mermaid
stateDiagram-v2
    state "échu" as Echu
    state "reporté" as Reporte
    state "abandonné" as Abandonne

    [*] --> Echu: signal enregistré ou modifié
    Echu --> [*]: corrélé, non redemandé
    Echu --> Reporte: échec, tentatives restantes
    Reporte --> Echu: délai écoulé
    Reporte --> Echu: nouvelle demande
    Echu --> Abandonne: échec à la dernière tentative
    Abandonne --> Echu: nouvelle demande
    Echu --> Echu: redemandé pendant le passage
```

| État | Lecture dans `correlation_attente` | Jauge `argos_correlation_file` |
|---|---|---|
| échu | `abandonne_le IS NULL` et `prochain_essai_le` atteint | `echus` |
| reporté | `abandonne_le IS NULL` et `prochain_essai_le` à venir | `reportes` |
| abandonné | `abandonne_le` renseigné | `abandonnes` |

| Transition | Règle | Preuve |
|---|---|---|
| Entrée | inscription dans la transaction qui enregistre le signal ; elle échoue avec lui (COR-14-S4) | `FileCorrelation#demander` |
| Sortie | la ligne est supprimée si `demande_le` est celle lue au début du passage | `FileCorrelation#terminer` |
| Report | délai de 5 minutes doublé à chaque échec, 6 heures au plus (`argos.correlation.delai-initial`, `delai-max`) | `TraitementCorrelations#reporterErreur` |
| Abandon | à la huitième tentative (`argos.correlation.tentatives-max`), journal au niveau erreur et compteur `argos_correlation_abandons_total` (COR-16-S1) | `TraitementCorrelations#abandonner` |
| Nouvelle demande | tentatives à zéro, `abandonne_le` effacé, échéance immédiate (COR-16-S3, S4) | `FileCorrelation#demander` |
| Redemandé pendant le passage | ni retiré, ni reporté, ni abandonné : la garde `demande_le` écarte l'écriture (COR-16-S5) | `FileAttente#reporter`, `FileAttente#abandonner` |

Les trois états ne sont pas une colonne : ils se déduisent de `abandonne_le` et de `prochain_essai_le`, et un signal reporté redevient échu par le seul passage du temps. Un signal abandonné garde sa ligne hors des passages de la tâche `impact-correlation` et n'en sort que par une nouvelle demande, c'est-à-dire une modification de l'avis par sa source (COR-16-S2). Un report que la base refuse d'enregistrer laisse le signal échu pour le passage suivant.

## Critères d'acceptation

- Scénarios `COR-01-S1` à `COR-19-S3` de la spec.
- Baseline v2.3 §6 critères 1 (avis critique de test traité sans intervention manuelle, jusqu'à l'alerte : lot 2), 3, 6 et 7.
- QS-01 (impact traçable) et QS-10 (Claude indisponible).

## Interprétations introduites par un changement

Interprétations validées par le porteur du projet le 2026-11-16 [DÉCISION].

- COR-01-S3 : un impact sur dépendance transitive indique son caractère transitif ;
- COR-02-S1 : correspondance PURL + version sur SBOM non obsolète ⇒ niveau `exact` (interprétation de BE-0058) ;
- COR-08-S2 : le refus ne révèle pas le contenu de l'impact.

[DÉCISION — porteur du projet, 2026-11-18] Critère 3 de la baseline v2.3 §6 (tâche 4.7) : le jeu de référence composé (avis OSV réels, SBOM de test) ne suffit pas ; la précision et le rappel se mesurent sur les inventaires des projets pilotes, avec la tâche 7.1. La mesure du jeu composé reste une preuve partielle.

## Écarts constatés

- Le code de `argos-server` implémente les règles de cette fiche (`io.argos.impact`). La consultation des impacts s'exécute sous le rôle applicatif `argos_app` avec le compte de l'appelant : la RLS de `project_impact` (fonction `argos_espace_lisible`, migration V2) masque les impacts des espaces dont il n'est pas membre, même si le filtre explicite de la couche API était erroné (`chain/CorrelationTest#rlsAppliqueeSurLeCheminApplicatif`). La corrélation écrit sous le rôle de connexion d'Argos, qui n'est ni propriétaire des tables ni superutilisateur : il hérite des droits d'`argos_technique`, dont les politiques `<table>_technique` ne s'appliquent que hors de tout contexte utilisateur (migration V22, SEC-0055) ; le propriétaire de la base applique les migrations.
- Les refus sont journalisés dans le journal unique des refus d'accès (`refus_acces`, module `audit`) : compte, méthode et chemin, motif `NON_MEMBRE` (réponse 404) ou `ROLE_INSUFFISANT` (réponse 403).
- Un avis retiré par sa source (OSV `withdrawn`) ne produit aucun impact actif ; les impacts ouverts ou confirmés qu'il portait passent `résolu` avec le motif `AVIS_RETIRE`, sans suppression (COR-11-S3 [EXIGENCE] ; P-3 : décision K4 du porteur du projet, 2026-11-19) [EXISTANT, 2026-11-19 — `chain/CorrelationTest#avisRetireSansImpactEtCor11S3ImpactResoluAvisRetire`]. Un avis qui ne déclare plus aucun paquet affecté est traité comme retiré (le normaliseur OSV vide la liste des paquets d'un avis `withdrawn`) [EXISTANT] — `impact/CorrelationDeterministe#motif` (liste de paquets vide : `AVIS_RETIRE`), `ingestion/osv/OsvNormalizer` ; COR-11-S3 exige `AVIS_MODIFIE` ou `AVIS_RETIRE` sans fixer lequel (P-16 : proposition de l'intégration, non confirmée par le porteur).
- COR-11 exige qu'un impact `résolu` de nouveau vérifié repasse `ouvert`, sans distinguer l'auteur de la résolution ; le code et la fiche (P-6, J5) gardent `résolu` un impact résolu par un utilisateur autorisé et ne rouvrent que celui résolu par le système (`impact/CorrelationDeterministe#rouvrir`, `chain/EtatTraitementImpactTest#j5ResolutionHumaineConserveeALaRecorrelation`). La spec de référence ne reprend pas P-6 : écart à arbitrer par le porteur du projet.
- Les niveaux sont calculés à la corrélation et enregistrés ; le vieillissement d'une SBOM au-delà de 30 jours ne les fait pas recalculer sans nouvelle corrélation (aucune planification, tâche 6.3).
- Jeu de référence (écart E-2 du [rapport de mesure](../architecture/quality/mesure-correlation-jeu-reference.md)) : un composant de SBOM décrit sans PURL (groupe, nom, version, CPE) est écarté de l'inventaire (INV-01) et signalé à l'import (INV-01-S3, décision D6 du porteur du projet, 2026-11-18), puis affiché dans la vue d'inventaire de l'IHM (décision E4 du 2026-11-19) ; un avis qui le concerne ne produit aucun impact, même `à vérifier`. Le faux négatif reste consigné dans le jeu de référence.
- Deux avis d'une même vulnérabilité publiés sous des identifiants différents (alias CVE commun, par exemple GHSA et PYSEC) produisent chacun leur impact sur le même composant ; aucun regroupement par alias n'a lieu à la corrélation.
- [DÉCISION — porteur du projet, 2026-11-19 ; J5, Q-COR-2] Deux axes distincts : le niveau de confiance de la corrélation (`exact`, `probable`, `à vérifier`, BE-0058) et l'état de traitement d'un impact (`ouvert`, `confirmé`, `écarté`, `résolu`) ; le glossaire les nomme « Niveau d'impact » et « État de traitement d'un impact ». L'état de traitement est porté par `project_impact.state` et son historique par `project_impact_transition` (migration V20) ; `GET /api/v1/impacts/{id}` restitue `level` et `etat` séparément, l'historique et les transitions que l'appelant peut demander ; `POST /api/v1/impacts/{id}/transitions` applique une transition (`io.argos.impact.TraitementImpacts`) [EXISTANT].
- La corrélation ne supprime aucun impact : un impact qui n'est plus vérifié est résolu par le système avec son motif (`COMPOSANT_RETIRE`, `VERSION_HORS_PLAGE`, `AVIS_MODIFIE`, `AVIS_RETIRE`). La conservation supprime, avec son historique, l'impact résolu par le système depuis plus de 365 jours (`argos.conservation.impacts-resolus`, COR-11, EXP-26) ; un impact écarté ou résolu par un utilisateur n'est jamais supprimé. La suppression d'un composant ne supprime pas ses impacts : l'impact garde l'instantané paquet, PURL et version, et sa référence au composant est en `ON DELETE SET NULL` (migration V20) [EXISTANT].
- INV-C3 (un impact sans composant est `résolu` ou `écarté`) est un invariant au repos, vérifié par le contrôle d'intégrité (`GET /api/v1/ops/impacts/integrity`, champ `withoutComponent`), et non une contrainte `CHECK` : l'import qui retire un composant est validé avant que la recorrélation du projet ne résolve l'impact (événement `InventoryReplaced` après validation), et une contrainte ferait échouer cet import. Entre les deux, l'impact reste `ouvert` sans composant [DÉCISION — porteur du projet, 2026-11-19 ; K1, P-13]. Une transition utilisateur vers `ouvert` ou `confirmé` d'un impact sans composant est refusée (409) et n'est pas proposée ([DÉCISION] K1, PI-3 ; [EXIGENCE] COR-18 — `chain/EtatTraitementImpactTest#cor18S1EtS2ImpactResoluSansComposantNonReactive`).
- La recorrélation d'un projet parcourt aussi les signaux qui portent un impact ouvert ou confirmé sur lui (D4), pour résoudre un impact dont le composant a disparu : `CorrelationEngine#signalsToRecorrelate` réunit les signaux qui affectent l'inventaire et ceux qui portent un impact actif ; le marqueur de reprise est la colonne `inventory.recorrelation_pending` (migration V19), effacée par `InventoryStore#recorrelationTerminee` en fin de recorrélation [EXISTANT].
- Un impact résolu dont le composant revient dans l'inventaire à la même version retrouve ce composant et repasse `ouvert` (`DE_NOUVEAU_VERIFIE`) ; un impact écarté le retrouve et reste écarté. Aucun doublon n'est créé (INV-C4) [EXISTANT] — `chain/CorrelationTest#composantRevenuRouvreLImpactSansDoublon`, `#cor11S4ImpactEcarteJamaisModifieParLeSysteme` ; la réouverture d'un impact résolu de nouveau vérifié est exigée par COR-11-S5 [EXIGENCE] ; P-14 : proposition de l'intégration, non confirmée par le porteur.
- Les listes d'impacts (signal, projet, espaces, veille, outils MCP) ne restituent par défaut que les impacts `ouvert` et `confirmé` : un impact sans objet est résolu, non supprimé, et n'encombre pas ces listes ; un impact écarté ou résolu reste consultable par son identifiant et par le filtre `etat` de `GET /api/v1/signals/{id}/impacts`. La recherche (`argos_selectionner_veille`, V28) rattache encore un avis à un projet par tout impact, quel que soit son état [EXISTANT] — `impact/ImpactQueries` (`forSignal`, `forProject`, `forSignals`, `pourEspaces`), `mcp/OutilsSecurite`, `V28__recherche_bornee.sql` (aucun filtre d'état) ; le défaut `ouvert` et `confirmé` des listes d'un signal et d'un projet est exigé par COR-12-S2 [EXIGENCE] ; P-15 : proposition de l'intégration, non confirmée par le porteur.

- Un signal dont la corrélation est en cours à l'arrêt d'une version qui corrèle sur le fil de la synchronisation n'est corrélé qu'à sa prochaine modification : la migration V30 n'amorce pas la file, faute de marqueur des signaux non corrélés [DÉCISION — porteur du projet, 2026-11-29, risque de déploiement accepté].

## Questions ouvertes

| ID | Question | Impact | Destinataire |
|---|---|---|---|
| Q-2 (changement) | Règles des niveaux `probable` et `à vérifier` ? | répondue le 2026-11-16 : `exact` : PURL et version dans la plage affectée, SBOM non obsolète ; `probable` : même correspondance, mais inventaire de repli ou SBOM obsolète ; `à vérifier` : correspondance sans PURL (nom ou CPE seul), version inconnue ou plage non interprétable [DÉCISION] | architecte / sécurité |
| Q-1 ([`preciser-obsolescence-et-transitions-des-impacts`](/openspec/changes/archive/2026-12-27-preciser-obsolescence-et-transitions-des-impacts/proposal.md)) | Une SBOM sans date de génération est-elle obsolète ? | répondue le 2026-12-24 : oui ; règle inscrite dans COR-06 et INV-03 [DÉCISION — porteur du projet] | porteur du projet |
| Q-2 ([`preciser-obsolescence-et-transitions-des-impacts`](/openspec/changes/archive/2026-12-27-preciser-obsolescence-et-transitions-des-impacts/proposal.md)) | Le délai de 30 jours court-il depuis la date de génération de la SBOM ou depuis son import ? | répondue le 2026-12-24 : depuis la date de génération [DÉCISION — porteur du projet] | porteur du projet |
| Q-COR-1 | Quand une analyse IA est-elle « autorisée et nécessaire » ? | répondue par le code et la configuration : analyse activée par l'exploitant et passerelle disponible, pour les espaces qui ont un impact déterministe et un projet que la corrélation en cours ne touche pas (voir DF-COR-2 ; COR-13) [EXISTANT] | architecte / sécurité |
| Q-COR-2 | Quel cycle de vie de traitement pour un impact (confirmé, résolu…) ? | levée le 2026-11-19 : état de traitement `ouvert`, `confirmé`, `écarté`, `résolu`, distinct du niveau de confiance ; transitions faites par un utilisateur autorisé (RBAC existant), sauf `résolu` qui peut aussi résulter d'un import (composant retiré ou mis à jour hors plage) [DÉCISION — porteur du projet, 2026-11-19 ; J5] ; voir DF-COR-4 et COR-09 à COR-12 du changement [`automatiser-chaine-veille`](/openspec/changes/archive/2026-11-20-automatiser-chaine-veille/design.md) | Product Owner |
| Q-COR-3 | Comment traiter une plage de versions non interprétable pour un écosystème ? | tranchée le 2026-11-18 par le porteur du projet (D5), puis révisée le 2026-11-19 (E3) : pour l'écosystème Maven, toute comparaison suit `ComparableVersion` de `maven-artifact` ; les autres écosystèmes gardent l'ordre générique et le niveau `à vérifier` (COR-01-S5) [DÉCISION] | backend |

## Traçabilité

Voir la matrice du changement : [`tasks.md`](/openspec/changes/archive/2026-11-20-formaliser-chaine-securite-poc/tasks.md#matrice-de-traçabilité). Les scénarios COR-01-S1 à COR-08-S3 sont vérifiés par `argos-server/src/test/java/io/argos/chain/MatchRulesTest.java` et `chain/CorrelationTest` (RLS vérifiée sur le chemin applicatif, sous le rôle non super-utilisateur `argos_app`). Le jeu de référence annoté (`argos-server/src/test/resources/fixtures/jeu-reference-correlation/`) et la mesure de précision et de rappel par niveau sont exécutés par `chain/JeuReferenceCorrelationTest` ([rapport de mesure](../architecture/quality/mesure-correlation-jeu-reference.md)) ; la tâche 4.7 reste ouverte tant que la mesure ne porte pas sur les inventaires des projets pilotes ou qu'une [DÉCISION] du porteur n'accepte pas un jeu composé. COR-09 à COR-12 : matrice du changement [`automatiser-chaine-veille`](/openspec/changes/archive/2026-11-20-automatiser-chaine-veille/tasks.md#matrice-de-traçabilité) ; vérifiés le 2026-11-19 sur la branche intégrée par `chain/EtatTraitementImpactTest` (jetons réels, RLS sous `argos_app`, contrat OpenAPI), `chain/CorrelationTest` (COR-11-S1 à S5) et `argos-ui/tests/traitement-impact.test.mjs`. COR-14 : matrice du changement [`debloquer-file-enrichissement`](/openspec/changes/archive/2026-12-02-debloquer-file-enrichissement/tasks.md#matrice-de-traçabilité) ; vérifiée par `chain/CorrelationDiffereeTest`. COR-14-S4 et COR-16 : matrice du changement [`garantir-correlation-signaux`](/openspec/changes/archive/2026-12-09-garantir-correlation-signaux/tasks.md#matrice-de-traçabilité) ; vérifiées par `chain/CorrelationDiffereeTest`.

| Exigence | Scénarios | Conception / diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| COR-06 | COR-06-S1 à S4 | `preciser-obsolescence-et-transitions-des-impacts` D1, DF-COR-3 | 1.1, 1.2, 1.5 | `chain/MatchRulesTest#cor06S1ProbableSurInventaireDeRepliOuSbomObsolete` (S1) ; `chain/CorrelationTest#cor06S2SbomDeTrenteJoursExactsNiveauExact`, `#cor06S3SbomDeTrenteJoursEtUneSecondeNiveauProbable`, `#cor06S4SbomSansDateDeGenerationNiveauProbable` |
| COR-07 | COR-07-S1 à S3 | `2026-11-27-accelerer-requetes-chaudes` D2 | 2.1 | `chain/CorrelationTest#cor07S1CorrelationRejoueeSansDoublon` (S1, et S2 : la recorrélation du projet laisse l'impact inchangé et sa date de mise à jour intacte ; aucune méthode ne porte S2 dans son nom), `cor07S3NouvelleVersionDeLAvis` |
| COR-08 | COR-08-S1 à S3 | DF-COR-5 | 1.3 | `chain/CorrelationTest#cor08S1EtS2ConsultationFiltreeEtRefusJournalise`, `#cor08S3ImpactInexistantSansRefusJournalise` |
| COR-11 | COR-11-S1 | `preciser-obsolescence-et-transitions-des-impacts` D3, DF-COR-4 | 1.4 | `chain/CorrelationTest#composantRevenuRouvreLImpactSansDoublon`, `chain/EtatTraitementImpactTest#cor12S1HistoriqueConsulteParUnLecteur` ; durée : `impact/ConservationImpactsResolusTest#exp26S5SeulLImpactResoluParLeSystemeEchuEstSupprime` |
| COR-12 | COR-12-S3, S4 | `preciser-obsolescence-et-transitions-des-impacts` | 2.1, 2.2 | `chain/EtatTraitementImpactTest#cor12S3EtatDeFiltreInconnu`, `#cor12S4ImpactsDuProjetDUnAutreEspace` |
| COR-13 | COR-13-S1, S2 | `2026-11-27-accelerer-requetes-chaudes` D3, DC-1 | 2.2, 2.3 | `chain/RequetesConstantesTest#cor13S1CorrelationEnNombreFixeDInstructions` ; tests de corrélation existants (`chain/CorrelationTest`, `chain/EtatTraitementImpactTest`, `chain/JeuReferenceCorrelationTest`, `chain/RecorrelationImportTest`) |
| COR-15 | COR-15-S1 à S3 | `appliquer-arbitrages-sprints-2-3` design.md D5 | 3.1 | `argos-ui/tests/vues/integrite.spec.ts` ; `e2e/tests/accessibilite-ecrans.spec.ts` (rapport pour l'administratrice de la plateforme, refus sans chiffre pour un autre compte, audit d'accessibilité) |
| COR-17 | COR-17-S1 à S5 | `preciser-obsolescence-et-transitions-des-impacts` D2, DF-COR-5 | 2.3 à 2.7 | `chain/EtatTraitementImpactTest`, méthodes `cor17S1MotifEtCommentaireDeMilleCaracteres` à `cor17S5AutreEspaceAvantLaSaisie` ; règle du module : `impact/ValidationTextesImpactTest` |
| COR-18 | COR-18-S1 à S6 | `preciser-obsolescence-et-transitions-des-impacts` D2, DF-COR-5 | 2.8 à 2.12 | `chain/EtatTraitementImpactTest`, méthodes `cor18S1EtS2ImpactResoluSansComposantNonReactive` à `cor18S6AutreEspaceAvantLaTransition` ; règle du module : `impact/EtatImpactTest` |
| COR-19 | COR-19-S1 à S3 | `preciser-obsolescence-et-transitions-des-impacts` D2, DF-COR-5 | 2.13 à 2.15 | `chain/EtatTraitementImpactTest#cor19S1DeuxConfirmationsSimultanees`, `#cor19S2DemandesSimultaneesVersDeuxEtats` (demandes retenues par un verrou de la ligne, dix passages chacune), `#cor19S3DemandeRepeteeVersLEtatCourant`, `#cor18ResolutionSansComposantPendantUneConfirmation` (impact résolu sans composant pendant la demande) |
