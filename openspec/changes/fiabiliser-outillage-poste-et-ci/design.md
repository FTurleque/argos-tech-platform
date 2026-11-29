# Conception : Fiabiliser l'outillage du client de poste et de la CI

**Niveau de conception** : allégée — outillage sans comportement nouveau (`skip_specs: true`) ; trois décisions locales et leurs vérifications.

## Contexte technique

Voir proposal.md, « Sources et preuves ». Points utiles [EXISTANT] :

- `argos-desktop/package.json` : `check` enchaîne `check:syntax`, `typecheck` (`tsc -p tsconfig.json`) et `test` ; exécuté par le job « desktop » de `integration-continue.yml:97-118`.
- `renovate.json` : le premier gestionnaire `regex` (valeurs par défaut des variables d'image) et le second (version de Keycloak) ne visent que `compose.yaml` (et `.env.example` pour le second).
- `.gitattributes` racine : `*.sh text eol=lf` ; `argos-server/src/test/resources/fixtures/scm/enregistrees/.gitattributes` : `*.http -text`.

## Exigences couvertes

Non applicable — aucune exigence (`skip_specs: true`). Constats couverts : AUD-QUA-27 (D1), AUD-DEP-31 (D2), AUD-TST-32 (D3).

## Objectifs et non-objectifs

**Objectifs :**
- toute erreur de type nouvelle dans `argos-desktop` fait échouer `npm run check` ;
- une seule pull request Renovate met à jour toutes les occurrences de la version de Keycloak ;
- `mvn -B clean verify` passe sur un poste Windows avec `core.autocrlf=true`.

**Non-objectifs :**
- réécrire `argos-desktop` en TypeScript ;
- modifier le comportement du client : les erreurs strictes sont corrigées par annotations ou par des gardes de type sans effet observable ; une erreur qui ne peut être corrigée sans changer un comportement observable est signalée au porteur avant toute correction (« Risques ») ;
- toucher aux fixtures `*.http`.

## Composants impactés, responsabilités et frontières

| Composant | Responsabilité dans ce changement | Ne doit pas | Statut |
|---|---|---|---|
| Client desktop Electron | Annotations JSDoc, configuration `tsc` | changer un comportement observable | modifié (typage seul) |
| Outillage de dépôt (Renovate, Git) | Suivi de version, fins de ligne | modifier les octets des fixtures `-text` | modifié |

## Modèle de domaine et invariants

Non applicable — aucun modèle métier.

## Traitements et interactions

Non applicable — aucune interaction nouvelle.

## États et transitions

Non applicable.

## Contrats d'interface

Non applicable — le pont `window.argosDesktop` est seulement typé, sa forme ne change pas (vérifié par `test/preload.test.js`).

## Persistance et intégrité

Non applicable — aucune donnée ; aucune migration.

## Transactions, concurrence et idempotence

Non applicable.

## Sécurité et isolation

Le typage des messages IPC et du preload réduit le risque d'une forme de message erronée à la frontière Electron (AUD-QUA-27, impact). Aucun autre effet.

## Gestion des erreurs et reprise

Non applicable.

## Observabilité

Non applicable.

## Performance et stratégie de mesure

Non applicable.

## Compatibilité, migration et retour arrière

- Renormalisation : un commit dédié (`git add --renormalize .` après modification de `.gitattributes`) ; sur un poste existant, `git rm --cached -r . && git reset --hard` ou une nouvelle extraction rafraîchit la copie de travail — consigne ajoutée au README racine.
- Retour arrière : retirer la règle et renormaliser de nouveau.

## Décisions, alternatives et compromis

### D1 — Mode strict complet de `argos-desktop`

- **Statut** : [DÉCISION — porteur du projet, 2026-11-29, Q-1] ; méthode d'annotation : [PROPOSITION]
- **Choix** : `strict: true` dans `argos-desktop/tsconfig.json`, dans ce changement ; remesurer les erreurs strictes, puis les corriger toutes : annotations JSDoc (paramètres, `@typedef` des messages IPC) en commençant par `preload.js`, `canaux.js`, `connexion.js`, `main.js`, puis les autres modules de `src/` et `scripts/` ; `npm run check` exécute `tsc` avec cette configuration. Ni `// @ts-ignore`, ni `// @ts-expect-error`, ni option stricte désactivée individuellement.
- **Justification** : atteint directement le critère de sortie du sprint 2 (`argos-desktop` passe `tsc` en mode strict) ; aucune période où des erreurs strictes subsistent ; aucun compteur à maintenir.
- **Alternatives écartées** : B — `noImplicitAny` d'abord, puis compteur décroissant des erreurs strictes restantes avec une échéance [DÉCISION — porteur du projet, 2026-11-29, Q-1] ; `// @ts-ignore` (proscrit par arc42 §8) ; conversion en TypeScript (hors périmètre, chaîne de build à ajouter).
- **Compromis** : volume de travail concentré dans ce changement (125 erreurs selon l'audit, à remesurer) ; conflits probables avec `securiser-publication-desktop`, fusionné d'abord (« Risques »).
- **ADR** : non : la décision de strictness progressive consignée en arc42 §8 (« Typage », porteur, 2026-11-24) est remplacée par le mode strict complet ; le paragraphe est mis à jour (tâche 1.5).

### D2 — Version de Keycloak de l'e2e suivie par Renovate

- **Statut** : [PROPOSITION]
- **Choix** : ajouter `/(^|/)compose\.image\.yaml$/` aux `managerFilePatterns` de la règle « Version de Keycloak » de `renovate.json`, dont le motif `\$\{ARGOS_KEYCLOAK_VERSION:-…\}` reconnaît déjà la ligne de `e2e/compose.image.yaml:17`.
- **Justification** : modification d'une ligne ; même `depName` pour toutes les occurrences, donc une seule pull request groupée.
- **Alternatives écartées** : faire lire la version par l'e2e depuis `.env.example` (seconde action de l'audit : ajoute une lecture de fichier dans la campagne, plus fragile) ; élargir le premier gestionnaire (produirait une seconde mise à jour concurrente du même paquet).
- **Compromis** : la règle doit continuer à exclure toute double détection ; vérifié par le journal Renovate.
- **ADR** : non.

### D3 — Fins de ligne des JSON

- **Statut** : [PROPOSITION]
- **Choix** : ajouter à `.gitattributes` racine `*.json text eol=lf`, puis renormaliser.
- **Justification** : corrige la source (l'instantané et tous les JSON versionnés), pas seulement le test ; cohérent avec la règle existante des scripts shell.
- **Alternatives écartées** : normaliser `\r\n` dans `ContratClientIhmTest` (masque le problème pour d'autres comparaisons d'octets, par exemple les instantanés lus par l'IHM) ; `* text=auto eol=lf` global (toucherait beaucoup plus de fichiers ; à envisager séparément).
- **Compromis** : renormalisation sans effet attendu sur l'index (les JSON y sont déjà en LF : `git ls-files --eol`) ; seule la copie de travail des postes Windows change.
- **ADR** : non.

## Risques

- Erreur stricte révélant un vrai défaut de comportement : le mode strict complet doit passer dans ce changement → défaut signalé au porteur, qui décide de sa correction ici (commit distinct, test qui le prouve) ou dans un changement dédié fusionné avant ; ni `@ts-ignore` ni option relâchée pour le contourner.
- Conflit de fusion avec `securiser-publication-desktop` (mêmes fichiers `argos-desktop/src/`) → fusionner d'abord la publication (sprint 2, ordre interne : AUD-DEP-29 avant AUD-QUA-27), puis annoter.
- Fixtures `*.http` touchées par erreur → le `.gitattributes` local (`-text`) prime ; vérification `git ls-files --eol` avant et après.

## Écarts code / tests / specs / documentation

Voir proposal.md, « Écarts constatés » (second `.gitattributes`, numéro de ligne, mesure de 125 erreurs non rejouée, texte d'arc42 §8).

## Stratégie de vérification

| Constat | Niveau de test | Moyen de preuve | État |
|---|---|---|---|
| AUD-QUA-27 | outillage | `npm --prefix argos-desktop run check` vert avec `strict: true` ; aucune directive `@ts-ignore` ni `@ts-expect-error` dans `argos-desktop/` ; job « desktop » de la CI vert | à exécuter |
| AUD-DEP-31 | outillage | journal Renovate (Dependency Dashboard) listant `e2e/compose.image.yaml` pour `quay.io/keycloak/keycloak` | à exécuter |
| AUD-TST-32 | intégration | `mvn -B -f argos-server/pom.xml clean verify` sur un poste Windows `core.autocrlf=true` après nouvelle extraction : `ContratClientIhmTest` vert ; `git ls-files --eol argos-ui/src/api/openapi.json` → `w/lf` | à exécuter |

## Documentation durable impactée

- arc42 §8 (« Typage ») ; arc42 §8.11 ou §8.12 (veille des dépendances : couverture de `e2e/compose.image.yaml`) ; README racine (« Vérifications locales » : fins de ligne et rafraîchissement de la copie de travail).

## Questions ouvertes

Aucune : Q-1 est tranchée par le porteur le 2026-11-29 (proposal.md ; D1).
