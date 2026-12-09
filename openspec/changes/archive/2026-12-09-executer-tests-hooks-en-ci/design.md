# Conception : exécuter les tests des hooks de l'assistant dans l'intégration continue

<!-- Statuts : [EXIGENCE] [EXISTANT] [DÉCISION] [PROPOSITION] [QUESTION] — légende : /docs/specifications/README.md#statuts-des-informations. -->

**Niveau de conception** : non applicable — outillage sans comportement nouveau ; les sections utiles sont courtes.

## Contexte technique

- Le job `outils` extrait le dépôt sans option (`actions/checkout`, profondeur 1, référence de la pull request seulement), puis exécute `node --test scripts/*.test.mjs "e2e/performance/*.test.mjs"`, récupère `origin/main` et exécute `node --test ".claude/hooks/*.test.mjs"` [EXISTANT — `.github/workflows/integration-continue.yml`, job `outils`].
- `branchePrincipale()` renvoie `origin/main` ou `main` s'ils existent ; deux tests de `hooks.test.mjs` sont sautés sinon [EXISTANT — `branchePrincipale` de `.claude/lib/depot.mjs` ; tests « migration présente sur la branche principale : refusée par le hook réel » et « AUD-SEC-40 : la garde des migrations ne lance pas Git dans un dépôt étranger » de `.claude/hooks/hooks.test.mjs`].
- GitHub Actions positionne `CI=true` dans chaque job [EXISTANT — documentation GitHub Actions, variables par défaut].

Motivation : proposal.md.

## Exigences couvertes

Non applicable — `skip_specs: true` ; le changement traite AUD-TST-35.

## Objectifs et non-objectifs

**Objectifs :** les tests des hooks s'exécutent dans chaque pull request, sans saut silencieux.

**Non-objectifs :** modifier les hooks ou leurs règles.

## Composants impactés, responsabilités et frontières

| Composant | Responsabilité dans ce changement | Ne doit pas | Statut |
|---|---|---|---|
| Job `outils` (`.github/workflows/integration-continue.yml`) | récupérer `origin/main`, exécuter les tests des hooks | demander un droit d'écriture ou un secret | modifié |
| `.claude/hooks/hooks.test.mjs` | échouer en CI quand la branche principale manque | échouer sur un poste sans `main` | modifié |

## Modèle de domaine et invariants

Non applicable. Invariant : INV-1 — avec `CI=true`, aucun test de `hooks.test.mjs` n'est sauté faute de branche principale.

## Traitements et interactions

Non applicable — deux étapes successives du job `outils` (D1), sans interaction nouvelle.

## États et transitions

Non applicable.

## Contrats d'interface

Non applicable.

## Persistance et intégrité

Non applicable.

## Transactions, concurrence et idempotence

Non applicable.

## Sécurité et isolation

`git fetch` d'une branche publique du même dépôt avec le jeton en lecture seule ; aucun droit ajouté.

## Gestion des erreurs et reprise

Un échec de la récupération ou d'un test fait échouer le job `outils`, donc la pull request.

## Observabilité

Non applicable.

## Performance et stratégie de mesure

Non applicable — récupération d'un seul commit (`--depth=1`) et 18 tests.

## Compatibilité, migration et retour arrière

Retour arrière : `git revert`.

## Décisions, alternatives et compromis

### D1 — Récupération de `origin/main` puis tests

- **Statut** : [PROPOSITION] — action d'AUD-TST-35.
- **Choix** : dans le job `outils`, avant les tests, `git fetch --no-tags --depth=1 origin +refs/heads/main:refs/remotes/origin/main`, puis une étape `node --test ".claude/hooks/*.test.mjs"` (motif entre guillemets, développé par Node, qui exclut les copies sous `worktrees/`).
- **Justification** : le test des migrations lit `origin/main:<chemin>` ; un seul commit suffit.
- **Alternatives écartées** : `fetch-depth: 0` à l'extraction — récupère tout l'historique pour un seul commit utile ; job dédié — le job `outils` est déjà requis par la protection de `main`.
- **Compromis** : sur un push vers `main`, la récupération est redondante ; sans effet.
- **ADR** : non.

### D2 — Saut interdit en CI

- **Statut** : [PROPOSITION].
- **Choix** : dans `hooks.test.mjs`, un test « la branche principale est disponible dans l'intégration continue » échoue quand `process.env.CI === 'true'` et que `branchePrincipale()` ne renvoie rien ; les conditions de saut des deux tests restent pour le poste.
- **Justification** : une régression de D1 (étape retirée, référence renommée) ferait sinon repasser les deux tests en saut silencieux.
- **Alternatives écartées** : supprimer les conditions de saut — un poste sans `main` (clone partiel) échouerait sans raison.
- **ADR** : non.

## Risques

- Branche principale renommée : D2 le signale immédiatement.

## Écarts code / tests / specs / documentation

Voir proposal.md, « Écarts constatés » (deux tests conditionnels au lieu d'un, lignes décalées).

## Stratégie de vérification

| Constat | Niveau de test | Moyen de preuve | État |
|---|---|---|---|
| AUD-TST-35 | CI | étape « Tests des hooks de l'assistant » verte, journal montrant les deux tests dépendant de la branche principale exécutés (aucun `# SKIP`) | réalisé le 2026-12-05 : `# tests 18`, `# pass 18`, `# skipped 0` (`tasks.md`, « Preuves » 2.1, exécution 47559817741) |
| AUD-TST-35 (INV-1) | unitaire | `CI=true node --test ".claude/hooks/*.test.mjs"` dans un clone sans `main` ni `origin/main` : échec du test de D2 | réalisé : test écrit, échec prouvé en local sans branche principale (`tasks.md`, matrice) ; branche d'essai rouge en CI (« Preuves » 2.2, exécution 47781754751) |

## Documentation durable impactée

- arc42 §8.11 (`/docs/architecture/arc42/08-concepts-transverses.md`, ligne « Outils » du tableau « Intégration continue »).
- `.claude/README.md` (« Maintenir cette configuration » : tests exécutés aussi par la CI).
- Aucun diagramme.

## Questions ouvertes

Aucune.
