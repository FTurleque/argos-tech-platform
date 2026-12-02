# Tâches : isoler les lectures SQL étrangères

<!--
Refactoring (skip_specs: true), audit du 2026-11-28, sprint 4 (/docs/audit/2026-11-28/sprints.md), constat AUD-ARC-06
(fusionné avec AUD-QUA-07 et AUD-ARC-17). Dernier du sprint (ordre interne). Migration : V33 réservée et utilisée (vues publiées,
décision Q-2 du porteur du 2026-11-29 ; ADR-0032). Voie B retenue (Q-1). Aucun résultat de requête modifié.
-->

## 1. Décisions préalables

- [x] 1.1 Faire trancher Q-1 (voie A : amender ADR-0037:61 ; voie B : services et vues) et Q-2 (mécanisme par lecture) par le porteur du projet — tranchées le 2026-11-29 : voie B, voie A écartée (design.md, D2) ; répartition proposée retenue, vues `V33` pour les jointures, services pour les recherches isolées (D3) ; groupe de la voie A retiré — couvre AUD-ARC-06 — vérification : réponses datées dans proposal.md

## 2. Écritures réservées au propriétaire

- [x] 2.1 Distinguer dans `ProprieteTablesTest` les écritures (`INSERT INTO`, `UPDATE`, `DELETE FROM`) des lectures et refuser toute écriture hors du propriétaire (design.md D1) — couvre AUD-ARC-06 — vérification : nouveaux cas `@TempDir` (écriture étrangère → refus ; `DELETE FROM` d'une table étrangère classé comme écriture et refusé, plus jamais admis comme lecture) ; test vert sur la base — preuve (2026-11-30) : `ProprieteTablesTest` (`laRegleRefuseUneEcritureEtrangere`, `laRegleClasseDeleteFromCommeUneEcriture`), vert sur la base
- [x] 2.2 Documentation du groupe : arc42 §5.3.1 (« lui seul l'écrit », vérifié par le test) ; corriger la mention « lectures croisées autorisées » (`/docs/architecture/arc42/05-vue-blocs.md`, l. 176-180) pour l'aligner sur ADR-0037 : lecture étrangère par service de lecture ou vue publiée seulement — couvre AUD-ARC-06 (D2) — vérification : `node scripts/verifier-docs.mjs` sans erreur ; plus aucune occurrence de « lectures croisées autorisées » dans arc42 — preuve (2026-11-30) : arc42 §5.3.1 ; aucune occurrence de « lectures croisées autorisées » dans arc42 ; `verifier-docs.mjs` sans erreur

## 3. Services de lecture et vues publiées (voie B, décisions Q-1 et Q-2)

- [x] 3.1 Écrire `V33__vues_publiees_lectures_etrangeres.sql` (nom indicatif ; vérifier avant d'écrire que V33 est libre) : vues de design.md D3 (`impact` → signal, paquets, versions, projets, composants, actualités ; `alerting` → appartenances, comptes, impacts ; `inventory` → espaces), `security_invoker`, colonnes lues seulement, `GRANT SELECT` à `argos_app`, retour arrière documenté ; déclarer chaque vue dans `PROPRIETAIRES` et `VUES_PUBLIEES` — couvre AUD-ARC-06 — vérification : `chaqueTableOuVueDesMigrationsAUnProprietaire` vert ; `CouvertureRlsTest` étendu aux vues — preuve (2026-11-30) : `V33__vues_publiees_lectures_etrangeres.sql` : une vue par table lue (`appartenance` et `compte` séparés : une réservation joint un compte sans appartenance) ; `argos_app` ne reçoit que les vues lues sous le contexte d'un utilisateur ; `chaqueTableOuVueDesMigrationsAUnProprietaire` et `CouvertureRlsTest.lesVuesAppliquentLaRlsDeLAppelant` verts
- [x] 3.2 Basculer les lectures de `impact` (signal, paquets, versions, actualités, projets, composants) sur les vues de `V33` (D3) — couvre AUD-ARC-06 — vérification : tests d'`impact` verts ; `EXPLAIN` des requêtes paginées d'`ImpactQueries` avant/après consigné dans ce fichier — preuve (2026-11-30) : tests d'`impact` verts ; `EXPLAIN (COSTS OFF)` des requêtes paginées d'`ImpactQueries` par projet et par signal sous `argos_app` : plans identiques avant (tables) et après (vues), aux alias près (12 000 impacts, tables analysées)
- [x] 3.3 Basculer les lectures d'`alerting` (appartenances, comptes, impacts) et d'`inventory` (espaces) sur les vues de `V33` (D3) — couvre AUD-ARC-06 — vérification : tests des modules verts ; la réservation `FOR UPDATE … SKIP LOCKED` d'`EnvoiAlertes` reste une seule instruction ; `EXPLAIN` de `Destinataires` avant/après consigné dans ce fichier — preuve (2026-11-30) : tests des modules verts ; réservation `FOR UPDATE OF a SKIP LOCKED` en une instruction ; `EXPLAIN` de `Destinataires.membres`, `membresEtEspaces` et de la réservation : plans identiques avant et après, à la numérotation des alias près
- [x] 3.4 Publier les services de lecture et y basculer les recherches isolées (D3) : `vulnintel` → alias de signal par le module `signal` (`SignalQueries`), `regintel` → domaines métier par `catalog`, `catalog` → noms de comptes par `workspace` (`LectureMembres`) — couvre AUD-ARC-06 — vérification : tests de `vulnintel`, `regintel` et `catalog` verts ; aucune citation de `signal_alias`, `domaine_metier` ou `compte` hors de leur propriétaire dans ces modules — preuve (2026-11-30) : `signal.SignalQueries.signauxAvecAliasCve` (rattrapage lu par pages de 1 000, `vulnintel/RattrapageEnrichissementTest`), `catalog.dictionnaire.LectureDomaines`, `workspace.LectureMembres.courriels` ; tests de `vulnintel`, `regintel` et `catalog` verts ; aucune citation de `signal_alias`, `domaine_metier` ni `compte` hors du propriétaire dans ces modules
- [x] 3.5 Retirer la tolérance « dépendance » de `lectureAutorisee` : seules la propre table du module et les vues publiées sont admises — couvre AUD-ARC-06 — vérification : `citationsInterdites` vide ; cas `@TempDir` d'une lecture directe d'un module dépendant → refus — preuve (2026-11-30) : `ProprieteTablesTest.chaqueModuleNeLitQueSesTablesOuUneVuePubliee` (aucune citation interdite) et `laRegleRefuseUneLectureEtrangereDirecte`
- [x] 3.6 Documentation du groupe : arc42 §5.3.1 (vues publiées et services par lecteur, liste de D3), §8.7 (vues publiées de `V33`, retour arrière) — vérification : `node scripts/verifier-docs.mjs` sans erreur — preuve (2026-11-30) : arc42 §5.3.1 et §8.7, modèle physique D-13 ; `verifier-docs.mjs` sans erreur

## 4. Vérifications d'intégration

- [x] 4.1 Valider le changement — vérification : `openspec validate isoler-lectures-sql-etrangeres --strict` réussit et `node scripts/verifier-docs.mjs` sans erreur — preuve (2026-11-30) : `openspec validate isoler-lectures-sql-etrangeres --strict` : valide ; `verifier-docs.mjs` sans erreur
- [x] 4.2 Non-régression : `mvn -B -f argos-server/pom.xml clean verify` en intégration continue (nombre de tests au moins égal à la base, seuils JaCoCo tenus) — vérification : exécution du workflow liée dans ce fichier — état (2026-11-30) : en local, `mvn -B -f argos-server/pom.xml clean verify` réussit (1 327 tests, 0 échec, 1 test de mesure ignoré, 4 tests d'intégration, PMD et JaCoCo tenus) ; job « Serveur » vert en intégration continue sur le commit de fusion de la #102 ([exécution](https://github.com/FTurleque/argos-tech-platform/actions/runs/46639686702)), seuils JaCoCo tenus par le build

## Matrice de traçabilité

| Constat | Exigence / scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| AUD-ARC-06 (écriture réservée non vérifiée, `DELETE FROM` classé comme lecture) | aucune (`skip_specs`) | design.md D1, DC-1 | 2.1, 2.2 | `architecture/ProprieteTablesTest` (cas d'écriture étrangère et de `DELETE FROM`) | à écrire |
| AUD-ARC-06 (arc42 §5.3.1 contre ADR-0037) | aucune | design.md D2 | 2.2 | arc42 §5.3.1 corrigé ; `verifier-docs.mjs` | à écrire |
| AUD-ARC-06 / AUD-QUA-07 (13 lectures directes) | aucune | design.md D2, D3, « Persistance et intégrité » | 3.1 à 3.6 | `ProprieteTablesTest` sans tolérance ; `CouvertureRlsTest` ; `EXPLAIN` consignés | à écrire |
| AUD-ARC-17 (préférences lues par service) | aucune | design.md « Contexte technique » | — | `LECTURE_PAR_SERVICE` et `PreferencesIsolationTest`, inchangés | exécuté (base `f441c47`) |
| Non-régression | aucune | design.md « Risques » | 4.2 | intégration continue | non réalisée |

## Workflow follow-up

- Après la fusion, signaler au coordinateur de l'audit le passage d'AUD-ARC-06 à « Corrigé » selon les preuves.
- Archiver le changement uniquement sur demande explicite, après revue (`openspec archive isoler-lectures-sql-etrangeres`).
- Après archivage, remplacer dans la documentation les liens vers `/openspec/changes/isoler-lectures-sql-etrangeres/` par le dossier d'archive, puis exécuter `node scripts/verifier-docs.mjs`.
