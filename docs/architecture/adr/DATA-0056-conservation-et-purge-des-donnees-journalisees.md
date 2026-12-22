---
id: DATA-0056
title: "Conservation des données journalisées et purge isolée par règle"
domain: data
rules: false
---

# Conservation des données journalisées et purge isolée par règle

## Context

Les journaux (refus d'accès, appels MCP et IA), les échecs de collecte et d'import, les traces d'exploitation et une partie du contenu collecté grossissent sans limite, sur un NAS au stockage borné (AUD-PER-18). Certains journaux gardent des identifiants de personnes sans durée, ce que la minimisation des données interdit (AUD-SEC-03).

Chaque table a un module propriétaire, et le noyau commun ne nomme aucune table ([ARCH-0053](ARCH-0053-serveur-monolithe-modulaire-noyau-commun-traitements-de-fond.md)). La purge d'une table ne doit pas empêcher celle des autres (EXP-17).

### Critères de décision

1. Une table ajoutée plus tard ne peut pas échapper à la décision (critère décisif).
2. Chaque table concernée a une durée réglable.
3. Le propriétaire d'une table reste seul à connaître son SQL.
4. Une règle en erreur n'arrête pas les suivantes, et aucune erreur n'est absorbée.
5. Aucune dépendance ni aucun service de plus.

### Alternatives

- **Une tâche planifiée par module** — horaires et réglages multipliés, complétude invérifiable. Étudiée à l'époque (ADR-0041).
- **Partitionnement par date** — suppression instantanée, mais partitions à maintenir et migrations lourdes sans besoin mesuré. Étudiée à l'époque (ADR-0041).
- **Arrêt à la première erreur imprévue** — une règle fautive bloque chaque jour toutes les suivantes. Étudiée à l'époque (ADR-0049, AUD-QUA-32).

## Decision

**Statut : acceptée (2026-12-19).** Porteur du projet ; consolide ADR-0041 (2026-11-29) et ADR-0049 (2026-12-05).

Chaque module déclare ses règles de purge, une tâche unique les applique une par une, et un test refuse toute table non classée. C'est ce test qui garantit qu'aucune table n'est oubliée.

1. **Contrat.** Un module implémente `RegleConservation` pour chaque table, ou groupe de tables liées, dont il est propriétaire. Son SQL épargne les lignes encore utiles : traitement en cours, version courante, ligne citée.
2. **Tâche.** `argos-purge-conservation`, du module technique `conservation`, applique les règles par lots, hors transaction longue. Ce module ne dépend d'aucun module métier.
3. **Durée.** Chaque règle se règle par `argos.conservation.<règle>`, en durée ISO-8601. Une durée absente ou non positive empêche le démarrage.
4. **Isolement.** Une règle en erreur est journalisée et comptée, les suivantes s'exécutent, puis la tâche finit en échec visible.
5. **Complétude.** Un test tient la liste fermée des tables : règle de purge, ou raison de son absence.
6. **Exclusions.** L'historique d'une entité vivante disparaît avec elle, pas par durée. Une trace qui porte une idempotence ou une décision humaine est gardée : alertes envoyées, rappels et annonces du radar, impacts écartés ou résolus par une personne.
7. **Activité des projets.** `PurgeActivite` reste une tâche distincte, réglée en mois.

Périmètre : tables de journal, d'échec et d'historique de la base `argos`. Hors périmètre : la valeur des durées, réglée par l'exploitant.

## Do's and Don'ts

### Do
- Classer une nouvelle table dans `ConservationCompleteTest` dans le même changement que sa migration.
- Indexer toute clé étrangère qui référence une table purgée.

### Don't
- Ne pas purger la table d'un autre module.
- Ne pas supprimer une ligne citée par une donnée vivante.
- Ne pas masquer l'échec d'une règle.

## Consequences

### Positive
- Le volume des journaux est borné, et les identifiants de personnes disparaissent à l'échéance.
- Un horaire, une métrique et un journal suffisent à suivre toutes les purges.
- L'exploitant voit quelle règle échoue.

### Negative
- Une enquête plus ancienne que la durée réglée n'est plus possible.
- Une ligne citée peut demander un index sur la table qui la cite.
- Une erreur systématique met la tâche en échec chaque jour jusqu'à sa correction.

### Risks
- Une durée trop courte détruit une donnée utile sans retour. La convenance des durées par défaut reste une question ouverte (arc42 [§8.13](../arc42/08-concepts-transverses.md#813-questions-ouvertes)).
- Un volume que la suppression par lots n'absorbe plus rouvre l'étude du partitionnement.

### Réversibilité
Allonger une durée suffit à garder davantage ; une ligne purgée ne revient que d'une sauvegarde.

## Compliance and Enforcement

### Automated Enforcement
- `argos-server/src/test/java/io/argos/architecture/ConservationCompleteTest.java` : toute table du schéma est classée.
- `argos-server/src/test/java/io/argos/architecture/IndexClesEtrangeresPurgeesTest.java` : index des clés étrangères.
- `argos-server/src/test/java/io/argos/conservation/` : isolement des règles (`PurgesConservationTest`), lignes échues et lignes épargnées (`ConservationTest`).
- `argos-server/src/test/java/io/argos/architecture/ModuleBoundariesTest.java` : `conservation` sans dépendance métier.

### Manual Enforcement
- La revue vérifie qu'une règle épargne les lignes encore utiles et que la raison d'une exclusion est juste.

## References

- Changement OpenSpec : [`retenir-importer-et-paginer`](/openspec/changes/archive/2026-11-27-retenir-importer-et-paginer/design.md), [`fiabiliser-purges-conservation`](/openspec/changes/archive/2026-12-09-fiabiliser-purges-conservation/design.md) ; exigences EXP-17, EXP-24, EXP-25
- Vues arc42 : [§8.5 Résilience](../arc42/08-concepts-transverses.md#85-résilience)
- Étude ou PR : [audit du 2026-11-21](../../project/audits/2026-11-21/findings.md)
- Remplace : [ADR-0041](../../project/history/adr/0041-conservation-des-donnees-journalisees.md), [ADR-0049](../../project/history/adr/0049-isolement-des-regles-de-purge.md) · Remplacé par : —
