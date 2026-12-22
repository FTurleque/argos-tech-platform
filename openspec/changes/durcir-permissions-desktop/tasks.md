# Tâches : durcir les permissions et les fusibles du client desktop

<!--
Constat source : AUD-SEC-45 (/docs/project/audits/2026-12-14/findings.md), sprint 2. Aucune migration Flyway, aucun ADR.
Décision du porteur du projet du 2026-12-15 : publier une nouvelle version du client une fois le changement fusionné (groupe 4).
-->

## 1. Vérification des permissions (NOT-11-S1 à S3)

- [x] 1.1 Écrire d'abord dans `argos-desktop/test/fenetre.test.js` les cas du gestionnaire de vérification (design.md D1) : `notifications` accordée ; `geolocation`, `media`, `clipboard-read`, `fullscreen`, `openExternal` refusées ; contenu web nul, type inconnu (`local-network`) et chaîne vide refusés ; la réponse égale celle du gestionnaire de demandes pour chaque type (INV-1) — couvre NOT-11-S1, S2, S3 — vérification : `npm --prefix argos-desktop test` échoue (fonction absente) avant 1.3
- [x] 1.2 Écrire d'abord dans `argos-desktop/test/main.test.js` le branchement par `main.js` : le double `argos-desktop/test/electron-principal-factice.js` reçoit `setPermissionCheckHandler` et journalise le gestionnaire ; le gestionnaire retenu accorde `notifications` et refuse `media`, `geolocation`, `clipboard-read`, `openExternal`, appelé avec un contenu web nul — couvre NOT-11-S1, S2 — vérification : le test échoue avant 1.3 (aucun gestionnaire de vérification branché)
- [x] 1.3 Implémenter design.md D1 dans `argos-desktop/src/fenetre.js` (fonction exportée, typée en JSDoc, fondée sur `permissionAccordee`) et `argos-desktop/src/main.js` (`session.defaultSession.setPermissionCheckHandler`, à côté du gestionnaire de demandes, `:421-422`) — couvre NOT-11-S1 à S3 — vérification : `npm --prefix argos-desktop run check` vert (syntaxe, `tsc` strict, tests)

## 2. Fusibles du binaire publié (NOT-11-S4 à S6)

- [x] 2.1 Écrire d'abord un test `node --test` de la configuration d'empaquetage (par exemple un nouveau fichier `empaquetage.test.js` sous `argos-desktop/test/`) : `build.electronFuses` d'`argos-desktop/package.json` porte `runAsNode`, `enableNodeOptionsEnvironmentVariable` et `enableNodeCliInspectArguments` à `false` — couvre NOT-11-S4 — vérification : le test échoue avant 2.2
- [x] 2.2 Déclarer `electronFuses` dans le bloc `build` d'`argos-desktop/package.json` (design.md D2), en vérifiant le nom de la propriété et des options dans la documentation d'electron-builder de la version du verrou — couvre NOT-11-S4 — vérification : le test de 2.1 passe
- [x] 2.3 Ajouter `@electron/fuses` aux dépendances de développement d'`argos-desktop`, à la version déjà résolue par electron-builder (licence MIT ; skill `maintenance-dependances`) — couvre NOT-11-S4, S5 — vérification : `npm --prefix argos-desktop ci` puis `npm --prefix argos-desktop audit --audit-level=high` sans vulnérabilité au seuil ; `node scripts/verifier-licences-npm.mjs --paquet argos-ui --paquet argos-desktop --sortie <scratchpad>` sans licence refusée
- [x] 2.4 Écrire d'abord les tests `node --test` de `verifier-fusibles.mjs` (nouveau script sous `argos-desktop/scripts/`) sur des binaires factices (sentinelle des fusibles suivie d'un fil où l'un des trois est actif, où tous sont désactivés, sans sentinelle), puis écrire le script : il lit chaque binaire donné en argument, nomme le binaire et le fusible en cause, sort en 1 si un des trois est actif ou si les fusibles sont illisibles, en 0 sans sortie sinon — couvre NOT-11-S4, S5 (INV-2) — vérification : les tests échouent avant le script, passent après ; `tsc` strict couvre le script (`argos-desktop/tsconfig.json`, `scripts/**/*.mjs`)
- [x] 2.5 Ajouter au job `construction` de `.github/workflows/publication-desktop.yml`, après l'étape « Installeur, sans publication ni signature » et avant les empreintes, l'appel du script sur le binaire décompressé de la cible (`release/win-unpacked`, `release/linux-unpacked`), lancé par Node sans `npx` ; mettre à jour l'en-tête du workflow — couvre NOT-11-S5 (DC-1) — vérification : relecture ; `node scripts/verifier-docs.mjs` sans erreur ; preuve d'exécution à la tâche 4.2
- [x] 2.6 Sur le poste Windows, construire le binaire sans publication (`node node_modules/electron-builder/cli.js --win --dir --publish never` dans `argos-desktop`, après `npm --prefix argos-ui run build` et l'avis des licences), lancer `verifier-fusibles.mjs` sur `release/win-unpacked`, puis retirer un fusible de la configuration et constater l'échec du script — couvre NOT-11-S4, S5 — vérification : sorties consignées sous « Preuves » ; configuration rétablie

## 3. Documentation durable

- [x] 3.1 Mettre à jour la fiche `/docs/specifications/notifications-poste.md` (en-tête : changement `durcir-permissions-desktop` ; règle « Seule la permission `notifications` est accordée, en demande comme en vérification ; binaire publié sans `RunAsNode`, `NODE_OPTIONS` ni inspection » NOT-11 [PROPOSITION — `durcir-permissions-desktop`] ; « Droits d'accès et restrictions » ; critères d'acceptation et traçabilité NOT-11) et la ligne `notifications-poste` du registre `/docs/specifications/README.md` — couvre NOT-11 — vérification : `node scripts/verifier-docs.mjs` sans erreur (RI-5, RI-10)
- [x] 3.2 Mettre à jour `.claude/rules/desktop-electron.md` (« Frontière de sécurité » : demandes et vérifications par la même règle ; « Publication » : fusibles déclarés et contrôlés), `argos-desktop/README.md` (le client publié ignore `ELECTRON_RUN_AS_NODE`, `NODE_OPTIONS`, `NODE_EXTRA_CA_CERTS` et `--inspect`), arc42 §5.1 « Client desktop Electron » (`/docs/architecture/arc42/05-vue-blocs.md`) et §8.11 « Publication du client desktop » (`/docs/architecture/arc42/08-concepts-transverses.md`, contrôle des fusibles dans le job `construction`) — couvre NOT-11 — vérification : `node scripts/verifier-docs.mjs` sans erreur

## 4. Publication d'une nouvelle version [DÉCISION — porteur du projet, 2026-12-15]

- [ ] 4.1 Après la fusion des groupes 1 à 3, constater les changements de `argos-desktop/` et `argos-ui/` depuis l'étiquette `desktop-v0.4.0` et en déduire le numéro : `0.4.1` si seul ce changement les touche, sinon `0.5.0` [DÉCISION — porteur du projet, 2026-12-15, Q-1] ; puis, dans une pull request dédiée comme le commit `f78bd70a` pour la 0.4.0, porter ce numéro dans `argos-desktop/package.json` et `argos-desktop/package-lock.json` (`npm --prefix argos-desktop version <numéro> --no-git-tag-version`) — couvre D3 — vérification : constat et numéro consignés sous « Preuves » ; `npm --prefix argos-desktop run check` vert ; pull request fusionnée par `pr-autopilot`, CI verte
- [ ] 4.2 Poser l'étiquette `desktop-v<numéro>` sur le commit de `main` qui porte la version et la pousser ; le mainteneur approuve le job `publication` dans l'environnement `publication-desktop` (action du porteur) — couvre NOT-09 (inchangée), NOT-11-S4, S5 (contrôle des fusibles exécuté par le job `construction` sur Windows et Linux) — vérification : exécution du workflow « Publication du client desktop » verte, release publiée comme dernière version avec installeurs, `latest*.yml`, `SHA256SUMS-*.txt` et attestation ; adresse de l'exécution consignée sous « Preuves »
- [ ] 4.3 Consigner la publication comme le commit `ae084c49` : versions publiées de `/docs/user/deploiement/synology-et-pc.md` (« Client desktop »), règle de NOT-09 de la fiche `notifications-poste` (releases `desktop-v0.4.0` et nouvelle version, exécutions) — couvre D3 et l'écart de proposal.md — vérification : `node scripts/verifier-docs.mjs` sans erreur
- [ ] 4.4 Recette sur un poste Windows, client installé depuis l'installeur publié (attestation vérifiée par `gh attestation verify`) : lancement avec `ELECTRON_RUN_AS_NODE=1` et un script en argument, avec `NODE_OPTIONS=--require <script>` qui écrit un fichier témoin, avec `--inspect=9229` ; aucun script exécuté, aucun fichier témoin, aucun port 9229 en écoute, client démarré normalement ; la version précédente installée annonce la nouvelle (NOT-08-S1) — couvre NOT-11-S6 — vérification : commandes et observations consignées sous « Preuves » (action sur le poste du porteur)

## 5. Vérifications d'intégration

- [ ] 5.1 Valider le changement — vérification : `openspec validate durcir-permissions-desktop --strict` réussit ; `node scripts/verifier-docs.mjs` et `node scripts/verifier-nommage.mjs` sans erreur
- [ ] 5.2 Rejouer les contrôles du client — vérification : `npm --prefix argos-desktop run check` vert ; projet `desktop` de l'E2E vert dans l'intégration continue (`e2e/desktop/`, binaire non empaqueté, inchangé) ; revues `relecteur-securite` et `relecteur-ihm-desktop`

## Matrice de traçabilité

| Exigence | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| NOT-11 | NOT-11-S1 | D1 ; INV-1 | 1.1, 1.2, 1.3 | `argos-desktop/test/fenetre.test.js`, `argos-desktop/test/main.test.js` | prouvé le 2026-12-18 (Preuves) |
| NOT-11 | NOT-11-S2 | D1 ; INV-1 | 1.1, 1.2, 1.3 | `argos-desktop/test/fenetre.test.js`, `argos-desktop/test/main.test.js` | prouvé le 2026-12-18 (Preuves) |
| NOT-11 | NOT-11-S3 | D1 ; INV-1 | 1.1, 1.3 | `argos-desktop/test/fenetre.test.js` | prouvé le 2026-12-18 (Preuves) |
| NOT-11 | NOT-11-S4 | D2 ; DC-1 ; INV-2 | 2.1, 2.2, 2.4, 2.6, 4.2 | test de configuration d'empaquetage ; `verifier-fusibles.mjs` (nouveau script sous `argos-desktop/scripts/`) sur le binaire Windows du poste et dans le job `construction` | prouvé le 2026-12-18 (Preuves) |
| NOT-11 | NOT-11-S5 | D2 ; DC-1 | 2.4, 2.5, 2.6, 4.2 | tests du script sur binaires factices ; étape du job `construction` ; échec constaté en 2.6 | prouvé le 2026-12-18 (Preuves) |
| NOT-11 | NOT-11-S6 | D2 | 4.4 | recette sur poste Windows, client installé | non réalisée |

## Preuves

Sorties de 1.1 à 2.6, consignées le 2026-12-18 sur le poste Windows (Electron 45.7.0, electron-builder 26.18.1, `@electron/fuses` 1.8.0) :

- 1.1 et 1.2, avant 1.3 : `node --test test/fenetre.test.js test/main.test.js` — 5 tests en échec (`verificationPermission` absente, aucun gestionnaire de vérification branché). Après 1.3 : `npm --prefix argos-desktop run check` vert, 149 tests.
- 2.1, avant 2.2 : `node --test test/empaquetage.test.js` — 2 échecs (`build.electronFuses` et `@electron/fuses` absents) ; après 2.2 et 2.3 : 2 réussites.
- 2.3 : `npm --prefix argos-desktop ci` ; `npm audit --audit-level=high` sans vulnérabilité au seuil (code de sortie 0 ; restent des avis `moderate` sur `glob`, hors seuil) ; `node scripts/verifier-licences-npm.mjs --paquet argos-ui --paquet argos-desktop` : 83 et 16 dépendances livrées, aucune licence refusée. `package-lock.json` : une seule ligne ajoutée (`@electron/fuses` `^1.8.0`), version résolue inchangée (1.8.0).
- 2.4, avant le script : `node --test test/verifier-fusibles.test.js` — 9 tests, 9 en échec (script absent) ; après : 9 réussites ; `npm --prefix argos-desktop run check` vert, 160 tests, `tsc` strict sur `argos-desktop/scripts/verifier-fusibles.mjs`.
- 2.6 : `npm --prefix argos-ui run build`, avis des licences, puis `node node_modules/electron-builder/cli.js --win --dir --publish never` dans `argos-desktop` (journal : « executing @electron/fuses » sur `release\win-unpacked\ARGOS.exe`). `node argos-desktop/scripts/verifier-fusibles.mjs argos-desktop/release/win-unpacked/ARGOS.exe` : aucune sortie, code 0. Après retrait de `enableNodeCliInspectArguments` de la configuration et reconstruction : `ARGOS.exe : fusible EnableNodeCliInspectArguments actif`, code 1. Configuration rétablie, binaire reconstruit, contrôle à nouveau en code 0.
- Écart au plan : le job `desktop` de l'intégration continue construit déjà l'installeur Linux quand les manifestes du desktop changent ; il lit aussi les fusibles de `release/linux-unpacked/argos-desktop` (étape ajoutée à `integration-continue.yml`), ce qui éprouve le nom du binaire Linux avant la première publication. Le nom `argos-desktop` vient de `LinuxPackager.executableName` (`appInfo.sanitizedName` en minuscules) ; il n'a pas été constaté sur un binaire Linux construit localement, mais l'étape « Fusibles Electron du binaire Linux » du job `desktop` de l'intégration continue l'a lu et validé sur la [pull request 357](https://github.com/FTurleque/argos-tech-platform/pull/357) (exécution du 2026-12-18, [job](https://github.com/FTurleque/argos-tech-platform/actions/runs/50300903054/job/155154374466)).

À consigner à l'exécution : exécution du workflow de 4.2, recette de 4.4. Non exécutable dans l'intégration continue : la lecture des fusibles du binaire Windows (seul le binaire Linux y est construit) et la recette NOT-11-S6.

## Workflow follow-up

- Basculer dans la fiche `notifications-poste` le statut [PROPOSITION] de NOT-11 en [EXIGENCE] ou [EXISTANT] selon les preuves obtenues.
- Archiver le changement uniquement sur demande explicite, après revue (`openspec archive durcir-permissions-desktop`).
- Après archivage, remplacer dans la fiche les liens vers `/openspec/changes/durcir-permissions-desktop/` par la spec principale ou le dossier d'archive, puis exécuter `node scripts/verifier-docs.mjs`.
- Mettre à jour le statut d'AUD-SEC-45 dans le prochain état d'audit.
