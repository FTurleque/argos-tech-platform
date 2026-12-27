# Tâches : préciser l'obsolescence d'une SBOM et les refus des transitions d'un impact

Partie touchée : Corrélation et impacts (tests de `argos-server`) et documentation durable. Aucun code de production n'est modifié : chaque test ci-dessous doit passer dès son écriture ; un test qui échoue révèle un écart entre le code et la spec, à consigner dans la fiche (« Écarts constatés ») sans adapter ni l'exigence ni le test.

Fichiers de test : `argos-server/src/test/java/io/argos/chain/CorrelationTest.java` et `argos-server/src/test/java/io/argos/chain/EtatTraitementImpactTest.java` (application démarrée, base réelle, jetons réels). Commande ciblée d'un groupe : `mvn -B -f argos-server/pom.xml clean test -Dtest=<Classe>`, un seul Maven à la fois dans le worktree.

## 1. Obsolescence d'une SBOM et consultation (COR-06, COR-08, COR-11)

- [x] 1.1 Écrire dans `CorrelationTest` le test « cor06S2SbomDeTrenteJoursExactsNiveauExact » : horloge fixée par `argos-server/src/test/java/io/argos/testsupport/HorlogeReglable.java`, SBOM générée 30 jours exactement avant l'instant de l'horloge, niveau `EXACT` — couvre COR-06-S2 — vérification : le test passe — preuve : vert (tâche 4.4)
- [x] 1.2 Écrire dans `CorrelationTest` le test « cor06S3SbomDeTrenteJoursEtUneSecondeNiveauProbable » : même montage, SBOM générée 30 jours et une seconde avant, niveau `PROBABLE` ; il s'apparie à 1.1, qui prouve que le même montage donne `EXACT` — couvre COR-06-S3 — vérification : le test passe — preuve : vert (tâche 4.4)
- [x] 1.3 Extraire de `chain/CorrelationTest#cor08S1EtS2ConsultationFiltreeEtRefusJournalise` les assertions de l'impact inexistant (404, aucun refus journalisé de plus) dans un test « cor08S3ImpactInexistantSansRefusJournalise », en gardant l'assertion positive du refus journalisé de COR-08-S2 dans la méthode d'origine — couvre COR-08-S2, COR-08-S3 — vérification : les deux tests passent — preuve : vert (tâche 4.4)
- [x] 1.4 Vérifier que COR-11-S1 garde sa preuve (`CorrelationTest`, résolution `COMPOSANT_RETIRE`) et que la durée est prouvée par EXP-26-S5 (`argos-server/src/test/java/io/argos/impact/ConservationImpactsResolusTest.java`) — couvre COR-11-S1 — vérification : références inscrites dans la matrice, aucune assertion retirée — preuve : `chain/CorrelationTest#composantRevenuRouvreLImpactSansDoublon` et `impact/ConservationImpactsResolusTest#exp26S5SeulLImpactResoluParLeSystemeEchuEstSupprime` passent, références dans la matrice
- [x] 1.5 Écrire dans `CorrelationTest` le test « cor06S4SbomSansDateDeGenerationNiveauProbable » : SBOM CycloneDX conforme sans `metadata.timestamp`, importée à l'instant de l'horloge, niveau `PROBABLE` ; il s'apparie à 1.1, où la même SBOM datée donne `EXACT` — couvre COR-06-S4 — vérification : le test passe — preuve : vert (tâche 4.4)

## 2. Transitions d'état et filtre (COR-12, COR-17, COR-18, COR-19)

- [x] 2.1 Extraire de `EtatTraitementImpactTest#cor12S2ListeFiltreeParEtat` un test « cor12S3EtatDeFiltreInconnu » (400 `DONNEE_INVALIDE`, attribut `etat`, sur la liste du signal et sur celle du projet) — couvre COR-12-S3 — vérification : le test passe — preuve : vert (tâche 4.4)
- [x] 2.2 Extraire de la même méthode un test « cor12S4ImpactsDuProjetDUnAutreEspace » : 404 pour un membre de l'espace B seulement, avec et sans filtre, et une ligne `NON_MEMBRE` dans `refus_acces` ; assertion positive appariée : un membre de l'espace A obtient la liste — couvre COR-12-S4 — vérification : le test passe — preuve : vert (tâche 4.4)
- [x] 2.3 Écrire dans `EtatTraitementImpactTest` le test « cor17S1MotifEtCommentaireDeMilleCaracteres » (200, état `ECARTE`, textes entiers dans l'historique) — couvre COR-17-S1 — vérification : le test passe — preuve : vert (tâche 4.4)
- [x] 2.4 Écrire le test « cor17S2MotifDeMilleUnCaracteres » (400, attribut `motif`, état et historique inchangés) — couvre COR-17-S2 — vérification : le test passe — preuve : vert (tâche 4.4)
- [x] 2.5 Extraire de `EtatTraitementImpactTest#cor10S4EcarterSansMotifEtDonneesInvalides` l'assertion du commentaire de 1 001 caractères dans un test « cor17S3CommentaireDeMilleUnCaracteres » — couvre COR-17-S3 — vérification : les deux tests passent, COR-10-S4 garde ses assertions — preuve : vert (tâche 4.4)
- [x] 2.6 Écrire le test « cor17S4EspacesDeBordNonComptes » (motif de 1 000 caractères entouré d'espaces : 200, motif historisé sans les espaces) — couvre COR-17-S4 — vérification : le test passe — preuve : vert (tâche 4.4)
- [x] 2.7 Écrire le test « cor17S5AutreEspaceAvantLaSaisie » (administratrice de l'espace A, impact de l'espace B, motif de 1 001 caractères : 404, refus `NON_MEMBRE`, état inchangé) — couvre COR-17-S5 — vérification : le test passe — preuve : vert (tâche 4.4)
- [x] 2.8 Renommer le test « invC3ImpactSansComposantNeRedevientPasActif » d'`EtatTraitementImpactTest` en « cor18S1EtS2ImpactResoluSansComposantNonReactive », sans retirer d'assertion ; le test unitaire homonyme de `argos-server/src/test/java/io/argos/impact/EtatImpactTest.java` reste — couvre COR-18-S1, COR-18-S2 — vérification : le test passe, la fiche cite le nouveau nom (tâche 3.1) — preuve : vert (tâche 4.4)
- [x] 2.9 Écrire le test « cor18S3ImpactEcarteSansComposant » (impact écarté, composant retiré par un import, demande vers `OUVERT` : 409, état `ECARTE`, historique inchangé) — couvre COR-18-S3 — vérification : le test passe — preuve : vert (tâche 4.4)
- [x] 2.10 Écrire le test « cor18S4ImpactOuvertSansComposantNonConfirme » : l'état transitoire (impact `OUVERT`, `component_id` nul) se pose dans la base de test, la demande vers `CONFIRME` reçoit 409 et le message nomme `ECARTE` et `RESOLU` — couvre COR-18-S4 — vérification : le test passe — preuve : vert (tâche 4.4)
- [x] 2.11 Écrire le test « cor18S5ComposantPresentReouvertureAcceptee » (impact écarté, composant présent, demande vers `OUVERT` : 200 et transition historisée) : assertion positive appariée aux refus de 2.8 à 2.10 — couvre COR-18-S5 — vérification : le test passe — preuve : vert (tâche 4.4)
- [x] 2.12 Écrire le test « cor18S6AutreEspaceAvantLaTransition » (404 et non 409, refus `NON_MEMBRE`) — couvre COR-18-S6 — vérification : le test passe — preuve : vert (tâche 4.4)
- [x] 2.13 Écrire le test « cor19S1DeuxConfirmationsSimultanees » avec `argos-server/src/test/java/io/argos/testsupport/EnParallele.java` : une réponse 200, une réponse 409 `TRANSITION_INTERDITE`, état `CONFIRME`, une seule ligne d'historique — couvre COR-19-S1 — vérification : le test passe dix fois de suite — preuve : dix passages verts par `@RepeatedTest(10)`, les deux demandes étant retenues par un verrou de la ligne
- [x] 2.14 Écrire le test « cor19S2DemandesSimultaneesVersDeuxEtats » (une acceptée, une refusée 409, état de la demande acceptée, une seule ligne d'historique), les deux demandes étant retenues par un verrou de la ligne `project_impact` pris depuis une autre connexion, sur le modèle de `DefenseEnProfondeurTest` — couvre COR-19-S2 — vérification : le test passe dix fois de suite — preuve : dix passages verts par `@RepeatedTest(10)`, attente des deux demandes observée dans `pg_locks`
- [x] 2.15 Extraire de `EtatTraitementImpactTest#cor10S3TransitionNonPrevueEt409Idempotent` l'assertion de la demande répétée vers l'état courant dans un test « cor19S3DemandeRepeteeVersLEtatCourant » — couvre COR-19-S3 — vérification : les deux tests passent, COR-10-S3 garde ses assertions — preuve : vert (tâche 4.4)

## 3. Documentation durable

- [x] 3.1 Mettre à jour la fiche [/docs/specifications/correlation-impact.md](/docs/specifications/correlation-impact.md) : en-tête (ce changement, RI-10), règles métier (COR-06 au seuil strict, compté depuis la date de génération, SBOM sans date de génération obsolète ; lignes COR-17, COR-18, COR-19 en [EXIGENCE]), critères d'acceptation, tableau de traçabilité, noms de tests renommés, et les réponses du porteur du projet du 2026-12-24 à Q-1 et Q-2 ; ne pas toucher à l'écart P-6 — couvre COR-06, COR-08, COR-11, COR-12, COR-17, COR-18, COR-19 — vérification : `node scripts/verifier-docs.mjs` sans erreur — preuve : 0 erreur
- [x] 3.2 Corriger l'explication de DF-COR-3 dans la fiche : « obsolète strictement plus de 30 jours après sa date de génération, ou sans date de génération » — couvre COR-06 — vérification : `node scripts/verifier-docs.mjs` sans erreur — preuve : 0 erreur
- [x] 3.3 Mettre à jour le registre [/docs/specifications/README.md](/docs/specifications/README.md) : ligne de `correlation-impact` (ce changement, en cours) et tableau « Inventaire OpenSpec » (RI-5, RI-6) — vérification : `node scripts/verifier-docs.mjs` sans erreur
- [x] 3.4 Arc42, glossaire, diagrammes et ADR : aucune mise à jour, aucune vue n'étant dessinée et aucun terme, frontière ni décision ne changeant — vérification : relecture de arc42 §6.1 et §12 pour le mot « obsolète », résultat noté ici — résultat : le mot « obsolète » est absent des douze sections d'arc42, aucune mise à jour

## 4. Vérifications d'intégration

- [x] 4.1 Valider le changement — vérification : `openspec validate preciser-obsolescence-et-transitions-des-impacts --strict` réussit — preuve : « is valid »
- [x] 4.2 Rejouer les contrôles ciblés des fichiers modifiés — vérification : `node scripts/verifier-docs.mjs`, `node scripts/verifier-configuration.mjs` et `node scripts/verifier-nommage.mjs` sans erreur, tests d'architecture de la tâche 4.4 — preuve : trois scripts sans erreur
- [x] 4.3 Contrôler les ADR — vérification : `archgate check` sans violation, en relevant le nombre de règles exécutées (un total de 0 ne prouve rien) — preuve : 7 règles exécutées, 7 réussies
- [x] 4.4 Rejouer les deux classes de test touchées — vérification, agent : `mvn -B -f argos-server/pom.xml clean test -Dtest=<classes touchées>` local, décomptes de tests et de tests sautés notés ici ; la suite complète est rejouée sur la branche de campagne — preuve : `chain/CorrelationTest` 20 tests, `chain/EtatTraitementImpactTest` 46 tests (dont vingt passages de COR-19-S1 et S2), aucun échec ni test sauté ; avec les tests unitaires et d'architecture ciblés, 164 tests verts

## Matrice de traçabilité

« passe » : test exécuté et réussi pour ce changement (tâche 4.4).

| Exigence | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| COR-06 | COR-06-S1 | design.md, « Contexte technique » | — | `argos-server/src/test/java/io/argos/chain/MatchRulesTest.java`, méthode `cor06S1ProbableSurInventaireDeRepliOuSbomObsolete` | passe |
| COR-06 | COR-06-S2 | design.md, D1 | 1.1 | « cor06S2SbomDeTrenteJoursExactsNiveauExact » | passe |
| COR-06 | COR-06-S3 | design.md, D1 | 1.2 | « cor06S3SbomDeTrenteJoursEtUneSecondeNiveauProbable » | passe |
| COR-06 | COR-06-S4 | design.md, D1 | 1.5 | « cor06S4SbomSansDateDeGenerationNiveauProbable » | passe |
| COR-08 | COR-08-S1 | design.md, « Contexte technique » | — | `chain/CorrelationTest#cor08S1EtS2ConsultationFiltreeEtRefusJournalise` | passe |
| COR-08 | COR-08-S2 | design.md, « Contexte technique » | 1.3 | `chain/CorrelationTest#cor08S1EtS2ConsultationFiltreeEtRefusJournalise` | passe |
| COR-08 | COR-08-S3 | design.md, « Contexte technique » | 1.3 | « cor08S3ImpactInexistantSansRefusJournalise » | passe |
| COR-11 | COR-11-S1 | design.md, D3 | 1.4 | `argos-server/src/test/java/io/argos/chain/CorrelationTest.java` ; durée : EXP-26-S5 | passe |
| COR-11 | COR-11-S2 à COR-11-S5 | inchangés | — | `argos-server/src/test/java/io/argos/chain/CorrelationTest.java` | passe |
| COR-12 | COR-12-S1, COR-12-S2 | inchangés | — | `EtatTraitementImpactTest#cor12S1HistoriqueConsulteParUnLecteur`, `#cor12S2ListeFiltreeParEtat` | passe |
| COR-12 | COR-12-S3 | design.md, « Contexte technique » | 2.1 | « cor12S3EtatDeFiltreInconnu » | passe |
| COR-12 | COR-12-S4 | design.md, « Sécurité et isolation » | 2.2 | « cor12S4ImpactsDuProjetDUnAutreEspace » | passe |
| COR-17 | COR-17-S1 | design.md, D2 | 2.3 | « cor17S1MotifEtCommentaireDeMilleCaracteres » | passe |
| COR-17 | COR-17-S2 | design.md, D2 | 2.4 | « cor17S2MotifDeMilleUnCaracteres » | passe |
| COR-17 | COR-17-S3 | design.md, D2 | 2.5 | « cor17S3CommentaireDeMilleUnCaracteres » | passe |
| COR-17 | COR-17-S4 | design.md, « Contexte technique » | 2.6 | « cor17S4EspacesDeBordNonComptes » | passe |
| COR-17 | COR-17-S5 | design.md, « Sécurité et isolation » | 2.7 | « cor17S5AutreEspaceAvantLaSaisie » | passe |
| COR-18 | COR-18-S1, COR-18-S2 | design.md, « Contexte technique » | 2.8 | « cor18S1EtS2ImpactResoluSansComposantNonReactive » | passe |
| COR-18 | COR-18-S3 | design.md, « Contexte technique » | 2.9 | « cor18S3ImpactEcarteSansComposant » | passe |
| COR-18 | COR-18-S4 | design.md, « Contexte technique » | 2.10 | « cor18S4ImpactOuvertSansComposantNonConfirme » | passe |
| COR-18 | COR-18-S5 | design.md, « Contexte technique » | 2.11 | « cor18S5ComposantPresentReouvertureAcceptee » | passe |
| COR-18 | COR-18-S6 | design.md, « Sécurité et isolation » | 2.12 | « cor18S6AutreEspaceAvantLaTransition » | passe |
| COR-19 | COR-19-S1 | design.md, « Transactions, concurrence et idempotence » | 2.13 | « cor19S1DeuxConfirmationsSimultanees » | passe |
| COR-19 | COR-19-S2 | design.md, « Transactions, concurrence et idempotence » | 2.14 | « cor19S2DemandesSimultaneesVersDeuxEtats » | passe |
| COR-19 | COR-19-S3 | design.md, « Contexte technique » | 2.15 | « cor19S3DemandeRepeteeVersLEtatCourant » | passe |

## Workflow follow-up

- Q-1 et Q-2 de la proposition sont répondues le 2026-12-24 ; l'écart P-6 reste à arbitrer, hors de ce changement.
- Archiver le changement uniquement sur demande explicite, après revue (`openspec archive preciser-obsolescence-et-transitions-des-impacts`).
- Après archivage, remplacer dans la fiche les liens vers `/openspec/changes/archive/2026-12-27-preciser-obsolescence-et-transitions-des-impacts/` par la spec principale ou le dossier d'archive, puis exécuter `node scripts/verifier-docs.mjs`.
