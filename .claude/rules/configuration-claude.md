---
paths:
  - "CLAUDE.md"
  - ".claude/README.md"
  - ".claude/settings.json"
  - ".claude/supervisor.config.json"
  - ".claude/{agents,commands,rules,skills}/**/*.md"
  - ".claude/{hooks,lib,scripts}/*.mjs"
---

# Configuration de Claude Code (CLAUDE.md et .claude/)

S'applique aux instructions, règles, skills, agents, commandes, hooks et réglages de Claude. Inventaire et rôle de chaque pièce : [`.claude/README.md`](../README.md), à tenir à jour dans le même commit que toute pièce ajoutée, renommée ou retirée.

## Où placer une consigne

- Vraie partout et courte : `CLAUDE.md` (moins de 200 lignes, chargé à chaque session).
- Vraie pour une partie des fichiers : une règle `.claude/rules/<sujet>.md` avec `paths`.
- Procédure pour un type de tâche : un skill `.claude/skills/<nom>/SKILL.md`, chargé seulement quand la demande le concerne.
- Revue spécialisée sans écriture : un agent `.claude/agents/<nom>.md`.
- Doit se produire à coup sûr (refus, contrôle après écriture) : un hook. Une règle ou un skill se suit en général ; un hook s'exécute toujours.
- Une même consigne n'est écrite qu'à un endroit ; les autres renvoient vers lui. Deux consignes contradictoires se lisent au hasard.

## Règles (`.claude/rules/`)

- En-tête : seul `paths` est lu ; tout autre champ est ignoré sans erreur. Liste YAML de motifs entre guillemets, relatifs à la racine du dépôt : `"argos-ui/**"`, `"src/**/*.{ts,vue}"`. Un motif sans `/` (`"*.md"`) vaut à toute profondeur ; `"/*.md"` ne vise que la racine.
- Une règle avec `paths` se charge quand Claude lit ou écrit un fichier qui correspond, pas au démarrage ; sans `paths`, elle se charge à chaque session. Un YAML illisible fait charger la règle partout : relire l'en-tête.
- Chaque motif vise des fichiers qui existent (vérifier avec `git ls-files '<motif>'`) ; un fichier gouverné par la règle mais absent des motifs ne la charge jamais.
- Contenu : consignes vérifiables, une par puce, chacune avec le test, le script ou la section d'arc42 qui l'impose. « Utiliser `commun.Pagination` (ARCH-0059) » plutôt que « paginer correctement ». Se terminer par les commandes de vérification du dossier.
- Un invariant nouveau du projet s'ajoute à la règle de son dossier et, s'il se repère dans le texte écrit, à `INVARIANTS` de `hooks/controle-apres-ecriture.mjs`, avec son test.
- Un ADR `Proposé` cité porte son statut : la consigne tient alors par le test qu'elle cite.

## Skills, agents, commandes

- Skill : en-tête `name` (nom du dossier) et `description` qui dit ce que fait le skill puis « À utiliser … » avec les formulations qui doivent le déclencher.
- Agent : en-tête `name`, `description` (rôle, quand l'utiliser, « Ne modifie aucun fichier » pour un relecteur), `tools` (sans `Edit` ni `Write` pour un relecteur), `color`.
- Commande : en-tête `description`, `argument-hint` si elle prend des arguments (repris par `$ARGUMENTS`), `disable-model-invocation: true` pour une commande que seul l'utilisateur lance (`/livrer`).
- Le tableau correspondant de `.claude/README.md` suit.

## Hooks et scripts

- Node pur, sans dépendance ; fonctions communes dans `lib/depot.mjs` ; soumis à `node scripts/verifier-nommage.mjs`.
- Un hook ne donne jamais d'autorisation (`allow`) et ne réécrit aucune commande : il refuse (`deny`), demande (`ask`) ou informe. Il n'exécute rien depuis le dossier du fichier écrit.
- Une commande ajoutée à l'intégration continue s'ajoute à `CONTROLES` de `.claude/scripts/verifier-changements.mjs`.
- Un test qui crée un dépôt Git jetable retire d'abord les variables `GIT_*` héritées (`GIT_DIR` l'emporte sur `-C`).
- Chaque comportement de hook a son test dans `hooks/hooks.test.mjs`.

## Réglages

- `settings.json` est partagé : permissions minimales (`allow` en lecture ou commandes sans effet de bord), `deny` sur `.env`, `.env.*` et `sauvegardes/` conservé. Réglages personnels dans `settings.local.json`, jamais commité (le `.gitignore` du dépôt ne l'exclut pas).
- Ne jamais affaiblir un hook, une permission refusée ni un contrôle pour faire passer une tâche.

## Rédaction

- Français, phrases courtes, à l'impératif ou à l'indicatif présent ; l'état présent, sans récit des changements.
- Chemins, commandes et noms de tests exacts, vérifiés dans le dépôt avant d'être écrits.
- `scripts/verifier-docs.mjs` ne lit de `.claude/` que les skills cités (RI-16) : liens et chemins cités se vérifient à la main.

## Vérifier

- `node --test ".claude/hooks/*.test.mjs"` (lancé aussi par le job `outils` de la CI).
- `node scripts/verifier-nommage.mjs`.
- `node .claude/scripts/verifier-changements.mjs --liste` pour voir ce qu'appellent les fichiers modifiés.
