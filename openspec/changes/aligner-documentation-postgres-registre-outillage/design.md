# Conception : aligner la documentation sur PostgreSQL, le registre des spécifications et l'outillage d'assistant

<!-- Statuts : [EXIGENCE] [EXISTANT] [DÉCISION] [PROPOSITION] [QUESTION] — légende : /docs/specifications/README.md#statuts-des-informations. -->

**Niveau de conception** : allégée — outillage documentaire et corrections de texte ; seules les sections utiles sont remplies.

## Contexte technique

- `scripts/verifier-docs.mjs` appelle des fonctions pures de `scripts/inventaires-docs.mjs` (statut des ADR, migrations de §8.7, tâches planifiées de §8.5) et lit les fichiers lui-même ; les tests construisent leurs textes sans le dépôt [EXISTANT — `actualiser-arc42-et-points-entree`, D1].
- `compose.yaml` fixe l'image de la base (`image: postgres:18`) ; `scripts/verifier-configuration.mjs` compare cette version à `e2e/compose.yaml` et aux Dev Services du serveur [EXISTANT — `compose.yaml:41`, `/docs/specifications/exploitation-plateforme.md`, EXP-27].
- Le registre `/docs/specifications/README.md` tient une ligne par capacité (colonne « Changement ») et un tableau « Inventaire OpenSpec » (specs de référence, changements actifs, changements archivés) [EXISTANT — `:34-56`, `:105-112`].
- `.claude/settings.json` déclare deux catalogues, trois plugins, des hooks et des permissions ; les hooks sont décrits par `.claude/README.md` [EXISTANT].

Motivation : proposal.md.

## Exigences couvertes

Non applicable — `skip_specs: true` ; le changement traite AUD-DOC-30, AUD-DOC-31 et AUD-DOC-32.

## Objectifs et non-objectifs

**Objectifs :**
- Un tag d'image PostgreSQL cité par la documentation durable ne peut plus diverger de `compose.yaml` sans faire échouer le contrôle.
- Le registre des spécifications ne peut plus prendre de retard sur les changements actifs, archivés et les specs de référence sans faire échouer le contrôle.
- Un développeur qui ouvre le dépôt sait quels plugins et permissions `.claude/settings.json` apporte, et qu'ils sont facultatifs.

**Non-objectifs :**
- Contrôler la prose « PostgreSQL 18 » ni les fichiers qui ne sont pas du Markdown.
- Contrôler le nombre d'exigences (il vient de l'outil `openspec`, non disponible au contrôle documentaire).
- Modifier `CLAUDE.md` ou `.claude/settings.json`.

## Composants impactés, responsabilités et frontières

| Composant | Responsabilité dans ce changement | Ne doit pas | Statut |
|---|---|---|---|
| `scripts/inventaires-docs.mjs` (outillage) | fonctions pures : tags PostgreSQL cités, registre contre le dépôt | lire des fichiers | modifié |
| `scripts/verifier-docs.mjs` (outillage) | lire `compose.yaml`, les dossiers `openspec/` et le registre, appeler les fonctions | grossir d'un bloc monolithique | modifié |
| `scripts/inventaires-docs.test.mjs` | tests des fonctions pures | dépendre de l'état réel du dépôt | modifié |

## Modèle de domaine et invariants

Non applicable — aucun modèle. Invariants vérifiables :
- RI-4 : tout `postgres:<n>` cité par le README racine ou par un fichier Markdown de `/docs/` hors `/docs/audit/` porte la version majeure de `compose.yaml`.
- RI-5 : pour chaque changement actif qui porte un delta de spec `specs/<capacité>/spec.md`, la ligne de `<capacité>` du registre cite le nom du changement.
- RI-6 : dans le tableau « Inventaire OpenSpec », « Specs de référence », « Changements actifs » et « Changements archivés » donnent le nombre de dossiers correspondants et citent chaque nom.

## Traitements et interactions

Non applicable — aucun traitement du système ; les contrôles sont des lectures de fichiers dans le processus de `verifier-docs`.

## États et transitions

Non applicable.

## Contrats d'interface

Non applicable — interface en ligne de commande inchangée (`node scripts/verifier-docs.mjs [--rendu]`).

## Persistance et intégrité

Non applicable — aucune migration.

## Transactions, concurrence et idempotence

Non applicable.

## Sécurité et isolation

Non applicable.

## Gestion des erreurs et reprise

Chaque écart produit `ERREUR <fichier> <motif>` et le code 1 ; une source absente (`compose.yaml`, dossiers de `openspec/`) est une erreur.

## Observabilité

Non applicable.

## Performance et stratégie de mesure

Non applicable — quelques dizaines de fichiers lus en plus.

## Compatibilité, migration et retour arrière

Les contrôles rendent bloquant un registre jusqu'ici déclaratif : l'archivage d'un changement, la création d'un changement ou d'une spec devra mettre à jour le registre dans le même commit (même règle que pour §8.5 et §8.7). Retour arrière : `git revert`.

## Décisions, alternatives et compromis

### D1 — Contrôle du tag PostgreSQL cité

- **Statut** : [PROPOSITION] — action d'AUD-DOC-30 (« faire contrôler par verifier-docs que le tag postgres cité est celui de compose.yaml »).
- **Choix** : une fonction pure rend les `postgres:<n>` d'un texte ; `verifier-docs` les compare à la version de `compose.yaml` pour le README racine et les fichiers de `/docs/` hors audits datés ; les changements OpenSpec (actifs et archivés) sont exclus, ils racontent l'historique (`postgres:19` y est cité comme état passé).
- **Justification** : la version majeure de PostgreSQL est épinglée et sa montée suit une procédure (EXP-27) ; contrairement aux versions que Renovate met à jour à chaque publication (décision du porteur du 2026-11-29, Q-2 de `actualiser-arc42-et-points-entree`), elle ne change que par décision, et le tag cité est une valeur qu'il est utile de garder égale à celle qui tourne.
- **Alternatives écartées** : retirer les tags de la documentation — le tableau des images et le diagramme de déploiement perdent leur précision ; contrôler aussi « PostgreSQL 18 » en prose — des phrases vraies pour la version 18 seulement (« à partir de PostgreSQL 18, l'image range ses données… ») seraient relevées à tort.
- **Compromis** : la prose n'est pas contrôlée.
- **ADR** : non : décision locale.

### D2 — Registre contre le dépôt

- **Statut** : [PROPOSITION] — action d'AUD-DOC-31.
- **Choix** : fonction pure `ecartsRegistre(texte, depot)` où `depot` donne les changements actifs avec leurs capacités, les noms des changements archivés et des specs de référence ; RI-5 sur les lignes de capacités, RI-6 sur le tableau d'inventaire.
- **Justification** : cause de l'écart : le registre se mettait à jour à la main et aucun contrôle ne le comparait aux dossiers.
- **Alternatives écartées** : générer le registre — perd les colonnes rédigées ; contrôler seulement le nombre — ne dit pas lequel manque.
- **Compromis** : le nombre d'exigences (`openspec list --specs`) reste à la main.
- **ADR** : non : décision locale.

### D3 — Section « Outillage d'assistant » du README racine

- **Statut** : [PROPOSITION] — action d'AUD-DOC-32.
- **Choix** : un court paragraphe de la section Développement renvoie à `.claude/README.md` et dit que Claude Code est facultatif : la CI n'appelle aucun des trois plugins.
- **Alternatives écartées** : un `CONTRIBUTING.md` — un fichier de plus pour un projet personnel.
- **ADR** : non.

### D4 — Description des plugins, des permissions et de `rtk` dans `.claude/README.md`

- **Statut** : [PROPOSITION] — action d'AUD-DOC-32 ; « décrire » est retenu plutôt que « retirer » pour `CLAUDE.md`.
- **Choix** : `.claude/README.md` gagne une section « Plugins, catalogues et permissions » (rôle de chaque plugin, origine de chaque catalogue, permissions accordées et refusées, configuration du superviseur et emplacement des rapports) et une ligne sur la consigne `rtk` ; `.gitignore` ignore `docs/rapport-supervisor`.
- **Justification** : l'ignorance locale du dossier n'existe pas dans un dépôt cloné ; la consigne `rtk` est une consigne d'outil du poste, qu'il n'appartient pas à ce changement de retirer.
- **Alternatives écartées** : déplacer les rapports hors de `docs/` — le chemin vient de la configuration du plugin (`log_subdir`).
- **ADR** : non.

## Risques

- Un changement en cours ajoute un changement actif ou une migration avant celui-ci → RI-5, RI-6 échouent au premier passage ; la ligne manquante est ajoutée dans le même changement.
- Le registre cite un changement archivé sous un autre nom que son dossier → RI-6 le relève ; le nom du dossier fait foi.

## Écarts code / tests / specs / documentation

Voir proposal.md, « Écarts constatés ».

## Stratégie de vérification

| Constat | Niveau de test | Moyen de preuve | État |
|---|---|---|---|
| AUD-DOC-30 | unitaire (script) | tests RI-4 (tag égal accepté, tag différent relevé, nom composé et port ignorés, CRLF) ; `verifier-docs` vert sur le dépôt ; essai d'injection d'un `postgres:19` dans un guide, consigné sous « Preuves » de tasks.md | réalisée |
| AUD-DOC-31 | unitaire (script) | tests RI-5 et RI-6 (changement absent, nombre faux, nom absent ou périmé, ligne répétée) ; `verifier-docs` vert après la mise à jour du registre ; essais d'injection consignés sous « Preuves » | réalisée |
| AUD-DOC-32 | revue | sections relues contre `.claude/settings.json` et `.claude/supervisor.config.json` ; `git check-ignore -v docs/rapport-supervisor/rapport-x.md` | réalisée |

Le branchement de `verifier-docs` (lecture des fichiers, filtre README racine et `docs/`) n'a pas de test automatique : le script ne s'importe pas sans lancer le contrôle ; les essais d'injection tiennent lieu de preuve.

## Documentation durable impactée

- `/docs/specifications/README.md` (bilan, lignes des capacités, « Vérification »), `/docs/specifications/guide-openspec-detailed-uml.md` (contrôles et limites).
- `README.md` (Outillage d'assistant), `.claude/README.md`, `.gitignore`. Aucun diagramme.

## Questions ouvertes

Aucune.
