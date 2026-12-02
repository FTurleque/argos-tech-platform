# Conception : Indexer les purges de conservation et borner les versions d'avis, les alertes et les impacts résolus

**Niveau de conception** : complète — migration V31, trois règles de suppression qui doivent préserver des invariants d'idempotence (ALR-03, COR-07, COL-03) et une exigence existante modifiée (COR-11) (proposal.md, « Conception requise »).

## Contexte technique

- [DÉCISION — porteur du projet, 2026-11-29, Q-1 à Q-5] Versions d'avis anciennes conservées 365 jours, âge seul (D2) ; alertes : option (a), immédiates `ANNULEE` et résumés avec leurs éléments après 180 jours (D3) ; impacts résolus par le système conservés 365 jours, COR-11 consultable pendant cette durée (D4). Réglages : `argos.conservation.versions-avis=P365D`, `argos.conservation.alertes=P180D`, `argos.conservation.impacts-resolus=P365D`.
- [EXISTANT] Module technique `conservation` (ADR-0041, Proposé) : contrat `RegleConservation` (nom, `purger(limite)`), tâche `argos-purge-conservation` (cron `argos.conservation.cron`, 04:45), `SuppressionParLots` (lots de `argos.conservation.taille-lot` = 5 000, instruction autonome par lot, boucle tant qu'un lot est plein, `SuppressionParLots.java:40-43`), `RegleParHorodatage` (gabarit `DELETE FROM t WHERE id IN (SELECT id FROM t WHERE col < ? LIMIT ?)`, `:18`). Durées : `argos.conservation.<règle>` dans `application.properties:257-267`.
- [EXISTANT] Colonnes comparées sans index utilisable : `ingestion_failure.received_at` et `ops_event.occurred_at` (`ConservationCollecte.java:70`, `:79`), `inventory_import_failure.received_at` (`ConservationEchecsImport.java:15`), `opportunite.recu_le` quand `date_limite IS NULL` (`ConservationOpportunites.java:43-44`), et `sync_run.finished_at` (`ConservationCollecte.java:24-37`, index existants `sync_run_source_state`, `sync_run_one_running`, V3). Les index V27 (`ingestion_failure_source`, `ops_event_source`, `inventory_import_failure_projet`) ont la date en deuxième colonne.
- [EXISTANT] `signal_version` (V3:93-103, V18) : `signal.current_version_id` la référence (contrainte différée) ; `project_impact.signal_version_id` la référence sans cascade ni index (V5:8) ; `SignalRecorder` cherche une version existante par `normalized_hash` ou `content_hash` (`SignalRecorder.java:194`) ; `SignalQueries.versions` restitue l'historique (`:129-132`).
- [EXISTANT] `alerte` (V8, V20) : natures `IMMEDIATE`, `DAILY`, `WEEKLY` ; états `EN_ATTENTE`, `ENVOYEE`, `EN_ECHEC`, `ANNULEE` ; clé `alerte_immediate_uk (signal_id, compte_id, canal) WHERE nature = 'IMMEDIATE'` ; `MoteurAlertes.creerImmediates` rétablit une alerte `ANNULEE` par `ON CONFLICT … DO UPDATE … WHERE alerte.etat = 'ANNULEE'` et ne fait rien pour une alerte déjà envoyée (`MoteurAlertes.java:389-399`). `resume_element.alerte_id` → `alerte (id) ON DELETE SET NULL`, sans index hors `resume_element_en_attente … WHERE alerte_id IS NULL` (V8:56-59).
- [EXISTANT] `project_impact` : état `RESOLU` posé par le système (`actor_system = true`) ou par un utilisateur (COR-10) ; historique `project_impact_transition` (`ON DELETE CASCADE`, index `(impact_id, occurred_at, id)`, V20:64-80) ; unicité du triplet signal, projet, composant (COR-07).
- [EXISTANT] `ConservationCompleteTest` tient la liste fermée : `signal_version`, `alerte` exclues (`:47-48`), `project_impact` en données de référence (`:59`).

## Exigences couvertes

| Exigence | Section(s) de conception | Diagramme(s) |
|---|---|---|
| EXP-17 (S6) | Persistance ; D1, D5 | — |
| EXP-26 | Traitements ; D2, D3, D4 ; INV-1 à INV-5 ; Réglages | DC-1 |
| COR-11 (modifiée) | D4 | DC-1 |

## Objectifs et non-objectifs

**Objectifs :**
- Chaque lot de chaque règle trouve ses lignes par un index.
- `signal_version`, `alerte` et `project_impact` résolus ont une règle de conservation, sans rompre ALR-03, COR-07 ni COL-03-S2.

**Non-objectifs :**
- Compacter des lignes : contrat de suppression seulement ; option (b) de Q-4 écartée [DÉCISION — porteur du projet, 2026-11-29, Q-4].
- Changer l'ordre, la cadence ou la métrique de la tâche de purge.
- Purger `resume_element` en attente, les historiques métier, les impacts `écarté`.

## Composants impactés, responsabilités et frontières

| Composant | Responsabilité dans ce changement | Ne doit pas | Statut |
|---|---|---|---|
| `conservation` | Inchangé : applique les règles déclarées | Nommer une table (ADR-0037) | existant |
| signal | Règle `versions-avis` | Supprimer la version courante, précédente ou citée | modifié |
| alerting | Règle `alertes` (alertes et éléments de résumé envoyés) | Supprimer une alerte immédiate envoyée ou en attente | modifié |
| impact-engine | Règle `impacts-resolus` | Supprimer un impact `écarté` ou résolu par un utilisateur | modifié |
| source-ingestion, inventory | Aucune ligne de code ; leurs purges profitent des index V31 | — | existant |

## Modèle de domaine et invariants

Aucun changement du modèle. Invariants testables :

- **INV-1** — Après purge, chaque avis garde sa version courante, sa version de numéro immédiatement inférieur s'il en a une, chaque version citée par un impact et chaque version collectée depuis moins de la durée réglée (365 jours par défaut) ; aucune autre version n'est gardée au titre d'un nombre fixe (EXP-26-S1, S2).
- **INV-2** — Aucune alerte immédiate `ENVOYEE`, `EN_ATTENTE` ou `EN_ECHEC` n'est supprimée (EXP-26-S3, ALR-03).
- **INV-3** — Un élément de résumé n'est jamais remis « en attente » par la purge : il est supprimé avec l'alerte de résumé qui l'a envoyé (EXP-26-S4).
- **INV-4** — Seul un impact `RESOLU` dont la dernière transition est une résolution par le système, antérieure à la limite, est supprimé ; son historique part avec lui (EXP-26-S5).
- **INV-5** — La suppression d'un impact ne casse pas COR-07 : une nouvelle corrélation crée au plus un impact par triplet (EXP-26-S6).

## Traitements et interactions

### DC-1 — Lignes supprimables par les trois nouvelles règles (organigramme, cible ; EXP-26, COR-11)

Question : quelle ligne chaque règle supprime-t-elle, et laquelle épargne-t-elle ?

```mermaid
flowchart TD
    V["version d'avis"] --> V1{"courante, précédente ou citée par un impact ?"}
    V1 -- oui --> GV["conservée"]
    V1 -- non --> V2{"collectée avant la limite ?"}
    V2 -- non --> GV
    V2 -- oui --> SV["supprimée"]
    A["alerte"] --> A1{"immédiate ?"}
    A1 -- oui --> A2{"ANNULEE ?"}
    A2 -- non --> GA["conservée (ALR-03)"]
    A2 -- oui --> A3{"créée avant la limite ?"}
    A1 -- non --> A4{"ENVOYEE ou ANNULEE ?"}
    A4 -- non --> GA
    A4 -- oui --> A3
    A3 -- non --> GA
    A3 -- oui --> SA["supprimée, avec ses éléments de résumé"]
    I["impact"] --> I1{"RESOLU par le système en dernière transition ?"}
    I1 -- non --> GI["conservé (écarté, résolu par un utilisateur, actif)"]
    I1 -- oui --> I2{"transition antérieure à la limite ?"}
    I2 -- non --> GI
    I2 -- oui --> SI["supprimé, avec son historique"]
```

Explication : chaque branche « supprimée » correspond à la sous-requête `SELECT … LIMIT ?` de la règle, exécutée par `SuppressionParLots`. Les gardes sont dans la requête (ADR-0041 : « le SQL de chaque règle épargne les lignes encore utiles »).

### Requêtes proposées (à affiner à l'implémentation)

- `versions-avis` : `DELETE FROM signal_version WHERE id IN (SELECT v.id FROM signal_version v JOIN signal s ON s.id = v.signal_id WHERE v.collected_at < ? AND v.id <> s.current_version_id AND v.version_no < (SELECT max(o.version_no) FROM signal_version o WHERE o.signal_id = v.signal_id) - 1 AND NOT EXISTS (SELECT 1 FROM project_impact i WHERE i.signal_version_id = v.id) LIMIT ?)`. « Précédente » = numéro immédiatement inférieur au maximum ; aucune « N dernières versions » [DÉCISION — porteur du projet, 2026-11-29, Q-5].
- `alertes` : supprimer d'abord les `resume_element` dont l'alerte est supprimable, puis les alertes (`nature <> 'IMMEDIATE' AND etat IN ('ENVOYEE','ANNULEE')` ou `nature = 'IMMEDIATE' AND etat = 'ANNULEE'`, `cree_le < ?`), deux suppressions par lots comme `Synchronisations` (tentatives puis traitements).
- `impacts-resolus` : `DELETE FROM project_impact WHERE id IN (SELECT i.id FROM project_impact i WHERE i.state = 'RESOLU' AND i.updated_at < ? AND EXISTS (SELECT 1 FROM (SELECT t.actor_system, t.to_state, t.occurred_at FROM project_impact_transition t WHERE t.impact_id = i.id ORDER BY t.occurred_at DESC, t.id DESC LIMIT 1) d WHERE d.actor_system AND d.to_state = 'RESOLU' AND d.occurred_at < ?) LIMIT ?)`.

## États et transitions

Non applicable — aucun cycle de vie modifié ; la purge retire une ligne à l'état terminal temporaire `résolu` (COR-11 modifiée).

## Contrats d'interface

Aucun schéma OpenAPI ni MCP modifié. Effets visibles : historique d'un avis (`GET /api/v1/signals/{id}` et ses versions) réduit aux versions conservées ; impacts `résolu` d'un projet (`GET /api/v1/projects/{id}/impacts?etat=RESOLU`) réduits à ceux qui ne sont pas échus ; liste des alertes d'un compte (`ConsultationAlertes`) sans les alertes purgées.

## Persistance et intégrité

Migration **V31** `V31__index_purges_conservation.sql` (index seulement, aucune donnée ni droit modifié) :

| Index proposé | Sert | Constat |
|---|---|---|
| `ingestion_failure (received_at)` | `avis-mis-a-l-ecart` | AUD-PER-34 |
| `ops_event (occurred_at)` | `evenements-exploitation` | AUD-PER-34 |
| `inventory_import_failure (received_at)` | `echecs-import` | AUD-PER-34 |
| `opportunite (recu_le) WHERE date_limite IS NULL` | `opportunites` (avec `opportunite_date_limite`) | AUD-PER-34 |
| `sync_run (finished_at) WHERE state IN ('SUCCEEDED','FAILED')` | `synchronisations` | critère du sprint 4 (colonne filtrée non citée par l'audit) |
| `signal_version (collected_at)` | `versions-avis` | AUD-PER-35 |
| `project_impact (signal_version_id)` | garde « citée » et contrôle de clé étrangère à la suppression d'une version | AUD-PER-35 |
| `alerte (cree_le) WHERE nature <> 'IMMEDIATE' OR etat = 'ANNULEE'` | `alertes` | AUD-PER-35 |
| `resume_element (alerte_id) WHERE alerte_id IS NOT NULL` | suppression des éléments d'une alerte, contrôle `ON DELETE SET NULL` | AUD-PER-35 |
| `project_impact (updated_at) WHERE state = 'RESOLU'` | `impacts-resolus` | AUD-PER-35 |

Création par `CREATE INDEX` simple, comme V27 (Flyway transactionnel) ; si la mesure montre un verrou trop long sur la base du NAS, `CREATE INDEX CONCURRENTLY` hors transaction est une option (Q de conception ci-dessous). Retour arrière : migration suivante qui supprime ces index (arc42 §8.7).

### Réglages de conservation

| Réglage | Valeur par défaut | Règle | Statut |
|---|---|---|---|
| `argos.conservation.versions-avis` | `P365D` | `versions-avis` (module `signal`) | [DÉCISION — porteur du projet, 2026-11-29, Q-1] |
| `argos.conservation.alertes` | `P180D` | `alertes` (module `alerting`) | [DÉCISION — porteur du projet, 2026-11-29, Q-2] |
| `argos.conservation.impacts-resolus` | `P365D` | `impacts-resolus` (module `impact`) | [DÉCISION — porteur du projet, 2026-11-29, Q-3] |

Déclarés dans `application.properties` avec les autres durées `argos.conservation.<règle>` (`:257-267`), au format ISO-8601 des réglages existants.

## Transactions, concurrence et idempotence

- Chaque lot est autonome (ADR-0041). Une corrélation concurrente peut citer une version entre la sélection et la suppression : la clé étrangère `project_impact.signal_version_id` refuse alors la suppression du lot ; l'erreur d'accès à la base est journalisée et comptée (EXP-17-S4), le lot suivant reprend au prochain passage. Une variante qui verrouille (`FOR UPDATE SKIP LOCKED`) est à évaluer à l'implémentation.
- ALR-03 : seule l'alerte immédiate `ANNULEE` est supprimée ; or `creerImmediates` la rétablit déjà en nouvelle alerte en attente : la supprimer ne change pas ce qu'un nouvel événement produit (INV-2).
- Résumés : supprimer `resume_element` avec son alerte libère la clé `(compte_id, signal_id, frequence, canal)` ; un avis déjà cité pourra l'être de nouveau dans un résumé futur s'il produit un nouvel événement, conséquence acceptée [DÉCISION — porteur du projet, 2026-11-29, Q-4] (EXP-26-S7).
- Impacts : la suppression libère le triplet ; une nouvelle corrélation crée un impact `ouvert` (INV-5, EXP-26-S6).

## Sécurité et isolation

Les règles s'exécutent comme les règles existantes (rôle technique de la tâche, hors RLS de l'appelant). Aucune donnée n'est exposée ; la purge réduit la durée de conservation de contenus envoyés (alertes).

## Gestion des erreurs et reprise

Inchangée (EXP-17-S4) : erreur d'accès à la base → journalisée, comptée `argos_purges_echecs_total{regle}`, règle suivante exécutée ; reprise au passage suivant.

## Observabilité

Métriques existantes étiquetées par les nouvelles règles (`argos_purges_lignes_total{regle="versions-avis"|"alertes"|"impacts-resolus"}`).

## Performance et stratégie de mesure

- Aucune cible chiffrée de durée de purge dans les sources : la première purge est mesurée et consignée (tâche 7.2), sans cible.
- Preuve par plan d'exécution : chaque test de règle exécute `EXPLAIN` sur la sous-requête de sélection d'un lot et refuse un `Seq Scan` sur la table purgée (EXP-17-S6), sur une table remplie et analysée (`ANALYZE`) pour que le planificateur choisisse l'index.
- Mesure de la première purge sur le jeu volumineux (`e2e/resultats/performance/`, 500 000 impacts) : durée et lignes supprimées consignées.

## Compatibilité, migration et retour arrière

Déploiement : V31 appliquée au démarrage ; les nouvelles règles s'exécutent à la purge suivante avec leurs durées par défaut (`versions-avis=P365D`, `alertes=P180D`, `impacts-resolus=P365D`), déclarées avec un commentaire dans `application.properties`. La première purge rattrape l'historique par lots : versions et impacts résolus de plus d'un an, alertes purgeables de plus de six mois ; la note de version l'annonce. Retour arrière des règles : régler leur durée à une valeur très longue (pas d'interrupteur proposé) ou revenir au commit précédent ; les lignes supprimées ne reviennent qu'en restaurant une sauvegarde (EXP-04).

## Décisions, alternatives et compromis

### D1 — Index sur la colonne comparée plutôt que réécriture des purges

- **Statut** : [PROPOSITION]
- **Choix** : index V31 listés ci-dessus.
- **Justification** : la sous-requête reste celle du gabarit commun ; un index d'une colonne est peu coûteux à l'écriture de tables de journal.
- **Alternatives écartées** : réécrire les purges par source (`source_id` en tête des index V27) — multiplie les requêtes et ne couvre pas `opportunite` ; partitionnement — écarté par ADR-0041.
- **Compromis** : écritures un peu plus coûteuses sur les tables de journal.
- **ADR** : non : décision locale (application d'ADR-0041).

### D2 — Versions d'avis : âge et gardes, sans nombre fixe

- **Statut** : [DÉCISION — porteur du projet, 2026-11-29, Q-1 et Q-5] ; requête [PROPOSITION]
- **Choix** : garder courante, précédente, citées ; supprimer les autres collectées il y a plus de 365 jours (`argos.conservation.versions-avis=P365D`) ; âge seul.
- **Justification** : satisfait COL-03-S2 ; une version citée ne peut pas partir (clé étrangère) et documente un impact.
- **Alternatives écartées** : N dernières versions — écartée [DÉCISION — porteur du projet, 2026-11-29, Q-5] ; tout garder — constat AUD-PER-35.
- **Compromis** : un avis qui revient à un ancien contenu purgé crée une nouvelle version (le dédoublonnage de `SignalRecorder` ne la retrouve plus) ; historique à trous dans `version_no`.
- **ADR** : non : décision locale.

### D3 — Alertes : ne purger que ce qui ne porte pas l'idempotence

- **Statut** : [DÉCISION — porteur du projet, 2026-11-29, Q-2 et Q-4] ; requête [PROPOSITION]
- **Choix** : option (a) de Q-4 : alertes immédiates `ANNULEE` et résumés (`ENVOYEE`, `ANNULEE`) avec leurs éléments, créés il y a plus de 180 jours (`argos.conservation.alertes=P180D`).
- **Justification** : ALR-03 est une [EXIGENCE] ; l'alerte immédiate `ANNULEE` est déjà rétablie par le moteur ; les éléments de résumé sont supprimés avec leur alerte pour ne pas être renvoyés (écart de la proposition).
- **Alternatives écartées** : (b) compacter le contenu des alertes immédiates envoyées — écartée [DÉCISION — porteur du projet, 2026-11-29, Q-4] : étendrait le contrat `RegleConservation` (révision d'ADR-0041) ; (c) supprimer aussi les alertes immédiates envoyées — écartée [DÉCISION — porteur du projet, 2026-11-29, Q-4] : rompt ALR-03.
- **Compromis** : les alertes immédiates envoyées restent sans limite (une par avis, compte et canal) ; un avis déjà cité dans un résumé purgé peut être cité de nouveau.
- **ADR** : non : ADR-0041 appliqué sans révision.

### D4 — Impacts : seulement les résolutions du système

- **Statut** : durée [DÉCISION — porteur du projet, 2026-11-29, Q-3] ; critère et requête [PROPOSITION]
- **Choix** : dernière transition `RESOLU` par le système, antérieure de plus de 365 jours (`argos.conservation.impacts-resolus=P365D`) ; COR-11 modifiée : impact consultable pendant cette durée.
- **Justification** : un impact `écarté` ou résolu par un utilisateur porte une décision humaine ; le supprimer laisserait la recorrélation recréer un impact `ouvert` (COR-07) et perdre cette décision. Un impact résolu par le système ne revient que s'il est de nouveau vérifié (COR-11-S5 → EXP-26-S6).
- **Alternatives écartées** : archiver dans une autre table — déplace le volume sans le borner ; purger aussi les `écarté` — rouvrirait des impacts motivés.
- **Compromis** : l'historique d'un impact purgé puis revenu est perdu.
- **ADR** : non : décision locale ; ADR-0041 (traçabilité) à compléter.

### D5 — Preuve par plan d'exécution dans les tests

- **Statut** : [PROPOSITION]
- **Choix** : `EXPLAIN (FORMAT JSON)` de la sous-requête de lot, refus d'un `Seq Scan` sur la table purgée.
- **Justification** : action d'AUD-PER-34 ; garde contre une régression d'index.
- **Alternatives écartées** : mesure de durée — instable en CI.
- **Compromis** : dépend des statistiques ; le test remplit et analyse la table.
- **ADR** : non.

## Risques

- Suppression concurrente d'une version citée → clé étrangère, lot en échec compté, reprise (Transactions).
- Première purge longue sur une base ancienne → lots autonomes, cadence nocturne ; mesure sur le jeu volumineux.
- Première purge volumineuse après déploiement (un an d'impacts résolus, six mois d'alertes) → lots autonomes ; durées tranchées [DÉCISION — porteur du projet, 2026-11-29, Q-1 à Q-3] annoncées dans la note de version.

## Écarts code / tests / specs / documentation

- Motif d'exclusion de `signal_version` dans `ConservationCompleteTest` plus large que COL-03-S2 → remplacé par la règle `versions-avis`.
- COR-11 « conserver consultable » sans durée → modifiée dans ce changement.
- `resume_element.alerte_id ON DELETE SET NULL` remettrait un élément envoyé « en attente » → les éléments sont supprimés avant leur alerte (D3).
- arc42 §8 (« Règles : … ») et fiche `exploitation-plateforme` ne listent pas les nouvelles règles → tâches documentaires.

## Stratégie de vérification

| Exigence / scénario | Niveau de test | Moyen de preuve | État |
|---|---|---|---|
| EXP-17-S6 | intégration | `EXPLAIN` dans le test de chaque règle (`ConservationTest`) | à écrire |
| EXP-26-S1, S2 | intégration | test de `versions-avis` | à écrire |
| EXP-26-S3 | intégration | purge puis recorrélation, aucune seconde alerte | à écrire |
| EXP-26-S4 | intégration | test de `alertes` : éléments de résumé non renvoyés, annulée de 30 jours conservée | à écrire |
| EXP-26-S7 | intégration | test de `alertes` : avis cité de nouveau après purge du résumé, alerte immédiate non réémise | à écrire |
| EXP-26-S5 | intégration | test de `impacts-resolus` | à écrire |
| EXP-26-S6, COR-11-S1 | intégration | purge puis corrélation, un seul impact | à écrire |
| complétude | architecture | `ConservationCompleteTest` mis à jour | à adapter |

## Documentation durable impactée

- `/docs/specifications/exploitation-plateforme.md` (EXP-17-S6, EXP-26), `/docs/specifications/correlation-impact.md` (COR-11), `/docs/specifications/collecte-avis-securite.md` (historique des versions), `/docs/specifications/alertes-digests.md` (conservation des alertes et résumés).
- arc42 §8 (`/docs/architecture/arc42/08-concepts-transverses.md`, paragraphe conservation : règles et index), ADR-0041 (traçabilité : EXP-26), `application.properties` (réglages commentés).

## Questions ouvertes

- Création des index V31 en `CONCURRENTLY` (hors transaction Flyway) si la mesure montre un verrou trop long sur le NAS : ne change ni les specs ni les tâches.
- Cible de durée de la purge quotidienne : aucune source ; non bloquante.
