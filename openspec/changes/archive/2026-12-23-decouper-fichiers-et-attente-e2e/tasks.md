# Tâches : découper deux fichiers démesurés et remplacer l'attente fixe d'un parcours E2E

<!--
Refactoring et test du sprint 2 (AUD-QUA-44, AUD-TST-40), skip_specs: true. Aucune migration Flyway, aucun ADR.
Décisions du porteur du projet, 2026-12-15 : découper RechercheView.vue et SubscriptionService.java sous 300 lignes ;
signaler-fichiers-longs.mjs signale sans bloquer ; LecteurJorf non touché ; attente fixe remplacée par un état observable.
Constats : /docs/project/audits/2026-12-14/findings.md.
-->

## 1. Écran Recherche (AUD-QUA-44)

- [x] 1.1 Faire lire par `argos-ui/tests/recherche.test.mjs` l'ensemble des sources de l'écran (la vue et les fichiers de son dossier de sections, design.md D1) au lieu du seul `RechercheView.vue`, avec les mêmes expressions ; vérifier d'abord que le test reste vert sur le code actuel (dossier absent : la vue seule) — couvre AUD-QUA-44, RCH-01 à RCH-04 (inchangés) — vérification : `npm --prefix argos-ui test` vert avant le découpage, assertions inchangées
- [x] 1.2 Extraire les quatre sections de `RechercheView.vue` (critères, sujets à suivre, éléments de veille, vues enregistrées) dans le dossier de sections, à comportement constant (design.md D1) — couvre AUD-QUA-44, RCH-01 à RCH-04, RCH-08 (inchangés) — vérification : `npm --prefix argos-ui test` (dont `argos-ui/tests/vues/recherche.spec.ts`, `argos-ui/tests/vues/recherche-sujets.spec.ts`), `npm --prefix argos-ui run typecheck` et `npm --prefix argos-ui run build` verts sans modification d'assertion ; `node scripts/verifier-nommage.mjs` vert
- [x] 1.3 Compter les lignes de `RechercheView.vue` et de chaque section — couvre AUD-QUA-44, design.md I-1 [DÉCISION — porteur du projet, 2026-12-15] — vérification : `wc -l` ≤ 300 pour chaque fichier, consigné sous « Preuves »
- [x] 1.4 Fiche `/docs/specifications/recherche-veille.md:33` : fichiers de l'écran — couvre AUD-QUA-44 — vérification : `node scripts/verifier-docs.mjs` sans erreur

## 2. `SubscriptionService` (AUD-QUA-44)

- [x] 2.1 Écrire d'abord l'extension de la règle `seuleLApiChangeLEtatOuSupprimeUnAbonnement` d'`argos-server/src/test/java/io/argos/architecture/SubscriptionIsolationTest.java` (méthodes `suspend`, `reactivate`, `delete` de toute classe de `workspace.subscription`), prouvée contre une classe d'exemple de `architecture/exemples` hors d'`api` qui appelle une telle méthode — couvre AUD-QUA-44, design.md I-3 — vérification : la règle échoue sur la classe d'exemple et passe sur le code de production
- [x] 2.2 Extraire de `SubscriptionService.java` les classes de paquet de design.md D2 (validation et contrôle des filtres, suivis uniques sous verrou, stockage et lectures, état et retrait), à comportement constant ; `SubscriptionService` garde ses types, constantes et méthodes publiques `@Transactional`, qui délèguent ; reporter dans `SubscriptionServiceTest` et `UniciteSuiviSujetTest` les références aux méthodes déplacées, sans modification d'assertion — couvre AUD-QUA-44, design.md I-2 — vérification : `SubscriptionIsolationTest` (trois règles), `SubscriptionServiceTest`, `UniciteSuiviSujetTest` et `chain/SubscriptionTest` passent ; aucune classe hors de `workspace.subscription` n'est modifiée (`git diff --stat`)
- [x] 2.3 Exécuter la suite du serveur — couvre AUD-QUA-44, design.md I-2 — vérification : `mvn -B -f argos-server/pom.xml clean verify` vert (PMD, JaCoCo, `MethodesAtteintesEnProductionTest`, `ModuleBoundariesTest`, `ProprieteTablesTest`) ; `node scripts/verifier-couverture-modules.mjs` vert
- [x] 2.4 Compter les lignes et relancer le signalement — couvre AUD-QUA-44, design.md I-1 [DÉCISION — porteur du projet, 2026-12-15] — vérification : `wc -l` ≤ 300 pour `SubscriptionService.java` et chaque classe extraite ; `node scripts/signaler-fichiers-longs.mjs` ne cite aucun fichier de `workspace/subscription`, sort avec le code 0 et cite toujours `LecteurJorf.java`, non modifié
- [x] 2.5 arc42 §5.3 (`/docs/architecture/arc42/05-vue-blocs.md:139`, `:284`, `:302`, `:318`) : `SubscriptionService` reste le point d'entrée ; nommer la classe des suivis uniques sous verrou là où la ligne les décrit — couvre AUD-QUA-44 — vérification : `node scripts/verifier-docs.mjs` sans erreur

## 3. Parcours de la chaîne sans attente fixe (AUD-TST-40)

- [x] 3.1 Dans `e2e/support/donnees.ts`, créer dans `preparerChaine`, s'il n'existe pas, l'abonnement `PERSONAL` immédiat `DESKTOP` du témoin `marc` sur les paquets de la chaîne, et une lecture de ses alertes ; dans `e2e/tests/chaine-automatisee.spec.ts`, remplacer `page.waitForTimeout(5_000)` par l'attente de l'alerte du témoin pour l'avis « suspendu », puis garder l'assertion d'absence chez `gina` ; corriger le commentaire (design.md D3, DC-1) — couvre AUD-TST-40, ABO-07-S1 (inchangé), design.md I-4 — vérification : `npm --prefix e2e run typecheck` vert ; `git grep waitForTimeout -- e2e/tests` vide
- [x] 3.2 Essai de mutation local, non versionné : réactiver l'abonnement de `gina` par l'API juste avant la programmation de l'avis « suspendu » ; constater l'échec de l'assertion d'absence, puis retirer la mutation — couvre AUD-TST-40 [DÉCISION — porteur du projet, 2026-12-15 : garder un contrôle qui échouerait si une alerte apparaissait] — vérification : échec constaté et consigné sous « Preuves » ; parcours vert sans la mutation
- [x] 3.3 `e2e/README.md` : données de la chaîne (abonnement du témoin) et ligne du tableau « Parcours » de `tests/chaine-automatisee.spec.ts` — couvre AUD-TST-40 — vérification : `node scripts/verifier-docs.mjs` sans erreur

## 4. `CollecteMusiqueTest` (AUD-QUA-44)

- [x] 4.1 Découper `CollecteMusiqueTest.java` (dossier `argos-server/src/test/java/io/argos/entites/`) par groupe de scénarios (design.md D4) : réponses factices et lectures communes dans une classe d'appui du même dossier, chaque classe de test sous 800 lignes, mêmes tests et mêmes assertions — couvre AUD-QUA-44, ENT-13 à ENT-16 (inchangés), design.md I-5 [DÉCISION — porteur du projet, 2026-12-18] — vérification : `mvn -B -f argos-server/pom.xml clean verify` vert, nombre de tests de `entites` inchangé, `wc -l` < 800 pour chaque fichier, consigné sous « Preuves »

## 5. Vérifications d'intégration

- [x] 5.1 Valider le changement — vérification : `openspec validate decouper-fichiers-et-attente-e2e --strict` réussit
- [x] 5.2 Contrôles des fichiers modifiés (`node .claude/scripts/verifier-changements.mjs`) et `archgate check` — vérification : tout est vert
- [x] 5.3 Campagne E2E complète (`npm --prefix e2e test`, ou job E2E de la pull request), dont `e2e/tests/chaine-automatisee.spec.ts`, `e2e/tests/recherche.spec.ts` et `e2e/desktop/recherche.spec.ts` — vérification : verte ; durée de l'étape de l'abonnement suspendu relevée sous « Preuves »

## Matrice de traçabilité

| Constat | Exigence / scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| AUD-QUA-44 (écran Recherche) | RCH-01 à RCH-04, RCH-08 (inchangés) | design.md D1, I-1 | 1.1, 1.2, 1.3 | `argos-ui/tests/recherche.test.mjs`, `argos-ui/tests/vues/recherche.spec.ts`, `argos-ui/tests/vues/recherche-sujets.spec.ts`, `wc -l` | prouvé |
| AUD-QUA-44 (`SubscriptionService`) | exigences des abonnements (inchangées) | design.md D2, I-1, I-2 | 2.2, 2.3, 2.4 | `SubscriptionServiceTest`, `UniciteSuiviSujetTest`, `chain/SubscriptionTest`, `mvn clean verify`, `scripts/signaler-fichiers-longs.mjs` | prouvé |
| AUD-QUA-44 (règle d'état) | ABO-07, ABO-08 (inchangés) | design.md D2, I-3 | 2.1 | `SubscriptionIsolationTest` et classe d'exemple | prouvé |
| AUD-QUA-44 (`CollecteMusiqueTest`) | ENT-13 à ENT-16 (inchangés) | design.md D4, I-5 | 4.1 | `CollecteMusiqueTest` et classes extraites, `mvn clean verify`, `wc -l` | prouvé |
| AUD-QUA-44 (documentation) | aucune | design.md « Documentation durable impactée » | 1.4, 2.5 | `node scripts/verifier-docs.mjs` | prouvé |
| AUD-TST-40 | ABO-07-S1 (inchangé) | design.md D3, I-4, DC-1 | 3.1, 3.2, 5.3 | `e2e/tests/chaine-automatisee.spec.ts` ; essai de mutation | prouvé |
| AUD-TST-40 (documentation) | aucune | design.md « Documentation durable impactée » | 3.3 | `node scripts/verifier-docs.mjs` | prouvé |

## Preuves

- Au HEAD `c37b73dc` (2026-12-15) : `RechercheView.vue` 605 lignes, `SubscriptionService.java` 667 lignes (`wc -l`) ; `node scripts/signaler-fichiers-longs.mjs` signale 25 fichiers Java ; `e2e/tests/chaine-automatisee.spec.ts:154` est la seule attente fixe de `e2e/tests`.
- Au HEAD `47c04b3d` (2026-12-18) : `CollecteMusiqueTest.java` 931 lignes (`wc -l`).
- Tâche 1.1 (2026-12-18) : `argos-ui/tests/recherche.test.mjs` lit la vue et les fichiers `.vue` et `.ts` de `argos-ui/src/views/recherche/` (dossier absent : la vue seule), expressions inchangées ; `npm --prefix argos-ui test` vert avant le découpage (517 tests `node --test`, 702 tests Vitest).
- Tâches 1.2 et 1.3 (2026-12-18) : `npm --prefix argos-ui test` vert (517 et 702 tests, mêmes assertions), `npm --prefix argos-ui run typecheck`, `npm --prefix argos-ui run build` et `node scripts/verifier-budget-ihm.mjs argos-ui/dist` verts, `node scripts/verifier-nommage.mjs` : 0 violation. `wc -l` : `RechercheView.vue` 183, `SectionCriteres.vue` 183, `SectionVues.vue` 143, `SectionResultats.vue` 88, `SectionSujets.vue` 67, `sujets-trouves.ts` 108, `erreurs.ts` 17 (tous ≤ 300). Une première exécution à froid de Vitest a échoué sur `tests/vues/connexion.spec.ts` (vue lue avant la fin du chargement différé) ; trois relances du fichier et deux de la suite complète sont vertes.
- Tâche 1.4 (2026-12-18) : fiche `recherche-veille` à jour (trois lignes) ; `node scripts/verifier-docs.mjs` : aucune erreur.
- Tâche 2.1 (2026-12-18) : `SubscriptionIsolationTest` : 5 tests verts ; la règle `regleDesChangementsDEtat` (méthodes `suspend`, `reactivate`, `delete` de toute classe de `io.argos.workspace.subscription`) échoue sur `architecture/exemples/AppelantDEtatDUnAbonnement` et passe sur le code de production ; `laRegleVisePareillementLesClassesDuPaquet` prouve qu'elle reconnaît l'appel de `SubscriptionService` à `EtatAbonnements.suspend`.
- Tâches 2.2 et 2.4 (2026-12-18) : `SubscriptionIsolationTest` (5), `SubscriptionServiceTest` (14), `UniciteSuiviSujetTest` (5), `chain/SubscriptionTest` (30) verts ; `git diff --stat origin/main -- argos-server/src/main` : six fichiers, tous dans `workspace/subscription`. `wc -l` : `SubscriptionService` 207, `StockageAbonnements` 216, `SuivisUniques` 185, `ValidationAbonnement` 178, `EtatAbonnements` 105, `ValeursAbonnement` 17 (tous ≤ 300). `node scripts/signaler-fichiers-longs.mjs` : code 0, 24 fichiers cités, aucun de `workspace/subscription`, `LecteurJorf.java` (302 lignes) toujours cité. `mvn pmd:check@seuils-methodes` : succès.
- Tâche 2.5 (2026-12-18) : arc42 §5.3, ligne `workspace` des sujets, nomme `SuivisUniques` (suivis uniques sous verrou) et garde `SubscriptionService` comme point d'entrée ; `node scripts/verifier-docs.mjs` : aucune erreur.
- Tâche 3.1 (2026-12-18) : `npm --prefix e2e run typecheck` sans erreur ; `git grep waitForTimeout -- e2e/tests` : aucun résultat ; `npm --prefix e2e test -- --project=portail-web chaine-automatisee.spec.ts` (Keycloak de test sur 8181, `quarkus:dev`) : parcours vert en 49,4 s, étape de l'abonnement suspendu comprise (l'attente fixe de 5 s est retirée).
- Tâche 3.2 (2026-12-18), essai de mutation local non versionné : réactivation de l'abonnement de `gina` par `POST /api/v1/subscriptions/{id}/reactivation` juste avant la programmation de l'avis « suspendu » : le parcours échoue à l'assertion « aucune alerte au titre de l’abonnement suspendu » (`Received` : l'identifiant de l'alerte de `gina`) ; mutation retirée (`git checkout`), parcours vert sans elle.
- Tâche 3.3 (2026-12-18) : `e2e/README.md` (données de la chaîne, ligne du tableau « Parcours ») ; `node scripts/verifier-docs.mjs` : aucune erreur.
- Écran Recherche en navigateur (2026-12-18) : `npm --prefix e2e test -- --project=portail-web recherche.spec.ts` : vert (RCH-01, RCH-02-S1, RCH-04-S1). Le parcours du client desktop est celui du job E2E de la pull request.
- Tâche 4.1, lignes (2026-12-18) : `wc -l` : `AppuiCollecteMusique` 262, `CollecteMusiqueParutionsTest` 205, `CollecteMusiqueCreditsEtPassagesTest` 505 (tous < 800, contre 931) ; 27 méthodes `@Test` avant (`CollecteMusiqueTest`) et 27 après (9 et 18) ; `mvn -B -f argos-server/pom.xml clean test -Dtest='CollecteMusique*Test,ListeTestsDockerTest'` : 9 + 18 tests verts, `tests-docker.txt` à jour ; fiche `entites-suivies` et arc42 §8 citent les nouvelles classes.
- Tâches 2.3 et 4.1 (2026-12-18) : `mvn -B -f argos-server/pom.xml clean verify` vert (3018 tests, 0 échec, 0 erreur ; PMD et JaCoCo compris) et `node scripts/verifier-couverture-modules.mjs` vert, lancés par `node .claude/scripts/verifier-changements.mjs`.
- Tâches 5.1 et 5.2 (2026-12-18) : `openspec validate decouper-fichiers-et-attente-e2e --strict` : valide ; `node .claude/scripts/verifier-changements.mjs` : 0 commande en échec ; `archgate check` : aucun échec.
- Tâche 5.3, campagne complète : job « E2E et accessibilité sur l'image construite » vert sur la [pull request 360](https://github.com/FTurleque/argos-tech-platform/actions/runs/50336482734/job/155277511030) (2026-12-18 : 71 parcours puis 121 contrôles d'accessibilité, dont `chaine-automatisee.spec.ts` en 42,5 s, `tests/recherche.spec.ts` et `desktop/recherche.spec.ts`), et de nouveau au commit `a08dd1b8` de `main` (2026-12-22).
- Tâche 5.3, durée de l'étape : 13,0 s pour « abonnement suspendu : critères conservés, aucune alerte (ABO-07-S1) », lue dans `e2e/test-results/rapport.json` après `npm --prefix e2e test -- --project=portail-web chaine-automatisee.spec.ts recherche.spec.ts` au commit `81adb663` (2026-12-22, poste Windows, `quarkus:dev`, Keycloak de test sur 8181 : 6 parcours verts, chaîne en 41,6 s).


## Workflow follow-up

- Mettre à jour le statut d'AUD-QUA-44 et d'AUD-TST-40 dans le prochain état d'audit.
- Archiver le changement uniquement sur demande explicite, après revue (`openspec archive decouper-fichiers-et-attente-e2e`).
