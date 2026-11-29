# Tâches : Fiabiliser l'outillage du client de poste et de la CI

<!--
Changement d'outillage (skip_specs: true) issu de l'audit du 2026-11-28, sprint 2 (/docs/audit/2026-11-28/sprints.md) : AUD-QUA-27, AUD-DEP-31, AUD-TST-32.
Aucun comportement applicatif modifié ; aucune migration Flyway.
À fusionner après securiser-publication-desktop (mêmes fichiers argos-desktop/src/).
-->

## 1. Typage strict d'argos-desktop

- [x] 1.1 Faire trancher Q-1 par le porteur (A : `strict: true` complet ; B : `noImplicitAny` puis compteur décroissant avec échéance) — tranchée le 2026-11-29 : option A, `strict: true` complet dans ce changement, toutes les erreurs corrigées ; option B écartée (design.md, D1) — couvre AUD-QUA-27 — vérification : réponse datée dans proposal.md
- [x] 1.2 Remesurer les erreurs strictes (`npx --prefix argos-desktop tsc -p argos-desktop/tsconfig.json --strict`) et consigner le nombre par fichier — couvre AUD-QUA-27 — vérification : nombre mesuré consigné dans « Preuves » et comparé aux 125 de l'audit
- [x] 1.3 Corriger toutes les erreurs strictes : annotations JSDoc des paramètres de `preload.js`, `canaux.js`, `connexion.js`, `main.js`, puis des autres modules de `src/` et `scripts/` (`@typedef` des messages IPC), gardes de type sans effet observable ; ni `// @ts-ignore` ni `// @ts-expect-error` ; une erreur qui exige un changement de comportement est signalée au porteur avant correction (design.md D1, « Risques ») [DÉCISION — porteur du projet, 2026-11-29, Q-1 ; design.md, D1] — couvre AUD-QUA-27 — vérification : `npx --prefix argos-desktop tsc -p argos-desktop/tsconfig.json --strict` sans erreur ; `npm --prefix argos-desktop test` vert, tests inchangés ; `grep -rn "@ts-ignore\|@ts-expect-error" argos-desktop/src argos-desktop/scripts` vide
- [x] 1.4 Activer `strict: true` dans `argos-desktop/tsconfig.json`, sans désactiver individuellement d'option stricte, pour que `npm run check` (script `typecheck`) l'applique [DÉCISION — porteur du projet, 2026-11-29, Q-1 ; design.md, D1] — couvre AUD-QUA-27 — vérification : `npm --prefix argos-desktop run check` vert ; une annotation retirée sur une branche de test le rend rouge ; job « desktop » de la CI vert
- [x] 1.5 Documentation du groupe : arc42 §8 (« Typage » : `argos-desktop` en mode strict complet, décision du porteur du 2026-11-29 qui remplace la strictness progressive du 2026-11-24) — vérification : `node scripts/verifier-docs.mjs` sans erreur

## 2. Version de Keycloak de l'e2e suivie par Renovate

- [x] 2.1 Ajouter `/(^|/)compose\.image\.yaml$/` aux `managerFilePatterns` de la règle « Version de Keycloak » de `renovate.json` et en mettre à jour la description (design.md D2) — couvre AUD-DEP-31 — vérification : `npx --yes --package renovate -- renovate-config-validator renovate.json` sans erreur ; après fusion, le Dependency Dashboard liste `e2e/compose.image.yaml` pour `quay.io/keycloak/keycloak`
- [x] 2.2 Documentation du groupe : arc42 §8.11 ou §8.12 (veille des dépendances : version de Keycloak suivie dans `compose.yaml`, `.env.example` et `e2e/compose.image.yaml`) — vérification : `node scripts/verifier-docs.mjs` sans erreur

## 3. Fins de ligne des JSON

- [x] 3.1 Ajouter `*.json text eol=lf` à `.gitattributes` racine, puis `git add --renormalize .` dans un commit dédié ; contrôler que les fixtures `*.http` (`-text`) sont inchangées (design.md D3) — couvre AUD-TST-32 — vérification : `git ls-files --eol` avant/après : aucun `.http` modifié, `argos-ui/src/api/openapi.json` en `attr/text eol=lf`
- [x] 3.2 Rejouer la suite serveur sur un poste Windows avec `core.autocrlf=true` après rafraîchissement de la copie de travail — couvre AUD-TST-32 — vérification : `mvn -B -f argos-server/pom.xml clean verify` : `ContratClientIhmTest` vert, nombre de tests et d'échecs consignés
- [x] 3.3 Documentation du groupe : README racine (« Vérifications locales » : règle de fins de ligne, commande de rafraîchissement d'une copie existante) — vérification : `node scripts/verifier-docs.mjs` sans erreur

## 4. Vérifications d'intégration

- [x] 4.1 Valider le changement — vérification : `openspec validate fiabiliser-outillage-poste-et-ci --strict` réussit et `node scripts/verifier-docs.mjs` sans erreur
- [x] 4.2 Contrôler la part de ce changement dans le critère de sortie du sprint 2 (`tsc` en mode strict complet, Renovate sur l'e2e, suite serveur verte sous `core.autocrlf=true`) — vérification : liste cochée avec liens vers l'exécution de la CI

## Matrice de traçabilité

| Exigence | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| — (AUD-QUA-27, sans exigence) | — | design.md D1 | 1.1 à 1.5 | `npm --prefix argos-desktop run check` ; job « desktop » de `integration-continue.yml` | vert en local le 2026-11-29 ; CI à constater sur la pull request |
| — (AUD-DEP-31, sans exigence) | — | design.md D2 | 2.1, 2.2 | motifs de la règle rejoués sur les fichiers ; Dependency Dashboard | motifs vérifiés le 2026-11-29 ; Dependency Dashboard (#37) liste `e2e/compose.image.yaml` pour `quay.io/keycloak/keycloak` le 2026-11-29 |
| — (AUD-TST-32, sans exigence) | — | design.md D3 | 3.1 à 3.3 | `git ls-files --eol` ; `ContratClientIhmTest` sous Windows | `w/lf` et suite serveur verte sous Windows le 2026-11-29 |

## Preuves

Relevées le 2026-11-29 sur la branche `claude/sprint2-publication-desktop-79f578`, après `securiser-publication-desktop` (même branche, commit précédent) :

- 1.2 : `npx tsc -p tsconfig.json --strict` dans `argos-desktop` : 111 erreurs (125 dans l'audit, mesurées avant `securiser-publication-desktop`) : `connexion.js` 38, `main.js` 16, `canaux.js` 15, `preload.js` 13, `poste.js` 9, `fenetre.js` 7, `notifications.js` 7, `ui-protocol.js` 6 ; `preferences.js`, `reglages-emballes.js` et `mise-a-jour.js`, réécrits par le changement précédent, étaient déjà annotés.
- 1.3 : toutes corrigées par annotations JSDoc (`@typedef` des fenêtres, messages IPC, dépendances du poste et de la connexion) et par des gardes de type sans effet observable (`typeof … === 'number'` avant `Number.isInteger`, chaînage optionnel sur le serveur d'écoute toujours présent, message d'erreur lu par `instanceof Error`) ; `npm --prefix argos-desktop test` : 113 tests, tous verts, tests inchangés ; aucune directive `@ts-ignore` ni `@ts-expect-error` (`grep` vide). Aucune erreur n'a révélé de défaut de comportement.
- 1.4 : `strict: true` dans `argos-desktop/tsconfig.json`, aucune option stricte désactivée ; `npm --prefix argos-desktop run check` vert ; l'annotation `@param {string} file` retirée de `ui-protocol.js` rend `npm run typecheck` rouge (TS7006).
- 2.1 : motif `/(^|/)compose\.image\.yaml$/` ajouté à la règle « Version de Keycloak ». Les motifs de la règle, rejoués par Node sur les fichiers du dépôt, trouvent `26.7.4` dans `compose.yaml`, `.env.example` et `e2e/compose.image.yaml`, et aucune autre règle ne vise `e2e/compose.image.yaml`. `renovate-config-validator` n'a pas été exécuté sur le poste (téléchargement du paquet `renovate` refusé) : à rejouer, ou constater sur le Dependency Dashboard après fusion.
- 3.1 : `*.json text eol=lf` dans `.gitattributes` ; `git add --renormalize .` sans effet sur l'index (JSON déjà en LF) ; fixtures `*.http` inchangées (`-text`) ; après nouvelle extraction, `git ls-files --eol argos-ui/src/api/openapi.json` → `i/lf w/lf attr/text eol=lf`.
- 3.2 : `mvn -B -f argos-server/pom.xml clean verify` sur le poste Windows du mainteneur (`core.autocrlf=true`), après nouvelle extraction des JSON : BUILD SUCCESS ; tests unitaires et d'intégration 1255, 0 échec, 0 erreur, 1 ignoré ; artefact empaqueté (`*IT`) 4, 0 échec ; `ContratClientIhmTest` vert.
- 4.2 : critère de sortie tenu. `tsc` strict : job « Client desktop argos-desktop » vert sur la PR #92 ; Renovate : le Dependency Dashboard (#37), mis à jour après la fusion, liste `e2e/compose.image.yaml` avec `compose.yaml` et `.env.example` pour `quay.io/keycloak/keycloak 26.7.4 → 26.8.2`, dans une seule mise à jour ; suite serveur verte sous `core.autocrlf=true` (3.2) et job « Serveur » vert sur la PR #92.
- 1.5, 2.2, 3.3 : arc42 §8 (« Typage », tableau de l'intégration continue, veille des dépendances) et README racine (« Vérifications locales ») à jour ; `node scripts/verifier-docs.mjs` sans erreur.

## Workflow follow-up

- Archiver le changement uniquement sur demande explicite, après revue (`openspec archive fiabiliser-outillage-poste-et-ci`).
- Après archivage, mettre à jour le statut des constats AUD-QUA-27, AUD-DEP-31 et AUD-TST-32 lors de la prochaine mise à jour de l'audit, puis exécuter `node scripts/verifier-docs.mjs`.
