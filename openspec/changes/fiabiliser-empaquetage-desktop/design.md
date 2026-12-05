# Conception : empaqueter le client desktop dans l'intégration continue et débloquer la version 0.2.0

<!-- Statuts : [EXIGENCE] [EXISTANT] [DÉCISION] [PROPOSITION] [QUESTION] — légende : /docs/specifications/README.md#statuts-des-informations. -->

**Niveau de conception** : allégée — une étape conditionnelle du job `desktop` et une décision documentaire du porteur ; seules les sections utiles sont remplies.

## Contexte technique

- Le workflow de publication construit les installeurs par `node node_modules/electron-builder/cli.js "$CIBLE" --publish never` (Windows `--win`, Linux `--linux`), après `npm ci --ignore-scripts` de l'IHM et du desktop, la construction de l'IHM et la production de l'avis de licences, avec `CSC_IDENTITY_AUTO_DISCOVERY=false` [EXISTANT — `.github/workflows/publication-desktop.yml:83-135`].
- La cible Linux du bloc `build` est `AppImage` ; l'avis `licences-tierces/` est une ressource embarquée (`extraResources`) [EXISTANT — `argos-desktop/package.json:35-41`, `:54-55`].
- Le job `desktop` de la CI tourne dans `argos-desktop`, n'installe que ses propres dépendances et n'exécute pas electron-builder [EXISTANT — `.github/workflows/integration-continue.yml:97-118`].
- L'environnement `publication-desktop` exige l'approbation du mainteneur pour le job « Release publiée » [DÉCISION — porteur du projet, 2026-11-29, Q-3 de `securiser-publication-desktop` ; `.github/workflows/publication-desktop.yml:153`].

Motivation : proposal.md.

## Exigences couvertes

Non applicable — `skip_specs: true` ; le changement traite AUD-DEP-36 et AUD-DEP-37.

## Objectifs et non-objectifs

**Objectifs :**
- Une pull request qui change les manifestes du desktop prouve qu'un installeur se construit encore.
- L'état de la 0.2.0 et la consigne de mise à jour du guide concordent.

**Non-objectifs :**
- Modifier le workflow de publication, ses droits ou son environnement (`securiser-publication-desktop`).
- Signer ou publier quoi que ce soit depuis la CI.

## Composants impactés, responsabilités et frontières

| Composant | Responsabilité dans ce changement | Ne doit pas | Statut |
|---|---|---|---|
| Job `desktop` (`.github/workflows/integration-continue.yml`) | détecter le changement des manifestes ; construire l'installeur Linux sans publication | publier, signer, détenir un droit d'écriture ; exécuter les scripts d'installation npm | modifié |
| `argos-desktop/package.json` (`overrides`) | retirer ou réduire l'override `tar` si l'empaquetage échoue | être modifié si l'empaquetage réussit | inchangé ou modifié |
| Guide de déploiement | dire quand mettre à jour le serveur au regard de la 0.2.0 | annoncer une version non publiée comme disponible | modifié selon Q-1 |

## Modèle de domaine et invariants

Non applicable. Invariants :
- INV-1 : aucune étape du job `desktop` ne publie, ne signe ni n'envoie d'artefact hors de l'exécution.
- INV-2 : un changement de `argos-desktop/package.json` ou `package-lock.json` n'atteint `main` qu'après un empaquetage Linux réussi.

## Traitements et interactions

### DC-1 — Job `desktop` après le changement

Question : quand l'installeur est-il construit dans la CI ? Type : organigramme (flowchart). Vue cible. Concerne AUD-DEP-36.

```mermaid
flowchart TD
    A[npm ci du desktop, check, licences, npm audit] --> B{package.json ou package-lock.json du desktop modifié ?}
    B -->|non| Z[Fin du job]
    B -->|oui| C[npm ci de l'IHM, construction de l'IHM, avis des licences]
    C --> D[electron-builder --linux --publish never, sans signature]
    D -->|échec| E[Job en échec]
    D -->|succès| F[Fichier AppImage et latest-linux.yml présents, rien publié]
```

Explication : la branche « oui » reprend la commande Linux du workflow de publication, sans dépôt dans une release.

## États et transitions

Non applicable.

## Contrats d'interface

Non applicable.

## Persistance et intégrité

Non applicable — les fichiers construits restent dans l'exécuteur ; aucun artefact n'est téléversé.

## Transactions, concurrence et idempotence

Non applicable.

## Sécurité et isolation

- Jeton en lecture seule, sans secret ; `CSC_IDENTITY_AUTO_DISCOVERY=false` ; `--publish never` (INV-1).
- Installations `npm ci --ignore-scripts` ; electron-builder lancé par Node depuis `node_modules`, comme dans la publication (règle `deploiement-configuration`).

## Gestion des erreurs et reprise

Un échec d'electron-builder fait échouer le job `desktop`, requis par la protection de `main` ; une pull request Renovate qui casse l'empaquetage reste donc ouverte.

## Observabilité

Non applicable.

## Performance et stratégie de mesure

La durée de l'étape est mesurée à la première exécution (tâche 2.3) contre le plafond du job (15 minutes, `.github/workflows/integration-continue.yml:100`) ; la cible `AppImage` télécharge le binaire Electron à l'empaquetage.

## Compatibilité, migration et retour arrière

Retour arrière : `git revert`. Retrait de l'override `tar` : à rejouer par `npm audit` au seuil de la CI, la raison de l'override (`0ca0d3d`) devant rester couverte.

## Décisions, alternatives et compromis

### D1 — Condition par comparaison avec la base

- **Statut** : [PROPOSITION] — action d'AUD-DEP-36 (« quand package.json ou package-lock.json du desktop change »).
- **Choix** : une étape calcule, par `git diff --name-only` entre la base de la pull request (`github.event.pull_request.base.sha`, ou `github.event.before` sur un push) et `HEAD`, si `argos-desktop/package.json` ou `argos-desktop/package-lock.json` a changé ; l'extraction récupère l'historique nécessaire (`fetch-depth: 0`, ou récupération du seul commit de base) ; les étapes d'empaquetage portent la condition.
- **Justification** : le job `desktop` reste requis et toujours exécuté ; seule l'étape coûteuse est conditionnelle.
- **Alternatives écartées** : workflow séparé filtré par `paths:` — un contrôle requis sauté bloque la protection de `main`, un contrôle non requis peut rester rouge ; action tierce de filtre de chemins — dépendance de plus, à épingler et suivre ; empaquetage à chaque pull request — plusieurs minutes pour des changements sans rapport.
- **Compromis** : une mise à jour d'electron-builder transitive sans changement du `package-lock.json` est impossible (le verrou fige l'arbre) ; aucun angle mort sur ce point.
- **ADR** : non.

### D2 — Cible Linux seule

- **Statut** : [PROPOSITION].
- **Choix** : `--linux` (AppImage), sur l'exécuteur `ubuntu-latest` du job.
- **Justification** : `tar` et app-builder-lib sont communs aux cibles ; la cible Linux tourne sur l'exécuteur du job sans matrice.
- **Alternatives écartées** : matrice Windows et Linux — double le coût pour une chaîne commune ; `--dir` seul — n'exerce pas la production de l'archive finale, l'étape la plus proche de la publication.
- **Compromis** : une régression propre à NSIS (Windows) ne serait vue qu'à la publication, dont le job `construction` est la garde.
- **ADR** : non.

### D3 — Version 0.2.0

- **Statut** : [QUESTION] — Q-1 de la proposition ; décision du porteur exigée par AUD-DEP-37.
- **Options** : (a) approuver le job « Release publiée » de l'exécution 46705899615 : installeurs construits avant l'override `tar` 8, vérifications réussies ; preuves (attestation, R-8) consignées dans la tâche 6.2 de `securiser-publication-desktop` ; (b) écrire au guide, note « Client desktop » de « 6. Mettre à jour », qu'un serveur ne se met pas à jour tant que la 0.2.0 n'est pas publiée ; (c) relancer une publication sur une nouvelle étiquette après la tâche 1.1 (empaquetage avec l'override).
- **Justification** : l'approbation est un acte du mainteneur dans l'environnement protégé ; aucun agent ne la donne.
- **ADR** : non.

## Risques

- L'empaquetage échoue avec `tar` 8 → retrait ou réduction de l'override (tâche 1.2) avant toute publication.
- L'exécution en attente n'est plus approuvable → option (c) de D3.

## Écarts code / tests / specs / documentation

Voir proposal.md, « Écarts constatés » (ligne du guide, état de la tâche 6.2 de `securiser-publication-desktop`, installeurs 0.2.0 antérieurs à l'override).

## Stratégie de vérification

| Constat | Niveau de test | Moyen de preuve | État |
|---|---|---|---|
| AUD-DEP-36 | empaquetage local | `npm --prefix argos-desktop run dist` avec le `package-lock.json` actuel : installeur produit, journal consigné | à exécuter |
| AUD-DEP-36 | CI | pull request du changement qui touche `argos-desktop/package.json` (ou commit d'essai) : étape d'empaquetage exécutée et verte ; pull request sans changement des manifestes : étape sautée | à exécuter |
| AUD-DEP-37 | décision | réponse datée du porteur (Q-1) ; selon l'option, release 0.2.0 visible (`gh release list`) ou phrase du guide | non réalisée |

## Documentation durable impactée

- arc42 §8.11 (`/docs/architecture/arc42/08-concepts-transverses.md`, ligne « Desktop » du tableau « Intégration continue »).
- `/docs/deploiement/synology-et-pc.md:306` selon Q-1.
- `argos-desktop/README.md` (commandes) si l'empaquetage de vérification y est cité.
- Aucun diagramme d'arc42 ; inventaire `/docs/architecture/diagrams/README.md` inchangé.

## Questions ouvertes

Q-1 de la proposition (sort de `desktop-v0.2.0`) : ne bloque pas le groupe CI ; bloque la tâche du guide.
