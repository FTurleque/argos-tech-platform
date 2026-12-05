# Tâches : solder les changements actifs livrés et corriger leurs documents

<!--
Sprint 4 (AUD-DOC-50, AUD-DEP-33) et sprint 6 (AUD-DOC-52), skip_specs: true. Aucune migration, aucun ADR.
Ordre : groupe 1 (AUD-DOC-50) avant le groupe 3 (AUD-DEP-33) ; groupe 4 demandé par le porteur du projet (décision du 2026-12-05, Q-1), après les groupes 1 et 3.
Constats : /docs/audit/2026-12-05/findings.md.
-->

## 1. Documents des quatre changements livrés (AUD-DOC-50)

- [ ] 1.1 `borner-imports-inventaire` : corriger `tasks.md:9`, `:13`, `design.md:7`, `:45`, `:106`, `:142-144` selon le tableau DOC-50 de design.md (classes `chain/BornesImportsTest`, `inventory/PlafondsLectureTest` ; champ `limiteurImports`) — couvre AUD-DOC-50, RS-1, RS-2 — vérification : `grep -n "ImportManuelTest\|limiteurRelance\|à écrire" openspec/changes/borner-imports-inventaire/*.md` ne relève plus ces passages ; `openspec validate borner-imports-inventaire --strict` réussit
- [ ] 1.2 `durcir-sante-et-sauvegardes` : corriger `design.md:73` (DC-2, validé par l'outil Mermaid), `:144`, `:148`, `:153`, `:190-195`, `proposal.md:39`, `tasks.md:48` selon le tableau DOC-50 — couvre AUD-DOC-50, RS-1 — vérification : relecture contre `scripts/sauvegarder-base.sh` et `compose.yaml:305-309` ; diagramme valide ; `openspec validate durcir-sante-et-sauvegardes --strict` réussit
- [ ] 1.3 `restreindre-rattachement-depots` : corriger `tasks.md:11`, `:13`, `:14`, `design.md:36`, `:56` (DC-1, validé par l'outil Mermaid), `:209-210`, `:216-221` selon le tableau DOC-50 — couvre AUD-DOC-50, RS-1, RS-2 — vérification : chaque classe citée existe et contient les méthodes de la matrice (`grep -n "void inv15\|void pin07\|void reg10"`) ; `openspec validate restreindre-rattachement-depots --strict` réussit
- [ ] 1.4 `securiser-publication-desktop` : corriger `specs/notifications-poste/spec.md:7` (ADR-0047 et ADR-0048 acceptés, sans changer l'exigence NOT-07), `proposal.md:7`, `:36`, `:94`, `design.md:21`, `:135`, `:166`, `:205-212`, `:224` selon le tableau DOC-50 — couvre AUD-DOC-50, RS-1 — vérification : `grep -n "Proposé\|DC-3\|Aucune n'existe" openspec/changes/securiser-publication-desktop -r` ne relève plus ces passages ; `openspec validate securiser-publication-desktop --strict` réussit
- [ ] 1.5 Contrôle du groupe — vérification : `node scripts/verifier-docs.mjs` sans erreur

## 2. Classes de test des changements de spécification (AUD-DOC-52)

- [ ] 2.1 `suivre-des-sujets` (`design.md:290-294`, `tasks.md:19-22`, `:38`, `:80-90`), `suivre-des-entites-cinema` (`design.md:254`, `:263-264`, `tasks.md:10-11`, `:22`, `:55`, `:63-64`), `suivre-des-entites-musique` (`design.md:179`, `tasks.md:22`, `:36`), `barometres-emploi` (`design.md:188`, `:192`, `:196-197`, `tasks.md:16`, `:24`, `:26`, `:37`, `:41`, `:45-46`) : remplacer `SignauxAbonnementsTest`, `SubscriptionResourceTest` et `VeilleProfilsResourceTest` par la classe existante qui teste l'opération visée, ou « à créer » (design.md D3), après lecture de l'état courant de chaque changement — couvre AUD-DOC-52, RS-2 — vérification : `grep -rn "SignauxAbonnementsTest\|SubscriptionResourceTest\|VeilleProfilsResourceTest" openspec/changes --include=*.md` ne relève que les archives et ce changement ; `openspec validate <changement> --strict` réussit pour les quatre
- [ ] 2.2 `enrichir-ma-veille/design.md:170` : ligne PRF-11 alignée sur la matrice (`tasks.md:46-48`, `api/veille/VeilleFaitsTest`, `FaitsSourceTest`, `ExtraitSourceTest`), PRF-12 à PRF-14 laissées à leur état — couvre AUD-DOC-52, RS-1 — vérification : relecture ; `openspec validate enrichir-ma-veille --strict` réussit ; `node scripts/verifier-docs.mjs` sans erreur

## 3. Tâches restantes ou motif du maintien (AUD-DEP-33)

- [ ] 3.1 Exécuter la CI locale demandée par `borner-imports-inventaire` 4.2 et `restreindre-rattachement-depots` 4.2 (serveur `mvn -B -f argos-server/pom.xml clean verify`, IHM, outils, `archgate check`), consigner le résultat daté sous « Preuves » de chacun et cocher la tâche si tout est vert — couvre AUD-DEP-33 — vérification : preuve datée dans les deux `tasks.md`
- [ ] 3.2 `durcir-sante-et-sauvegardes` : si le porteur a exécuté l'exercice de restauration chiffrée (3.4, consigné dans `/docs/deploiement/recette-poste.md`) et la CI de 5.2, cocher avec la preuve ; sinon écrire la section « Motif du maintien » (RS-3 : tâche 3.4, preuve attendue, AUD-TST-34) — couvre AUD-DEP-33 — vérification : tâches cochées avec preuve, ou section présente
- [ ] 3.3 `securiser-publication-desktop` : consigner l'état de 4.3 (preuve des gardes) et de 6.2 (publication approuvée, dépend d'AUD-DEP-37 et du changement `fiabiliser-empaquetage-desktop`) ; cocher avec preuve ou écrire la section « Motif du maintien » (RS-3) — couvre AUD-DEP-33 — vérification : tâches cochées avec liens d'exécution, ou section présente
- [ ] 3.4 Contrôle du groupe — vérification : `node scripts/verifier-docs.mjs` sans erreur ; aucun changement livré actif sans tâches cochées ni motif écrit

## 4. Archivage demandé par le porteur (AUD-DEP-33)

- [ ] 4.1 Après les groupes 1 et 3, archivage demandé par le porteur du projet (décision du 2026-12-05, Q-1) : archiver `borner-imports-inventaire` (`openspec archive borner-imports-inventaire`), puis `restreindre-rattachement-depots`, puis ceux des deux autres dont toutes les tâches sont cochées (design.md D2) ; un changement dont une preuve d'exploitation manque (restauration chiffrée, publication du desktop) n'est pas archivé et garde son « Motif du maintien » (3.2, 3.3) ; un archivage à la fois, `openspec validate --specs` entre deux — couvre AUD-DEP-33, RS-3 — vérification : `grep -n "INV-17" openspec/specs/inventaire-sbom/spec.md` montre l'exigence ; dossiers sous `openspec/changes/archive/` ; `openspec validate --specs` réussit ; tout changement resté actif porte une section « Motif du maintien »
- [ ] 4.2 Après chaque archivage : lien de Purpose vérifié, statuts des fiches liées basculés selon les preuves, liens des fiches et du registre `/docs/specifications/README.md` repointés vers les specs principales ou l'archive (`openspec/config.yaml`, `operations.archive.guidance`) — couvre AUD-DEP-33 — vérification : `node scripts/verifier-docs.mjs` sans erreur ni lien cassé

## 5. Vérifications d'intégration

- [ ] 5.1 Valider le changement — vérification : `openspec validate solder-changements-actifs --strict` réussit
- [ ] 5.2 Contrôles documentaires complets — vérification : `node scripts/verifier-docs.mjs` et `node scripts/verifier-nommage.mjs` sans erreur ; `openspec validate --all --strict` sans erreur sur les changements touchés

## Matrice de traçabilité

| Constat | Exigence / invariant | Conception | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| AUD-DOC-50 (`borner-imports-inventaire`) | RS-1, RS-2 | D1, tableau DOC-50 | 1.1 | `grep`, `openspec validate --strict` | non réalisée |
| AUD-DOC-50 (`durcir-sante-et-sauvegardes`) | RS-1 | D1, tableau DOC-50 | 1.2 | relecture, validation Mermaid, `openspec validate --strict` | non réalisée |
| AUD-DOC-50 (`restreindre-rattachement-depots`) | RS-1, RS-2 | D1, tableau DOC-50 | 1.3 | `grep` des méthodes, `openspec validate --strict` | non réalisée |
| AUD-DOC-50 (`securiser-publication-desktop`) | RS-1 | D1, tableau DOC-50 | 1.4 | `grep`, `openspec validate --strict` | non réalisée |
| AUD-DOC-52 (quatre changements de spécification) | RS-2 | D3 | 2.1 | `grep` des classes, `openspec validate --strict` | non réalisée |
| AUD-DOC-52 (`enrichir-ma-veille`) | RS-1 | D1 | 2.2 | relecture contre la matrice | non réalisée |
| AUD-DEP-33 (tâches restantes) | RS-3 | D2, DC-1 | 3.1, 3.2, 3.3 | preuves datées ou motifs écrits | non réalisée ; 3.2 et 3.3 dépendent du porteur |
| AUD-DEP-33 (INV-17, archivage) | — | D2, DC-1 | 4.1, 4.2 | `grep INV-17`, `openspec validate --specs`, `verifier-docs` | non réalisée ; archivage demandé par le porteur (Q-1, 2026-12-05) |

## Preuves

Aucune à la rédaction (2026-12-05).

## Workflow follow-up

- Mettre à jour le statut d'AUD-DEP-33, d'AUD-DOC-50 et d'AUD-DOC-52 dans le prochain état d'audit.
- Archiver ce changement uniquement sur demande explicite, après revue (`openspec archive solder-changements-actifs`).
