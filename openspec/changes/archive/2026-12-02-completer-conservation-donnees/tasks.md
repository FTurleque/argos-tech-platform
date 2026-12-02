# Tâches : Indexer les purges de conservation et borner les versions d'avis, les alertes et les impacts résolus

## 1. Décisions préalables

- [x] 1.1 Faire trancher par le porteur du projet Q-1 (durée des versions d'avis), Q-2 (durée des alertes), Q-3 (durée des impacts résolus), Q-4 (traitement des alertes) et Q-5 (N dernières versions) — tranchées le 2026-11-29 : versions P365D, âge seul, sans « N dernières versions » (design.md, D2) ; option (a), alertes immédiates `ANNULEE` et résumés avec leurs éléments après P180D, (b) et (c) écartées, ALR-03 intact (D3) ; impacts résolus par le système P365D, COR-11 consultable pendant cette durée (D4) — couvre AUD-PER-35, EXP-26, COR-11 — vérification : réponses datées dans proposal.md

## 2. Index des purges (AUD-PER-34)

- [x] 2.1 Migration `V31__index_purges_conservation.sql` : les dix index de design.md (« Persistance et intégrité »), en-tête citant le changement, EXP-17-S6 et EXP-26 — couvre EXP-17-S6 (D1) — vérification : démarrage Flyway des tests (`mvn verify`) ; `ConservationCompleteTest` passe — preuve (2026-11-30) : dix index et la vue `impact_version_citee_public` (garde « citée », le module `signal` ne dépendant pas d'`impact`, ADR-0037) ; Flyway au démarrage des tests, `ConservationCompleteTest` passe
- [x] 2.2 `ConservationTest` : pour chaque règle existante (`refus-acces`, `appels-mcp`, `appels-ia`, `quotas-ia`, `synchronisations`, `avis-mis-a-l-ecart`, `evenements-exploitation`, `echecs-import`, `actualites`, `opportunites`), `EXPLAIN` de la sous-requête de lot sur une table remplie et analysée, sans `Seq Scan` de la table purgée — couvre EXP-17-S6 (D5) — vérification : `ConservationTest` passe et échoue si l'on retire un index V31 — preuve (2026-11-30) : `conservation/PlansDesPurgesTest` (les treize règles, sous-requête de chaque lot : aucun `Seq Scan` des tables purgées et gardées, index de la colonne comparée employé) ; échoue avec `ops_event_survenu` retiré de V31
- [x] 2.3 Fiche `/docs/specifications/exploitation-plateforme.md` : EXP-17 (scénario S6, [PROPOSITION] `completer-conservation-donnees`) — vérification : `node scripts/verifier-docs.mjs` sans erreur — preuve (2026-11-30) : fiche et `verifier-docs.mjs` sans erreur

## 3. Versions d'avis (AUD-PER-35)

- [x] 3.1 Règle `versions-avis` dans le module `signal` (requête de design.md, gardes INV-1), réglage `argos.conservation.versions-avis=P365D` (Q-1), âge seul sans nombre de versions gardées (Q-5) — couvre EXP-26-S1, S2 (D2) — vérification : test de la règle dans `ConservationTest` (cinq versions de plus de 365 jours dont une citée, version de 100 jours conservée) et son `EXPLAIN` passent — preuve (2026-11-30) : `signal/ConservationVersionsAvisTest` (S1, S2, retour à un contenu antérieur) et `PlansDesPurgesTest`
- [x] 3.2 `ConservationCompleteTest` : `signal_version` → règle `versions-avis` — couvre EXP-26 — vérification : `ConservationCompleteTest` passe — preuve (2026-11-30) : `ConservationCompleteTest` passe
- [x] 3.3 Fiche `/docs/specifications/collecte-avis-securite.md` : historique des versions borné (EXP-26, COL-03-S2 inchangée) — vérification : `node scripts/verifier-docs.mjs` sans erreur — preuve (2026-11-30) : fiche et `verifier-docs.mjs` sans erreur

## 4. Alertes (AUD-PER-35)

- [x] 4.1 Règle `alertes` dans le module `alerting` : éléments de résumé des alertes supprimables, puis alertes de résumé `ENVOYEE`/`ANNULEE` et alertes immédiates `ANNULEE` créées il y a plus de la limite ; réglage `argos.conservation.alertes=P180D` (Q-2, Q-4 option a) — couvre EXP-26-S3, S4, S7, INV-2, INV-3 (D3) — vérification : tests de la règle (alerte immédiate envoyée de 400 jours conservée puis aucune seconde alerte après recorrélation ; résumé de 200 jours purgé non renvoyé ; annulée de 30 jours conservée ; avis cité de nouveau dans un résumé après un nouvel événement) et son `EXPLAIN` passent ; tests d'alertes existants (ALR-03, ALR-07) passent — preuve (2026-11-30) : `alerting/ConservationAlertesTest` (S3, S4, S7), `PlansDesPurgesTest`, `AlertesTest` (18 tests) ; les rappels et annonces du radar, hors de la décision Q-4, ne sont pas purgés ; le moteur ne met pas en résumé un avis qui a une alerte immédiate pour le destinataire, S7 se constate donc en deux temps
- [x] 4.2 `ConservationCompleteTest` : `alerte` → règle `alertes` ; motif d'exclusion de `resume_element` mis à jour (éléments en attente ou d'une alerte conservée) — couvre EXP-26 — vérification : `ConservationCompleteTest` passe — preuve (2026-11-30) : `ConservationCompleteTest` passe (`alerte` et `resume_element` → `alertes`)
- [x] 4.3 Fiche `/docs/specifications/alertes-digests.md` : conservation des alertes et des résumés (EXP-26, 180 jours), avis pouvant reparaître dans un résumé après purge (décision Q-4 du porteur, 2026-11-29) — vérification : `node scripts/verifier-docs.mjs` sans erreur — preuve (2026-11-30) : fiche et `verifier-docs.mjs` sans erreur

## 5. Impacts résolus (AUD-PER-35)

- [x] 5.1 Règle `impacts-resolus` dans le module `impact` (dernière transition `RESOLU` par le système avant la limite, historique supprimé en cascade) ; réglage `argos.conservation.impacts-resolus=P365D` (Q-3) — couvre EXP-26-S5, S6, COR-11-S1, INV-4, INV-5 (D4) — vérification : tests de la règle (résolu par le système depuis 400 jours supprimé ; résolu par le système depuis 300 jours, résolu par un contributeur et écarté conservés ; purge puis corrélation : un seul impact `ouvert`) et son `EXPLAIN` passent ; tests existants des transitions et de la corrélation (COR-07, COR-10, COR-11) passent — preuve (2026-11-30) : `impact/ConservationImpactsResolusTest` (S5, S6, COR-11-S1), `PlansDesPurgesTest`, `EtatTraitementImpactTest` (14) et `chain/CorrelationTest` (16) verts
- [x] 5.2 `ConservationCompleteTest` : `project_impact` passe des données de référence aux tables purgées (règle `impacts-resolus`) — couvre EXP-26 — vérification : `ConservationCompleteTest` passe — preuve (2026-11-30) : `ConservationCompleteTest` passe
- [x] 5.3 Fiche `/docs/specifications/correlation-impact.md` : COR-11 modifiée (consultable 365 jours ; [PROPOSITION] `completer-conservation-donnees`) — vérification : `node scripts/verifier-docs.mjs` sans erreur — preuve (2026-11-30) : fiche et `verifier-docs.mjs` sans erreur

## 6. Documentation durable et décisions

- [x] 6.1 Fiche `/docs/specifications/exploitation-plateforme.md` (EXP-26 et ses durées tranchées : P365D, P180D, P365D) ; arc42 §8 (`/docs/architecture/arc42/08-concepts-transverses.md`, paragraphe conservation : nouvelles règles, durées et index) ; `application.properties` : `argos.conservation.versions-avis=P365D`, `argos.conservation.alertes=P180D`, `argos.conservation.impacts-resolus=P365D`, chacun commenté ; note de version annonçant la première purge (versions et impacts résolus de plus d'un an, alertes purgeables de plus de six mois) — vérification : `node scripts/verifier-docs.mjs` et `node scripts/verifier-configuration.mjs` sans erreur — preuve (2026-11-30) : fiche, arc42 §8, `application.properties`, note de version dans `docs/deploiement/synology-et-pc.md` ; `verifier-docs.mjs` et `verifier-configuration.mjs` sans erreur
- [x] 6.2 ADR-0041 (Proposé) : compléter « Traçabilité » (EXP-26) et les exclusions motivées, sans changer son statut ; diagramme DC-1 reporté dans la fiche si retenu, inventaire `/docs/architecture/diagrams/README.md` — vérification : `node scripts/verifier-docs.mjs` sans erreur — preuve (2026-11-30) : ADR-0041 « Traçabilité » et conséquences, statut inchangé ; `verifier-docs.mjs` sans erreur

## 7. Vérifications d'intégration

- [x] 7.1 Valider le changement — vérification : `openspec validate completer-conservation-donnees --strict` réussit — preuve (2026-11-30) : `openspec validate completer-conservation-donnees --strict` : valide
- [x] 7.2 CI locale serveur (`mvn verify`) et `archgate check` ; première purge mesurée sur le jeu volumineux (durée, lignes supprimées par règle) et consignée dans `e2e/resultats/performance/` — vérification : tout est vert, mesure versionnée — état (2026-12-01) : `mvn -B -f argos-server/pom.xml clean verify` réussit (1 551 tests, 0 échec, 1 ignoré, 4 tests d'intégration, PMD et seuils JaCoCo tenus) ; `node --test scripts/*.test.mjs "e2e/performance/*.test.mjs"` 106/106, `verifier-docs`, `verifier-nommage`, `verifier-configuration` sans erreur, `archgate check` sans violation ; première purge mesurée sur 520 150 impacts (450 000 impacts supprimés en 8,0 s, 3 000 versions d'avis en 7,8 s), versionnée dans `e2e/resultats/performance/premiere-purge-2026-12-01.json`

## Matrice de traçabilité

| Exigence | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| EXP-17 | EXP-17-S1 à S5 | inchangés | — | `conservation/ConservationTest`, `conservation/PurgesConservationTest` | existant, à relancer |
| EXP-17 | EXP-17-S6 | D1, D5 | 2.1, 2.2 | `conservation/ConservationTest` (`EXPLAIN`) | à écrire |
| EXP-26 | EXP-26-S1 | D2 / DC-1, INV-1 | 3.1 | `conservation/ConservationTest` (`versions-avis`) | à écrire |
| EXP-26 | EXP-26-S2 | D2 / DC-1 | 3.1 | `conservation/ConservationTest` (`versions-avis`) | à écrire |
| EXP-26 | EXP-26-S3 | D3 / DC-1, INV-2 | 4.1 | test de la règle `alertes` avec recorrélation | à écrire |
| EXP-26 | EXP-26-S4 | D3 / DC-1, INV-3 | 4.1 | test de la règle `alertes` (résumés) | à écrire |
| EXP-26 | EXP-26-S5 | D4 / DC-1, INV-4 | 5.1 | test de la règle `impacts-resolus` | à écrire |
| EXP-26 | EXP-26-S6 | D4, INV-5 | 5.1 | purge puis corrélation | à écrire |
| EXP-26 | EXP-26-S7 | D3 | 4.1 | test de la règle `alertes` (avis cité de nouveau) | à écrire |
| EXP-26 | complétude | Contexte technique | 3.2, 4.2, 5.2 | `architecture/ConservationCompleteTest` | à adapter |
| COR-11 | COR-11-S1 | D4 | 5.1 | purge après l'échéance ; tests de corrélation existants | à écrire |
| COR-11 | COR-11-S2 à S5 | inchangés | 5.1 | tests de corrélation existants | existant, à relancer |

## Workflow follow-up

- Basculer dans les fiches durables les statuts [PROPOSITION] de ce changement en [EXIGENCE] ou [EXISTANT] selon les preuves obtenues.
- Archiver le changement uniquement sur demande explicite, après revue (openspec archive completer-conservation-donnees).
- Après archivage, remplacer dans les fiches les liens vers /openspec/changes/completer-conservation-donnees/ par la spec principale ou le dossier d'archive, puis exécuter node scripts/verifier-docs.mjs (il signale ces liens cassés).
