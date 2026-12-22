---
id: ADR-0049
title: "Isoler chaque règle de purge de conservation, erreur imprévue comprise"
domain: architecture
rules: false
---

# ADR-0049 — Isoler chaque règle de purge de conservation, erreur imprévue comprise

> **Archivé le 2026-12-19** (consolidation du registre, changement `consolider-registre-adr`). Remplacé par [DATA-0056](../../../architecture/adr/DATA-0056-conservation-et-purge-des-donnees-journalisees.md). Ce document est conservé pour l'historique ; Archgate ne le lit plus.

- **Statut** : Remplacé par DATA-0056
- **Date** : 2026-12-05 (proposition et acceptation)
- **Décideurs** : porteur du projet (comportement tranché le 2026-12-05 ; acceptation du 2026-12-05)
- **Remplace** : [ADR-0041](0041-conservation-des-donnees-journalisees.md), en partie (4ᵉ puce de la décision : « Toute autre erreur remonte au planificateur »)
- **Remplacé par** : [DATA-0056](../../../architecture/adr/DATA-0056-conservation-et-purge-des-donnees-journalisees.md)
- **Précise** : [ADR-0039](0039-traitements-de-fond-evenements-et-appels-sortants.md) (aucune erreur imprévue absorbée), arc42 §8.5 (frontières d'erreur)

## Contexte

- ADR-0041 (Accepté) fait appliquer par la tâche `argos-purge-conservation` une règle par table ou groupe de tables. Sa décision isole une règle en panne d'accès à la base et fait remonter toute autre erreur au planificateur : une erreur imprévue d'une règle arrête les règles suivantes (constat AUD-QUA-32 de l'audit du 2026-12-05).
- EXP-17 exige que l'échec de la purge d'une table n'empêche pas celle des autres ; EXP-24 exige, sur une erreur imprévue, que les unités suivantes soient traitées puis que l'exécution finisse en échec visible ; EXP-25 exige une seule pile journalisée.
- arc42 §8.5, règle 2 des frontières d'erreur (« isoler puis relancer », décision du porteur du 2026-11-24), s'applique aux autres boucles planifiées sur des unités indépendantes par `observabilite.ErreursImprevues`.
- Le porteur du projet a tranché la divergence le 2026-12-05 en faveur de la spécification : chaque règle est isolée.

## Critères de décision

1. Une règle en erreur, quelle que soit l'erreur, n'empêche pas les règles suivantes de s'exécuter (EXP-17).
2. Aucune erreur imprévue absorbée : l'exécution finit en échec visible dans son contrôle de santé (ADR-0039 critère 3, EXP-15, EXP-24).
3. Une seule pile journalisée par erreur (EXP-25).
4. Même forme que les autres frontières d'erreur du serveur (arc42 §8.5).

## Options considérées

### Option A — Remontée immédiate de l'erreur imprévue (ADR-0041)

- avantages : la première erreur imprévue arrête l'exécution au plus tôt ;
- inconvénients : une règle fautive empêche la purge de toutes les règles qui la suivent dans l'ordre des noms, chaque jour, jusqu'à correction ; contraire à EXP-17 et EXP-24.

### Option B — Chaque règle isolée, erreur imprévue relancée en fin d'exécution

- avantages : toutes les règles s'appliquent ; l'erreur reste visible ; même méthode de frontière que les autres tâches planifiées ;
- inconvénients : une erreur systématique d'une règle fait échouer chaque exécution jusqu'à correction, les autres règles ayant purgé.

## Décision

Décision : **option B**, acceptée par le porteur du projet le 2026-12-05.

- Chaque règle de conservation est une unité isolée de la tâche `argos-purge-conservation`, au sens de la règle 2 des frontières d'erreur d'arc42 §8.5 : la tâche l'applique par `ErreursImprevues.isolerHorsTransaction`.
- Une panne d'accès à la base (`commun.ErreurBase`) comme une erreur imprévue est journalisée au niveau erreur avec sa cause et comptée dans `argos_purges_echecs_total{regle}` ; le bilan de la règle est en échec et la règle suivante s'exécute.
- L'erreur imprévue est retenue. La méthode testable rend le bilan de chaque règle et les erreurs retenues ; le point d'entrée `@Scheduled` relance la première, les suivantes en erreurs supprimées, signalée comme déjà journalisée.
- Le reste d'ADR-0041 s'applique sans changement.

## Conséquences positives

- Une règle fautive ne laisse plus grossir les tables des règles suivantes.
- L'exploitant voit l'échec par règle (métrique) et l'exécution en échec (contrôle `tache-argos-purge-conservation`).

## Conséquences négatives

- Une erreur systématique d'une règle fait échouer chaque exécution quotidienne jusqu'à sa correction.

## Conséquences neutres / compromis

- La vérification de configuration au démarrage (durée absente ou non positive, nom en double) reste une erreur de démarrage, hors de la boucle.

## Méthode de validation

- `conservation/PurgesConservationTest` : une règle qui lève une erreur imprévue n'empêche pas la suivante ; l'échec est compté par règle, la pile journalisée une fois, l'erreur relancée par le bilan ; la panne d'accès à la base reste isolée sans relance.
- `architecture/CapturesEtatIllegalTest` : aucune capture d'`IllegalStateException` hors de la frontière commune.
- Revue humaine : la tâche `argos-purge-conservation` figure dans l'inventaire des frontières d'arc42 §8.5.

## Traçabilité

- **Exigences** : EXP-17 (S4, S7), EXP-24, EXP-25
- **Scénarios qualité** : arc42 §10
- **Diagrammes** : `openspec/changes/archive/2026-12-09-fiabiliser-purges-conservation/design.md` (DC-1)
- **Tickets/PR** : changement OpenSpec `fiabiliser-purges-conservation` ; constat AUD-QUA-32
- **Fichiers source** : `argos-server/src/main/java/io/argos/conservation/PurgesConservation.java`
