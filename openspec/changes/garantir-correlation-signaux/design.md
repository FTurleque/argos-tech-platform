# Conception : garantir la corrélation de chaque signal enregistré ou modifié

**Niveau de conception** : complète — frontière transactionnelle déplacée entre `signal` et `impact-engine`, cycle de vie d'une unité de file modifié, migration et métriques (proposal.md, « Conception requise »).

## Contexte technique

- [DÉCISION — décision du porteur du projet, 2026-12-05] Mise en file dans la transaction du signal ; un signal qui épuise ses tentatives est marqué « corrélation abandonnée », compté, visible de l'exploitant, repris à une nouvelle demande ; report gardé par date de demande dans les deux files ; tentatives remises à zéro à une nouvelle demande.
- [EXISTANT] `SignalRecorder.record` est `@Transactional(MANDATORY)` et émet `SignalChanged` dans la transaction de l'enregistrement (`argos-server/src/main/java/io/argos/signal/SignalRecorder.java`, méthode `record`).
- [EXISTANT] `CorrelationEngine.onSignalChanged` observe `SignalChanged` de façon synchrone (`@Observes`) et appelle `FileCorrelation.demander` dans la transaction de l'enregistrement ; une erreur n'est pas capturée (`impact/CorrelationEngine.java`).
- [EXISTANT] `FileCorrelation` : `demander` (insertion ou mise à jour, tentatives et abandon remis à zéro), `echus` (non abandonnés), `terminer` (suppression gardée par `demande_le`), `profondeur` (échus, reportés, abandonnés) (`impact/FileCorrelation.java`) ; `reporter` et `abandonner`, gardés par `demande_le`, viennent de `signal/FileAttente.java`.
- [EXISTANT] `TraitementCorrelations.reporterErreur` abandonne le signal à la `tentatives-max`-ième erreur (ligne gardée, `abandonne_le` posé, journal au niveau erreur, compteur `argos_correlation_abandons_total`) ; jauge `argos.correlation.file` à trois états (`impact/TraitementCorrelations.java`).
- [EXISTANT] `FileEnrichissement` : `abandonne_le`, `abandonner` gardé par `demande_le`, réactivation à zéro tentative par `demander`, jauge à trois états ; `reporter` et `differer` gardés par `demande_le` (`vulnintel/FileEnrichissement.java`).
- [EXISTANT] Table `correlation_attente` (`V30__files_enrichissement_et_correlation.sql`, complétée par `V36__correlation_abandonnee.sql`) : `signal_id` PK, `demande_le`, `tentatives`, `prochain_essai_le`, `derniere_erreur`, `abandonne_le` ; index partiel `correlation_attente_echeance (prochain_essai_le) WHERE abandonne_le IS NULL`.

Motivation : proposal.md.

## Exigences couvertes

| Exigence | Section(s) de conception | Diagramme(s) |
|---|---|---|
| COR-14 (S4) | Transactions ; D1 | DC-1 |
| COR-16 | États ; D2, D3 ; Observabilité | DC-1, DC-2 |

## Objectifs et non-objectifs

**Objectifs :**
- Aucun signal validé sans ligne dans `correlation_attente` (INV-1).
- Aucune ligne supprimée sans corrélation réussie (INV-2).
- Les deux files appliquent la même garde par date de demande.

**Non-objectifs :**
- Rattrapage périodique de la corrélation (écarté par la décision).
- Changer la cadence, le lot, les délais ou le nombre de tentatives (COR-14, réglages `argos.correlation.*` inchangés).
- Changer la mise en file d'enrichissement (`Enricher`, `AFTER_SUCCESS`, couverte par `vulnintel-rattrapage`).

## Composants impactés, responsabilités et frontières

| Composant | Responsabilité dans ce changement | Ne doit pas | Statut |
|---|---|---|---|
| signal | Émet `SignalChanged` dans sa transaction (inchangé) | Connaître la file de corrélation (ADR-0037 : `signal` ne dépend pas d'`impact`) | existant |
| impact-engine | Observateur synchrone qui inscrit le signal dans la transaction ; état abandonné, reprise, garde du report ; compteur et jauge | Appeler un service externe ou corréler dans la transaction de l'enregistrement | modifié |
| vuln-intel | Garde par `demande_le` de `reporter` et `differer` | Modifier la réactivation d'un signal abandonné (COL-15-S4) | modifié |
| observabilite | Jauge par état (`JaugesParEtat`) réutilisée | — | existant |

## Modèle de domaine et invariants

Aucune classe métier nouvelle. Invariants testables :

- **INV-1** — Toute transaction validée qui émet `SignalChanged` pour un signal laisse une ligne de ce signal dans `correlation_attente` (COR-14-S4).
- **INV-2** — Une ligne n'est supprimée que par une corrélation réussie de la demande lue (même `demande_le`) (COR-16-S1, S5).
- **INV-3** — Une ligne abandonnée n'est jamais lue par `echus` ; sa seule sortie est une nouvelle demande, qui efface l'abandon et remet les tentatives à zéro (COR-16-S2, S3).
- **INV-4** — Un report, un report sans tentative (enrichissement) ou un abandon ne modifie pas une ligne dont `demande_le` a changé depuis sa lecture (COR-16-S5).

## Traitements et interactions

### DC-1 — Mise en file transactionnelle et abandon (UML séquence, cible ; COR-14, COR-16)

Question : où la mise en file et l'abandon interviennent-ils, et que voit l'exploitant ?

```mermaid
sequenceDiagram
    participant Sync as Synchronisation
    participant Rec as SignalRecorder
    participant Cor as CorrelationEngine
    participant DB as PostgreSQL
    participant Trt as TraitementCorrelations
    Sync->>Rec: enregistrer l'avis (transaction)
    Rec->>DB: écrire le signal et sa version
    Rec->>Cor: SignalChanged (observateur synchrone)
    Cor->>DB: inscrire ou réactiver la ligne de correlation_attente
    alt inscription refusée
        DB-->>Sync: erreur, transaction annulée (signal non enregistré)
    else inscription faite
        Rec-->>Sync: validation commune du signal et de la ligne
    end
    Trt->>DB: lire les signaux échus non abandonnés
    Trt->>Cor: corréler le lot
    alt échec et tentatives restantes
        Trt->>DB: reporter si la demande lue est la dernière
    else échec à la dernière tentative
        Trt->>DB: marquer abandonné si la demande lue est la dernière
        Trt->>Trt: compter l'abandon et journaliser au niveau erreur
    end
```

La mise en file rejoint la transaction de l'enregistrement : une base qui la refuse annule l'enregistrement de l'avis, que la synchronisation reprend selon ses règles (COR-14-S4). L'abandon ne supprime plus la ligne ; il la sort des passages. Existant : branche « reporter » ; cible : observateur synchrone, abandon marqué.

## États et transitions

### DC-2 — Cycle de vie d'une ligne de `correlation_attente` (UML états, cible ; COR-14, COR-16)

Question : quels états une demande de corrélation traverse-t-elle, et qu'est-ce qui en sort ?

```mermaid
stateDiagram-v2
    [*] --> Echue: enregistrement ou modification du signal
    Echue --> [*]: corrélation réussie de la demande lue
    Echue --> Reportee: échec, tentatives restantes
    Reportee --> Echue: échéance du report
    Reportee --> Echue: nouvelle demande (tentatives à zéro)
    Echue --> Abandonnee: échec à la dernière tentative
    Abandonnee --> Echue: nouvelle demande (tentatives à zéro)
```

Un échec qui suit une nouvelle demande arrivée pendant le traitement ne change pas l'état (INV-4) : la ligne reste échue. Existant : `Abandonnee` est aujourd'hui une sortie (`[*]`) ; cible : état gardé.

## Contrats d'interface

Non applicable — aucun contrat REST, MCP ou d'événement ne change ; `SignalChanged` garde sa forme. Métriques : voir Observabilité.

## Persistance et intégrité

- Migration additive `V36__correlation_abandonnee.sql` (numéro réservé pour ce changement, tâche 1.1) : `ALTER TABLE correlation_attente ADD COLUMN abandonne_le timestamptz` ; index partiel d'échéance `WHERE abandonne_le IS NULL`, sous le nom `correlation_attente_echeance`, pour que `echus` ne lise pas les abandonnés (la jauge les compte à part) [PROPOSITION — modèle de V30 pour `enrichissement_attente`].
- `demander` : `ON CONFLICT … DO UPDATE SET demande_le = excluded.demande_le, tentatives = 0, abandonne_le = NULL, prochain_essai_le = excluded.prochain_essai_le` (D3).
- `reporter` et `abandonner` : `WHERE signal_id = ? AND demande_le = ?` ; même garde pour `FileEnrichissement.reporter` et `differer` (D4).
- Aucune donnée transformée ; aucune RLS (table technique de `impact`, comme V30).

## Transactions, concurrence et idempotence

- `CorrelationEngine.onSignalChanged` devient un observateur `@Observes` synchrone ; `FileCorrelation.demander` (`@Transactional` REQUIRED) rejoint la transaction de `SignalRecorder.record`. Le travail reste une instruction SQL locale, sans appel réseau (ADR-0039, style synchrone).
- Concurrence enregistrement / passage : la ligne est verrouillée par l'`INSERT … ON CONFLICT` jusqu'à la validation du signal ; un passage qui l'a lue avant garde l'ancienne `demande_le`, et ses écritures gardées n'ont alors aucun effet (INV-4).
- Idempotence : rejouer une corrélation ne crée aucun impact en double (COR-07, inchangé).

## Sécurité et isolation

Non applicable — aucune donnée, aucun droit ni appel sortant nouveau ; les métriques restent derrière la politique `admin-plateforme`.

## Gestion des erreurs et reprise

- Panne pendant la mise en file : elle remonte à la synchronisation, qui traite l'avis en échec selon la frontière d'erreur de `source-ingestion` (arc42 §8.5) ; plus aucune perte silencieuse.
- Erreur de corrélation : report à délai croissant (inchangé), puis abandon marqué ; panne pendant le report ou l'abandon : le signal reste échu (inchangé).
- Reprise d'un abandonné : à la modification suivante de l'avis (nouvelle demande).

## Observabilité

- Jauge `argos_correlation_file{etat}` : états `echus`, `reportes`, `abandonnes` (comme `argos_enrichissement_file`).
- Compteur `argos_correlation_abandons_total`, sans étiquette (aucun identifiant de signal en étiquette, arc42 §8.6), enregistré au démarrage.
- Journal : abandon au niveau erreur avec l'identifiant du signal, le nombre de tentatives et le motif.
- Aucune autre visibilité : ni contrôle de santé dégradé ni ligne sur la page « État » [DÉCISION — décision du porteur du projet, 2026-12-05 ; Q-1 de proposal.md].

## Performance et stratégie de mesure

Une instruction SQL de plus dans la transaction de chaque enregistrement de signal, qui en faisait déjà une juste après : coût constant par avis. Aucune cible nouvelle ; COR-14-S1 et la campagne existante s'appliquent.

## Compatibilité, migration et retour arrière

- Migration additive, applicable avant le code ; l'application précédente ignore la colonne.
- Retour arrière : suppression de la colonne et de l'index partiel, recréation de `correlation_attente_echeance` ; les signaux abandonnés redeviennent des lignes ordinaires, au nombre de tentatives enregistré, à corréler de nouveau.

## Décisions, alternatives et compromis

### D1 — Mise en file dans la transaction du signal

- **Statut** : [DÉCISION — décision du porteur du projet, 2026-12-05]
- **Choix** : observateur synchrone de `SignalChanged` dans `impact-engine`, inscription dans la transaction de l'enregistrement.
- **Justification** : INV-1 tenu sans tâche supplémentaire ; `signal` ne dépend toujours pas d'`impact`.
- **Alternatives écartées** : rattrapage périodique — détection différée et parcours des signaux ; écriture directe de `correlation_attente` par `signal` — viole la propriété des tables (ADR-0037, arc42 §5.3.1).
- **Compromis** : une panne de la file fait échouer l'enregistrement d'un avis (repris par la synchronisation).
- **ADR** : non — application d'ADR-0039 (Accepté), entrée à ajouter à la liste fermée de `ObservateursEvenementsTest` et au tableau d'arc42 §8.

### D2 — Abandon marqué dans la file

- **Statut** : [DÉCISION — décision du porteur du projet, 2026-12-05]
- **Choix** : colonne `abandonne_le`, ligne gardée hors des passages, comptée.
- **Justification** : même modèle que la file d'enrichissement (COL-15), visible par la jauge.
- **Alternatives écartées** : suppression avec trace dans `ops_event` — pas de reprise automatique ; nouvel essai sans fin — un signal fautif reviendrait toutes les 6 h.
- **Compromis** : migration.
- **ADR** : non : décision locale.

### D3 — Tentatives remises à zéro à une nouvelle demande

- **Statut** : [DÉCISION — décision du porteur du projet, 2026-12-05]
- **Choix** : toute nouvelle demande remet `tentatives` à zéro et rend la ligne échue.
- **Justification** : un avis modifié est une nouvelle donnée, qui mérite le jeu complet de tentatives.
- **Alternatives écartées** : garder les tentatives — un avis modifié à sept tentatives est abandonné au premier échec.
- **Compromis** : un avis modifié très souvent et toujours en erreur n'est jamais abandonné ; la jauge `reportes` le montre.
- **ADR** : non : décision locale.

### D4 — Garde par date de demande dans les deux files

- **Statut** : [DÉCISION — décision du porteur du projet, 2026-12-05]
- **Choix** : `reporter`, `abandonner` (corrélation) et `reporter`, `differer` (enrichissement) filtrent sur `demande_le` lue.
- **Justification** : une modification arrivée pendant un traitement en échec n'est pas repoussée.
- **Alternatives écartées** : verrou de ligne pendant le traitement — transaction longue contraire à ADR-0039.
- **Compromis** : dans la file d'enrichissement, où une nouvelle demande garde les tentatives (COL-15), une tentative ratée n'est pas comptée si le signal a été demandé de nouveau pendant le passage : l'abandon d'un avis souvent modifié et toujours en échec est retardé. Conséquence consignée telle quelle dans COL-15, sans changer le comportement [DÉCISION — décision du porteur du projet, 2026-12-05].
- **ADR** : non : décision locale.

## Risques

- Une panne durable de la base fait échouer toute la synchronisation, et non plus la seule corrélation → déjà le cas pour l'écriture du signal ; la synchronisation garde son état de reprise.
- Un avis qui échoue toujours reste abandonné jusqu'à sa modification → visible par la jauge, le compteur et le journal, sans autre alerte d'exploitation [DÉCISION — décision du porteur du projet, 2026-12-05 ; Q-1].

## Écarts code / tests / specs / documentation

- COR-14 contre `TraitementCorrelations.java:156-159` (abandon supprimé) et `CorrelationEngine.java:93-99` (mise en file hors transaction) : traités par ce changement.
- Fiche `correlation-impact` (ligne de COR-14) et javadoc de `FileCorrelation` : décrivent l'abandon par suppression ; à mettre à jour (tâche 2.6).
- arc42 §8, tableau des styles d'observateurs : `SignalChanged` → `CorrelationEngine` en `AFTER_SUCCESS` ; à déplacer en style synchrone (tâche 3.1).

## Stratégie de vérification

| Exigence / scénario | Niveau de test | Moyen de preuve | État |
|---|---|---|---|
| COR-14-S1 à S3 | intégration | `chain/CorrelationDiffereeTest` existant | prouvé : vert (tâche 5.2, 2026-12-07) |
| COR-14-S4 | intégration | base qui refuse l'insertion dans `correlation_attente` (déclencheur de test) : signal absent après la synchronisation | prouvé : `cor14S4MiseEnFileImpossible` (tâche 5.2, 2026-12-07) |
| COR-16-S1 | intégration | huit échecs : ligne gardée et abandonnée, compteur +1, jauge `abandonnes` = 1 | prouvé (tâche 5.2, 2026-12-07) |
| COR-16-S2 | intégration | passages successifs sans demande : aucune tentative comptée | prouvé (tâche 5.2, 2026-12-07) |
| COR-16-S3, S4 | intégration | modification après abandon ou à sept tentatives : tentatives à zéro, corrélé | prouvé (tâche 5.2, 2026-12-07) |
| COR-16-S5 | intégration | demande pendant un passage en échec : ligne échue, non reportée ; même cas pour `FileEnrichissement` | prouvé : `chain/CorrelationDiffereeTest` et `chain/EnrichmentTest` (tâche 5.2, 2026-12-07) |
| INV-1 | architecture | `ObservateursEvenementsTest` (liste fermée mise à jour) | prouvé : `mvn clean verify` vert (tâches 2.3 et 5.2, 2026-12-07) |

## Documentation durable impactée

- `/docs/specifications/correlation-impact.md` : COR-14, COR-16, diagramme de la corrélation différée.
- `/docs/specifications/collecte-avis-securite.md` : garde du report et du report sans tentative.
- `/docs/specifications/README.md` : COR-16 dans la ligne `correlation-impact`.
- arc42 §6 (corrélation différée), §8 (styles d'observateurs, métriques, inventaire des migrations, retour arrière) ; inventaire `/docs/architecture/diagrams/README.md` si un diagramme d'architecture change.

## Questions ouvertes

Aucune. Q-1 et Q-2 de proposal.md sont tranchées [DÉCISION — décision du porteur du projet, 2026-12-05] : les métriques (`/q/metrics`) et le journal suffisent à rendre l'abandon visible, sans contrôle de santé ni ligne sur la page « État » ; la remise à zéro des tentatives à une nouvelle demande ne concerne que la file de corrélation, COL-15 est inchangée. Ni les specs ni les tâches ne changent.
