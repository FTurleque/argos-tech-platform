# Proposition : exécuter les tests des hooks de l'assistant dans l'intégration continue

<!-- Statuts : [EXIGENCE] [EXISTANT] [DÉCISION] [PROPOSITION] [QUESTION] — légende : /docs/specifications/README.md#statuts-des-informations. -->

## Why — Pourquoi

Les hooks de l'assistant de codage gardent des règles non négociables du projet : refus de `docker compose down -v` et de la lecture de `.env`, refus de modifier une migration fusionnée, contrôles après écriture. Leurs tests (`.claude/hooks/hooks.test.mjs`) s'exécutent sur le poste et dans le job `outils` de la CI, étape « Tests des hooks de l'assistant » [EXISTANT — `.github/workflows/integration-continue.yml`], parce que les pull requests fusionnent automatiquement quand la CI est verte [EXIGENCE — `CLAUDE.md`, « Pull request pour tout changement de `main` … fusion automatique » ; AUD-TST-35, `/docs/audit/2026-12-05/README.md`, Faible]. Une modification qui désarme une garde fait échouer ce job (exécution 47781754751 consignée sous « Preuves » de `tasks.md`), donc ne se fusionne pas avec une CI verte.

Deux tests ne s'exécutent que si une référence `main` ou `origin/main` existe ; le dépôt extrait par la CI pour une pull request n'en porte pas par défaut, l'étape « Récupération de origin/main » la fournit et le test « la branche principale est disponible dans l'intégration continue » échoue si elle manque [EXISTANT — AUD-TST-35 ; `.claude/hooks/hooks.test.mjs` (tests « migration présente sur la branche principale : refusée par le hook réel » et « AUD-SEC-40 : la garde des migrations ne lance pas Git dans un dépôt étranger ») ; `branchePrincipale` de `.claude/lib/depot.mjs`].

## What Changes — Changements

- Le job `outils` de l'intégration continue exécute `node --test ".claude/hooks/*.test.mjs"` [PROPOSITION — action d'AUD-TST-35].
- Le job récupère la référence `origin/main` avant ces tests, pour que les cas qui en dépendent s'exécutent [PROPOSITION — action d'AUD-TST-35].
- Dans la CI, l'absence de la branche principale fait échouer les tests au lieu de les sauter ; sur le poste, le saut reste permis [PROPOSITION].
- Aucun comportement du produit ne change (`skip_specs: true`). Aucune migration.

## Capabilities — Capacités

### New Capabilities — Nouvelles capacités

Aucune.

### Modified Capabilities — Capacités modifiées

Aucune — outillage de l'assistant et intégration continue, sans comportement contractuel (`skip_specs: true` dans `.openspec.yaml`).

## Périmètre

### Inclus

- `.github/workflows/integration-continue.yml` (job `outils`) ; `.claude/hooks/hooks.test.mjs` (garde de CI sur la branche principale).
- Documentation : arc42 §8.11 (« Intégration continue »), `.claude/README.md` (« Maintenir cette configuration »).

### Exclu

- Le contenu des hooks et de leurs règles : inchangé.
- L'ajout du job à la protection de `main` : le job `outils` y figure déjà [DÉCISION — porteur du projet, 2026-12-01, `/docs/architecture/arc42/08-concepts-transverses.md`, §8.11 « Intégration continue », puce « Protection de `main` »].
- Les tests de `scripts/*.test.mjs` : déjà exécutés par le job `outils`.

## Acteurs et parties prenantes

| Acteur | Rôle dans ce changement | Statut |
|---|---|---|
| Intégration continue (job `outils`) | exécute les tests des hooks avec `origin/main` disponible | [PROPOSITION] |
| Développeur, agent de codage | voit sa pull request échouer s'il désarme une garde | [PROPOSITION] |

## Sources et preuves

| Élément | Statut | Source |
|---|---|---|
| Le job `outils` lance les tests des scripts (`scripts/*.test.mjs`, `e2e/performance/*.test.mjs`) puis ceux des hooks (`.claude/hooks/*.test.mjs`) | [EXISTANT] | `.github/workflows/integration-continue.yml`, job `outils`, étapes « Tests des scripts et de la campagne de performance » et « Tests des hooks de l'assistant » |
| Les workflows citent `.claude/hooks` | [EXISTANT] | `grep -rn ".claude" .github/workflows` : étape « Tests des hooks de l'assistant » et son commentaire |
| Lancement local aussi | [EXISTANT] | `.claude/README.md` (puce « Tests » de « Maintenir cette configuration ») ; `.claude/scripts/verifier-changements.mjs` (contrôle `outils-claude` de `CONTROLES`) |
| Tests sautés sans branche principale | [EXISTANT] | `.claude/hooks/hooks.test.mjs` (`skip: !branchePrincipale()` et `sansBranchePrincipale`) ; `branchePrincipale` de `.claude/lib/depot.mjs` (`origin/main` puis `main`) |
| Extraction de la CI sans option de profondeur ni de références, complétée par l'étape « Récupération de origin/main » | [EXISTANT] | `.github/workflows/integration-continue.yml`, job `outils` (`actions/checkout` sans `with:`, puis `git fetch … origin +refs/heads/main:refs/remotes/origin/main`) |
| 18 tests sur 18 réussis, 0 sauté, dans le journal de la CI | [EXISTANT] | `tasks.md`, « Preuves » 2.1 (exécution 47559817741, pull request 161) |
| Fusion automatique sur CI verte | [EXIGENCE] | `CLAUDE.md` (« Règles non négociables ») |

## Écarts constatés

- L'audit cite un seul test conditionnel de `hooks.test.mjs` ; deux tests dépendent de la branche principale : « migration présente sur la branche principale : refusée par le hook réel » (garde réelle des migrations) et « AUD-SEC-40 : la garde des migrations ne lance pas Git dans un dépôt étranger » (dépôt étranger).
- Le contrôle `outils-claude` de `verifier-changements.mjs` lance les tests des hooks sur le poste. Les autres preuves de l'audit tiennent.

## Impact

- **Composants** (arc42 §5) : aucun composant du système ; outillage de l'assistant et intégration continue.
- **Contrats d'interface** : aucun.
- **Données et persistance** : aucune ; aucune migration.
- **Sécurité, confidentialité, droits** : les gardes de l'assistant deviennent protégées contre une régression fusionnée ; le jeton de la CI reste en lecture seule (la récupération de `origin/main` n'exige aucun droit supplémentaire).
- **Exploitation et observabilité** : quelques secondes de plus au job `outils`.
- **Documentation durable à mettre à jour** : arc42 §8.11, `.claude/README.md`.
- **ADR** : aucun ; application d'ADR-0034 (Accepté).
- **Dépendances entre changements** : `prouver-sauvegarde-restauration` ajoute aussi une étape au job `outils` et un cas à `hooks.test.mjs` : modifications voisines, sans recouvrement ; l'ordre d'application est libre (rebase simple).

## Conception requise

non applicable — deux étapes de workflow et une garde de test ; la conception le justifie section par section.

## Questions ouvertes

Aucune.
