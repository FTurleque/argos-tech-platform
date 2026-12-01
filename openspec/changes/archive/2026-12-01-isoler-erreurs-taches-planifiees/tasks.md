# Tâches : isoler les erreurs imprévues des tâches planifiées, les journaliser une fois et garder leur cause

<!--
Sprint 3 (AUD-QUA-25, AUD-QUA-28, AUD-QUA-29). Prérequis : traduire-erreurs-jdbc-domaine fusionné (AUD-QUA-25 dépend d'AUD-QUA-26).
Aucune migration. Chaque tâche laisse mvn -B -f argos-server/pom.xml verify vert.
-->

## 1. Préalables

- [x] 1.1 Faire trancher Q-1 par le porteur (source du profil artiste en erreur imprévue) — tranchée le 2026-11-29 : `EN_ERREUR` avec le motif générique « ERREUR_INTERNE : la collecte a été interrompue. », comme une panne ; « seulement comptée » écarté (design.md, D1 ; EXP-24-S5) — couvre AUD-QUA-25, EXP-24-S5 — vérification : réponse datée dans proposal.md et sous « Décisions du porteur »
- [x] 1.2 Vérifier que `traduire-erreurs-jdbc-domaine` est fusionné (captures des six boucles en `ErreurBase`) ; sinon s'arrêter et le signaler — couvre AUD-QUA-25 — vérification : `grep -n "catch (IllegalStateException" ` sur les six fichiers vide — vérifié le 2026-11-30 : l'étape 1 est présente sur la branche ; aucune capture d'`IllegalStateException` dans les six fichiers

## 2. Six boucles alignées sur « isoler puis relancer » (AUD-QUA-25)

- [x] 2.1 `CollecteWeb` : par source, `catch (RuntimeException)` après la panne — journaliser avec la pile, marquer la source `EN_ERREUR` (motif générique) et la reporter par `stock.echec`, retenir l'erreur ; `collecterSourcesEchues` rend un bilan, le point d'entrée planifié relance (design.md D1, DC-1) — couvre EXP-24-S1, EXP-24-S3, EXP-24-S4 — vérification : test d'intégration qui simule une erreur imprévue à l'intégration de la première de deux sources échues : seconde collectée, première `EN_ERREUR` avec `prochaine_collecte_le` postérieure, non reprise au passage suivant, erreur relancée ; test de panne existant vert — vérifié le 2026-11-30 : `signal/web/CollecteWebTest.exp24S1SourceEnErreurImprevueReporteeSansBloquerLesAutres` ; tests existants de la classe et `VeilleWebTest` verts
- [x] 2.2 `ResumesPeriodiques` : par boîte (compte, canal), même motif ; bilan relancé par les deux points d'entrée (quotidien, hebdomadaire) — couvre EXP-24-S2, EXP-24-S4 — vérification : test avec deux destinataires dont le premier échoue sur une erreur imprévue : résumé du second créé, erreur relancée — vérifié le 2026-11-30 : `alerting/AlertesTest.exp24S2ResumeEnErreurImprevueNEmpechePasLeSuivant`
- [x] 2.3 `RappelsReglementaires` : par échéance, même motif ; lecture des échéances : erreur imprévue journalisée puis relancée — couvre EXP-24-S2, EXP-24-S4 — vérification : test avec deux échéances dont la première échoue : rappel de la seconde créé, erreur relancée — vérifié le 2026-11-30 : `alerting/RappelsEnErreurTest` (erreur imprévue, panne, lecture des échéances)
- [x] 2.4 `RappelsOpportunites` : par suiveur, même motif — couvre EXP-24-S2, EXP-24-S4 — vérification : test avec deux suiveurs dont le premier échoue : rappels du second créés, erreur relancée — vérifié le 2026-11-30 : `alerting/RappelsEnErreurTest` (erreur imprévue, panne, lecture des suiveurs) ; `RappelsOpportunitesTest` vert
- [x] 2.5 `CollecteOpportunites` : par source du profil, `catch (RuntimeException)` après la panne — journaliser avec la pile, passer la source `EN_ERREUR` avec le motif « ERREUR_INTERNE : la collecte a été interrompue. » par l'écriture d'état de la panne (design.md D1), retenir l'erreur ; `collecter` rend un bilan, le point d'entrée planifié relance — couvre EXP-24-S5, EXP-24-S4 — vérification : test avec deux sources dont la première échoue sur une erreur imprévue : seconde collectée, première `EN_ERREUR` avec `derniere_erreur` égale au motif générique, de nouveau collectée au passage suivant, erreur relancée ; test de panne existant vert — vérifié le 2026-11-30 : `chain/ProfilArtisteTest.exp24S5SourceEnErreurImprevueMarqueeSansBloquerLaSuivante` ; tests existants verts
- [x] 2.6 `CollecteReglementaire` : par jour collecté et pour l'étape de préparation des fiches, erreur imprévue journalisée, comptée, retenue puis relancée en fin de passage (le jour fautif reste repris selon la règle de reprise existante) — couvre EXP-24, EXP-24-S4 — vérification : test qui simule une erreur imprévue dans la préparation : textes du passage enregistrés, erreur relancée ; `VeilleReglementaireTest` vert — vérifié le 2026-11-30 : `chain/VeilleReglementaireTest` (étape de préparation et jour en erreur imprévue) ; `CollecteReglementaireTest` vert
- [x] 2.7 Documentation du groupe : arc42 §8.5, inventaire des frontières (six lignes avec unité isolée et test), ligne « Frontières à aligner » retirée ; fiche `/docs/specifications/exploitation-plateforme.md`, EXP-24 ([PROPOSITION], changement `isoler-erreurs-taches-planifiees`), critères d'acceptation — vérification : `node scripts/verifier-docs.mjs` sans erreur — vérifié le 2026-11-30 : arc42 §8.5 (six frontières, ligne « à aligner » retirée) et fiche `exploitation-plateforme` ; `verifier-docs.mjs` sans erreur

## 3. Journalisation unique et causes conservées (AUD-QUA-28, AUD-QUA-29)

- [x] 3.1 Point à vérifier V-1 (vérification technique du développeur, pas une question au porteur) : un test montre si le planificateur Quarkus journalise l'erreur relancée par une méthode planifiée ; consigner le résultat et, s'il journalise, appliquer la parade de design.md (« Observabilité ») avant 3.2 — couvre AUD-QUA-28, EXP-25-S1 — vérification : test présent ; résultat consigné dans design.md (« Observabilité ») ; EXP-25-S1 tient avec une seule pile — vérifié le 2026-11-30 : le planificateur journalise l'erreur relancée (`JournauxJsonTest.exp25S2…` rouge avant la parade : deux piles) ; résultat et parade consignés dans design.md
- [x] 3.2 `ErreursImprevues.relancer` signale l'erreur comme déjà journalisée ; `IntercepteurTaches` journalise alors l'échec avec l'identité de la tâche et le type de l'erreur, sans pile, et garde la pile pour une erreur non signalée (design.md D2) — couvre EXP-25-S1, EXP-25-S2 — vérification : test unitaire avec capture des journaux : une seule pile pour une erreur retenue par une frontière, une pile pour une erreur sortie d'une tâche sans frontière ; `TachesObserveesTest` et tests de santé EXP-15 verts — vérifié le 2026-11-30 : `observabilite/JournauxJsonTest` (`exp25S1…`, `exp25S2…`), `TachesObserveesTest`, `MetriquesEtSanteTest` verts
- [x] 3.3 `RepositoryActivity.java:399` et `ClientEndoflife.java:120` : passer l'`IOException` en cause — couvre AUD-QUA-29, EXP-13-S3 — vérification : tests unitaires d'une réponse illisible : l'exception levée a l'`IOException` pour cause ; `ActiviteProjetsTest` et `RadarStandardsTest` verts — vérifié le 2026-11-30 : `ClientEndoflifeTest` et `RepositoryActivityTest` : cause `IOException` présente
- [x] 3.4 Documentation du groupe : arc42 §8.6 (« Journaux » : l'échec d'une tâche est journalisé sans pile quand la frontière l'a fait) ; fiche `exploitation-plateforme`, EXP-25 ([PROPOSITION]) — vérification : `node scripts/verifier-docs.mjs` sans erreur — vérifié le 2026-11-30 : arc42 §8.6 et fiche `exploitation-plateforme` ; `verifier-docs.mjs` sans erreur

## 4. Vérifications d'intégration

- [x] 4.1 Valider le changement — vérification : `openspec validate isoler-erreurs-taches-planifiees --strict` réussit ; `node scripts/verifier-docs.mjs` sans erreur — vérifié le 2026-11-30 : `openspec validate --strict` réussi ; `verifier-docs.mjs` sans erreur
- [x] 4.2 Suite complète — vérification : `mvn -B -f argos-server/pom.xml verify` vert ; `grep -rn "Frontières à aligner" docs/architecture` vide — vérifié le 2026-11-30 : `mvn -B clean verify` vert (1351 tests, 0 échec, 1 ignoré) ; `grep -rn "Frontières à aligner" docs/architecture` vide

## Matrice de traçabilité

| Exigence | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| EXP-24 | EXP-24-S1 | D1, DC-1 | 2.1 | test de `CollecteWeb` | passe (2026-11-30) |
| EXP-24 | EXP-24-S2 | D1, DC-1 | 2.2, 2.3, 2.4 | tests de `ResumesPeriodiques`, `RappelsReglementaires`, `RappelsOpportunites` | passe (2026-11-30) |
| EXP-24 | EXP-24-S3 | D1, INV-3 | 2.1 | passage suivant dans le test de 2.1 | passe (2026-11-30) |
| EXP-24 | EXP-24-S5 | D1, INV-4 | 2.5 | test de `CollecteOpportunites` | passe (2026-11-30) |
| EXP-24 | EXP-24-S4 | Gestion des erreurs et reprise | 2.1 à 2.6 | tests de panne existants des six boucles | passe (2026-11-30) |
| EXP-24 | (reg-intel) | D1 | 2.6 | test de `CollecteReglementaire` | passe (2026-11-30) |
| EXP-25 | EXP-25-S1 | D2, DC-1, V-1 | 3.1, 3.2 | test d'`IntercepteurTaches` ; test des traces du planificateur | passe (2026-11-30) |
| EXP-25 | EXP-25-S2 | D2 | 3.2 | test d'`IntercepteurTaches` | passe (2026-11-30) |
| EXP-13 (existante) | EXP-13-S3 | Gestion des erreurs et reprise | 3.3 | tests de `RepositoryActivity`, `ClientEndoflife` | passe (2026-11-30) |

## Décisions du porteur

- Q-1 — traitement d'une source du profil artiste en erreur imprévue : `EN_ERREUR` avec le motif générique « ERREUR_INTERNE : la collecte a été interrompue. », comme une panne [DÉCISION — porteur du projet, 2026-11-29, Q-1 ; design.md, D1].

## Workflow follow-up

- Basculer dans la fiche `exploitation-plateforme` les statuts [PROPOSITION] d'EXP-24 et EXP-25 selon les preuves obtenues ; mettre à jour le statut d'AUD-QUA-25, AUD-QUA-28, AUD-QUA-29 et signaler AUD-DOC-25 (débloqué par AUD-QUA-25).
- Archiver le changement uniquement sur demande explicite, après revue (`openspec archive isoler-erreurs-taches-planifiees`).
- Après archivage, remplacer dans la fiche les liens vers `/openspec/changes/isoler-erreurs-taches-planifiees/` par la spec principale, puis exécuter `node scripts/verifier-docs.mjs`.
