# Conception : isoler les erreurs imprévues des tâches planifiées, les journaliser une fois et garder leur cause

<!-- Statuts : [EXIGENCE] [EXISTANT] [DÉCISION] [PROPOSITION] [QUESTION] (légende : /docs/specifications/README.md#statuts-des-informations). -->

**Niveau de conception** : allégée — application d'un motif existant (`ErreursImprevues`, bilan relancé) à six boucles, réglage de l'intercepteur des tâches et deux constructeurs ; aucune donnée ni contrat modifié.

## Contexte technique

- [EXISTANT] Motif des frontières conformes : capture de la panne par unité, puis `catch (RuntimeException imprevue)` → `LOG.errorf(imprevue, …)`, comptage, `imprevues.retenir(imprevue)` ; la méthode testable rend un bilan, le point d'entrée `@Scheduled` appelle `relancerErreurImprevue()` (ex. `inventory/ImportPlanifie.java:85-96`, `vulnintel/TraitementEnrichissements.java:83,114-130`).
- [EXISTANT] Les six boucles ne capturent que la panne (preuves : proposal.md). Après `traduire-erreurs-jdbc-domaine`, cette capture porte sur `ErreurBase` (prérequis).
- [EXISTANT] `IntercepteurTaches` (`observabilite/IntercepteurTaches.java:46-48`) journalise toute `RuntimeException` avec sa pile avant de la relancer, puis enregistre l'issue pour le contrôle `tache-<identité>`.
- [EXISTANT] `CollecteWeb.echecInterne` (`:194-198`) marque une source `EN_ERREUR` avec un motif générique et la reporte par `StockActualites.echec` (attente = fréquence × 2^min(échecs−1, 3), `StockActualites.java:226-234`).
- [EXISTANT] `ScmException(String, Throwable)` existe (`scm/ScmException.java:6`) ; `SourceIndisponible(String, Throwable)` existe (`releaseradar/ClientEndoflife.java:59`).

## Exigences couvertes

| Exigence | Section(s) de conception | Diagramme(s) |
|---|---|---|
| EXP-24 | Traitements et interactions ; D1 | DC-1 |
| EXP-25 | Observabilité ; D2 | DC-1 |
| EXP-13-S3 (mise en conformité, AUD-QUA-29) | Gestion des erreurs et reprise | — |

## Objectifs et non-objectifs

**Objectifs :** chaque boucle planifiée suit la règle 2 d'arc42 §8.5 et a son test (règle 6) ; une pile par erreur ; aucune cause perdue.

**Non-objectifs :** changer les délais de report des sources ; aligner des frontières non planifiées (observateurs, déjà conformes à la règle 3).

## Composants impactés, responsabilités et frontières

| Composant | Responsabilité dans ce changement | Ne doit pas | Statut |
|---|---|---|---|
| alerting (`RappelsReglementaires`, `RappelsOpportunites`, `ResumesPeriodiques`) | Isoler l'échéance, le suiveur, la boîte (compte, canal) ; rendre un bilan relancé | absorber une erreur imprévue | modifié |
| signal (`signal.web.CollecteWeb`, `signal.opportunite.CollecteOpportunites`) | Isoler la source ; la marquer `EN_ERREUR` (motif générique) avant de retenir l'erreur ; reporter la source web (`stock.echec`) ; la source du profil artiste, sans échéance propre, est reprise à la collecte quotidienne suivante | laisser une source web fautive échue ; exposer un message interne | modifié |
| reg-intel (`CollecteReglementaire`) | Isoler le jour collecté et l'étape de préparation des fiches | absorber une erreur imprévue de préparation | modifié |
| module technique `observabilite` (`IntercepteurTaches`, `ErreursImprevues`) | Journaliser l'échec de l'exécution sans répéter une pile déjà journalisée | perdre la pile d'une erreur non journalisée | modifié |
| scm-connector (`RepositoryActivity`), release-radar (`ClientEndoflife`) | Garder l'`IOException` en cause | — | modifié |

## Modèle de domaine et invariants

- INV-1 : toute erreur imprévue retenue par `ErreursImprevues` a été journalisée avec sa pile par la frontière (précondition existante de `retenir`).
- INV-2 : une erreur relancée par `ErreursImprevues.relancer` est reconnaissable comme déjà journalisée (D2).
- INV-3 : une source de veille web en erreur imprévue a `prochaine_collecte_le` postérieure au passage.
- INV-4 : une source du profil artiste en erreur imprévue a l'état `EN_ERREUR` et `derniere_erreur` = « ERREUR_INTERNE : la collecte a été interrompue. » [DÉCISION — porteur du projet, 2026-11-29, Q-1].

## Traitements et interactions

### DC-1 — Passage d'une boucle planifiée alignée (UML séquence, cible ; EXP-24, EXP-25)

Question : que devient une unité en erreur imprévue, et qui journalise quoi ?

```mermaid
sequenceDiagram
    participant P as Planificateur Quarkus
    participant I as IntercepteurTaches
    participant B as Boucle planifiée
    participant U as Unité (source, destinataire)
    participant E as ErreursImprevues
    P->>I: exécution de la tâche
    I->>B: point d'entrée planifié
    loop chaque unité
        B->>U: traiter
        alt panne d'accès aux données
            U-->>B: ErreurBase
            B->>B: journaliser avec la pile, compter en échec
        else erreur imprévue
            U-->>B: RuntimeException
            B->>B: journaliser avec la pile, compter, marquer et reporter la source
            B->>E: retenir
        end
    end
    B->>E: relancer la première erreur retenue
    E-->>I: erreur marquée déjà journalisée
    I->>I: journaliser l'échec, tâche et type, sans pile
    I-->>P: erreur relancée, contrôle tache en échec
```

Explication : la frontière journalise l'erreur avec sa pile (EXP-13-S3) et traite les unités suivantes (EXP-24) ; l'intercepteur ne journalise que l'échec de l'exécution (EXP-25-S1). Une erreur qui ne vient pas d'`ErreursImprevues` garde sa journalisation avec pile par l'intercepteur (EXP-25-S2). Existant : seules les flèches « panne » existent dans les six boucles ; l'intercepteur journalise toujours la pile.

## États et transitions

Non applicable — les états `ACTIVE`/`EN_ERREUR` des sources web et du profil existent ; seul un nouvel événement (erreur imprévue) mène à `EN_ERREUR`, comme la panne (profil artiste : [DÉCISION — porteur du projet, 2026-11-29, Q-1]).

## Contrats d'interface

Non applicable — aucune API ni événement modifié.

## Persistance et intégrité

Aucune migration. Pour `CollecteWeb`, le marquage `stock.echec` s'exécute dans sa propre transaction avant de retenir l'erreur ; s'il échoue lui-même (panne), la panne est journalisée et l'erreur imprévue reste retenue. Pour `CollecteOpportunites`, le marquage `EN_ERREUR` réutilise l'écriture d'état de la panne (`etat(source, EN_ERREUR, motif, maintenant)`), avec la même règle si elle échoue.

## Transactions, concurrence et idempotence

Inchangé : verrou de source de `CollecteWeb` (`stock.verrouiller`) libéré par `try-with-resources` même en erreur ; `concurrentExecution = SKIP` des tâches inchangé.

## Sécurité et isolation

Le motif enregistré pour l'utilisateur reste générique (« ERREUR_INTERNE : la collecte a été interrompue. ») : aucun message d'exception interne n'est exposé.

## Gestion des erreurs et reprise

- Six boucles : ajout du `catch (RuntimeException imprevue)` par unité (D1).
- `CollecteOpportunites` : l'erreur imprévue d'une source reçoit le traitement de la panne (journalisation avec la pile, `EN_ERREUR`, motif « ERREUR_INTERNE : la collecte a été interrompue. »), puis est retenue et relancée en fin de passage [DÉCISION — porteur du projet, 2026-11-29, Q-1].
- `RepositoryActivity.java:399` : `new ScmException("réponse illisible de " + uri.getHost(), illisible)` ; `ClientEndoflife.java:120` : `new SourceIndisponible("réponse illisible", illisible)` (EXP-13-S3).

## Observabilité

- D2 : l'intercepteur journalise au niveau erreur « exécution de la tâche planifiée %s en échec : %s » (identité, type de l'erreur) sans l'exception quand l'erreur est marquée déjà journalisée ; avec l'exception sinon.
- V-1, vérifié le 2026-11-30 (tâche 3.1) : le planificateur Quarkus 3.40 journalise à son tour, avec sa pile, l'erreur relancée par une méthode planifiée (`StatusEmitterInvoker`, « Error occurred while executing task », erreur enveloppée dans une `CompletionException`). Parade : `observabilite.JournalPlanificateur` pose au démarrage, sur cette catégorie, un filtre qui écarte l'événement dont l'erreur est signalée comme journalisée ; l'erreur reste relancée au planificateur, et une `Error`, non capturée par l'intercepteur, garde ce journal.

## Performance et stratégie de mesure

Non applicable — aucun chemin chaud modifié.

## Compatibilité, migration et retour arrière

Déploiement simple ; retour arrière par revert. Prérequis : `traduire-erreurs-jdbc-domaine` fusionné (sinon la capture de panne de ces boucles est encore `IllegalStateException`, et une `IllegalStateException` imprévue y serait absorbée).

## Décisions, alternatives et compromis

### D1 — Aligner les six boucles sur le motif factorisé

- **Statut** : [PROPOSITION]
- **Choix** : motif d'`ImportPlanifie` : méthode testable qui rend un bilan avec les erreurs retenues, point d'entrée qui relance ; pour les sources web, marquage `EN_ERREUR` et report avant de retenir ; pour les sources du profil artiste, marquage `EN_ERREUR` avec le motif générique « ERREUR_INTERNE : la collecte a été interrompue. », comme une panne [DÉCISION — porteur du projet, 2026-11-29, Q-1].
- **Justification** : règle 2 d'arc42 §8.5 déjà décidée ; motif testé.
- **Alternatives écartées** : capture large unique autour du passage — interromprait toujours les unités suivantes ; source du profil artiste seulement comptée, sans changer d'état — écartée [DÉCISION — porteur du projet, 2026-11-29, Q-1] : l'utilisateur ne verrait pas la source en échec.
- **Compromis** : légère duplication de la structure try/catch dans chaque boucle.
- **ADR** : non : application d'une décision existante.

### D2 — Repérer une erreur déjà journalisée

- **Statut** : [PROPOSITION]
- **Choix** : `ErreursImprevues.relancer` signale l'erreur relancée comme déjà journalisée (registre à références faibles par identité, ou erreur supprimée marqueur attachée) ; l'intercepteur consulte ce signal.
- **Justification** : garde la pile pour les tâches sans frontière (EXP-25-S2) tout en supprimant le doublon (EXP-25-S1).
- **Alternatives écartées** : ne jamais journaliser la pile dans l'intercepteur — perd la pile d'une erreur sortie d'une tâche sans frontière ; enveloppe dédiée (`ErreurDejaJournalisee`) — change le type relancé vu par les tests existants.
- **Compromis** : couplage léger entre `ErreursImprevues` et `IntercepteurTaches`, tous deux dans `observabilite`.
- **ADR** : non : décision locale.

## Risques

- Une boucle ajoute la relance mais oublie le report de la source → la source reste en tête ; atténuation : EXP-24-S3 testé pour `CollecteWeb` ; EXP-24-S5 testé pour `CollecteOpportunites`.

## Écarts code / tests / specs / documentation

- arc42 §8.5 : contradiction entre règle 6 et la ligne « Frontières à aligner » ; résolue par la tâche 2.7.
- AUD-QUA-29 : le constructeur à cause de `SourceIndisponible` existe déjà (proposal.md, « Écarts constatés »).

## Stratégie de vérification

| Exigence / scénario | Niveau de test | Moyen de preuve | État |
|---|---|---|---|
| EXP-24-S1, EXP-24-S3 | intégration | test de `CollecteWeb` (erreur imprévue simulée à l'intégration d'une source) | à écrire |
| EXP-24-S5 | intégration | test de `CollecteOpportunites` (erreur imprévue simulée à la lecture d'une source) | à écrire |
| EXP-24-S2 | intégration | tests de `ResumesPeriodiques`, `RappelsReglementaires`, `RappelsOpportunites` | à écrire |
| EXP-24 (reg-intel) | intégration | test de `CollecteReglementaire` (erreur imprévue de préparation) | à écrire |
| EXP-24-S4 | intégration | tests de panne existants des six boucles | existants, à réexécuter |
| EXP-25-S1, EXP-25-S2 | unitaire | test d'`IntercepteurTaches` avec capture des journaux | à écrire |
| EXP-25-S1 (V-1) | intégration | test d'une méthode planifiée qui relance : traces du planificateur Quarkus | à écrire |
| EXP-13-S3 | unitaire | tests de `RepositoryActivity` et `ClientEndoflife` (réponse illisible : cause présente) | à écrire |

## Documentation durable impactée

- `/docs/specifications/exploitation-plateforme.md` : EXP-24, EXP-25 ([PROPOSITION], changement `isoler-erreurs-taches-planifiees`), critères d'acceptation.
- `/docs/architecture/arc42/08-concepts-transverses.md` §8.5 (inventaire des frontières : six lignes avec test ; ligne « à aligner » retirée), §8.6 (journalisation unique de l'échec d'une tâche).
- Aucun diagramme d'arc42 modifié ; DC-1 reste dans ce design.

## Questions ouvertes

Aucune : Q-1 est tranchée (proposal.md ; D1). V-1 est un point à vérifier par le développeur (tâche 3.1), pas une question au porteur.
