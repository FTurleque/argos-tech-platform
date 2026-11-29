# Tâches : Fiabiliser l'outillage du client de poste et de la CI

<!--
Changement d'outillage (skip_specs: true) issu de l'audit du 2026-11-28, sprint 2 (/docs/audit/2026-11-28/sprints.md) : AUD-QUA-27, AUD-DEP-31, AUD-TST-32.
Aucun comportement applicatif modifié ; aucune migration Flyway.
À fusionner après securiser-publication-desktop (mêmes fichiers argos-desktop/src/).
-->

## 1. Typage strict d'argos-desktop

- [x] 1.1 Faire trancher Q-1 par le porteur (A : `strict: true` complet ; B : `noImplicitAny` puis compteur décroissant avec échéance) — tranchée le 2026-11-29 : option A, `strict: true` complet dans ce changement, toutes les erreurs corrigées ; option B écartée (design.md, D1) — couvre AUD-QUA-27 — vérification : réponse datée dans proposal.md
- [ ] 1.2 Remesurer les erreurs strictes (`npx --prefix argos-desktop tsc -p argos-desktop/tsconfig.json --strict`) et consigner le nombre par fichier — couvre AUD-QUA-27 — vérification : nombre mesuré consigné dans « Preuves » et comparé aux 125 de l'audit
- [ ] 1.3 Corriger toutes les erreurs strictes : annotations JSDoc des paramètres de `preload.js`, `canaux.js`, `connexion.js`, `main.js`, puis des autres modules de `src/` et `scripts/` (`@typedef` des messages IPC), gardes de type sans effet observable ; ni `// @ts-ignore` ni `// @ts-expect-error` ; une erreur qui exige un changement de comportement est signalée au porteur avant correction (design.md D1, « Risques ») [DÉCISION — porteur du projet, 2026-11-29, Q-1 ; design.md, D1] — couvre AUD-QUA-27 — vérification : `npx --prefix argos-desktop tsc -p argos-desktop/tsconfig.json --strict` sans erreur ; `npm --prefix argos-desktop test` vert, tests inchangés ; `grep -rn "@ts-ignore\|@ts-expect-error" argos-desktop/src argos-desktop/scripts` vide
- [ ] 1.4 Activer `strict: true` dans `argos-desktop/tsconfig.json`, sans désactiver individuellement d'option stricte, pour que `npm run check` (script `typecheck`) l'applique [DÉCISION — porteur du projet, 2026-11-29, Q-1 ; design.md, D1] — couvre AUD-QUA-27 — vérification : `npm --prefix argos-desktop run check` vert ; une annotation retirée sur une branche de test le rend rouge ; job « desktop » de la CI vert
- [ ] 1.5 Documentation du groupe : arc42 §8 (« Typage » : `argos-desktop` en mode strict complet, décision du porteur du 2026-11-29 qui remplace la strictness progressive du 2026-11-24) — vérification : `node scripts/verifier-docs.mjs` sans erreur

## 2. Version de Keycloak de l'e2e suivie par Renovate

- [ ] 2.1 Ajouter `/(^|/)compose\.image\.yaml$/` aux `managerFilePatterns` de la règle « Version de Keycloak » de `renovate.json` et en mettre à jour la description (design.md D2) — couvre AUD-DEP-31 — vérification : `npx --yes --package renovate -- renovate-config-validator renovate.json` sans erreur ; après fusion, le Dependency Dashboard liste `e2e/compose.image.yaml` pour `quay.io/keycloak/keycloak`
- [ ] 2.2 Documentation du groupe : arc42 §8.11 ou §8.12 (veille des dépendances : version de Keycloak suivie dans `compose.yaml`, `.env.example` et `e2e/compose.image.yaml`) — vérification : `node scripts/verifier-docs.mjs` sans erreur

## 3. Fins de ligne des JSON

- [ ] 3.1 Ajouter `*.json text eol=lf` à `.gitattributes` racine, puis `git add --renormalize .` dans un commit dédié ; contrôler que les fixtures `*.http` (`-text`) sont inchangées (design.md D3) — couvre AUD-TST-32 — vérification : `git ls-files --eol` avant/après : aucun `.http` modifié, `argos-ui/src/api/openapi.json` en `attr/text eol=lf`
- [ ] 3.2 Rejouer la suite serveur sur un poste Windows avec `core.autocrlf=true` après rafraîchissement de la copie de travail — couvre AUD-TST-32 — vérification : `mvn -B -f argos-server/pom.xml clean verify` : `ContratClientIhmTest` vert, nombre de tests et d'échecs consignés
- [ ] 3.3 Documentation du groupe : README racine (« Vérifications locales » : règle de fins de ligne, commande de rafraîchissement d'une copie existante) — vérification : `node scripts/verifier-docs.mjs` sans erreur

## 4. Vérifications d'intégration

- [ ] 4.1 Valider le changement — vérification : `openspec validate fiabiliser-outillage-poste-et-ci --strict` réussit et `node scripts/verifier-docs.mjs` sans erreur
- [ ] 4.2 Contrôler la part de ce changement dans le critère de sortie du sprint 2 (`tsc` en mode strict complet, Renovate sur l'e2e, suite serveur verte sous `core.autocrlf=true`) — vérification : liste cochée avec liens vers l'exécution de la CI

## Matrice de traçabilité

| Exigence | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| — (AUD-QUA-27, sans exigence) | — | design.md D1 | 1.1 à 1.5 | `npm --prefix argos-desktop run check` ; job « desktop » de `integration-continue.yml` | à exécuter |
| — (AUD-DEP-31, sans exigence) | — | design.md D2 | 2.1, 2.2 | validation de `renovate.json` ; Dependency Dashboard | à exécuter ; preuve manquante (Renovate après fusion) |
| — (AUD-TST-32, sans exigence) | — | design.md D3 | 3.1 à 3.3 | `git ls-files --eol` ; `mvn -B clean verify` sous Windows | à exécuter |

## Workflow follow-up

- Archiver le changement uniquement sur demande explicite, après revue (`openspec archive fiabiliser-outillage-poste-et-ci`).
- Après archivage, mettre à jour le statut des constats AUD-QUA-27, AUD-DEP-31 et AUD-TST-32 lors de la prochaine mise à jour de l'audit, puis exécuter `node scripts/verifier-docs.mjs`.
