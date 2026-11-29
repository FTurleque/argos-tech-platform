# Proposition : Indexer les purges de conservation et borner les versions d'avis, les alertes et les impacts résolus

## Why — Pourquoi

La purge quotidienne (EXP-17, ADR-0041 Proposé) supprime par lots de 5 000 lignes, chaque lot relançant `DELETE … WHERE id IN (SELECT id … WHERE <horodatage> < ? LIMIT ?)`. Sur quatre tables, la colonne comparée n'est pas indexée : `ingestion_failure.received_at`, `ops_event.occurred_at`, `inventory_import_failure.received_at`, `opportunite.recu_le` ; chaque lot parcourt donc la table entière, la plus lourde (`ingestion_failure`) gardant le contenu brut des avis rejetés [EXISTANT — `/docs/audit/2026-11-28/findings.md`, AUD-PER-34]. Par ailleurs, la liste fermée de la conservation exclut trois tables qui croissent sans limite : toutes les versions d'avis (`signal_version`), les alertes (`alerte`) et les impacts résolus (`project_impact`, 450 000 lignes `RESOLU` et 50 000 `ECARTE` dans le jeu de mesure) [EXISTANT — `/docs/audit/2026-11-28/findings.md`, AUD-PER-35]. Le sprint 4 fixe le critère de sortie : chaque colonne filtrée par une purge est indexée ; `signal_version`, `alerte` et les impacts résolus ont une rétention écrite et appliquée [EXIGENCE — `/docs/audit/2026-11-28/sprints.md`, « Sprint 4 »].

## What Changes — Changements

- Migration `V31__index_purges_conservation.sql` : index sur la colonne comparée par chaque purge qui n'en a pas, et sur les gardes des nouvelles règles (EXP-17 modifiée, scénario S6) [PROPOSITION — action d'AUD-PER-34].
- Le test de chaque règle de conservation vérifie que sa suppression ne parcourt pas la table entière (EXP-17-S6) [PROPOSITION — action d'AUD-PER-34].
- Nouvelle règle `versions-avis` (module `signal`) : une version d'avis est supprimée quand elle n'est ni la version courante, ni la version précédente (COL-03-S2), ni citée par un impact, et qu'elle a été collectée il y a plus de 365 jours (`argos.conservation.versions-avis=P365D`), selon l'âge seul, sans « N dernières versions » gardées (EXP-26) [PROPOSITION — action d'AUD-PER-35 ; durée et critère d'âge seul : DÉCISION — porteur du projet, 2026-11-29, Q-1 et Q-5 ; design.md, D2].
- Nouvelle règle `alertes` (module `alerting`) : suppression des seules alertes immédiates `ANNULEE` et des résumés avec leurs éléments, créés il y a plus de 180 jours (`argos.conservation.alertes=P180D`) ; les alertes immédiates envoyées sont conservées (ALR-03 intact) ; un avis déjà cité dans un résumé purgé peut y reparaître (EXP-26) [PROPOSITION — action d'AUD-PER-35, restreinte par ALR-03 ; périmètre et durée : DÉCISION — porteur du projet, 2026-11-29, Q-2 et Q-4, option (a) ; design.md, D3].
- Nouvelle règle `impacts-resolus` (module `impact`) : suppression, avec leur historique, des impacts `résolu` par le système depuis plus de 365 jours (`argos.conservation.impacts-resolus=P365D`) ; jamais un impact `écarté` ni un impact résolu par un utilisateur (EXP-26) [PROPOSITION — action d'AUD-PER-35 ; durée : DÉCISION — porteur du projet, 2026-11-29, Q-3 ; design.md, D4].
- **BREAKING** (comportement) COR-11 : un impact résolu par le système reste consultable pendant la durée de conservation des impacts résolus (365 jours par défaut), et non plus sans limite (COR-11 modifiée) [PROPOSITION ; durée : DÉCISION — porteur du projet, 2026-11-29, Q-3].
- `ConservationCompleteTest` : `signal_version`, `alerte` et `project_impact` passent des exclusions ou des données de référence aux tables purgées, avec leur règle.

## Capabilities — Capacités

### New Capabilities — Nouvelles capacités

Non applicable — chaque comportement complète une capacité existante.

### Modified Capabilities — Capacités modifiées

- `exploitation-plateforme` : EXP-17 modifiée (scénario S6 : purge par l'index de la colonne comparée) ; ajout d'EXP-26 (conservation des versions d'avis, des alertes et des impacts résolus).
- `correlation-impact` : COR-11 modifiée (impact résolu consultable pendant la durée de conservation).

## Périmètre

### Inclus

- Index des purges existantes (AUD-PER-34) et des nouvelles règles, dans la seule migration V31.
- Trois règles de conservation nouvelles, leurs réglages `argos.conservation.versions-avis=P365D`, `argos.conservation.alertes=P180D`, `argos.conservation.impacts-resolus=P365D` [DÉCISION — porteur du projet, 2026-11-29, Q-1 à Q-3], leurs tests, la mise à jour de `ConservationCompleteTest`.
- Mise à jour des fiches `exploitation-plateforme`, `correlation-impact`, `collecte-avis-securite`, `alertes-digests`, d'arc42 §8 (conservation) et d'ADR-0041 (traçabilité) — tâches.

### Exclu

- Acceptation d'ADR-0041 : sprint 5 (AUD-ARC-14) ; ce changement en complète la traçabilité sans changer son statut [EXISTANT — `/docs/audit/2026-11-28/sprints.md`, « Sprint 5 »].
- `resume_element`, `project_impact_transition`, `standard_historique`, `fiche_historique`, `reg_collecte_jour` : exclusions actuelles conservées ; `project_impact_transition` disparaît avec l'impact purgé (`ON DELETE CASCADE`) [EXISTANT — `ConservationCompleteTest.java:49-53`, `V20__etat_traitement_impacts.sql:66`].
- Partitionnement par date : écarté par ADR-0041 (option C).
- Compactage des alertes immédiates envoyées (révision d'ADR-0041) et purge de ces alertes (contraire à ALR-03) : écartés [DÉCISION — porteur du projet, 2026-11-29, Q-4, options (b) et (c)].
- Conservation des « N dernières versions » d'un avis : écartée, l'âge seul s'applique [DÉCISION — porteur du projet, 2026-11-29, Q-5].
- Impacts `écarté` : décision humaine motivée ; leur suppression rouvrirait l'impact à la recorrélation suivante [PROPOSITION — voir design.md, D4].

## Acteurs et parties prenantes

| Acteur | Rôle dans ce changement | Statut |
|---|---|---|
| Exploitant de la plateforme | Règle les trois nouvelles durées (défauts P365D, P180D, P365D) ; voit des purges qui ne parcourent plus les tables | [PROPOSITION] |
| Membre d'un espace | Ne voit plus un impact résolu par le système au-delà de la durée, ni les versions anciennes d'un avis au-delà de la précédente | [PROPOSITION] |
| Destinataire d'alertes | Ne reçoit jamais deux fois une alerte immédiate envoyée (ALR-03) | [EXIGENCE — ALR-03] |
| Porteur du projet | A tranché Q-1 à Q-5 le 2026-11-29 | [DÉCISION] |

## Sources et preuves

| Élément | Statut | Source |
|---|---|---|
| Gabarit de suppression par lots, boucle tant qu'un lot est plein | [EXISTANT] | `argos-server/src/main/java/io/argos/conservation/RegleParHorodatage.java:18` ; `argos-server/src/main/java/io/argos/conservation/SuppressionParLots.java:40-43` |
| Colonnes comparées sans index en tête | [EXISTANT] | `ingestion/ConservationCollecte.java:70`, `:79` ; `inventory/ConservationEchecsImport.java:15` ; `signal/opportunite/ConservationOpportunites.java:43-44` ; index existants `V27__index_requetes_chaudes.sql:18-22` (colonne d'horodatage en deuxième position), `V15__profil_artiste.sql:95` (`date_limite` seule) |
| Exclusions de la liste fermée | [EXISTANT] | `argos-server/src/test/java/io/argos/architecture/ConservationCompleteTest.java:47` (`signal_version`), `:48` (`alerte`), `:56-63` (`project_impact` en données de référence) |
| Impacts résolus qui s'accumulent | [EXISTANT] | `V20__etat_traitement_impacts.sql:54` ; `e2e/resultats/performance/rapport-2026-11-27.json` (RESOLU 450 000, ECARTE 50 000) |
| Version précédente consultable | [PROPOSITION] | COL-03-S2 (`/openspec/specs/collecte-avis-securite/spec.md`) |
| Une alerte par signal, utilisateur et canal | [EXIGENCE] | ALR-03 (`/openspec/specs/alertes-digests/spec.md`) ; clé `alerte_immediate_uk` (`V8__alertes_et_resumes.sql:36`) ; rétablissement d'une alerte `ANNULEE` par `ON CONFLICT … WHERE alerte.etat = 'ANNULEE'` (`alerting/MoteurAlertes.java:393-398`) |
| Impact résolu conservé consultable | [PROPOSITION] | COR-11 (`/openspec/specs/correlation-impact/spec.md`) |
| Version citée par un impact (clé étrangère sans cascade) | [EXISTANT] | `V5__impacts_projet.sql:8` (`signal_version_id … REFERENCES signal_version (id)`) |
| Règles déclarées par module, durée `argos.conservation.<règle>` | [PROPOSITION] | ADR-0041 (Proposé) ; EXP-17 |
| Versions d'avis anciennes conservées 365 jours (P365D), âge seul | [DÉCISION] | porteur du projet, 2026-11-29, Q-1, Q-5 |
| Alertes : immédiates `ANNULEE` et résumés avec leurs éléments, après 180 jours (P180D) ; option (a) | [DÉCISION] | porteur du projet, 2026-11-29, Q-2, Q-4 |
| Impacts résolus par le système conservés 365 jours (P365D) | [DÉCISION] | porteur du projet, 2026-11-29, Q-3 |

## Écarts constatés

- Les preuves d'AUD-PER-34 et d'AUD-PER-35 tiennent sur l'arbre du 2026-11-29, aux lignes citées. Précision : l'index `ingestion_failure_source (source_id, received_at DESC, id DESC)` et ses homologues de V27 portent bien la colonne d'horodatage, mais en deuxième position, inutilisable par un filtre sur la seule date.
- `ConservationCompleteTest` motive l'exclusion de `signal_version` par COL-03-S2 (« la version précédente reste consultable »), alors que COL-03-S2 n'exige que la version précédente et que toutes les versions sont gardées.
- COR-11 exige de « conserver consultable » un impact résolu, sans durée ; une conservation bornée des impacts résolus la contredit : ce changement la modifie plutôt que de laisser deux exigences incompatibles.
- `resume_element.alerte_id` passe à `NULL` quand son alerte est supprimée (`ON DELETE SET NULL`, `V8__alertes_et_resumes.sql:56`) : l'élément redeviendrait « en attente » et serait renvoyé dans le résumé suivant (`resume_element_en_attente`). Purger une alerte de résumé sans traiter ses éléments provoquerait un second envoi : la règle supprime les éléments avec leur alerte (design.md, D3).
- Le contrat `RegleConservation` (ADR-0041) ne prévoit qu'une suppression ; aucune règle ne compacte une ligne.

## Impact

- **Composants** (noms de arc42 §5) : `conservation` (inchangé), signal (règle `versions-avis`), alerting (règle `alertes`), impact-engine (règle `impacts-resolus`), source-ingestion, inventory (index de leurs purges).
- **Contrats d'interface** : aucun changement de schéma OpenAPI ou MCP ; l'historique d'un avis (`SignalQueries.versions`) et la liste des impacts `résolu` d'un projet restituent moins d'éléments anciens.
- **Données et persistance** : migration V31 (index seulement) ; suppressions planifiées dans `signal_version`, `alerte`, `project_impact` et, par cascade, `project_impact_transition`.
- **Sécurité, confidentialité, droits** : aucune donnée nouvelle ; la purge des alertes réduit la durée de conservation des adresses de destination et du contenu envoyé.
- **Exploitation et observabilité** : trois réglages nouveaux (`versions-avis=P365D`, `alertes=P180D`, `impacts-resolus=P365D`), métriques existantes `argos_purges_lignes_total{regle}` et `argos_purges_echecs_total{regle}` étiquetées par les nouvelles règles ; sauvegarde et `VACUUM` plus courts.
- **Documentation durable à mettre à jour** : `/docs/specifications/exploitation-plateforme.md`, `/docs/specifications/correlation-impact.md`, `/docs/specifications/collecte-avis-securite.md`, `/docs/specifications/alertes-digests.md` ; arc42 §8 (paragraphe conservation) et §5.3.1 si la propriété des tables change (non) ; `application.properties`, `.env.example` si les durées sont exposées.
- **ADR** : ADR-0041 (Proposé) appliqué sans révision : le compactage (Q-4, option b) qui en aurait étendu le contrat est écarté [DÉCISION — porteur du projet, 2026-11-29, Q-4].

## Conception requise

Complète — modèle de données (migration V31), trois règles de suppression qui doivent préserver des invariants d'idempotence (ALR-03, COR-07, COL-03) et une exigence existante modifiée.

## Questions ouvertes

Aucune : Q-1 à Q-5 sont tranchées par le porteur du projet le 2026-11-29.

| ID | Question | Réponse consignée | Destinataire |
|---|---|---|---|
| Q-1 | Durée de conservation des versions d'avis anciennes (ni courante, ni précédente, ni citée) ? | tranchée [DÉCISION — porteur du projet, 2026-11-29, Q-1 ; design.md, D2] : 365 jours, `argos.conservation.versions-avis=P365D` (EXP-26-S1, S2) | porteur du projet |
| Q-2 | Durée de conservation des alertes purgeables ? | tranchée [DÉCISION — porteur du projet, 2026-11-29, Q-2 ; design.md, D3] : 180 jours, `argos.conservation.alertes=P180D` (EXP-26-S4) | porteur du projet |
| Q-3 | Durée de conservation des impacts résolus par le système ? | tranchée [DÉCISION — porteur du projet, 2026-11-29, Q-3 ; design.md, D4] : 365 jours, `argos.conservation.impacts-resolus=P365D` ; COR-11 : impact résolu consultable pendant cette durée (EXP-26-S5, COR-11-S1) | porteur du projet |
| Q-4 | Alertes : (a) ne purger que les alertes immédiates `ANNULEE` et les résumés avec leurs éléments, en acceptant qu'un avis déjà cité dans un résumé purgé puisse l'être de nouveau ; (b) compacter aussi le contenu des alertes immédiates envoyées en gardant leur clé ; (c) purger aussi les alertes immédiates envoyées, contre ALR-03 ? | tranchée [DÉCISION — porteur du projet, 2026-11-29, Q-4 ; design.md, D3] : option (a), après 180 jours ; un avis déjà cité dans un résumé purgé peut y reparaître ; ALR-03 intact. Écartées : (b) compactage des envoyées (révision d'ADR-0041), (c) purge de tout (contraire à ALR-03) (EXP-26-S3, S4, S7) | porteur du projet |
| Q-5 | Garder, en plus de la courante et de la précédente, les N dernières versions d'un avis ? | tranchée [DÉCISION — porteur du projet, 2026-11-29, Q-5 ; design.md, D2] : non, l'âge seul s'applique ; aucune « N dernières versions » gardée (EXP-26-S1) | porteur du projet |
