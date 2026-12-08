# Conception : Indexer les clés étrangères des tables purgées et isoler chaque règle de purge

**Niveau de conception** : allégée — une migration d'index, un test d'architecture et une boucle qui reprend la méthode de frontière existante ; la décision structurante est tranchée par le porteur (proposal.md).

## Contexte technique

- [EXISTANT] `conservation.PurgesConservation.executer` trie les règles par nom puis appelle `appliquer` pour chacune ; `appliquer` ne capture que `commun.ErreurBase` (journalisée, comptée dans `argos.purges.echecs`), toute autre exception sort de la boucle (`argos-server/src/main/java/io/argos/conservation/PurgesConservation.java:85-115`). Le point d'entrée `@Scheduled` est annoté `@TacheObservee`.
- [EXISTANT] `observabilite.ErreursImprevues` offre `isolerHorsTransaction(Logger, String, Supplier, …)` : la panne d'accès aux données est journalisée, l'erreur imprévue journalisée et retenue ; `relancer()` relance la première, les suivantes en erreurs supprimées (arc42 §8.5, « Méthodes de frontière »).
- [EXISTANT] `signal.current_version_id` référence `signal_version (id)` par `signal_current_version_fk`, `DEFERRABLE INITIALLY DEFERRED`, sans index (`V3__collecte_avis_securite.sql:105-106`). PostgreSQL vérifie une clé étrangère à la suppression de la ligne référencée par une recherche dans la table référençante : sans index, un parcours séquentiel par ligne supprimée (comportement documenté de PostgreSQL, non confirmé ici par `EXPLAIN ANALYZE` — AUD-PER-39).
- [EXISTANT] Les tables purgées et leur règle sont listées par `ConservationCompleteTest.JOURNAUX_ET_HISTORIQUES` (`argos-server/src/test/java/io/argos/architecture/ConservationCompleteTest.java:31-54`).

## Exigences couvertes

| Exigence | Section(s) de conception | Diagramme(s) |
|---|---|---|
| EXP-17-S7 | D2, « Gestion des erreurs et reprise » | DC-1 |
| EXP-17-S8 | D1, « Persistance et intégrité » | — |
| EXP-17-S4 (inchangé) | D2 | DC-1 |

## Objectifs et non-objectifs

**Objectifs :**
- Aucune clé étrangère vers une table purgée sans index, garanti par un test qui échoue sur toute clé future.
- Chaque règle de purge est une unité isolée au sens d'arc42 §8.5, règle 2.

**Non-objectifs :**
- Revoir la taille des lots (`argos.conservation.taille-lot`) ou l'ordre des règles.
- Fixer une durée cible de purge : aucune cible, une cible se fixera sur les premières mesures réelles [DÉCISION — décision du porteur du projet, 2026-12-05, Q-1 de la proposition].

## Composants impactés, responsabilités et frontières

| Composant | Responsabilité dans ce changement | Ne doit pas | Statut |
|---|---|---|---|
| `conservation` | Isoler chaque règle, compter l'échec, relancer la première erreur imprévue en fin d'exécution | Dépendre d'un module métier (ADR-0041) | modifié |
| signal | Porter l'index de `signal (current_version_id)` dans V35 | — | modifié (schéma) |
| observabilité | Fournir la frontière (`ErreursImprevues`) et la journalisation unique | — | inchangé |

## Modèle de domaine et invariants

- INV-1 : toute clé étrangère dont la table référencée figure parmi les tables purgées (règle ou cascade) a un index dont les premières colonnes sont, dans l'ordre, les colonnes de la clé.
- INV-2 : une exécution de la purge applique toutes les règles déclarées, quelle que soit l'issue des précédentes.

## Traitements et interactions

DC-1 — Question : que fait la purge quand une règle échoue ? Type : UML, diagramme de séquence. Portée : cible. Exigences : EXP-17-S4, EXP-17-S7.

```mermaid
sequenceDiagram
    participant Planificateur
    participant Purge as PurgesConservation
    participant Frontiere as ErreursImprevues
    participant Regle as RegleConservation
    Planificateur->>Purge: planifiee()
    loop chaque règle, dans l'ordre des noms
        Purge->>Frontiere: isolerHorsTransaction(règle)
        Frontiere->>Regle: purger(limite)
        alt suppression réussie
            Regle-->>Purge: lignes supprimées, comptées
        else panne d'accès aux données
            Frontiere-->>Purge: journalisée, échec compté, bilan non réussi
        else erreur imprévue
            Frontiere-->>Purge: journalisée avec sa pile, retenue, échec compté
        end
    end
    Purge->>Frontiere: relancer()
    Frontiere-->>Planificateur: première erreur imprévue, les suivantes supprimées
```

Explication : la boucle ne s'arrête plus sur une erreur imprévue ; le bilan de chaque règle est rendu, puis le point d'entrée `@Scheduled` relance l'erreur retenue, ce qui fait échouer l'exécution dans son contrôle de santé (EXP-15) sans seconde pile (EXP-25).

## États et transitions

Non applicable — aucun cycle de vie introduit.

## Contrats d'interface

Non applicable — aucun contrat exposé ne change.

## Persistance et intégrité

- [EXISTANT — `V35__index_cles_etrangeres_purgees.sql`, `IndexClesEtrangeresPurgeesTest`] `CREATE INDEX signal_version_courante ON signal (current_version_id);` et `CREATE INDEX actualite_impact_actualite ON actualite_impact (actualite_id, workspace_id);`. Le test, avant V35, trouve ces deux clés sans index : `signal.signal_current_version_fk` et `actualite_impact.actualite_impact_actualite_fk` (l'index unique `actualite_impact_uk` est mené par `actualite_id` seul, suivi de `project_id`). `ingestion_failure_run_id_fkey` et `resume_element_alerte_id_fkey` ont déjà un index partiel « `IS NOT NULL` » de V27 et V31. L'index `actualite_impact_actualite` a un gain marginal : `actualite_impact_uk` sert déjà la recherche par `actualite_id` (relecture `relecteur-donnees`, plan générique) ; il tient la règle stricte d'INV-1.
- Pas de `CONCURRENTLY` (Flyway exécute la migration en transaction, comme V31 et V34) ; `signal` compte environ 11 600 lignes dans le jeu de mesure (AUD-PER-39) : verrou bref. Le volume réel de la pile installée n'est pas connu ici.
- Retour arrière : `DROP INDEX` de chaque index, sans perte de données ; ligne à ajouter à arc42 §8.7.

## Transactions, concurrence et idempotence

Inchangé : chaque lot est validé à part, hors transaction JTA (ADR-0041) ; `concurrentExecution = SKIP`.

## Sécurité et isolation

Non applicable — ni donnée, ni droit, ni politique RLS modifiés.

## Gestion des erreurs et reprise

- Panne d'accès aux données d'une règle : inchangé (journalisée, comptée, bilan non réussi).
- Erreur imprévue d'une règle : journalisée avec sa pile, comptée dans `argos_purges_echecs_total{regle}`, retenue ; les règles suivantes s'exécutent ; la première est relancée au planificateur à la fin. La purge suivante (jour suivant) reprend toutes les règles.
- La vérification de configuration au démarrage (`verifierAuDemarrage`, durée absente) reste une erreur de démarrage, hors de la boucle.

## Observabilité

Métriques existantes `argos_purges_lignes_total{regle}` et `argos_purges_echecs_total{regle}` ; journalisation unique de la pile par `ErreursImprevues` (EXP-25-S1).

## Performance et stratégie de mesure

- Méthode : mesurer en instruction SQL, après V35, sur le même jeu que `premiere-purge-2026-12-01.json` (`e2e/performance/donnees-performance.sql` et `vieillissement-purge.sql`), la clé étrangère `signal_current_version_fk` et le lot de `versions-avis` ; consigner le résultat dans `e2e/resultats/performance/cles-etrangeres-purge-2026-12-05.json`. La purge complète par l'application sur pile isolée (conteneur à 1 Go) n'est pas rejouée [DÉCISION — décision du porteur du projet, 2026-12-07, confirmée le 2026-12-08].
- Preuve du mécanisme : `EXPLAIN (ANALYZE)` d'une suppression d'un lot de `signal_version` avant et après V35, déclencheurs de clés étrangères compris (temps par déclencheur `RI_ConstraintTrigger`).
- Cible : aucune ; la mesure est consignée sans seuil, une cible se fixera sur les premières mesures réelles [DÉCISION — décision du porteur du projet, 2026-12-05, Q-1 de la proposition].

## Compatibilité, migration et retour arrière

Migration additive ; une application antérieure fonctionne avec les index. Retour arrière : `DROP INDEX`.

## Décisions, alternatives et compromis

### D1 — Un test générique des clés étrangères plutôt qu'un index isolé

- **Statut** : [PROPOSITION] pour le test ; [DÉCISION — décision du porteur du projet, 2026-12-05] pour la règle stricte d'EXP-17-S8 : un index mené par la clé complète, l'index `actualite_impact_actualite` de V35 compris
- **Choix** : test d'architecture `architecture/IndexClesEtrangeresPurgeesTest` qui lit `pg_constraint` (type `f`) pour chaque table référencée purgée, et exige un index (`pg_index`) sans expression dont les premières colonnes sont celles de la clé, complet ou partiel de seul prédicat « colonne de la clé `IS NOT NULL` » (la recherche par égalité de la vérification implique ce prédicat ; le test le prouve par le plan d'une table d'exemple) ; la liste des tables purgées est l'ensemble des clés de `ConservationCompleteTest.JOURNAUX_ET_HISTORIQUES` (règle, tâche dédiée ou suppression avec l'entité).
- **Justification** : l'action d'AUD-PER-39 et le critère du sprint 2 visent « toute clé étrangère vers une table purgée » ; un test garde les tables futures.
- **Alternatives écartées** : étendre `PlansDesPurgesTest` à `EXPLAIN ANALYZE` des suppressions — exécute réellement les suppressions et dépend du volume ; seulement l'index de `signal` — laisse revenir le défaut.
- **Compromis** : le test exige un index mené par la clé complète même quand un index mené par une partie de la clé sert déjà la recherche (cas de `actualite_impact_uk`, mené par `actualite_id`) ; il ne calcule pas la fermeture par cascade, les tables supprimées en cascade étant elles-mêmes classées parmi les journaux et historiques de `ConservationCompleteTest`. Le test n'a aucune exclusion ; une exclusion motivée s'y ajouterait par une liste fermée.
- **ADR** : non : décision locale.

### D2 — Chaque règle de purge isolée par `ErreursImprevues.isolerHorsTransaction`

- **Statut** : [DÉCISION — décision du porteur du projet, 2026-12-05] pour le comportement ; [PROPOSITION] pour la méthode.
- **Choix** : `appliquer` passe par `isolerHorsTransaction` ; l'échec imprévu incrémente aussi `argos.purges.echecs` ; `executer` rend le bilan et les erreurs retenues, `planifiee()` les relance.
- **Justification** : EXP-17, EXP-24 et la règle 2 d'arc42 §8.5 ; même forme que les autres tâches planifiées.
- **Alternatives écartées** : garder la remontée immédiate et écrire l'exception dans EXP-24 — refusée par le porteur.
- **Compromis** : une erreur systématique d'une règle n'arrête plus les suivantes mais fait échouer chaque exécution jusqu'à correction : c'est le signal attendu.
- **ADR** : ADR-0049, accepté le 2026-12-05 [DÉCISION — décision du porteur du projet, 2026-12-05], remplace le point « Toute autre erreur remonte au planificateur » d'ADR-0041.

## Risques

- Le test D1 révèle d'autres clés sans index → elles entrent dans V35 avant fusion ; aucune autre migration n'est prise.
- Construction de l'index sur une grande table `signal` en production → verrou en écriture pendant sa construction ; volume réel inconnu (proposition, Impact).

## Écarts code / tests / specs / documentation

- ADR-0041 contre EXP-17 / EXP-24 : voir proposal.md, « Écarts constatés » ; traité par ADR-0049.
- `PurgesConservationTest` ne couvre pas l'erreur imprévue d'une règle : ses seules `IllegalStateException` portent sur la durée de configuration, pas sur `purger` [EXISTANT — `argos-server/src/test/java/io/argos/conservation/PurgesConservationTest.java:103-104`].

## Stratégie de vérification

| Exigence / scénario | Niveau de test | Moyen de preuve | État |
|---|---|---|---|
| EXP-17-S7 | unitaire (hors conteneur) | `conservation/PurgesConservationTest` : règle factice qui lève `IllegalStateException`, règle suivante purgée, échec compté, une seule pile journalisée, `relancer` lève | écrit, vert |
| EXP-17-S8 | architecture (base migrée) | nouveau test des index de clés étrangères des tables purgées ; `architecture/IndexClesEtrangeresPurgeesTest` ; échoue avant V35 sur `signal_current_version_fk` et `actualite_impact_actualite_fk` | écrit, vert |
| EXP-17-S8 (mesure) | mesure | `EXPLAIN (ANALYZE)` avant/après : `e2e/resultats/performance/cles-etrangeres-purge-2026-12-05.json` ; purge complète par l'application non rejouée (décision du porteur du projet, 2026-12-07, confirmée le 2026-12-08) | mesure SQL acceptée |

## Documentation durable impactée

- `/docs/specifications/exploitation-plateforme.md` (règle EXP-17, traçabilité S7, S8).
- arc42 §8.5 (paragraphe « Conservation des données journalisées », inventaire des frontières), §8.7 (V35 et retour arrière), §9 (ADR-0049).
- `/docs/architecture/adr/0049-…` (Proposé), `/docs/architecture/adr/0041-conservation-des-donnees-journalisees.md` (lien), `/docs/architecture/adr/README.md`.
- `/docs/architecture/diagrams/d-13-modele-physique.md` si les index y sont représentés.

## Questions ouvertes

Aucune : Q-1 de la proposition (durée cible) est tranchée — aucune cible, mesure consignée sans seuil [DÉCISION — décision du porteur du projet, 2026-12-05] ; elle n'affecte ni la spec ni les tâches.
