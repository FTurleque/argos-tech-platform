# Proposition : exécuter les tests des hooks de l'assistant dans l'intégration continue

<!-- Statuts : [EXIGENCE] [EXISTANT] [DÉCISION] [PROPOSITION] [QUESTION] — légende : /docs/specifications/README.md#statuts-des-informations. -->

## Why — Pourquoi

Les hooks de l'assistant de codage gardent des règles non négociables du projet : refus de `docker compose down -v` et de la lecture de `.env`, refus de modifier une migration fusionnée, contrôles après écriture. Leurs tests (`.claude/hooks/hooks.test.mjs`) ne sont exécutés que sur le poste : aucun job de la CI ne les lance, alors que les pull requests fusionnent automatiquement quand la CI est verte [EXISTANT — `/docs/audit/2026-12-05/README.md`, AUD-TST-35, Faible ; `CLAUDE.md`, « Pull request pour tout changement de `main` … fusion automatique »]. Une modification qui désarme une garde peut donc atteindre `main` sans signal.

Deux tests ne s'exécutent que si une référence `main` ou `origin/main` existe ; le dépôt extrait par la CI pour une pull request n'en porte pas par défaut, et ces tests seraient sautés en silence [EXISTANT — AUD-TST-35 ; `.claude/hooks/hooks.test.mjs:179`, `:235` ; `.claude/lib/depot.mjs:56-58`].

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
- L'ajout du job à la protection de `main` : le job `outils` y figure déjà [DÉCISION — porteur du projet, 2026-12-01, `/docs/architecture/arc42/08-concepts-transverses.md:395`].
- Les tests de `scripts/*.test.mjs` : déjà exécutés par le job `outils`.

## Acteurs et parties prenantes

| Acteur | Rôle dans ce changement | Statut |
|---|---|---|
| Intégration continue (job `outils`) | exécute les tests des hooks avec `origin/main` disponible | [PROPOSITION] |
| Développeur, agent de codage | voit sa pull request échouer s'il désarme une garde | [PROPOSITION] |

## Sources et preuves

| Élément | Statut | Source |
|---|---|---|
| `node --test` de la CI limité à `scripts/*.test.mjs` et `e2e/performance/*.test.mjs` | [EXISTANT] | `.github/workflows/integration-continue.yml:131-132` |
| Aucune occurrence de `.claude` dans les workflows | [EXISTANT] | `grep -rn ".claude" .github/workflows` vide (AUD-TST-35, revérifié à HEAD `8ec6271`) |
| Lancement local seulement | [EXISTANT] | `.claude/README.md:80` ; `.claude/scripts/verifier-changements.mjs:36-38` (contrôle `outils-claude`) |
| Tests sautés sans branche principale | [EXISTANT] | `.claude/hooks/hooks.test.mjs:179` (`skip: !branchePrincipale()`), `:235` (`sansBranchePrincipale`) ; `.claude/lib/depot.mjs:56-58` (`origin/main` puis `main`) |
| Extraction de la CI sans option de profondeur ni de références | [EXISTANT] | `.github/workflows/integration-continue.yml:125` (`actions/checkout` sans `with:` dans le job `outils`) |
| 13 tests sur 13 réussis en local pendant l'audit | [EXISTANT] | AUD-TST-35 ; non rejoué ici |
| Fusion automatique sur CI verte | [EXIGENCE] | `CLAUDE.md` (« Règles non négociables ») |

## Écarts constatés

- L'audit cite le test conditionnel à `hooks.test.mjs:169` ; à HEAD `8ec6271`, deux tests en dépendent : `:179` (garde réelle des migrations) et `:235` (AUD-SEC-40, dépôt étranger).
- L'audit cite `verifier-changements.mjs:36` ; le contrôle `outils-claude` occupe `:36-38`. Les autres preuves tiennent.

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
