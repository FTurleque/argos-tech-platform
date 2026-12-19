---
id: DATA-0056
title: "Conservation des données journalisées et purge isolée par règle"
domain: data
rules: false
---

# Conservation des données journalisées et purge isolée par règle

- **Statut** : Accepté
- **Date** : 2026-12-19
- **Décideurs** : porteur du projet (consolidation validée le 2026-12-19, sens des décisions inchangé) ; décisions d'origine : acceptation du 2026-11-29 (proposition du 2026-11-26) pour la conservation par règles déclarées par module ; comportement tranché et acceptation du 2026-12-05 pour l'isolement de chaque règle de purge
- **Remplace** : [ADR-0041](archive/0041-conservation-des-donnees-journalisees.md), [ADR-0049](archive/0049-isolement-des-regles-de-purge.md)
- **Remplacé par** : —
- **Précise** : [ARCH-0053](ARCH-0053-serveur-monolithe-modulaire-noyau-commun-traitements-de-fond.md) (traitements planifiés, contenu du noyau commun, aucune erreur imprévue absorbée), arc42 §8.5 (frontières d'erreur)

## Context

- Les journaux (refus d'accès, appels MCP, appels IA), les échecs (avis mis à l'écart, imports refusés), les traces d'exploitation (synchronisations, tentatives, événements) et une partie du contenu collecté (versions d'avis, actualités, opportunités) grossissent sans limite. Seul l'historique d'activité des projets est purgé (`PurgeActivite`). Constats AUD-SEC-03 et AUD-PER-18 de l'audit du 2026-11-21.
- Les journaux conservent des sujets OIDC sans limite de durée, contraire à la minimisation des données.
- Chaque table a un module propriétaire (arc42 §5.3.1). Le noyau commun ne nomme aucune table ([ARCH-0053](ARCH-0053-serveur-monolithe-modulaire-noyau-commun-traitements-de-fond.md)).
- Le NAS a un stockage et une mémoire limités ([GEN-0026](GEN-0026-hebergement-synology.md)).
- EXP-17 exige que l'échec de la purge d'une table n'empêche pas celle des autres ; EXP-24 exige, sur une erreur imprévue, que les unités suivantes soient traitées puis que l'exécution finisse en échec visible ; EXP-25 exige une seule pile journalisée.
- arc42 §8.5, règle 2 des frontières d'erreur (« isoler puis relancer », décision du porteur du 2026-11-24), s'applique aux boucles planifiées sur des unités indépendantes par `observabilite.ErreursImprevues`.

### Critères de décision

1. Chaque table de journal, d'échec ou d'historique a une durée de conservation réglable.
2. Le propriétaire d'une table garde la seule connaissance de son SQL.
3. Une table ajoutée plus tard ne peut pas échapper à la décision sans qu'un test échoue.
4. Aucune dépendance ni aucun service de plus ([GEN-0062](GEN-0062-produit-ouvert-licence-et-titularite.md)).
5. Une règle en erreur, quelle que soit l'erreur, n'empêche pas les règles suivantes de s'exécuter (EXP-17).
6. Aucune erreur imprévue absorbée : l'exécution finit en échec visible dans son contrôle de santé (EXP-15, EXP-24).
7. Une seule pile journalisée par erreur (EXP-25).
8. Même forme que les autres frontières d'erreur du serveur (arc42 §8.5).

### Alternatives

- **Une tâche planifiée par module** — horaires et réglages multipliés, complétude dispersée. Étudiée à l'époque (ADR-0041).
- **Partitionnement par date** — suppression instantanée d'une partition, mais extension ou maintenance manuelle des partitions et migrations lourdes, sans besoin mesuré. Étudiée à l'époque (ADR-0041).
- **Remontée immédiate de l'erreur imprévue d'une règle** — la première erreur imprévue arrête l'exécution au plus tôt, mais une règle fautive empêche la purge de toutes les règles qui la suivent dans l'ordre des noms, chaque jour, jusqu'à correction ; contraire à EXP-17 et EXP-24. Étudiée à l'époque (ADR-0049, constat AUD-QUA-32 de l'audit du 2026-12-05).

## Decision

Un module technique `conservation` porte un contrat implémenté par chaque module et une tâche planifiée unique ; chaque règle y est une unité isolée.

1. Le module technique `io.argos.conservation` ne dépend d'aucun module métier. Il porte le contrat `RegleConservation` (nom stable, durée réglable, suppression des lignes antérieures à une limite), la tâche planifiée `argos-purge-conservation` (`cron` réglable, `concurrentExecution = SKIP`, méthode testable qui reçoit l'instant) et la suppression par lots.
2. Chaque module déclare, par un bean CDI, une règle par table ou groupe de tables liées dont il est propriétaire. Le SQL de chaque règle épargne les lignes encore utiles : traitement en cours, version courante, ligne citée.
3. La durée de chaque règle se règle par `argos.conservation.<règle>` (durée ISO-8601). La suppression procède par lots autonomes, hors transaction JTA.
4. Chaque règle de conservation est une unité isolée de la tâche `argos-purge-conservation`, au sens de la règle 2 des frontières d'erreur d'arc42 §8.5 : la tâche l'applique par `ErreursImprevues.isolerHorsTransaction`.
   - Une panne d'accès à la base (`commun.ErreurBase`) comme une erreur imprévue est journalisée au niveau erreur avec sa cause et comptée dans `argos_purges_echecs_total{regle}` ; le bilan de la règle est en échec et la règle suivante s'exécute.
   - L'erreur imprévue est retenue. La méthode testable rend le bilan de chaque règle et les erreurs retenues ; le point d'entrée `@Scheduled` relance la première, les suivantes en erreurs supprimées, signalée comme déjà journalisée.
   - La vérification de configuration au démarrage (durée absente ou non positive, nom en double) reste une erreur de démarrage, hors de la boucle.
5. Un test d'architecture tient la liste fermée des tables de journal, d'échec ou d'historique, avec la règle qui purge chacune ou la raison de son exclusion. Une table nouvelle du schéma absente de cette liste le fait échouer.
6. Les historiques métier attachés à une entité vivante (transitions d'un impact, historiques des standards et des fiches) disparaissent avec leur entité ; ils ne sont pas purgés par durée.
7. Restent sans durée, parce qu'elles portent une idempotence ou une décision humaine : les alertes immédiates envoyées, les rappels et annonces du radar, les impacts écartés ou résolus par un utilisateur.
8. `PurgeActivite` reste une tâche distincte : durée en mois, deux tables liées.

## Do's and Don'ts

### Do
- Déclarer, dans le module propriétaire d'une table de journal, d'échec ou d'historique, une règle `RegleConservation` par bean CDI.
- Classer toute table ajoutée par une migration dans la liste fermée du test d'architecture, avec sa règle ou la raison de son exclusion.
- Régler la durée par `argos.conservation.<règle>` en durée ISO-8601.
- Appliquer chaque règle par `ErreursImprevues.isolerHorsTransaction` et compter son échec dans `argos_purges_echecs_total{regle}`.
- Donner un index B-tree aux colonnes d'une clé étrangère qui référence une table purgée.
- Faire épargner par le SQL de chaque règle les lignes encore utiles (traitement en cours, version courante, ligne citée).

### Don't
- Ne pas faire dépendre `io.argos.conservation` d'un module métier.
- Ne pas nommer une table dans le noyau commun.
- Ne pas supprimer par un SQL étranger les lignes d'une table dont un autre module est propriétaire.
- Ne pas absorber une erreur imprévue d'une règle ni laisser une règle en erreur arrêter les suivantes.
- Ne pas purger par durée les historiques métier attachés à une entité vivante, ni les alertes immédiates envoyées, rappels et annonces du radar, impacts écartés ou résolus par un utilisateur.

## Consequences

### Positive
- Le volume des journaux et des échecs est borné par la durée réglée.
- Les sujets OIDC des journaux disparaissent à l'échéance.
- Un horaire, une métrique, un journal ; la propriété des tables est respectée ; la complétude est vérifiable.
- Une règle fautive ne laisse pas grossir les tables des règles suivantes.
- L'exploitant voit l'échec par règle (métrique) et l'exécution en échec (contrôle `tache-argos-purge-conservation`).

### Negative
- Les données purgées sont perdues : une enquête plus ancienne que la durée réglée n'est plus possible.
- Une garde de règle (« ligne citée ») peut demander un index sur la table qui cite.
- Un module de plus dans la liste fermée des modules.
- Une erreur systématique d'une règle fait échouer chaque exécution quotidienne jusqu'à sa correction, les autres règles ayant purgé.

### Risks
- Une table ajoutée sans règle ni exclusion déclarée : le test de complétude échoue.
- Une clé étrangère vers une table purgée sans index ralentit la suppression : un test l'attrape.

## Compliance and Enforcement

### Automated Enforcement
- `argos-server/src/test/java/io/argos/architecture/ConservationCompleteTest.java` (EXP-17) : chaque table du schéma est classée, soit parmi les tables de journal, d'échec ou d'historique avec sa règle ou la raison de son exclusion, soit parmi les données de référence ou de travail ; une table non classée fait échouer le test.
- `argos-server/src/test/java/io/argos/architecture/IndexClesEtrangeresPurgeesTest.java` (EXP-17-S8, AUD-PER-39) : toute clé étrangère vers une table de la liste fermée a un index B-tree valide mené par ses colonnes.
- `argos-server/src/test/java/io/argos/conservation/PurgesConservationTest.java` (EXP-17-S4, EXP-17-S7) : règles appliquées dans l'ordre de leurs noms ; une règle en panne d'accès à la base ou en erreur imprévue n'empêche pas la suivante ; échec compté par règle, pile journalisée une fois, erreur relancée par le bilan ; durée absente ou nulle refusée.
- `argos-server/src/test/java/io/argos/conservation/ConservationTest.java` et les tests de règle par module (`ConservationAlertesTest`, `ConservationEntitesTest`, `ConservationImpactsResolusTest`, `ConservationVersionsAvisTest`) : lignes échues supprimées, lignes récentes et lignes encore utiles conservées.
- `argos-server/src/test/java/io/argos/architecture/ModuleBoundariesTest.java` : `conservation` est un module transverse sans dépendance métier.
- `argos-server/src/test/java/io/argos/architecture/CapturesEtatIllegalTest.java` : aucune classe de `io.argos` ne capture `IllegalStateException` hors de la frontière commune.

### Manual Enforcement
- La revue vérifie que la tâche `argos-purge-conservation` figure dans l'inventaire des frontières d'arc42 §8.5.
- La revue vérifie qu'une règle nouvelle ou modifiée épargne les lignes encore utiles et que sa durée est réglable.

## References

- Exigences : EXP-17 (S4, S7, S8), EXP-24, EXP-25, EXP-26, ACC-15.
- Scénarios qualité : arc42 §10.
- Diagrammes : `openspec/changes/archive/2026-11-27-retenir-importer-et-paginer/design.md` (DC-1, DC-2), `openspec/changes/archive/2026-12-09-fiabiliser-purges-conservation/design.md` (DC-1).
- Changement OpenSpec : `fiabiliser-purges-conservation` ; constat AUD-QUA-32.
- Fichiers source : `argos-server/src/main/java/io/argos/conservation/`, `argos-server/src/main/java/io/argos/conservation/PurgesConservation.java`.
- Remplace : [ADR-0041](archive/0041-conservation-des-donnees-journalisees.md), [ADR-0049](archive/0049-isolement-des-regles-de-purge.md) · Remplacé par : —
