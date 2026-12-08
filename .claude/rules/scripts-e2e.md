---
paths:
  - "scripts/**/*.mjs"
  - "e2e/**"
---

# Scripts de contrôle et parcours E2E

S'applique aux contrôles Node de `scripts/` et aux parcours Playwright de `e2e/`. Les hooks et scripts de `.claude/` relèvent de la règle `configuration-claude`, les scripts shell de `deploiement-configuration`. Références : [arc42 §8.11](../../docs/architecture/arc42/08-concepts-transverses.md#811-tests), [`e2e/README.md`](../../e2e/README.md). Procédure : skill `ecrire-tests`.

## Scripts de contrôle (`scripts/`)

- Node pur : modules ES, imports `node:` ou relatifs, aucune dépendance npm.
- En-tête `//` : rôle, exigences couvertes, usage et codes de sortie.
- Fonctions pures exportées, testées par un `<script>.test.mjs` voisin (`node --test`) ; exécution directe gardée par `if (process.argv[1] && import.meta.url === pathToFileURL(resolve(process.argv[1])).href)`.
- Codes de sortie : 0 conforme, 1 écart trouvé, 2 usage ou entrée invalide. Chaque écart s'écrit sur stderr, préfixé `ERREUR`, avec `fichier:ligne`.
- Un contrôle échoue fort : un outil, un fichier ou une source absent est une erreur, jamais un succès silencieux. Seul `signaler-fichiers-longs.mjs` signale sans échouer.
- Un exécutable externe s'appelle par un chemin fixe ou une variable `ARGOS_*`, sans shell (modèles : `ARGOS_GIT` dans `scripts/verifier-nommage.mjs`, `ARGOS_E2E_DOCKER` dans `e2e/support/docker.mjs`).
- Un contrôle nouveau s'ajoute au job `outils` de la CI et à `CONTROLES` de `.claude/scripts/verifier-changements.mjs`.
- Un nom court imposé par un contrat externe s'ajoute à la liste blanche en tête de `verifier-nommage.mjs` ; une entrée devenue inutile fait échouer le contrôle.

## Parcours E2E (`e2e/`)

- Playwright et TypeScript strict (`tsc -p tsconfig.json`) ; un `.mjs` importé par un `.ts` a sa déclaration `.d.mts` voisine.
- Organisation : `tests/` (portail web), `desktop/` (Electron), `mcp/`, `accessibilite/` (bancs, configuration à part), `support/` (fixtures, pile, Docker, Maven, données, sources simulées), `donnees/`, `performance/` (campagne de mesure et ses tests `node --test`).
- Un parcours importe `test`, `expect` et les aides de `../support/fixtures`, qui posent la garde réseau : aucune requête hors de la boucle locale.
- En-tête `//` du parcours : changement, tâche, identifiants d'exigences, données ; une ligne par fichier dans le tableau « Parcours » de `e2e/README.md` avec ses exigences.
- Attendre une condition visible (`expect(...).toBeVisible()`, `toHaveText`), pas de délai fixe (`waitForTimeout`) dans un parcours nouveau ; sélection par rôle et nom accessible plutôt que par classe CSS.
- `workers: 1`, `retries: 0`, `forbidOnly` : un parcours instable se corrige, il ne se relance pas.
- Un port occupé fait échouer le lancement (`--strictPort`, pas de réutilisation sauf `ARGOS_E2E_REUTILISER=1`).

## Pile E2E

- Projet Compose `argos-e2e` (distinct du projet `argos` du poste), base en mémoire, lancée et arrêtée par `e2e/scripts/lancer.mjs`.
- Ports : 55432 (PostgreSQL), 8090 (serveur), 8099 (sources simulées), 5173 (Vite), 5174 (Vite du banc d'accessibilité), 8180 (Keycloak). Avant de lancer, vérifier que 8180 n'est pas tenu par le Keycloak de la pile installée ; ne rien arrêter sans l'accord du porteur.

## Vérifier

- `node --test "scripts/*.test.mjs" "e2e/performance/*.test.mjs"`.
- `node scripts/verifier-nommage.mjs`.
- `npm --prefix e2e run typecheck`.
- Parcours complets (Docker, long) : `npm --prefix e2e test` ; accessibilité : `npm --prefix e2e run test:accessibilite`.
