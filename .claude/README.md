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

`/etat`, `/verifier` et `/relire` déclarent dans `allowed-tools` les commandes de lecture et de contrôle qu'elles lancent sans confirmation.

## Skills, chargés quand la demande les concerne

`nouvelle-fonctionnalite`, `corriger-bug`, `refactorer`, `migration-flyway`, `point-api`, `source-externe`, `ecrire-tests`, `maintenance-dependances` ([`skills/`](skills/)).

### Skills du poste

Skills cités par la configuration et absents du dépôt : ils sont installés dans le dossier personnel du porteur. `scripts/verifier-docs.mjs` (RI-16) refuse un skill cité qui n'est ni défini sous [`skills/`](skills/), ni dans ce tableau, ni fourni par un plugin activé.

| Skill | Origine | Usage | Sans lui |
|---|---|---|---|
| `pr-autopilot` | `~/.claude/skills` du porteur | mener une pull request jusqu'à la fusion, puis le ménage | suivre les règles de livraison de [`CLAUDE.md`](../CLAUDE.md) |
| `adr-author` | `~/.claude/skills` du porteur | décider s'il faut un ADR et le rédiger | skill `archgate:adr-author`, ou les gabarits de [`docs/architecture/adr/gabarit/`](../docs/architecture/adr/gabarit/) |
| `adr-audit` | `~/.claude/skills` du porteur | auditer le registre des ADR (`/auditer documentation`) | `archgate check`, `node scripts/verifier-docs.mjs`, puis relecture selon [`rules/documentation.md`](rules/documentation.md) |
| `arc42-architecture` | `~/.claude/skills` du porteur | auditer la documentation arc42 (`/auditer documentation`) | `node scripts/verifier-docs.mjs`, puis relecture selon [`rules/documentation.md`](rules/documentation.md) |

## Agents ([`agents/`](agents/))

| Agent | Rôle | Écrit |
|---|---|---|
| `relecteur-securite` | cloisonnement, autorisation, SSRF, secrets, MCP, Electron | non |
| `relecteur-serveur` | bugs et architecture Java | non |
| `relecteur-donnees` | migrations, SQL, RLS, index | non |
| `relecteur-ihm-desktop` | Vue.js, Electron, accessibilité | non |
| `relecteur-non-regression` | ce qui marchait et peut casser | non |
| `diagnostiqueur` | cause racine prouvée | non |
| `redacteur-tests` | tests seulement (skill `ecrire-tests` préchargé) | oui |

Les relecteurs n'emploient Bash qu'en lecture et finissent leur rapport par une ligne `Verdict : à corriger avant livraison` ou `Verdict : rien de bloquant` ; `relecteur-donnees` précharge le skill `migration-flyway`.

La conformité aux ADR reste portée par `archgate`, la relecture automatique de fin de tour par le plugin `code-supervisor`.

## Plugins, catalogues et permissions ([`settings.json`](settings.json))

Tout cet outillage est facultatif : aucun fichier de `.github/workflows/` n'appelle `archgate`, le superviseur ni `openspec`.

| Catalogue (`extraKnownMarketplaces`) | Source |
|---|---|
| `archgate` | dépôt git `https://plugins.archgate.dev/archgate.git` |
| `ai-toolkit-registry` | dépôt GitHub `FTurleque/ai-toolkit-registry` |

Rôle de chaque plugin activé (`enabledPlugins`), selon la documentation et les descriptions des plugins, qui ne sont pas versionnées dans ce dépôt :

| Plugin | Rôle |
|---|---|
| `archgate@archgate` | gouvernance par les ADR : commande `archgate` (les sous-commandes `check`, `review-context`, `adr list` et `adr show` sont celles que `permissions.allow` autorise) et skills de relecture et de retour d'expérience |
| `code-supervisor@ai-toolkit-registry` | relecture automatique de fin de tour (sécurité, bugs introduits, duplication, complexité, nommage, conventions) sans modifier le code ; réglages dans [`supervisor.config.json`](supervisor.config.json) |

Les skills OpenSpec (proposer, continuer, appliquer, vérifier, archiver) viennent de la CLI `openspec` du poste, pas d'un plugin ; guide : [`guide-openspec-detailed-uml.md`](../docs/specifications/guide-openspec-detailed-uml.md).

Permissions accordées sans confirmation (`permissions.allow`) : `openspec`, `archgate check`, `archgate review-context`, `archgate adr list`, `archgate adr show`, `git status`, `git diff`, `git log`. Lecture refusée (`permissions.deny`) : `.env`, `.env.*` et `sauvegardes/`.

Superviseur : `quiet_paths` désigne les fichiers dont la forme n'est pas écrite à la main (réponses enregistrées des sources, contrat OpenAPI figé) ; `log_subdir` fixe le dossier des rapports, `docs/project/rapport-supervisor`, ignoré par le `.gitignore` racine et exclu de `scripts/verifier-docs.mjs`.

`CLAUDE.md` s'ouvre par une consigne de l'outil `rtk` : la sortie des commandes est condensée, et `rtk proxy <commande>` rend la sortie brute quand le résultat condensé est inutilisable. Elle ne concerne que les postes où `rtk` est installé.

## Mémoire d'agent ([`agent-memory/`](agent-memory/))

`agent-memory/archgate-developer/` est la mémoire versionnée de l'agent `archgate:developer` du plugin `archgate`, conservée d'une session à l'autre : un index `MEMORY.md` et une note par sujet (préférences de travail du porteur, installation du poste, numérotation des ADR, ordre d'archivage). Ce sont des notes d'agent, vraies à la date de leur écriture : elles ne font foi ni sur les exigences ni sur les décisions, et `scripts/verifier-docs.mjs` ne les contrôle pas.

## Règles par dossier ([`rules/`](rules/))

Chargées quand Claude lit ou écrit un fichier de leur motif `paths` : serveur Java, tests du serveur, migrations, IHM, desktop, documentation, déploiement, scripts et E2E, configuration de Claude. Chaque règle donne les consignes vérifiables du dossier, le test ou le script qui les impose et les commandes de vérification ; leur forme est décrite dans [`rules/configuration-claude.md`](rules/configuration-claude.md).

## Hooks ([`hooks/`](hooks/), déclarés dans [`settings.json`](settings.json))

| Hook | Quand | Effet |
|---|---|---|
| `contexte-session.mjs` | début de session | branche, worktrees, changements actifs, numéros d'ADR et de migration libres |
| `garde-ecriture.mjs` | avant une écriture | refuse : `.env` et ses variantes du poste (hors `.env.example`), `sauvegardes/`, migration fusionnée, `openapi.json` à la main ; demande : migration dont la fusion ne peut pas être vérifiée, ADR accepté, licence, seuils de couverture et de complexité, budget du paquet initial de l'IHM, test désactivé |
| `garde-commande.mjs` | avant une commande | refuse : volumes Docker, `--no-verify` et `git commit -n`, push forcé de `main`, lecture de `.env` et de ses variantes (hors `.env.example`), Maven sans `clean`, `git checkout` et `git switch` qui quittent `main` dans la copie principale du dépôt (hors `-- fichier` et retour sur `main` ; le dossier suit `cd` et `git -C`) ; demande : fusion, release, étiquette `desktop-v*`, push forcé d'une autre branche que `main`, push de `main`, `reset --hard`, `git clean -f` ou `-x`, `git worktree remove --force`, restauration |
| `controle-apres-ecriture.mjs` | après une écriture | remet à Claude les écarts de nommage et d'invariants (serveur : horloge, client HTTP, transactions, RLS, captures, montants ; IHM : `v-html`, stockage, statuts HTTP en dur, réseau dans une mise en page, console dans `session/` et `api/` ; Electron ; `@ts-ignore`) |

Les fonctions communes aux hooks et aux scripts sont dans [`lib/depot.mjs`](lib/depot.mjs).

Les hooks de ce dépôt ne donnent jamais d'autorisation et ne réécrivent aucune commande. Ils préviennent les erreurs ; ils ne remplacent ni les permissions, ni les tests, ni la CI.

Un fichier écrit peut appartenir à un dépôt tiers (clone, archive extraite) : les hooks n'exécutent rien depuis son dossier. Le contrôle de nommage est celui de la copie qui porte le hook, appliqué à toute copie de travail qui contient `scripts/verifier-nommage.mjs`, et Git se lance dans cette même copie.

## Scripts

- `node .claude/scripts/verifier-changements.mjs --liste` : commandes qu'appellent les fichiers modifiés ;
- `node .claude/scripts/numeros-libres.mjs` : numéros d'ADR et de migration libres, toutes branches et worktrees.

## Maintenir cette configuration

- Tests : `node --test ".claude/hooks/*.test.mjs"` (le motif exclut les copies du dépôt sous `worktrees/`), exécutés aussi par le job `outils` de l'intégration continue ; sans `origin/main` ni `main`, les deux tests qui en dépendent sont sautés et, avec `CI=true`, le test de garde échoue.
- Un invariant nouveau du projet s'ajoute à la règle du dossier et, quand il se repère dans le texte écrit, à `INVARIANTS` de `controle-apres-ecriture.mjs` avec son test.
- Une commande ajoutée à l'intégration continue s'ajoute à `CONTROLES` de `verifier-changements.mjs`.
- Un test qui écrit dans un dépôt Git jetable retire d'abord les variables `GIT_*` héritées : `GIT_DIR` l'emporte sur `-C`.
- Un ADR `Proposé` cité dans une règle, un skill ou un message de hook porte son statut : la règle tient alors par le test qu'elle cite.
- Réglages personnels : `settings.local.json`.
