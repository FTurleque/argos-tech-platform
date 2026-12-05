# Tâches : corriger les fiches et les preuves de test

<!--
Changement documentaire et d'outillage (AUD-TST-37, AUD-DOC-48, AUD-DOC-44, AUD-DOC-07, AUD-DOC-47 hors mention IA par MCP, AUD-DOC-49), skip_specs: true.
Aucune migration Flyway, aucun ADR. Constats : /docs/audit/2026-12-05/README.md (détail : findings.md).
Ordre imposé : groupe 1 (AUD-TST-37) avant groupe 2 (AUD-DOC-48).
Lignes revérifiées au HEAD 8ec6271 (identiques à 5be2c83 pour ces fichiers) ; « audit : :NN » signale une ligne de la preuve d'origine qui a bougé.
Exclu : passerelle-ia.md:120 (changement mentionner-ia-dans-mcp).
-->

## 1. Contrôle des ancres `Classe#méthode` (AUD-TST-37)

- [ ] 1.1 Écrire d'abord dans `scripts/verifier-docs.test.mjs` les cas de design.md D1, qui échouent avant la règle : `Classe#methode` et `paquet/Classe#methode` résolus vers un fichier unique et acceptés quand la méthode est déclarée ; refus « méthode introuvable » (`chain/ResilienceTest#methodeInexistante`, `MatchRulesTest#methodeInexistante`, `scm/RepositoryActivityTest#methodeInexistante`, cas de l'audit) ; refus « classe introuvable » ; refus « classe homonyme » pour `CorrelationTest#x` face à `chain/CorrelationTest.java` et `observabilite/CorrelationTest.java`, accepté une fois qualifié ; ancre de titre en minuscules (`fichier#section`) ignorée ; forme `chemin.java#méthode` inchangée — couvre AUD-TST-37 (RD-1, DC-1) — vérification : `node --test scripts/verifier-docs.test.mjs` échoue sur les nouveaux cas avant 1.2
- [ ] 1.2 Implémenter D1 dans `scripts/verifier-docs.mjs` (fonctions pures exportées de reconnaissance et de résolution, index des `*.java` d'`argos-server/src` construit une fois, branchement dans `verifierAncresDeMethodes`, `:230-237`) et décrire la forme contrôlée dans l'en-tête du script et dans `/docs/specifications/guide-openspec-detailed-uml.md` (« Ce que contrôle `scripts/verifier-docs.mjs` », `:60-71`) — couvre AUD-TST-37 — vérification : `node --test scripts/verifier-docs.test.mjs` vert ; une ancre `chain/ResilienceTest#methodeInexistante` injectée dans une fiche produit `ERREUR … méthode introuvable`, fichier restauré ; essai consigné sous « Preuves »
- [ ] 1.3 Corriger toute ancre rompue ou ambiguë révélée par la règle hors des passages du groupe 2 (l'audit n'en relève aucune sur 22) — couvre AUD-TST-37 — vérification : `node scripts/verifier-docs.mjs` sans erreur d'ancre hors des lignes traitées en 2

## 2. Preuves de test et matrices (AUD-DOC-48)

- [ ] 2.1 Repointer les preuves des fiches sous la forme de design.md D2 — couvre AUD-DOC-48 (RD-2) — vérification : `node scripts/verifier-docs.mjs` sans erreur, la règle de 1.2 active :
  - `/docs/specifications/alertes-digests.md:167` : `alerting/ResumesPeriodiquesTest#horairesDesResumesConformesALaDecisionQ3` (`:47`), pas `AlertesTest` ;
  - `/docs/specifications/activite-projets.md:67`, `:135`, `:139` : `scm/RepositoryActivityTest#contratGithubLectureSeuleSansRedirectionNiJeton` (`:369`) et `#contratGitlab` (`:405`) ; garder `projectintel/ActiviteProjetsTest#pin05S1QuotaEpuiseCollecteReporteeEtAgeAffiche` (`:334`), qui y est bien ; vérifier chaque autre méthode de ces lignes avant de la garder ;
  - `/docs/specifications/radar-standards.md:168` : `SaisieStandardTest` est dans `catalog/standard/` (cité `:157`, `:165`) ; corriger « Tests dans `…/chain/` » ;
  - `/docs/specifications/veille-rss-web.md:159` (WEB-01, audit : :148) : la méthode absente (`adresseSansFluxRefuseeSansCreerDeSource`, retirée par `b29e815`) est remplacée par le test qui prouve le refus sans création, ou « preuve manquante » ; garder `chain/VeilleWebTest#fluxAtomValideCreeLaSourceEtSesArticlesApparaissent` (`:127`) ;
  - `veille-rss-web.md:161` (WEB-03, audit : :150) : `adressePriveeRefuseeSansRequete` devient `ingestion/web/RecuperateurWebTest#adressePriveeRefuseeSansAucuneRequete` (`:149`) ; `redirectionVersAdresseLocaleMetLaSourceEnErreur` repointée vers son remplaçant de `RecuperateurWebTest` ou « preuve manquante » ; garder les 19 méthodes R-19 existantes ;
  - `veille-rss-web.md:165` (WEB-05, audit : :153) : `memeArticleDansDeuxFluxRestitueUneFoisAvecSesDeuxSources` devient `signal/web/DeduplicationTest#memeArticleDansDeuxFluxAMemeEmpreinte` (`:23`) ; garder `chain/VeilleWebTest#contenuDUneSourcePersonnelleCloisonneParCompte` (`:354`) ;
  - `/docs/specifications/inventaire-sbom.md:349` : `ImportPlanifieTest#inv11S1SbomPortantUnPurlMalEncode` et `#inv11S2ErreurImprevuePendantLImportDUnProjet` deviennent `inventory/ParseursInventaireTest#inv11S1PurlMalEncodeEcarteLeResteLu` (`:145`) et `inventory/CheminsEchecInventaireTest#erreurImprevueRetenueEtRelanceeApresLePassage` (`:79`) ;
  - `/docs/specifications/passerelle-ia.md:119` : un parcours navigateur vérifie la mention IA du résumé d'une fiche réglementaire dans les quatre mises en page, données semées, sans modèle réel (`e2e/tests/veille.spec.ts:96`, `:148-149`) ; ne pas toucher `:120`.
- [ ] 2.2 Ajouter à la matrice de `/docs/specifications/exploitation-plateforme.md` (`:248-253`) la ligne EXP-18 : S1 à S3, `2026-12-02-fiabiliser-amorcage-osv` D2, DC-1, tâches 2.2 et 2.4, preuves `docker inspect`, relevé `docker stats`, écriture au-delà du tmpfs — « preuve manquante » tant que la matrice archivée les dit « à exécuter » (`openspec/changes/archive/2026-12-02-fiabiliser-amorcage-osv/tasks.md:39-41`) — couvre AUD-DOC-48 — vérification : relecture ; `node scripts/verifier-docs.mjs` sans erreur
- [ ] 2.3 Corriger les preuves des documents d'architecture — couvre AUD-DOC-48 — vérification : relecture ; `node scripts/inventaires-docs.mjs` et `node scripts/verifier-docs.mjs` sans erreur :
  - `/docs/architecture/arc42/08-concepts-transverses.md:371` (audit : :366) : « tests IA avec jeu de référence » n'existe pas (aucun jeu de référence sous `argos-server/src/test/java/io/argos/aigateway/`) ; écrire « à réaliser » (ADR-0029 `:75`) ; le seul jeu de référence est celui de la corrélation déterministe ;
  - `/docs/architecture/adr/0033-session-oidc-ihm-memoire-bouclage.md:89` : note datée — les tests de bout en bout de connexion existent pour le navigateur et Electron (`e2e/tests/connexion.spec.ts`, `e2e/desktop/connexion.spec.ts`).

## 3. États de livraison des fiches (AUD-DOC-44, AUD-DOC-07)

- [ ] 3.1 Mettre à l'état du HEAD les fiches de sécurité et d'inventaire — couvre AUD-DOC-44 (RD-3) — vérification : relecture contre chaque preuve ; `node scripts/verifier-docs.mjs` sans erreur :
  - `abonnements-veille.md:110` et Q-ABO-2 (`:188`) : une équipe est un espace (`:174`, ADR-0016 `0016-isolation-workspace-rbac-rls.md:18`) ; la question passe à « tranchée par le code, confirmation attendue » (Q-2), `:191` aligné ;
  - `comptes-acces.md:214` (Q-5) : la mémoire seule est la décision d'ADR-0033 (Accepté, `:10`, `:62-65`, `:82`), pas une proposition ; seule une persistance future reste ouverte ;
  - `comptes-acces.md:46` : troisième source, le réglage conservé dans `reglages-poste.json`, avant la valeur par défaut ; la variable du poste prime sur l'emballage (`argos-desktop/src/reglages-emballes.js:4-6`, `:72-86` ; ADR-0047, Décision point 1, `:63-66`) ;
  - `inventaire-sbom.md:342` (Q-INV-3) : réponse de la spec de référence pour les cas couverts (`/openspec/specs/inventaire-sbom/spec.md:273`, `:278`, `:331`), fermeture à confirmer (Q-3) ;
  - `recherche-veille.md:116` : `GET /api/v1/projects` existe (`api/ProjectResource.java` ; `inventaire-sbom.md:321-323`) ; seul reste vrai que l'écran Recherche ne l'utilise pas.
- [ ] 3.2 Mettre à l'état du HEAD les fiches de corrélation, d'IA et de performance — couvre AUD-DOC-44 — vérification : relecture ; `node scripts/verifier-docs.mjs` sans erreur :
  - `correlation-impact.md:253` : retirer « [EXISTANT sur la branche, non intégré] » ; intégré le 2026-11-19 (`:207` ; `TraitementImpacts`, V20) ;
  - `correlation-impact.md:88` : la capacité `passerelle-ia` est livrée (`/openspec/specs/passerelle-ia/spec.md` ; registre `/docs/specifications/README.md:49`) ;
  - `correlation-impact.md:183` : les conditions d'« analyse IA autorisée et nécessaire » sont définies par le code et la configuration (`impact/AnalyseComplementaireIa.java:26-41`, `:61-64` ; `application.properties:258-260` ; COR-13 `:66`) ; fermer Q-COR-1 en le citant ;
  - `passerelle-ia.md:23` (audit : :22), `:9`, `:39` : `regintel` appelle la passerelle (tâches `domaine-reglementaire` et `fiche-reglementaire`, `regintel/AnalyseIa.java:54`, `:68`, `PreparationFiches.java:165`) ; ajouter la tâche `suggestion-standard` du radar (`impact/SuggestionsRadar.java:104` ; `radar-standards.md:54`) aux acteurs, composants et déclencheurs ;
  - `serveur-mcp.md:80` : outils MCP mesurés le 2026-12-01, dans la cible (`/docs/architecture/quality/mesure-performance-api-mcp.md:45-51` ; `performance-api-mcp.md:75`) ; la [QUESTION] devient [EXISTANT] ;
  - `performance-api-mcp.md:131` : ajouter la campagne du 2026-11-20 qui atteint PERF-01-S1 (`:116`, `:75`).
- [ ] 3.3 Mettre à l'état du HEAD les fiches de profils, de notifications, d'exploitation et de veille web — couvre AUD-DOC-44, AUD-DOC-07 — vérification : relecture ; `node scripts/verifier-docs.mjs` sans erreur (dont le contrôle de statut de tâche cité) :
  - `profils-veille.md:58` (AUD-DOC-07) : la tâche 3.3 de `personnaliser-profils-et-affichage` est faite — stratégies de `developpeur` branchées et testées (`openspec/changes/archive/2026-11-19-personnaliser-profils-et-affichage/tasks.md:34`, `:88`) ; seuls les connecteurs restent sans confrontation au code ;
  - `profils-veille.md:83` et `:40` (audit : :82 ; occurrence nouvelle `:40`) : le rapprochement par domaine métier et NOR d'`expert-metier` est implémenté dans `regintel` (`regintel/Qualification.java:15-44` ; `veille-reglementaire.md:64`) ; seul l'identifiant `domaine-metier-nor` du manifeste (`catalog/profils/expert-metier.json:15`) n'est confronté à aucun code ;
  - `profils-veille.md:265` (audit : :253) : la composition de `paginer-listes-restantes` est mesurée — pages profondes (`e2e/resultats/performance/pages-profondes-2026-12-01.json:2-19`) puis campagne du 2026-12-01 (`GET /api/v1/me/veille` p95 172,3 ms, `mesure-performance-api-mcp.md:12`, `:40`) ;
  - `notifications-poste.md:67` : la règle `etiquettes-desktop` et l'environnement `publication-desktop` existent depuis le 2026-11-29 (`openspec/changes/securiser-publication-desktop/tasks.md:35`, `:80`) ;
  - `notifications-poste.md:172` : workflow exécuté — NOT-09-S1 et S3 prouvés, release `desktop-v0.1.0` ; restent S2 et une partie de S4 (`securiser-publication-desktop/tasks.md:61-64`, `:81-82`) ;
  - `notifications-poste.md:151` : la page `/signaux/:id` existe (`argos-ui/src/router.ts:45`, `argos-ui/src/views/SignalView.vue`, `alerting/LiensIhm.java:14`) ;
  - `exploitation-plateforme.md:10` et la ligne du registre (`/docs/specifications/README.md:56`) : livrée aussi pour EXP-18 et EXP-24 à EXP-27 (`/openspec/specs/exploitation-plateforme/spec.md`) ;
  - `veille-rss-web.md:143` (audit : :132) et `:38` : la passerelle est livrée et sert le résumé d'actualité ; ajouter `POST /api/v1/veille-web/actualites/{id}/resume-ia` à la liste d'API `:57` (`api/VeilleWebResource.java:193`, `signal/web/ResumesIaActualites.java:103`, `passerelle-ia.md:8`, `:39`) ;
  - `veille-rss-web.md:145` (audit : :134) : les actualités web et les changements de pages sont présentés par l'écran Recherche (`argos-ui/src/api/recherche-criteres.ts:52-56`, `recherche-veille.md:27-31`) ; les sources ne le sont pas.

## 4. Comportements décrits que le code ne suit plus (AUD-DOC-47, hors mention IA par MCP)

- [ ] 4.1 Corriger `/docs/specifications/alertes-digests.md` — couvre AUD-DOC-47 — vérification : relecture contre le code cité ; `node scripts/verifier-docs.mjs` sans erreur :
  - `:139` : l'évaluation est un observateur asynchrone (ADR-0039 ; `MoteurAlertes.java:142`, `:146-147`) et les alertes sont envoyées par la tâche planifiée ; la corrélation n'attend ni le résumé IA ni les envois d'e-mail (`06-vue-execution.md:43`, `:57`) ;
  - `:41` : rien n'est publié quand la corrélation n'a aucun impact nouveau, rouvert ou changé (`CorrelationEngine.java:211-215`, `:148`) ;
  - `:91` : retirer l'événement `AlerteEmise`, supprimé (aucune occurrence dans `argos-server/src/main` ; registre `:252`) ;
  - `:148` : un document inchangé ne remplace plus l'inventaire ; il n'y a plus de recorrélation quotidienne d'un projet sans changement (`/openspec/specs/inventaire-sbom/spec.md:168-172`, `:300-304`, INV-14-S1) ; « aucune alerte » reste vrai.
- [ ] 4.2 Corriger `exploitation-plateforme.md:51` : archives chiffrées, nommées `<base>-AAAAMMJJ-HHMMSS.sql.gz.age` (`scripts/sauvegarde-commun.sh`, `EXTENSION_CHIFFREE` ; `scripts/sauvegarder-base.sh` ; `:89`) ; `correlation-impact.md:254` : les impacts résolus par le système sont supprimés après 365 jours (`argos.conservation.impacts-resolus=P365D`, `application.properties:318` ; `:63`) — couvre AUD-DOC-47 — vérification : relecture
- [ ] 4.3 Corriger `radar-standards.md:142` (l'annonce s'exécute hors de la requête, RAD-07-S4, ADR-0039 : `impact/RadarProjets.java:219-229`, `@ObservesAsync` ; `alerting/RappelsRadar.java:158` ; la durée du `PUT` ne dépend plus du SMTP ni du nombre de membres, en accord avec `:76`), `inventaire-sbom.md:323` et `:327` (la réponse porte une page de composants, `inventory/InventoryQueries.java:64-66`, `InventoryResource.java:114-121`, `:212`) et `recherche-veille.md:82` et `:117` (au plus 1 000 résultats classés, `signal/recherche/RechercheVeille.java:41-42`, `:74`, V28 ; le p95 ≈ 3,7 s est une mesure d'avant V28, datée et marquée non refaite, `:65`) — couvre AUD-DOC-47 — vérification : relecture
- [ ] 4.4 Compléter DF-REG-2 de `veille-reglementaire.md:112-147` (`:138`) par le refus REG-10 avant tout appel à la forge (`regintel/ExpertiseFiches.java:198-202`, `:222`, `DEMANDE_NON_ADMISE` ; `:72`, `:80`), ou, si la portée du diagramme reste bornée à REG-08 et REG-09, le dire dans sa légende avec renvoi à REG-10 — couvre AUD-DOC-47 — vérification : bloc Mermaid validé, aucun « ; » dans un message ; relecture

## 5. Inventaires et listes de contrôles (AUD-DOC-49)

- [ ] 5.1 Compléter les inventaires d'architecture (design.md D3) — couvre AUD-DOC-49 — vérification : relecture ; blocs validés ; `node scripts/verifier-docs.mjs` sans erreur :
  - `/docs/architecture/diagrams/d-12-frontieres-confiance.md:20` : le composant liste les classes de `api.security` (`Access`, `OidcCallerResolver`, `EnTetesSecurite`, `PolitiqueAdminPlateforme`) ; `JournalRefus` (`audit/JournalRefus.java:34`), `LimiteurDebit` et `CallerResolver` (`commun/securite/LimiteurDebit.java:22`, `CallerResolver.java:6`) sont nommés avec leur module ;
  - `/docs/architecture/arc42/03-contexte-perimetre.md:108`, §3.3, diagramme de contexte, `d-11-deploiement-cible.md:33`, `d-12-frontieres-confiance.md:10` et `01` §1.5 : ajouter data.culture.gouv.fr (`application.properties:369`, `05-vue-blocs.md:248`) et la recherche de mise à jour du client desktop sur GitHub Releases (`argos-desktop/src/main.js:292-300`) ;
  - `/docs/architecture/arc42/02-contraintes.md:15` : exception des neuf API Jakarta sous EPL-2.0 admises par décision du porteur (`scripts/verifier-licences-serveur.mjs:75-85` ; `argos-server/README.md`, décision G3).
- [ ] 5.2 Identifier le diagramme de séquence de §6.7 (`06-vue-execution.md:329`) par le prochain identifiant libre (D-24 au HEAD, à revérifier dans les branches et changements actifs) et l'ajouter à l'inventaire `/docs/architecture/diagrams/README.md:48` ; ajouter DF-COL-4 (`collecte-avis-securite.md:210`) et DF-NOT-2 (`notifications-poste.md:111`) à l'inventaire des diagrammes métier de `/docs/specifications/README.md:61` — couvre AUD-DOC-49 — vérification : `node scripts/verifier-docs.mjs` et `node scripts/inventaires-docs.mjs` sans erreur
- [ ] 5.3 Remplacer les listes de contrôles recopiées par un renvoi à la source (design.md D3) : arc42 §8.11 (`08-concepts-transverses.md:378-387`, audit : :378) et `README.md:87` renvoient à `.github/workflows/integration-continue.yml` et nomment, comme exemples non exhaustifs, les contrôles omis (licences npm de l'IHM et du desktop, garde de version de la base, `verifier-royaume`, fichiers longs, `--rendu`, job E2E et accessibilité, `:91-93`, `:114-116`, `:133-158`, `:169-216`) ; corriger la contradiction `:390` / `:398` (la tâche E2E exécute le script d'installation d'`electron`, `integration-continue.yml:192-195`) ; le guide (`guide-openspec-detailed-uml.md:60-71`) renvoie à l'en-tête de `scripts/verifier-docs.mjs` et ajoute les contrôles omis (identifiants d'exigences cités, matrices des changements actifs, types Mermaid, interdiction de PlantUML ; `:7-8`, `:254-275`, `:363-407`, `:508-550`) ; `README.md:305` reste un renvoi — couvre AUD-DOC-49 — vérification : relecture contre le workflow et le script ; `node scripts/verifier-docs.mjs` sans erreur
- [ ] 5.4 Corriger `/docs/deploiement/synology-et-pc.md:421` (audit : :420) : `scripts/verifier-configuration.mjs` exige qu'une variable soit citée entre accents graves n'importe où dans le guide, pas dans un tableau (`:48`, `:292-312`) ; `.claude/commands/verifier.md:14` : le dossier des rapports du superviseur, ignoré par Git, est exclu par le script (`scripts/verifier-docs.mjs:49-58`), retirer la consigne ; `.claude/README.md` : ajouter `.claude/agent-memory/` (mémoire versionnée de l'agent `archgate:developer`, neuf fichiers) — couvre AUD-DOC-49 — vérification : relecture contre les scripts ; `git ls-files .claude/agent-memory` concorde avec la description

## 6. Vérifications d'intégration

- [ ] 6.1 Valider le changement et la documentation — vérification : `openspec validate corriger-fiches-et-preuves-de-test --strict` réussit ; `node --test scripts/*.test.mjs` vert ; `node scripts/verifier-docs.mjs --rendu` (ou validation Mermaid des blocs modifiés sans `mmdc`), `node scripts/inventaires-docs.mjs`, `node scripts/verifier-nommage.mjs` sans erreur

## Matrice de traçabilité

| Constat | Exigence / scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| AUD-TST-37 | aucune (`skip_specs`) | D1, RD-1, DC-1 | 1.1, 1.2, 1.3 | `scripts/verifier-docs.test.mjs` (cas de 1.1) ; injection | à écrire |
| AUD-DOC-48 | aucune | D2, RD-2 | 2.1, 2.2, 2.3 | `node scripts/verifier-docs.mjs` (règle D1 active) | non réalisée |
| AUD-DOC-44 | aucune | RD-3 | 3.1, 3.2, 3.3 | relecture contre les preuves citées | non réalisée |
| AUD-DOC-07 | aucune | RD-3 | 3.3 | relecture contre `personnaliser-profils-et-affichage/tasks.md:34` | non réalisée |
| AUD-DOC-47 (hors MCP) | aucune | — | 4.1 à 4.4 | relecture contre le code cité ; validation Mermaid (4.4) | non réalisée |
| AUD-DOC-49 | aucune | D3 | 5.1 à 5.4 | relecture ; `verifier-docs`, `inventaires-docs` | non réalisée |

## Preuves

À consigner à l'application (tâche 1.2 : essai d'injection ; tâche 6.1 : contrôles).

## Workflow follow-up

- Selon la réponse à Q-1, ouvrir un changement d'outillage pour les formes `Classe.méthode…`.
- Après `mentionner-ia-dans-mcp`, vérifier que `passerelle-ia.md:120` a été corrigé par ce changement-là.
- Mettre à jour le statut des constats dans le prochain état d'audit.
- Archiver uniquement sur demande explicite (`openspec archive corriger-fiches-et-preuves-de-test`).
