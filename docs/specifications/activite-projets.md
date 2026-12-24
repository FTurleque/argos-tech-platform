# Fiche capacité : `activite-projets`

| Élément | Valeur |
|---|---|
| Préfixe d'exigences | `PIN` |
| Spec de référence | [`/openspec/specs/activite-projets/spec.md`](/openspec/specs/activite-projets/spec.md) |
| Changements archivés | [`2026-11-17-mesurer-activite-projets`](/openspec/changes/archive/2026-11-17-mesurer-activite-projets/proposal.md) ; [`2026-11-26-alimenter-inventaire-et-completer-ihm`](/openspec/changes/archive/2026-11-26-alimenter-inventaire-et-completer-ihm/proposal.md) (PIN-06) |
| Changement en cours | [`inscrire-cadence-et-refus-de-l-activite-des-projets`](/openspec/changes/inscrire-cadence-et-refus-de-l-activite-des-projets/proposal.md) (PIN-01, PIN-04 et PIN-06 modifiées, PIN-08 et PIN-09) |
| Statut de la capacité | livrée ; section « Activité » de la vue d'inventaire d'`argos-ui` ; aucun adaptateur de la synthèse vers la passerelle IA |
| Composants (arc42 §5) | `project-intel`, `scm-connector`, `ai-gateway`, `API & Security`, IHM `argos-ui` |
| Autres changements archivés | [`2026-12-07-restreindre-rattachement-depots`](/openspec/changes/archive/2026-12-07-restreindre-rattachement-depots/proposal.md) (PIN-07, archivé) |

## Objectif

[EXISTANT — `mesurer-activite-projets`] Voir où en sont les projets à partir de faits vérifiables, sans pourcentage inventé et sans surveiller personne.

## Acteurs

| Acteur | Interaction | Statut |
|---|---|---|
| Utilisateur | consulte l'activité et la synthèse des projets de ses espaces par l'API REST (`GET /api/v1/projects/{id}/activite`, `/activite/synthese`) et dans la section « Activité » de la vue d'inventaire d'`argos-ui` (`ActiviteProjet.vue`) | [EXISTANT] — `projectintel/ActiviteProjetsTest`, `projectintel/ParcoursActiviteTest`, `argos-ui/tests/vues/inventaire.spec.ts` |
| Contributeur ou administrateur de l'espace du projet | lance la collecte immédiate de l'activité (`POST /api/v1/projects/{id}/activite/collecte`, bouton « Collecter maintenant ») | [EXIGENCE] — PIN-06 |
| GitHub / GitLab | fournissent tickets, demandes de fusion, jalons, pipelines et versions par leurs API REST, lues en lecture seule | [EXISTANT] — `RepositoryActivity` (`io.argos.scm`), forges simulées par un serveur HTTP local dans les tests |
| Passerelle IA | produirait la synthèse à partir des indicateurs affichés, par un adaptateur de `SyntheseIa` situé dans `project-intel` | [PROPOSITION] (aucun adaptateur de `SyntheseIa` livré dans `io.argos.projectintel`, aucun changement OpenSpec actif) ; capacité [`passerelle-ia`](passerelle-ia.md) |

## Périmètre et exclusions

Inclus :

- Compteurs par projet et par période : tickets ouverts et fermés, demandes de fusion ouvertes et fusionnées, pipelines réussis, échoués et autres, versions publiées.
- Jalons ouverts, ou fermés pendant la fenêtre de collecte, avec leur avancement « fermés sur total ».
- Synthèse marquée « produite par l'IA », fondée sur les seuls indicateurs affichés.
- GitHub et GitLab dès la première version (décision du 2026-11-16, Q-1).
- Collecte immédiate d'un projet à la demande, par l'API et l'IHM (PIN-06).
- Section « Activité » de la vue d'inventaire, web et desktop : compteurs sur 30 jours, jalons avec leur dénominateur, fraîcheur, collecte immédiate et synthèse marquée « produite par l'IA ».

Exclus :

- Toute mesure de productivité individuelle, tout classement de personnes.
- Les outils autres que GitHub et GitLab.
- Le choix de la période dans l'IHM : la section « Activité » affiche les 30 derniers jours ; l'API accepte de 1 à 397 jours.
- Les webhooks : la collecte est planifiée (*polling*) [EXISTANT — `CollecteActivite`, `argos.activite.cadence`].

## Préconditions et déclencheurs

Projet relié à un dépôt GitHub (`owner/repo`) ou GitLab (chemin ou identifiant). Jeton facultatif par forge (`ARGOS_GITHUB_TOKEN`, `ARGOS_GITLAB_TOKEN`), en lecture seule : GitLab `read_api`, GitHub jeton à granularité fine en lecture seule : le jeton en lecture seule est [EXIGENCE] — PIN-05 ; les niveaux de jeton nommés sont une consigne d'exploitation [EXISTANT — `application.properties`, `docs/user/deploiement/synology-et-pc.md`]. La collecte est déclenchée par le planificateur (`argos.activite.cadence`, 1 h) pour chaque projet dont la collecte est échue (une fois par 24 h, `argos.activite.frequence`) [EXISTANT — `CollecteActivite`, `application.properties`]. Un contributeur ou un administrateur de l'espace du projet déclenche aussi la collecte immédiate d'un projet, quelle que soit son échéance (PIN-06 du changement [`alimenter-inventaire-et-completer-ihm`](/openspec/changes/archive/2026-11-26-alimenter-inventaire-et-completer-ihm/proposal.md), [EXIGENCE]).

## Entrées, sorties et validations

| Entrée / sortie | Contenu | Validation ou contrainte | Statut |
|---|---|---|---|
| Activité du dépôt | dates de création, de fermeture, de fusion et de publication ; issue des pipelines ; jalons (titre, état, échéance, tickets fermés et total) | lue dans des structures sans champ d'identité ; titres de jalons nettoyés des caractères de contrôle et tronqués à 200 caractères ; réponses de 5 Mio au plus, 10 pages de 100 éléments par liste et 50 jalons au plus (collecte marquée incomplète au-delà) | [EXISTANT] — `projectintel/AgregationEtIdentiteTest`, `scm/RepositoryActivityTest#contratGitlab` |
| Compteurs | somme des compteurs quotidiens sur la période demandée | `jours` de 1 à 397, 30 par défaut ; sinon 400 `PERIODE_INVALIDE` | [EXISTANT] — `projectintel/ActiviteProjetsTest#pin01S1ProjetReliéGithubIndicateursSur30Jours` |
| Avancement d'un jalon | « 27 sur 30 (90 %) » | dénominateur strictement positif [EXIGENCE] — PIN-02 ; pourcentage arrondi à l'entier inférieur [DÉCISION] — D3 de `mesurer-activite-projets` ; [EXISTANT] — `Avancement#calculer` ; la spec de référence ne fixe pas l'arrondi (voir Écarts constatés) | [EXISTANT] — `projectintel/AvancementTest` |
| Fraîcheur | état de la collecte, date de dernière mise à jour, prochaine collecte, complétude, premier jour couvert, motif | motif sans jeton | [EXISTANT] — `projectintel/ActiviteProjetsTest#pin05S1QuotaEpuiseCollecteReporteeEtAgeAffiche` |
| Collecte immédiate | issue : `A_JOUR`, `REPORTEE_QUOTA`, `ECHEC`, `SANS_DEPOT` ou `NON_ADMIS` (PIN-07) | `POST /api/v1/projects/{id}/activite/collecte`, réponse 200 `{issue}` ; indicateurs existants conservés sauf `A_JOUR` | [EXIGENCE] — PIN-06, PIN-07 ; `projectintel/CollecteImmediateTest`, `chain/ProprietairesAdmisTest#pin07S1CollecteImmediateDUnDepotNonAdmis` |
| Synthèse | état, texte, mention « produite par l'IA », période, indicateurs dont elle découle | texte brut de 2 000 caractères au plus ; refusée si elle cite un chiffre absent des indicateurs affichés (heuristique, voir Écarts) | [EXISTANT] — `projectintel/ActiviteProjetsTest#pin04S1SyntheseMarqueeEtFondeeSurLesIndicateurs` |

## Règles métier

| Règle | Exigence(s) | Source | Statut |
|---|---|---|---|
| Indicateurs factuels par projet, avec leur période | PIN-01 | baseline v2.3 §2.4 | [EXISTANT] — `projectintel/ActiviteProjetsTest`, `projectintel/ParcoursActiviteTest` |
| Pourcentage seulement avec un dénominateur explicite ; aucun indicateur calculé par l'IA | PIN-02 | risque R-02 | [EXISTANT] — `projectintel/AvancementTest`, `projectintel/AgregationEtIdentiteTest#syntheseRefuseUnChiffreAbsentDesIndicateurs` |
| Aucune mesure individuelle : agrégation par jour avant stockage, aucune colonne ni aucun champ d'identité | PIN-03 | risque R-09 ; décision D1 | [EXISTANT] — `projectintel/ActiviteProjetsTest#pin03S1AucunIndicateurParPersonne`, `projectintel/AgregationEtIdentiteTest#pin03S1AucuneIdentiteDansLesStructuresDeLActivite` |
| Synthèse marquée « produite par l'IA », renvoyant aux indicateurs | PIN-04 | IAG-05 | [EXIGENCE] — PIN-04 ; `projectintel/ActiviteProjetsTest#pin04S1SyntheseMarqueeEtFondeeSurLesIndicateurs` la prouve avec un double de `SyntheseIa` (`SimulatedSyntheseIa`) ; aucun adaptateur réel n'est livré (voir Écarts constatés) |
| Une forge dotée d'un jeton du serveur n'est pas interrogée pour l'activité d'un dépôt dont le propriétaire n'est pas admis par l'exploitant : collecte immédiate d'issue `NON_ADMIS`, collecte planifiée sans requête pour ce dépôt, refus journalisé sans jeton, ni échec ni report enregistré, indicateurs existants conservés | PIN-07 | AUD-SEC-34 ; INV-15 ; décisions Q-1 à Q-3 du porteur du projet, 2026-11-29 | [EXIGENCE — PIN-07 ; [`restreindre-rattachement-depots`](/openspec/changes/archive/2026-12-07-restreindre-rattachement-depots/proposal.md)] |
| Lecture seule (`GET` uniquement, aucune redirection suivie) ; quota épuisé : collecte reportée après la réinitialisation annoncée, âge des données affiché | PIN-05 | risque R-14 | [EXISTANT] — `projectintel/ActiviteProjetsTest#pin05S1QuotaEpuiseCollecteReporteeEtAgeAffiche`, `scm/RepositoryActivityTest#contratGithubLectureSeuleSansRedirectionNiJeton` |
| Collecte immédiate de l'activité d'un projet par un contributeur ou un administrateur de son espace, par l'API et l'IHM, avec les règles de lecture seule et de quotas de la collecte planifiée ; lecteur : 403, non-membre : 404, refus journalisés  | PIN-06 | AUD-QUA-17 ; PIN-05 | [EXIGENCE] — [`alimenter-inventaire-et-completer-ihm`](/openspec/changes/archive/2026-11-26-alimenter-inventaire-et-completer-ihm/proposal.md) ; `projectintel/CollecteImmediateTest` |
| Historique conservé 13 mois puis supprimé chaque jour | — | décision du 2026-11-16 (Q-2) | [EXISTANT] — `projectintel/ActiviteProjetsTest#purgeDeLHistoriqueAuDelaDeTreizeMois` |

Un quota épuisé est reconnu à une réponse 429, ou 403 avec `x-ratelimit-remaining: 0`, avec `Retry-After` ou dont le corps mentionne une limite de débit (`argos-server/src/main/java/io/argos/scm/ForgeHttp.java`, `scm/QuotasEtFormatsForgeTest`) ; la reprise vient de `Retry-After`, de `x-ratelimit-reset` (GitHub) ou de `RateLimit-Reset` (GitLab), bornée à 24 heures, 1 heure par défaut. Les projets suivants de la même forge sont reportés à la même date sans appel [EXISTANT — `CollecteActivite#collecterEchu`, `projectintel/ActiviteProjetsTest#pin05S1QuotaEpuiseCollecteReporteeEtAgeAffiche`].

## Droits d'accès et restrictions

Activité et synthèse visibles des seuls membres de l'espace du projet, quel que soit leur rôle ; la collecte immédiate est réservée aux contributeurs et administrateurs de cet espace (`Access.contributor`), un lecteur recevant 403, refus journalisé (PIN-06). Un non-membre reçoit 404 sans révéler l'existence du projet et le refus est journalisé (`refus_acces`). Sous `argos_app`, la RLS des tables `activite_*` ne laisse lire que les projets des espaces du compte courant (SEC-0055) [EXISTANT — `projectintel/ActiviteProjetsTest#cloisonnementSousArgosAppEtRefusJournalise`]. Les demandes de synthèse sont limitées à 10 par minute et par compte [EXISTANT — `LimiteurDebit`, `argos.activite.synthese.debit.requetes-par-minute` de `application.properties`] ; aucun test ne couvre cette limite (voir Écarts constatés).

## Effets de bord observables

Compteurs quotidiens, jalons et état de collecte enregistrés (`activite_compteur`, `activite_jalon`, `activite_collecte`) ; aucune écriture dans les dépôts. Une collecte rejouée sur la même fenêtre produit le même résultat.

## Qualités mesurables

[QUESTION] Aucune cible chiffrée dans les sources ; la cible de consultation de arc42 §10 (Q-05) s'applique quand elle est pertinente.

## Diagrammes

### DF-PIN-1 — Affichage d'un avancement

- **Question** : quand un pourcentage d'avancement s'affiche-t-il ?
- **Type** : organigramme
- **Portée** : comportement implémenté (`Avancement`, `ActiviteResource`)
- **Exigences** : PIN-02, PIN-03

```mermaid
flowchart TD
    A["Indicateur demandé"] --> B{"Concerne une personne ?"}
    B -- "oui" --> X["Non disponible"]
    B -- "non" --> C{"Dénominateur explicite ?<br/>(ex. tickets du jalon)"}
    C -- "non" --> D["Compteurs seulement"]
    C -- "oui" --> E["« 27 sur 30 (90 %) »"]
```

Un pourcentage n'apparaît qu'avec son dénominateur, et jamais pour une personne : l'API n'a ni paramètre ni opération par personne.

### DF-PIN-2 — Collecte immédiate de l'activité d'un projet

- **Question** : dans quel ordre une collecte immédiate contrôle-t-elle l'appelant, le débit, le dépôt et son propriétaire, et que reste-t-il enregistré à chaque issue ?
- **Type** : UML séquence
- **Portée** : [EXISTANT] — `ActiviteResource` (`collecter`), `Access` (`contributor`), `CollecteActivite` (`collecterProjet`, `collecterDepot`), `RepositoryActivity` (`lire`), `ProprietairesAdmis` (`verifier`), `ActiviteStore` (`enregistrer`, `reporter`) ; `projectintel/CollecteImmediateTest`, `chain/ProprietairesAdmisTest`. La collecte planifiée et la consultation sont dessinées en arc42 §6.2 (D-07)
- **Exigences** : PIN-05, PIN-06, PIN-07

```mermaid
%%{init: {"sequence": {"wrap": true, "width": 120, "actorMargin": 24}}}%%
sequenceDiagram
    actor Membre as Membre de l'espace
    participant Api as ActiviteResource
    participant Acces as Access
    participant Collecte as CollecteActivite
    participant Forges as RepositoryActivity
    participant Forge as GitHub ou GitLab
    participant Stock as ActiviteStore

    Membre->>Api: POST /api/v1/projects/{id}/activite/collecte
    Api->>Acces: contributor(espace du projet)
    alt projet inconnu ou appelant non membre
        Api-->>Membre: 404
    else lecteur de l'espace
        Api-->>Membre: 403, refus journalisé
    else plus de 6 collectes du compte dans la minute
        Api-->>Membre: 429 LIMITE_DEBIT, Retry-After 60
    else contributeur ou administrateur
        Api->>Collecte: collecterProjet(projet, maintenant)
        alt projet sans dépôt
            Collecte-->>Api: SANS_DEPOT
        else projet relié à un dépôt
            Collecte->>Forges: lire(dépôt, début de la fenêtre)
            alt propriétaire non admis
                Forges-->>Collecte: ProprietaireNonAdmis, aucune requête
                Collecte-->>Api: NON_ADMIS
            else quota épuisé
                Forges->>Forge: GET en lecture seule
                Forge-->>Forges: 429, ou 403 de limite de débit
                Collecte->>Stock: reporter(REPORTEE_QUOTA, reprise annoncée)
                Collecte-->>Api: REPORTEE_QUOTA
            else autre erreur de la forge
                Collecte->>Stock: reporter(ECHEC, une heure plus tard)
                Collecte-->>Api: ECHEC
            else activité lue
                Forge-->>Forges: tickets, fusions, jalons, pipelines, versions
                Collecte->>Stock: enregistrer(compteurs de la fenêtre, jalons, A_JOUR)
                Collecte-->>Api: A_JOUR
            end
        end
        Api-->>Membre: 200 avec l'issue
    end
```

Le contrôle du rôle précède la limite de débit : un lecteur ou un non-membre ne consomme pas le compteur du compte. Les quatre issues autres que `A_JOUR` laissent les compteurs et les jalons enregistrés tels quels (PIN-06-S2, PIN-07-S1) ; l'âge des données reste lisible par `GET /api/v1/projects/{id}/activite` (PIN-05-S1).

| Issue | Requête vers la forge | Écriture | Preuve |
|---|---|---|---|
| `SANS_DEPOT` | aucune | aucune | `CollecteImmediateTest#pin06S2ProjetSansDepot` |
| `NON_ADMIS` | aucune | aucune, refus au journal applicatif sans jeton | `chain/ProprietairesAdmisTest#pin07S1CollecteImmediateDUnDepotNonAdmis` |
| `REPORTEE_QUOTA` | oui | état, motif et prochaine collecte de `activite_collecte` | aucun test de la collecte immédiate (voir « Écarts constatés ») |
| `ECHEC` | oui | état, motif et prochaine collecte (`argos.activite.delai-apres-echec`, 1 h) | aucun test de la collecte immédiate |
| `A_JOUR` | oui | compteurs de la fenêtre remplacés, jalons remplacés, prochaine collecte dans 24 h | `CollecteImmediateTest#pin06S1CollecteDUnProjetDoteDUnDepot` |

Un projet inconnu reçoit 404 sans ligne au journal des refus ; un non-membre reçoit la même réponse et son refus est journalisé (`CollecteImmediateTest#pin06S3LecteurOuNonMembre`). La limite de 6 collectes par minute et par compte (`argos.forges.debit.requetes-par-minute`) n'est portée par aucune exigence (voir « Écarts constatés »).

### DF-PIN-3 — État de la collecte d'un projet

- **Question** : quels états la collecte d'un projet traverse-t-elle, et quelles issues ne le changent pas ?
- **Type** : UML états (stateDiagram-v2)
- **Portée** : [EXISTANT] — `activite_collecte.etat` (migration `V14__activite_projets.sql`), `ActiviteStore` (`enregistrer`, `reporter`), `ActiviteQueries` (`fraicheur` : `JAMAIS_COLLECTE` sans ligne), `CollecteActivite` (`collecterDepot`, `collecterEchu`) ; `projectintel/ActiviteProjetsTest#pin05S1QuotaEpuiseCollecteReporteeEtAgeAffiche`
- **Exigences** : PIN-05, PIN-06, PIN-07

```mermaid
stateDiagram-v2
    state "JAMAIS_COLLECTE" as Jamais
    state "A_JOUR" as AJour
    state "REPORTEE_QUOTA" as Quota
    state "ECHEC" as Echec

    [*] --> Jamais: projet créé
    Jamais --> AJour: activité lue
    Jamais --> Quota: quota épuisé
    Jamais --> Echec: erreur de forge
    AJour --> AJour: activité lue
    AJour --> Quota: quota épuisé
    AJour --> Echec: erreur de forge
    Quota --> AJour: activité lue
    Quota --> Echec: erreur de forge
    Echec --> AJour: activité lue
    Echec --> Quota: quota épuisé
```

`JAMAIS_COLLECTE` est l'absence de ligne dans `activite_collecte` : la base ne connaît que les trois autres états (contrainte de la migration V14). La collecte planifiée et la collecte immédiate produisent les mêmes transitions. Trois situations laissent l'état, le motif et la prochaine collecte inchangés : un dépôt au propriétaire non admis (`NON_ADMIS`, PIN-07), un projet sans dépôt (`SANS_DEPOT`) et, dans la collecte planifiée, une panne d'accès aux données ou une erreur imprévue, comptée comme échec du passage sans écriture.

| État atteint | Dernière mise à jour | Prochaine collecte | Motif |
|---|---|---|---|
| `A_JOUR` | instant de la collecte | 24 h plus tard (`argos.activite.frequence`) | effacé |
| `REPORTEE_QUOTA` | inchangée, nulle si aucune collecte n'a réussi | réinitialisation annoncée par la forge, bornée à 24 h | message de quota, sans jeton |
| `ECHEC` | inchangée | 1 h plus tard (`argos.activite.delai-apres-echec`) | message de l'erreur de forge, 500 caractères au plus |

Dans un passage planifié, un quota épuisé sur une forge reporte aussi les projets suivants de cette forge, sans requête (PIN-05-S1).

### DF-PIN-4 — Ce que restitue l'activité d'un projet

- **Question** : de quoi une activité restituée est-elle composée, et où un pourcentage peut-il apparaître ?
- **Type** : UML classes
- **Portée** : [EXISTANT] — records `VueActivite` (`Periode`, `Compteurs`, `Jalon`, `Fraicheur`), `Avancement` (`calculer`), `SyntheseActivite.Synthese` ; `projectintel/AvancementTest`, `projectintel/AgregationEtIdentiteTest#pin03S1AucuneIdentiteDansLesStructuresDeLActivite`
- **Exigences** : PIN-01, PIN-02, PIN-03, PIN-04, PIN-05

```mermaid
classDiagram
    class VueActivite {
        projectId
    }
    class Periode {
        debut
        fin
        jours : 1 à 397
    }
    class Compteurs {
        tickets ouverts, fermés
        fusions ouvertes, fusionnées
        pipelines réussis, échoués, autres
        versions publiées
    }
    class Jalon {
        titre : texte externe
        etat : OUVERT ou FERME
        echeance
        ticketsFermes
        ticketsTotal
    }
    class Avancement {
        fermes
        total : strictement positif
        pourcentage : entier inférieur
        libelle
    }
    class Fraicheur {
        etat
        derniereMiseAJour
        prochaineCollecte
        complet
        motif
    }
    class Synthese {
        etat
        texte
        mention : produite par l'IA
        indicateurs
    }

    VueActivite "1" *-- "1" Periode
    VueActivite "1" *-- "1" Compteurs
    VueActivite "1" *-- "0..*" Jalon
    VueActivite "1" *-- "1" Fraicheur
    Jalon "1" *-- "0..1" Avancement : seulement avec un dénominateur
    Synthese "0..1" ..> "1" VueActivite : découle de
```

Aucune classe ne porte de champ d'identité : l'activité est agrégée par jour et par type avant d'être enregistrée (PIN-03). Le seul pourcentage du modèle est celui d'`Avancement`, absent quand le jalon n'a aucun ticket ou que ses chiffres sont incohérents (PIN-02-S2). Les états de `Fraicheur` sont ceux de DF-PIN-3.

| Élément | Invariant | Preuve |
|---|---|---|
| `Periode.jours` | de 1 à 397, 30 par défaut, sinon 400 `PERIODE_INVALIDE` | `ActiviteQueries` (`JOURS_MAX`) |
| `Avancement` | `0 ≤ fermes ≤ total` et `total > 0` ; pourcentage arrondi à l'entier inférieur | `Avancement` (`calculer`), `projectintel/AvancementTest` |
| `Synthese.etat` | `DISPONIBLE`, `INDISPONIBLE`, `PLAFOND_ATTEINT`, `REFUSEE` ou `SANS_DONNEES` ; le texte n'existe qu'à l'état `DISPONIBLE` | `SyntheseActivite` (`produire`) |
| `Synthese` | refusée si elle cite un nombre absent des compteurs, des jalons ou de la période | `SyntheseActivite` (`fondeeSurLesIndicateurs`) |

## Critères d'acceptation

Scénarios PIN-01-S1 à PIN-05-S1 du changement `mesurer-activite-projets` ; parcours de bout en bout `projectintel/ParcoursActiviteTest`. Scénarios PIN-06-S1 à PIN-06-S3 du changement [`alimenter-inventaire-et-completer-ihm`](/openspec/changes/archive/2026-11-26-alimenter-inventaire-et-completer-ihm/specs/activite-projets/spec.md) [EXIGENCE]. Scénarios PIN-07-S1 et PIN-07-S2 de [`restreindre-rattachement-depots`](/openspec/changes/archive/2026-12-07-restreindre-rattachement-depots/specs/activite-projets/spec.md) [EXIGENCE].

## Interprétations introduites par un changement

- Aucune donnée d'identité conservée, même temporairement (décision D1) : les réponses des forges sont lues dans des structures qui ne déclarent aucun champ d'identité [EXISTANT — `Agregation`, `projectintel/AgregationEtIdentiteTest#pin03S1AucuneIdentiteDansLesStructuresDeLActivite`] ; PIN-03 [EXIGENCE] interdit l'indicateur par personne mais ne dit rien des données temporaires : à faire valider [QUESTION].
- Les compteurs « ouverts » et « fermés » comptent les tickets créés et fermés pendant la période, non les tickets ouverts à une date [EXISTANT — `Agregation#compter`, types `TICKET_OUVERT` et `TICKET_FERME` datés par `creeLe` et `fermeLe`].
- Un jalon GitHub compte les tickets et les pull requests qui lui sont rattachés, comme l'API GitHub ; un jalon GitLab compte les tickets de même titre (`issues_statistics`) [EXISTANT — `scm/RepositoryActivity`, `GhMilestone` (`open_issues`, `closed_issues`) et `/issues_statistics?milestone=`].

## Écarts constatés

- PIN-04 : la synthèse n'est produite que si une implémentation de `SyntheseIa` existe ; aucun adaptateur vers la passerelle [`passerelle-ia`](passerelle-ia.md) n'est livré. Sans lui, l'état vaut `INDISPONIBLE` et les indicateurs restent affichés. L'adaptateur prévu se situe dans `project-intel` et appelle le seul contrat de la passerelle, comme `alerting.ResumeIaPasserelle` (décision D4) ; la passerelle sert un modèle local Ollama (MIT), sans API payante (décision Q-1 de `encadrer-appels-ia`) ; `project-intel` n'appelle aucun fournisseur directement.
- PIN-02 : la spec de référence ne fixe pas l'arrondi du pourcentage ; l'arrondi à l'entier inférieur est la décision D3 de `mesurer-activite-projets`, appliquée par `Avancement#calculer` et vérifiée par `projectintel/AvancementTest`. Écart consigné, sans modification de l'exigence.
- Le refus d'une synthèse porte sur les chiffres absents des indicateurs : c'est une heuristique. Un nombre écrit en lettres passe ; les chiffres des titres de jalons, texte externe, et les composantes des dates sont admis.
- La collecte immédiate est limitée à 6 par minute et par compte (`argos.forges.debit.requetes-par-minute`, compteur propre à cette opération, 429 `LIMITE_DEBIT` au-delà) [EXISTANT] — `api/ActiviteResource.java`, `application.properties` ; ni PIN-06 ni la spec de référence ne fixent cette limite : écart consigné. Les limites de débit des synthèses (10 demandes par minute et par compte) et de la collecte immédiate ne sont couvertes par aucun test : le profil de test les relève à 100 000 (`argos.activite.synthese.debit.requetes-par-minute`, `argos.forges.debit.requetes-par-minute`).
- PIN-06-S2 n'est vérifié que pour un projet sans dépôt (`SANS_DEPOT`) ; l'issue `REPORTEE_QUOTA` de la collecte immédiate repose sur le traitement de la collecte planifiée, vérifié par `projectintel/ActiviteProjetsTest#pin05S1QuotaEpuiseCollecteReporteeEtAgeAffiche`.
- Le rôle minimal de la collecte immédiate (contributeur) est la valeur proposée par la question Q-1 du changement `alimenter-inventaire-et-completer-ihm`, appliquée sans réponse du porteur du projet.
- La synthèse s'exécute sur un exécuteur commun à l'instance (1 fil, 2 au plus, file de 8) : avec un modèle local lent, la plupart des demandes simultanées valent `INDISPONIBLE`.

## Questions ouvertes

| ID | Question | Impact | Destinataire |
|---|---|---|---|
| Q-1 | Faut-il prendre en charge GitHub et GitLab dès la première version ? | répondue le 2026-11-16 : oui : GitHub et GitLab dès la première version, par les adapters `scm` existants [DÉCISION] | porteur du projet |
| Q-2 | Combien de temps conserver l'historique des indicateurs ? | répondue le 2026-11-16 : 13 mois, puis suppression [DÉCISION] | porteur du projet / DPO |

## Traçabilité

| Exigence | Scénarios | Conception / diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| PIN-01 | PIN-01-S1 | Composants, D1 | 1.2 | `projectintel/ActiviteProjetsTest#pin01S1ProjetReliéGithubIndicateursSur30Jours`, `scm/RepositoryActivityTest#contratGitlab`, `projectintel/ParcoursActiviteTest` |
| PIN-02 | PIN-02-S1, PIN-02-S2 | Composants, D3, DF-PIN-1 | 2.1 | `projectintel/AvancementTest`, `projectintel/ActiviteProjetsTest#pin02S1EtS2AvancementAvecDenominateurSeulement` |
| PIN-03 | PIN-03-S1 | Persistance, D1 | 1.2 | `projectintel/ActiviteProjetsTest#pin03S1AucunIndicateurParPersonne`, `projectintel/AgregationEtIdentiteTest#pin03S1AucuneIdentiteDansLesStructuresDeLActivite` |
| PIN-04 | PIN-04-S1 | Composants, D4 | 2.2 | `projectintel/ActiviteProjetsTest#pin04S1SyntheseMarqueeEtFondeeSurLesIndicateurs` (synthèse simulée) |
| PIN-05 | PIN-05-S1 | Gestion des erreurs, D2 | 1.1 | `projectintel/ActiviteProjetsTest#pin05S1QuotaEpuiseCollecteReporteeEtAgeAffiche`, `scm/RepositoryActivityTest#contratGithubLectureSeuleSansRedirectionNiJeton` |
| PIN-06 | PIN-06-S1 à PIN-06-S3 | `alimenter-inventaire-et-completer-ihm` design.md D3 | 2.2 | `projectintel/CollecteImmediateTest` (`pin06S1CollecteDUnProjetDoteDUnDepot`, `pin06S2ProjetSansDepot`, `pin06S3LecteurOuNonMembre`), `argos-ui/tests/vues/inventaire.spec.ts` |
| PIN-07 | PIN-07-S1, PIN-07-S2 | `restreindre-rattachement-depots` design.md D2, DC-1 | 2.1, 2.4, 2.6 | `chain/ProprietairesAdmisTest` (`pin07S1CollecteImmediateDUnDepotNonAdmis`, `pin07S2CollectePlanifiee`), `scm/ProprietairesAdmisTest`, `argos-ui/tests/alimentation.test.mjs` |
