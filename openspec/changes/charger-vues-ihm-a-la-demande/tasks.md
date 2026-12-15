# Tâches : charger les vues de l'IHM à la demande

<!--
Optimisation du sprint 2 (AUD-PER-46), skip_specs: true. Aucune migration Flyway, aucun ADR.
Règle du budget : décision du porteur du projet, 2026-12-15 (mesure après découpage + 10 %, relevée seulement par lui).
Constat : /docs/audit/2026-12-14/findings.md.
-->

## 1. Vues rares chargées à la demande

- [ ] 1.1 Écrire d'abord un test `node --test` d'`argos-ui/tests` qui lit `argos-ui/src/router.ts` et vérifie que les vues différées sont exactement celles de design.md D1, déclarées par une constante `() => import('./views/<Vue>.vue')`, et que toute autre vue est importée statiquement ; étendre `argos-ui/tests/support/routes.mjs` pour qu'il rende, pour chaque route, si sa vue est différée — couvre AUD-PER-46, design.md I-1 — vérification : le test échoue sur le routeur actuel (aucune vue différée)
- [ ] 1.2 Mesurer « avant » sur le HEAD de la branche : `npm --prefix argos-ui run build`, puis taille de `dist/assets`, du script et de la feuille de style initiaux, brute et compressée par gzip niveau 9 (méthode de design.md « Performance et stratégie de mesure ») ; consigner les valeurs sous « Preuves » — couvre AUD-PER-46 [DÉCISION — porteur du projet, 2026-12-15] — vérification : valeurs consignées, comparées à la mesure du 2026-12-15 (proposal.md)
- [ ] 1.3 Déclarer les vues de D1 par des constantes d'importation dynamique dans `argos-ui/src/router.ts`, adapter le type `VueAdressee` ; relire les montages de routeur des tests de composants (`argos-ui/tests/vues/support.ts`, `argos-ui/tests/vues/a-propos-desktop.spec.ts`, `argos-ui/tests/vues/alertes-poste-session.spec.ts`) pour qu'ils attendent la navigation — couvre AUD-PER-46, design.md I-1, I-3 — vérification : le test de 1.1 passe ; `npm --prefix argos-ui test` et `npm --prefix argos-ui run typecheck` passent sans modification d'assertion
- [ ] 1.4 Mesurer « après » avec la même méthode : nombre et taille des morceaux, paquet initial brut et compressé, total de `dist/assets` ; consigner sous « Preuves » — couvre AUD-PER-46 — vérification : le paquet initial a diminué ; aucun morceau différé n'est cité par `dist/index.html`

## 2. Budget du paquet initial

- [ ] 2.1 Écrire d'abord le test voisin du script de contrôle (`scripts/*.test.mjs`) : dossier construit factice dont le paquet initial dépasse le budget (code 1, ligne `ERREUR` avec mesures et budget), paquet conforme (code 0), dossier, `index.html` ou fichier cité absent (code 2), fichiers différés non comptés — couvre AUD-PER-46, design.md I-2, D2 — vérification : `node --test scripts/*.test.mjs` échoue tant que le script n'existe pas
- [ ] 2.2 Écrire le script de contrôle sous `scripts/` (design.md D2 ; en-tête : rôle, constat, décision du porteur du 2026-12-15, usage, codes de sortie), budget = mesure brute et compressée de 1.4 plus 10 %, arrondie à l'octet supérieur [DÉCISION — porteur du projet, 2026-12-15] — couvre AUD-PER-46, design.md I-2 — vérification : test de 2.1 vert ; le script échoue (code 1) sur le `dist` de la mesure « avant » (paquet unique) et réussit sur celui de 1.4, ou l'écart est consigné sous « Preuves »
- [ ] 2.3 Ajouter l'étape « Budget du paquet initial » au job `ihm` de `.github/workflows/integration-continue.yml`, après `npm run build` (`node ../scripts/verifier-budget-ihm.mjs dist` ou le nom retenu), et la commande à l'entrée `ihm` de `CONTROLES` dans `.claude/scripts/verifier-changements.mjs`, après la construction — couvre AUD-PER-46, design.md D2 — vérification : `node .claude/scripts/verifier-changements.mjs --liste` cite la commande pour un fichier d'`argos-ui/` ; le job `ihm` de la pull request est vert et affiche les mesures
- [ ] 2.4 Écrire d'abord un test de composants qui simule un morceau introuvable, puis afficher dans la vue « Cette page n'a pas pu se charger : ARGOS a peut-être été mis à jour. » avec un bouton « Recharger », sans rechargement automatique (design.md « Gestion des erreurs et reprise ») [DÉCISION — porteur du projet, 2026-12-15, Q-1] — couvre AUD-PER-46 — vérification : le test échoue avant le traitement (navigation échouée sans retour visible) et passe après : message affiché, page rechargée seulement au clic sur « Recharger » ; `npm --prefix argos-ui test` vert
- [ ] 2.5 Documentation : arc42 §8.10 (`/docs/architecture/arc42/08-concepts-transverses.md` : vues rares chargées à la demande, budget du paquet initial, règle de relèvement par le porteur) et §8.11 (tableau de l'intégration continue, ligne IHM) ; `README.md`, « Vérifications locales » — couvre AUD-PER-46 — vérification : `node scripts/verifier-docs.mjs` sans erreur

## 3. Client desktop

- [ ] 3.1 Compléter `argos-desktop/test/ui-protocol.test.js` d'un nom de morceau à empreinte sous `assets/` (résolution dans le dossier de l'IHM, type `text/javascript`), puis exécuter `e2e/desktop/recherche.spec.ts`, qui ouvre la vue différée `RechercheView` dans Electron — couvre AUD-PER-46, design.md D3 — vérification : `npm --prefix argos-desktop run check` vert ; parcours desktop vert dans le job E2E de la pull request (ou sur le poste, consigné sous « Preuves »)

## 4. Vérifications d'intégration

- [ ] 4.1 Valider le changement — vérification : `openspec validate charger-vues-ihm-a-la-demande --strict` réussit
- [ ] 4.2 Contrôles des fichiers modifiés (`node .claude/scripts/verifier-changements.mjs`), dont `npm --prefix argos-ui test`, `npm --prefix argos-ui run typecheck`, `npm --prefix argos-ui run build`, le contrôle du budget, `node --test scripts/*.test.mjs`, `node scripts/verifier-nommage.mjs` — vérification : tout est vert
- [ ] 4.3 Campagne E2E complète du portail et du desktop (`npm --prefix e2e test`, ou job E2E de la pull request) — vérification : verte, en particulier les parcours qui ouvrent une vue différée (recherche, espaces, exploitation)

## Matrice de traçabilité

| Constat | Exigence / scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| AUD-PER-46 (vues différées) | aucune (`skip_specs`) | design.md D1, I-1, DC-1 | 1.1, 1.3 | test du choix des vues différées (`argos-ui/tests`) | à écrire |
| AUD-PER-46 (comportement inchangé) | ACC-07, RCH-01 à RCH-04 (inchangés) | design.md I-3 | 1.3 | `argos-ui/tests/recherche.test.mjs`, `argos-ui/tests/garde.test.mjs`, tests de `argos-ui/tests/vues/` | à exécuter |
| AUD-PER-46 (mesure) | aucune | design.md « Performance et stratégie de mesure » | 1.2, 1.4 | mesures avant et après sous « Preuves » ; mesure du 2026-12-15 (proposal.md) | « avant » mesurée le 2026-12-15 ; « après » non réalisée |
| AUD-PER-46 (budget) | aucune | design.md D2, I-2 | 2.1, 2.2, 2.3 | test du script de contrôle ; étape du job `ihm` | à écrire |
| AUD-PER-46 (échec de chargement) | aucune | design.md « Gestion des erreurs et reprise » | 2.4 | test de composants du morceau introuvable | à écrire |
| AUD-PER-46 (desktop) | aucune | design.md D3, DC-1 | 3.1, 4.3 | `argos-desktop/test/ui-protocol.test.js`, `e2e/desktop/recherche.spec.ts` | à exécuter |
| AUD-PER-46 (documentation) | aucune | design.md « Documentation durable impactée » | 2.5 | `node scripts/verifier-docs.mjs` | à exécuter |

## Preuves

- Mesure « avant » du 2026-12-15 (HEAD `c37b73dc`, Vite 8.4.4, Node 24.18.0, construction vers le scratchpad de la session) : `dist/assets` 2 724 012 octets, 65 fichiers ; `index-*.js` 455 098 octets (gzip niveau 9 : 138 179) ; `index-*.css` 77 160 octets (gzip niveau 9 : 11 429).

## Workflow follow-up

- Mettre à jour le statut d'AUD-PER-46 dans le prochain état d'audit.
- Archiver le changement uniquement sur demande explicite, après revue (`openspec archive charger-vues-ihm-a-la-demande`).
