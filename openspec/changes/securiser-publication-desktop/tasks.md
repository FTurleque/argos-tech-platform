# Tâches : Sécuriser la chaîne de publication et de mise à jour du client desktop

<!--
Changement issu de l'audit du 2026-11-28, sprint 2 (/docs/audit/2026-11-28/sprints.md) : AUD-DEP-29, AUD-DEP-30, AUD-SEC-33, AUD-DEP-15, AUD-DOC-04.
Mesure conservatoire : aucune étiquette desktop-v* avant la fin de ce changement ; levée par le porteur le 2026-11-29 (« Preuves », 6.2).
Aucune migration Flyway.
-->

## 1. Décisions du porteur et préparation

- [x] 1.1 Faire trancher Q-1 (authenticité de la mise à jour), Q-2 (forme de l'amendement d'ADR-0022 décision 3) et Q-3 (environnement GitHub avec approbation) par le porteur — tranchées le 2026-11-29 : option B, pas de certificat, nouvelle version annoncée et jamais téléchargée ni installée automatiquement, renvoi à la release vérifiable par attestation, restriction d'usage (client non signé, avertissement SmartScreen documenté), options A, C et D écartées (design.md, D3) ; nouvel ADR « adresse du serveur et émetteur résolus à l'exécution » (ADR-0047, Accepté) remplaçant partiellement le point 3 d'ADR-0022, révision datée écartée (D1) ; publication soumise à un environnement à approbation obligatoire du mainteneur en plus de la protection des étiquettes, protection seule écartée (D5) — couvre AUD-SEC-33, AUD-DEP-15, AUD-DEP-29, AUD-DEP-30, NOT-07 à NOT-09 — vérification : réponses datées dans proposal.md
- [x] 1.3 Rappeler au porteur la mesure conservatoire (aucune étiquette `desktop-v*` avant la tâche 6.2) et élargir l'objectif de `/docs/specifications/notifications-poste.md` au client de poste (distribution, adresse, mise à jour), contenu marqué [PROPOSITION] `securiser-publication-desktop` — couvre NOT-07 à NOT-09 — vérification : `git tag -l "desktop-v*"` vide ; `node scripts/verifier-docs.mjs` sans erreur

## 2. Adresse du serveur fournie à l'IHM

- [x] 2.1 Étendre la résolution des réglages (`argos-desktop/src/reglages-emballes.js`, `preferences.js`) : variable du poste, puis emballage recopié dans `reglages-poste.json`, puis réglage conservé, puis défaut ; URL invalide ignorée et journalisée (design.md D2) — couvre AUD-DEP-29, NOT-07-S2, NOT-07-S3 — vérification : `npm --prefix argos-desktop test` avec nouveaux cas dans `test/reglages-emballes.test.js` et `test/preferences.test.js`
- [x] 2.2 Transmettre `apiUrl` et `oidcUrl` à la fenêtre (arguments supplémentaires) et les exposer en lecture sous `window.argosDesktop.serveur` ; vérifier que la CSP utilise les mêmes valeurs (design.md D1, INV-1) — couvre AUD-DEP-29, NOT-07-S1, NOT-07-S2 — vérification : `test/preload.test.js` et `test/main.test.js` passent ; `npm --prefix argos-desktop run check` vert
- [x] 2.3 Faire préférer à `argos-ui/src/api/client.ts` l'adresse du pont quand elle existe, sans changer la règle hors du desktop — couvre AUD-DEP-29, NOT-07-S1 — vérification : test de l'IHM (`argos-ui/tests/`) : avec pont, les appels et la lecture de l'émetteur visent l'adresse du pont ; sans pont, comportement actuel ; `npm --prefix argos-ui test` et typage verts
- [x] 2.4 Étendre `argos-ui/tests/bundle.test.mjs` au build destiné au desktop : aucune adresse `localhost` de serveur figée dans le bundle — couvre NOT-07-S4 — vérification : test vert ; une adresse figée introduite sur une branche de test le rend rouge
- [x] 2.5 Documentation du groupe : fiche `notifications-poste` (NOT-07, règles d'ordre de résolution), arc42 §5 (« Client desktop Electron » : le processus principal fournit l'adresse à l'IHM) — vérification : `node scripts/verifier-docs.mjs` sans erreur

## 3. Nouvelle version annoncée, jamais installée automatiquement

- [x] 3.1 Désactiver téléchargement et installation automatiques dans `argos-desktop/src/mise-a-jour.js` : `autoDownload` et `autoInstallOnAppQuit` à faux, recherche seule sans appel de téléchargement ni d'installation d'electron-updater (design.md D3, INV-3) [DÉCISION — porteur du projet, 2026-11-29, Q-1 ; design.md, D3] — couvre AUD-SEC-33, NOT-08-S1 — vérification : `test/mise-a-jour.test.js` : réglages à faux, aucune méthode de téléchargement ou d'installation appelée quand une version est disponible ; `npm --prefix argos-desktop run check` vert
- [x] 3.2 Annoncer la nouvelle version dans le client : notification « version disponible » journalisée, qui ouvre dans le navigateur par défaut la page de la release construite à partir de `build.publish` et de la version annoncée, sans ouvrir de lien lu dans le flux (design.md DC-2) — couvre NOT-08-S1, NOT-08-S2 — vérification : `test/mise-a-jour.test.js` : notification émise, adresse ouverte égale à la page de release attendue, aucune autre adresse ouverte
- [x] 3.3 Conserver la coupure par `ARGOS_MISE_A_JOUR=off` — couvre NOT-08-S3 — vérification : cas existant de `test/mise-a-jour.test.js` toujours vert
- [x] 3.4 Documenter la vérification d'un installeur par son attestation de provenance (`gh attestation verify <installeur> --repo FTurleque/argos-tech-platform`) et l'avertissement SmartScreen d'un client non signé, comme restriction officielle d'usage (AUD-DEP-15), dans `/docs/deploiement/synology-et-pc.md` (« Distribution et mise à jour ») et un `README.md` dans `argos-desktop/` ; rappel de la commande dans les notes de chaque release (design.md D3) — couvre AUD-DEP-15, AUD-SEC-33, NOT-08-S2 — vérification : commande rejouée sur l'installeur de la première release (tâche 6.2) ; `node scripts/verifier-docs.mjs` sans erreur
- [x] 3.5 Documentation du groupe : fiche `notifications-poste` (NOT-08, diagramme de DC-2), arc42 §7 (phrase sur l'empreinte SHA-512 remplacée par l'annonce et la vérification par attestation), arc42 §11 (client non signé, restriction d'usage d'AUD-DEP-15) — vérification : `node scripts/verifier-docs.mjs` sans erreur

## 4. Publication gardée et moindre privilège

- [x] 4.1 Réécrire `.github/workflows/publication-desktop.yml` en trois jobs (design.md D4) : `verifications` (étiquette = version, ancêtre de `origin/main`, `npm run check` desktop, tests et typage IHM, `npm audit --audit-level=high` IHM et desktop), `construction` (`contents: read`, sans `id-token`, `--publish never`, artefacts), `publication` (seul job avec `contents: write`, `id-token: write`, `attestations: write`, rattaché à l'environnement à approbation par `environment:`, design.md D5) — couvre AUD-DEP-30, AUD-SEC-33, NOT-09-S1, NOT-09-S2 — vérification : `grep -n "contents: write\|id-token" .github/workflows/publication-desktop.yml` ne montre ces droits que dans `publication` ; actions épinglées par empreinte
- [x] 4.2 Ajouter au job `construction` le contrôle « aucune adresse localhost figée » sur l'IHM construite — couvre NOT-07-S4 — vérification : étape présente et verte
- [ ] 4.3 Prouver les gardes sur une copie du dépôt (fork) ou par une exécution à blanc : étiquette sur un commit hors `main` → échec avant construction ; test du desktop cassé → échec — couvre NOT-09-S1, NOT-09-S2 — vérification : liens vers les exécutions en échec dans « Preuves »
- [x] 4.4 Réglages du dépôt GitHub, à faire par le porteur (hors du dépôt versionné) : créer la règle de dépôt protégeant les étiquettes `desktop-v*` et l'environnement du job `publication` (nom proposé `publication-desktop`) avec le mainteneur comme approbateur obligatoire, auto-approbation autorisée, déploiement limité aux étiquettes `desktop-v*` [DÉCISION — porteur du projet, 2026-11-29, Q-3 ; design.md, D5] — couvre AUD-DEP-30, AUD-SEC-33, NOT-09-S4 — vérification : constat du porteur (identifiant de la règle, nom et approbateurs de l'environnement) consigné dans « Preuves » ; une exécution de test reste en attente d'approbation puis, rejetée, ne dépose aucun fichier
- [x] 4.5 Documentation du groupe : arc42 §8.11 (chaîne de publication, gardes, droits par job, approbation), fiche `notifications-poste` (NOT-09) — vérification : `node scripts/verifier-docs.mjs` sans erreur

## 5. Documentation d'exploitation et décisions

- [x] 5.1 Corriger `/docs/deploiement/synology-et-pc.md`, sections « Client desktop » et « Distribution et mise à jour » : adresse et émetteur lus à l'exécution, ordre de résolution, conservation après mise à jour, nouvelle version annoncée et installée par l'utilisateur depuis la release (design.md D3) ; retirer la parade `ARGOS_API_URL` décrite comme suffisante — couvre AUD-DEP-29, AUD-DOC-04 — vérification : `node scripts/verifier-docs.mjs` sans erreur ; relecture contre le code
- [x] 5.2 Rédiger ADR-0048, qui remplace la partie mise à jour d'ADR-0042 : nouvelle version annoncée, jamais téléchargée ni installée automatiquement, vérification par attestation, client non signé et restriction d'usage, options A, C et D écartées ; il relève l'inexactitude de la phrase « une mise à jour altérée est refusée par le client (empreinte SHA-512) » sans réécrire ADR-0042 (arc42 §9.2) ; l'acceptation revient au porteur (ADR-0048 Accepté le 2026-11-29) [DÉCISION — porteur du projet, 2026-11-29, Q-1 ; design.md, D3] — couvre AUD-SEC-33, AUD-DEP-15 — vérification : ADR-0048 au statut Accepté, index arc42 §9 et `docs/architecture/adr/README.md` à jour ; `node scripts/verifier-docs.mjs` sans erreur
- [x] 5.3 Rédiger ADR-0047 « adresse du serveur et émetteur résolus à l'exécution », qui remplace partiellement le point 3 d'ADR-0022 ; à l'acceptation du nouvel ADR par le porteur seulement, marquer ADR-0022 partiellement remplacé avec renvoi au nouvel ADR, sans réécrire son texte (arc42 §9.2) ; le porteur a retenu deux ADR distincts, ADR-0047 et ADR-0048, plutôt qu'un seul sur la distribution du client desktop (design.md D3) [DÉCISION — porteur du projet, 2026-11-29, Q-2 ; design.md, D1] — couvre AUD-DEP-29 — vérification : ADR-0047 au statut Accepté, mention sur ADR-0022, index arc42 §9 et `docs/architecture/adr/README.md` à jour ; `node scripts/verifier-docs.mjs` sans erreur
- [x] 5.4 Écrire un `README.md` dans `argos-desktop/` court : rôle, commandes (`npm run check`, `dist`), réglages (variable du poste, emballage, réglage conservé), mise à jour annoncée, vérification par attestation et avertissement SmartScreen (tâche 3.4), renvoi au guide — couvre AUD-DOC-04 — vérification : `node scripts/verifier-docs.mjs` sans erreur

## 6. Vérifications d'intégration

- [x] 6.1 Valider le changement — vérification : `openspec validate securiser-publication-desktop --strict` réussit et `node scripts/verifier-docs.mjs` sans erreur
- [ ] 6.2 Contrôler le critère de sortie du sprint 2 pour la part de ce changement, puis lever la mesure conservatoire : première étiquette `desktop-v*` posée et publication approuvée par le porteur, release avec installeurs, `latest*.yml`, empreintes et attestation vérifiée par `gh attestation verify` ; nouvelle version annoncée sur un poste existant sans téléchargement ; poste emballé pour une autre adresse mis à jour par l'utilisateur sans perdre son serveur (recette R-8) — couvre NOT-07-S3, NOT-08-S1, NOT-08-S2, NOT-09-S3 — vérification : liens vers l'exécution et constat du poste consignés

## Matrice de traçabilité

| Exigence | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| NOT-07 | NOT-07-S1 | D1, DC-1 | 2.2, 2.3 | `argos-desktop/test/preload.test.js` (`NOT-07-S1…`), `fenetre.test.js`, `main.test.js` (`NOT-07-S1…`) ; `argos-ui/tests/adresse-serveur.test.mjs` (`NOT-07-S1…`) | vert le 2026-11-29 (`npm --prefix argos-desktop test`, `npm --prefix argos-ui test`) |
| NOT-07 | NOT-07-S2 | D2, DC-1 | 2.1, 2.2 | `argos-desktop/test/reglages-emballes.test.js` (`NOT-07-S2…`), `main.test.js` (`NOT-07-S2…`) | vert le 2026-11-29 |
| NOT-07 | NOT-07-S3 | D2 | 2.1, 6.2 | `reglages-emballes.test.js`, `preferences.test.js`, `main.test.js` (`NOT-07-S3…`) ; recette R-8 | vert le 2026-11-29 ; preuve manquante (poste réel, tâche 6.2) |
| NOT-07 | NOT-07-S4 | D4 | 2.4, 4.2 | `argos-ui/tests/bundle.test.mjs` (`NOT-07-S4…`), `scripts/verifier-adresses-figees.test.mjs` ; étape « Aucune adresse locale figée » du job `construction` ; installeur Windows construit localement | vert le 2026-11-29 ; étape réussie sous Windows et Linux à la publication de la 0.1.0 ([run 46300640352](https://github.com/FTurleque/argos-tech-platform/actions/runs/46300640352)) |
| NOT-08 | NOT-08-S1 | D3, DC-2, INV-3 | 3.1, 3.2, 6.2 | `argos-desktop/test/mise-a-jour.test.js` (`NOT-08-S1…`), `main.test.js` (`NOT-08-S1…`) ; constat sur un poste | vert le 2026-11-29 ; constat sur un poste manquant (tâche 6.2) |
| NOT-08 | NOT-08-S2 | D3, DC-2 | 3.2, 3.4, 6.2 | `argos-desktop/test/mise-a-jour.test.js` (`NOT-08-S2…`) ; `gh attestation verify` sur la première release | vert le 2026-11-29 ; attestations de la 0.1.0 vérifiées (« Preuves », 6.2) ; annonce sur un poste à constater (tâche 6.2) |
| NOT-08 | NOT-08-S3 | DC-2 | 3.3 | `argos-desktop/test/mise-a-jour.test.js` (`NOT-08-S3…`) | vert le 2026-11-29 |
| NOT-09 | NOT-09-S1 | D4, D5 | 4.1, 4.3, 4.4 | exécution du workflow sur étiquette hors `main` : [run 46300483896](https://github.com/FTurleque/argos-tech-platform/actions/runs/46300483896) | prouvé le 2026-11-29 |
| NOT-09 | NOT-09-S2 | D4 | 4.1, 4.3 | exécution du workflow avec test cassé | non réalisée |
| NOT-09 | NOT-09-S3 | D4, D5 | 6.2 | [release desktop-v0.1.0](https://github.com/FTurleque/argos-tech-platform/releases/tag/desktop-v0.1.0), approuvée ([run 46300640352](https://github.com/FTurleque/argos-tech-platform/actions/runs/46300640352)) ; attestations vérifiées | prouvé le 2026-11-29 |
| NOT-09 | NOT-09-S4 | D5 | 4.1, 4.4 | [run 46300640352](https://github.com/FTurleque/argos-tech-platform/actions/runs/46300640352) en attente d'approbation, job `publication` non démarré avant l'approbation ; rejet non exercé | partiel |

## Preuves

Relevées le 2026-11-29 sur la branche `claude/sprint2-publication-desktop-79f578` :

- 1.3 : `git tag -l "desktop-v*"` et `git ls-remote --tags origin "desktop-v*"` vides ; mesure conservatoire rappelée au porteur dans la pull request.
- 2.1 à 2.3, 3.1 à 3.3 : `npm --prefix argos-desktop test` (tests de `reglages-emballes`, `preferences`, `preload`, `fenetre`, `main`, `mise-a-jour`) et `npm --prefix argos-ui test` puis `npm --prefix argos-ui run typecheck` verts.
- 2.4 : `argos-ui/tests/bundle.test.mjs` vert ; le même contrôle (`node scripts/verifier-adresses-figees.mjs`) sur un build de l'IHM avec la version précédente de `argos-ui/src/api/client.ts` trouve `localhost:8080` et échoue (code 1).
- 4.1, 4.2 : `.github/workflows/publication-desktop.yml` : `contents: write`, `id-token: write` et `attestations: write` déclarés dans le seul job `publication`, rattaché à l'environnement `publication-desktop` ; actions épinglées par empreinte (`actions/download-artifact` v8.0.2 ajoutée). Emballage Windows local par `electron-builder --win --publish never` : `release/latest.yml` produit, IHM embarquée (`resources/ui`) sans adresse locale figée, `package.json` emballé sans champ `argos` ni bloc `build`.
- 2.5, 3.4, 3.5, 4.5, 5.1 à 5.4 : `node scripts/verifier-docs.mjs` sans erreur. ADR-0047 (adresses, tâche 5.3) et ADR-0048 (annonce des versions, tâche 5.2) acceptés, deux ADR distincts ; numéros 0043 à 0046 déjà pris par des branches non fusionnées.

Écart à faire valider : un build de production de l'IHM sans `VITE_ARGOS_API_URL`, hors du desktop, vise l'origine de la page : l'adresse `http://localhost:8080` n'existe que dans un build de développement, pour qu'aucune adresse locale ne reste dans le bundle (NOT-07-S4). L'image Docker (variable vide) et le serveur de développement Vite ne changent pas.

Relevées le 2026-11-29 après la fusion (PR #92, commit `62c9ef2`) :

- 4.4 : règle de dépôt `etiquettes-desktop` (identifiant 28348884) : cible les étiquettes `refs/tags/desktop-v*`, active, interdit création, modification, suppression et déplacement forcé, contournable par le seul rôle « Repository admin ». Environnement `publication-desktop` : approbateur obligatoire `FTurleque`, auto-approbation permise, contournement par les administrateurs désactivé, déploiement limité aux étiquettes `desktop-v*` (lus par `gh api …/rulesets` et `…/environments/publication-desktop`). L'[exécution de la première publication](https://github.com/FTurleque/argos-tech-platform/actions/runs/46300640352) est restée à l'état `waiting` sur `publication-desktop`, job `publication` non démarré, jusqu'à l'approbation du porteur. Le rejet (NOT-09-S4) n'a pas été exercé.
- 4.3 (partiel) : étiquette `desktop-v0.1.0` posée sur le commit `e3a86e9`, absent de `main` : [exécution](https://github.com/FTurleque/argos-tech-platform/actions/runs/46300483896) en échec à l'étape « Commit étiqueté présent sur main » (« n'appartient pas à main : publication refusée »), jobs de construction et de publication sautés, aucune release (NOT-09-S1). Le cas d'un test du desktop cassé (NOT-09-S2) reste à prouver.
- 6.2 (partiel) : mesure conservatoire levée par le porteur : étiquette `desktop-v0.1.0` sur `62c9ef2` (`main`), publication approuvée, [release](https://github.com/FTurleque/argos-tech-platform/releases/tag/desktop-v0.1.0) publiée comme dernière version avec `ARGOS-Setup-0.1.0.exe`, son `.blockmap`, `ARGOS-0.1.0.AppImage`, `latest.yml`, `latest-linux.yml`, `SHA256SUMS-Windows.txt`, `SHA256SUMS-Linux.txt` ; notes de release avec la commande `gh attestation verify` et l'avertissement SmartScreen. `gh attestation verify` réussit pour les deux installeurs (une attestation chacun, signataire : workflow `publication-desktop.yml` sur l’étiquette `desktop-v0.1.0`, commit `62c9ef2`) ; empreintes SHA-256 et SHA-512 des `latest*.yml` conformes aux fichiers téléchargés. Restent : annonce d'une version suivante sur un poste en 0.1.0 sans téléchargement, et recette R-8 (poste emballé pour une autre adresse, mis à jour sans perdre son serveur), qui demandent une version 0.1.1.
- 6.2, état du 2026-12-05 : l'étiquette `desktop-v0.2.0` est posée (2026-12-01) ; l'annonce sur un poste en 0.1.0 et la recette R-8 ne sont pas constatées.
- 5.2, 5.3 : ADR-0047 et ADR-0048 acceptés par le porteur le 2026-11-29 ; ADR-0022 (décision 3, client desktop) et ADR-0042 (décisions 2 et 3) marqués partiellement remplacés, sans réécriture de leur texte.

## Motif du maintien

Changement livré et maintenu actif sur décision du porteur du projet (2026-12-07), faute de preuve d'exploitation (RS-3) :

- tâche 4.3 : l'étiquette hors `main` est refusée avant construction (NOT-09-S1, exécution citée sous « Preuves ») ; le cas d'un test du desktop cassé (NOT-09-S2) reste à prouver ;
- tâche 6.2 : les étiquettes `desktop-v0.1.0`, `desktop-v0.2.0` et `desktop-v0.2.1` sont posées (la 0.2.1 est publiée et installée sur le poste du porteur) ; l'annonce de la nouvelle version sur un poste en 0.1.0 et la recette R-8 ne sont pas constatées.

Preuve attendue : les liens vers l'exécution du cas NOT-09-S2 et le constat du poste (recette R-8 de `/docs/deploiement/recette-poste.md`). Elles dépendent de AUD-DEP-37 et du changement [`fiabiliser-empaquetage-desktop`](/openspec/changes/fiabiliser-empaquetage-desktop/proposal.md).

## Workflow follow-up

- Basculer dans `/docs/specifications/notifications-poste.md` les statuts [PROPOSITION] de NOT-07 à NOT-09 en [EXIGENCE] ou [EXISTANT] selon les preuves obtenues.
- Archiver le changement uniquement sur demande explicite, après revue (`openspec archive securiser-publication-desktop`).
- Après archivage, élargir la section Purpose de `/openspec/specs/notifications-poste/spec.md` au client de poste et vérifier le lien vers la fiche durable.
- Après archivage, remplacer dans les fiches les liens vers `/openspec/changes/securiser-publication-desktop/` par la spec principale ou le dossier d'archive, puis exécuter `node scripts/verifier-docs.mjs`.
