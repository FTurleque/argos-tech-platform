# Configuration Claude Code d'ARGOS

Les instructions communes sont dans [`CLAUDE.md`](../CLAUDE.md).

## Commandes

| Commande | Effet |
|---|---|
| `/etat` | point sur les branches, worktrees, changements OpenSpec, numéros libres et pull requests |
| `/verifier [--rapide]` | contrôles de non-régression des fichiers modifiés |
| `/relire [cible]` | revue de code par les agents concernés, constats vérifiés et dédoublonnés |
| `/auditer <axe> [module]` | audit ciblé en lecture seule |
| `/livrer [titre]` | vérification, revue, commit, push, puis `pr-autopilot` jusqu'à la fusion automatique ; lancée par l'utilisateur seulement |

## Skills, chargés quand la demande les concerne

`nouvelle-fonctionnalite`, `corriger-bug`, `refactorer`, `migration-flyway`, `point-api`, `source-externe`, `ecrire-tests`, `maintenance-dependances` ([`skills/`](skills/)).

## Agents ([`agents/`](agents/))

| Agent | Rôle | Écrit |
|---|---|---|
| `relecteur-securite` | cloisonnement, autorisation, SSRF, secrets, MCP, Electron | non |
| `relecteur-serveur` | bugs et architecture Java | non |
| `relecteur-donnees` | migrations, SQL, RLS, index | non |
| `relecteur-ihm-desktop` | Vue.js, Electron, accessibilité | non |
| `relecteur-non-regression` | ce qui marchait et peut casser | non |
| `diagnostiqueur` | cause racine prouvée | non |
| `redacteur-tests` | tests seulement | oui |

La conformité aux ADR reste portée par `archgate`, la relecture automatique de fin de tour par le plugin `code-supervisor`.

## Règles par dossier ([`rules/`](rules/))

Chargées quand Claude travaille sur les fichiers de leur motif `paths` : serveur Java, tests du serveur, migrations, IHM, desktop, documentation, déploiement, scripts et E2E.

## Hooks ([`hooks/`](hooks/), déclarés dans [`settings.json`](settings.json))

| Hook | Quand | Effet |
|---|---|---|
| `contexte-session.mjs` | début de session | branche, worktrees, changements actifs, numéros d'ADR et de migration libres |
| `garde-ecriture.mjs` | avant une écriture | refuse : `.env`, migration fusionnée, `openapi.json` à la main ; demande : ADR accepté, licence, seuils, test désactivé |
| `garde-commande.mjs` | avant une commande | refuse : volumes Docker, `--no-verify`, push forcé de `main`, lecture de `.env`, Maven sans `clean` ; demande : fusion, release, push de `main`, `reset --hard`, restauration |
| `controle-apres-ecriture.mjs` | après une écriture | remet à Claude les écarts de nommage et d'invariants |

Les hooks ne donnent jamais d'autorisation et ne réécrivent aucune commande. Ils préviennent les erreurs ; ils ne remplacent ni les permissions, ni les tests, ni la CI.

## Scripts

- `node .claude/scripts/verifier-changements.mjs --liste` : commandes qu'appellent les fichiers modifiés ;
- `node .claude/scripts/numeros-libres.mjs` : numéros d'ADR et de migration libres, toutes branches et worktrees.

## Maintenir cette configuration

- Tests : `node --test ".claude/hooks/*.test.mjs"` (le motif exclut les copies du dépôt sous `worktrees/`).
- Un invariant nouveau du projet s'ajoute à la règle du dossier et, quand il se repère dans le texte écrit, à `INVARIANTS` de `controle-apres-ecriture.mjs` avec son test.
- Une commande ajoutée à l'intégration continue s'ajoute à `CONTROLES` de `verifier-changements.mjs`.
- Un ADR `Proposé` cité dans une règle, un skill ou un message de hook porte son statut : la règle tient alors par le test qu'elle cite.
- Réglages personnels : `settings.local.json`.
