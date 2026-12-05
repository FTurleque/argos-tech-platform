# Tâches : Indexer les clés étrangères des tables purgées et isoler chaque règle de purge

## 0. Inscription du changement

- [x] 0.1 Inscrire le changement dès sa création dans l'en-tête de `/docs/specifications/exploitation-plateforme.md` (« Changements en cours »), dans la ligne de la capacité `exploitation-plateforme` et dans la liste « Changements actifs » de `/docs/specifications/README.md` — vérification : `node scripts/verifier-docs.mjs` ne signale plus `fiabiliser-purges-conservation`.

## 1. Index des clés étrangères des tables purgées (AUD-PER-39)

- [x] 1.1 Écrire le test d'architecture des index de clés étrangères (design.md, D1) : pour chaque table purgée de `ConservationCompleteTest.JOURNAUX_ET_HISTORIQUES` (règle ou cascade), chaque clé étrangère qui la référence a un index dont les premières colonnes sont celles de la clé — couvre EXP-17-S8 — vérification : le test échoue avant V35 en citant au moins `signal_current_version_fk`, et la liste des clés en échec est consignée dans la pull request. — preuve (2026-12-05) : `architecture/IndexClesEtrangeresPurgeesTest` ; avant V35, il échoue sur `actualite_impact.actualite_impact_actualite_fk` et `signal.signal_current_version_fk` (les index partiels « `IS NOT NULL` » de `ingestion_failure_run` et `resume_element_alerte` sont acceptés, preuve par le plan générique d'une table d'exemple ; BRIN, colonne incluse, clé hors de tête et index invalide refusés)
- [x] 1.2 Mesurer avant correction : `EXPLAIN (ANALYZE)` d'une suppression d'un lot de `signal_version` sur le jeu de `premiere-purge-2026-12-01.json`, temps des déclencheurs de clés étrangères compris — couvre AUD-PER-39 (preuve du mécanisme) — vérification : plan versé avec la mesure de 1.4. — preuve (2026-12-05) : `e2e/resultats/performance/cles-etrangeres-purge-2026-12-05.json` (base PostgreSQL 18.7 jetable, même jeu, contraintes immédiates) : `signal_current_version_fk` 479 à 621 ms pour 3 000 versions avant V35
- [x] 1.3 Écrire `V35__index_cles_etrangeres_purgees.sql` (skill `migration-flyway`) : index `signal (current_version_id)` et un index par clé trouvée en 1.1, commentaire d'en-tête avec changement, exigence et retour arrière (`DROP INDEX`) — couvre EXP-17-S8 — vérification : le test de 1.1 passe ; `mvn -B -f argos-server/pom.xml clean verify` réussit ; relecture par l'agent `relecteur-donnees`. — preuve (2026-12-05) : V35 (`signal_version_courante`, `actualite_impact_actualite`) ; `IndexClesEtrangeresPurgeesTest` passe ; relecture `relecteur-donnees` (justification et retour arrière corrigés)
- [ ] 1.4 Remesurer la purge après V35 sur le même jeu et la même pile que `premiere-purge-2026-12-01.json` ; verser `e2e/resultats/performance/premiere-purge-<date>.json` avec la durée de chaque règle et le plan d'après — couvre AUD-PER-39 (« remesurer la purge ») — vérification : fichier versé, durée de `versions-avis` comparée à 7,8 s pour 3 000 lignes, consignée sans seuil (Q-1 tranchée : aucune durée cible, décision du porteur du projet, 2026-12-05). — état (2026-12-05) : partiellement fait. Après V35, sur la même base jetable et le même jeu, `signal_current_version_fk` passe à 32 à 53 ms et le lot de `versions-avis` (3 000 lignes, toute la règle sur ce jeu) de 668 à 976 ms à 160 à 246 ms, consignés sans seuil dans `e2e/resultats/performance/cles-etrangeres-purge-2026-12-05.json`. Non fait : la purge complète par l'application sur la même pile (conteneur `argos` à 1 Go, image construite, 11 550 avis) ; elle demande une pile isolée complète, à rejouer avant l'archivage
- [x] 1.5 Documenter V35 : ligne du tableau des migrations, attribution au changement et retour arrière dans arc42 §8.7 ; modèle physique `/docs/architecture/diagrams/d-13-modele-physique.md` s'il représente les index — vérification : `node scripts/verifier-docs.mjs` sans erreur (il contrôle la ligne de chaque migration). — preuve (2026-12-05) : arc42 §8.7 (attribution, ligne, retour arrière), D-13 (en-tête) ; `verifier-docs.mjs` sans erreur

## 2. Chaque règle de purge isolée (AUD-QUA-32)

- [x] 2.1 Écrire d'abord le test de panne dans `conservation/PurgesConservationTest` : deux règles factices, la première levant une `IllegalStateException` ; la seconde purge ses lignes, l'échec est compté dans `argos.purges.echecs{regle}`, une seule pile journalisée, l'exécution relance l'erreur — couvre EXP-17-S7, EXP-25-S1 — vérification : le test échoue sur le code actuel (la seconde règle n'est pas appliquée). — preuve (2026-12-05) : `uneErreurImprevueNArretePasLesReglesSuivantes` échoue sur le code d'origine (`IllegalStateException` sortie de `executer`, règle `beta` non appliquée)
- [x] 2.2 Faire passer chaque règle par `ErreursImprevues.isolerHorsTransaction`, compter l'échec imprévu, rendre les erreurs retenues et les relancer depuis `planifiee()` (design.md, D2) ; mettre à jour la javadoc de `PurgesConservation` — couvre EXP-17-S4, EXP-17-S7 — vérification : test de 2.1 et `PurgesConservationTest` passent ; `CapturesEtatIllegalTest` passe. — preuve (2026-12-05) : `PurgesConservationTest` (4 tests), `CapturesEtatIllegalTest`, `ModuleBoundariesTest` passent ; `executer` rend `PurgesConservation.Execution`
- [x] 2.3 Mettre à jour arc42 §8.5 : paragraphe « Conservation des données journalisées » (erreur imprévue isolée, renvoi à ADR-0049) et ligne de la purge dans l'inventaire des frontières d'erreur (module `conservation`, unité « règle », test `PurgesConservationTest`) — vérification : `node scripts/verifier-docs.mjs` sans erreur. — preuve (2026-12-05) : arc42 §8.5 (paragraphe et ligne `conservation` de l'inventaire) ; `verifier-docs.mjs` sans erreur
- [x] 2.4 Rédiger l'ADR-0049 au statut « Proposé » (skill `adr-author`), qui remplace le point « Toute autre erreur remonte au planificateur » d'ADR-0041 par l'isolement de chaque règle ; ajouter à ADR-0041 le lien « remplacé en partie par ADR-0049 (Proposé) » sans changer sa décision ; synchroniser `/docs/architecture/adr/README.md` et `/docs/architecture/arc42/09-decisions.md` — vérification : `node .claude/scripts/numeros-libres.mjs` confirme que 0049 n'est pris par aucune branche ; `node scripts/verifier-docs.mjs` et `archgate check` sans erreur. — preuve (2026-12-05) : `docs/architecture/adr/0049-isolement-des-regles-de-purge.md` (Proposé) ; lien dans ADR-0041 ; `adr/README.md` et arc42 §9 ; `numeros-libres.mjs` donnait ADR-0049 libre ; `archgate check` sans violation

## 3. Fiche durable

- [x] 3.1 Mettre à jour `/docs/specifications/exploitation-plateforme.md` : règle EXP-17 (échec imprévu d'une règle isolé, index des clés étrangères des tables purgées), ligne du changement en cours, matrice de traçabilité EXP-17-S7 et S8, décision Q-1 de la proposition (aucune durée cible de purge, mesure sans seuil, décision du porteur du projet, 2026-12-05) — statut [PROPOSITION — `fiabiliser-purges-conservation`] — vérification : `node scripts/verifier-docs.mjs` sans erreur. — preuve (2026-12-05) : règles EXP-17-S7 et S8, critères d'acceptation et traçabilité de la fiche ; `verifier-docs.mjs` sans erreur

## 4. Vérifications d'intégration

- [x] 4.1 Valider le changement — vérification : `openspec validate fiabiliser-purges-conservation --strict` réussit. — preuve (2026-12-05) : `openspec validate fiabiliser-purges-conservation --strict` valide
- [ ] 4.2 Contrôles des fichiers modifiés — vérification : `node .claude/scripts/verifier-changements.mjs` et `mvn -B -f argos-server/pom.xml clean verify` réussissent.

## Matrice de traçabilité

| Exigence | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| EXP-17 | EXP-17-S4 | design.md D2, DC-1 | 2.2 | `conservation/PurgesConservationTest` (existant) | vert |
| EXP-17 | EXP-17-S7 | design.md D2, DC-1 | 2.1, 2.2 | `conservation/PurgesConservationTest` (cas d'erreur imprévue) | écrit, vert |
| EXP-17 | EXP-17-S8 | design.md D1, « Persistance et intégrité » | 1.1, 1.3 | `architecture/IndexClesEtrangeresPurgeesTest` | écrit, vert |
| EXP-17 | EXP-17-S8 (mesure) | design.md « Performance et stratégie de mesure » | 1.2, 1.4 | `e2e/resultats/performance/cles-etrangeres-purge-2026-12-05.json` (instruction en base) ; purge complète par l'application à rejouer | preuve partielle |

## Workflow follow-up

- Basculer dans la fiche `exploitation-plateforme` les statuts [PROPOSITION] de ce changement en [EXIGENCE] ou [EXISTANT] selon les preuves obtenues.
- Faire trancher par le porteur l'acceptation d'ADR-0049 ; à la fusion, consigner son statut ou son écart.
- Archiver le changement uniquement sur demande explicite, après revue (`openspec archive fiabiliser-purges-conservation`).
- Après archivage, remplacer dans la fiche les liens vers `/openspec/changes/fiabiliser-purges-conservation/` par la spec principale ou le dossier d'archive, puis exécuter `node scripts/verifier-docs.mjs`.
