# Proposition : empaqueter le client desktop dans l'intégration continue et débloquer la version 0.2.0

<!-- Statuts : [EXIGENCE] [EXISTANT] [DÉCISION] [PROPOSITION] [QUESTION] — légende : /docs/specifications/README.md#statuts-des-informations. -->

## Why — Pourquoi

`argos-desktop/package.json` force `tar` en version 8 (`overrides`) alors qu'electron-builder (app-builder-lib) et node-gyp demandent `tar` 7 ; aucun empaquetage n'a été lancé depuis cet override, car electron-builder ne tourne que dans le workflow de publication, sur étiquette, et le job `desktop` de la CI s'arrête à `npm ci`, `npm run check` et `npm audit` [EXISTANT — `/docs/audit/2026-12-05/README.md`, AUD-DEP-36, Partiel]. Une incompatibilité n'apparaîtrait qu'au moment de publier des installeurs.

La version 0.2.0 du client, que le guide demande d'installer en même temps que le serveur (première version qui lit les listes paginées du radar), n'est pas publiée : l'exécution de publication de l'étiquette `desktop-v0.2.0` a réussi ses vérifications et ses installeurs et attend depuis le 2026-12-01 l'approbation du job « Release publiée » ; seule la 0.1.0 est en ligne [EXISTANT — `/docs/audit/2026-12-05/README.md`, AUD-DEP-37, Ouvert ; revérifié le 2026-12-05 par `gh release list` et `gh run view 46705899615`]. Un serveur mis à jour laisse les postes en 0.1.0 sans vue radar.

## What Changes — Changements

- Le job `desktop` de l'intégration continue construit un installeur Linux sans publication ni signature quand `argos-desktop/package.json` ou `argos-desktop/package-lock.json` change, avec la commande du workflow de publication [PROPOSITION — action d'AUD-DEP-36].
- Un empaquetage local est lancé une fois avec le `package-lock.json` actuel (override `tar` 8) et son résultat consigné ; en cas d'échec, l'override est retiré ou réduit avant toute autre publication [PROPOSITION — action d'AUD-DEP-36].
- L'exécution 46705899615 (`desktop-v0.2.0`) n'est pas approuvée ; une nouvelle exécution de publication est relancée sur une nouvelle étiquette, construite avec l'override `tar` 8 après l'empaquetage local, puis soumise à l'approbation du porteur dans l'environnement protégé [DÉCISION — décision du porteur du projet, 2026-12-05, Q-1]. La nouvelle publication porte la version 0.2.1, correctif au même contenu fonctionnel que la 0.2.0 reconstruit avec l'override `tar` 8, étiquette `desktop-v0.2.1` [DÉCISION — décision du porteur du projet, 2026-12-05, Q-2].
- La note « Client desktop » du guide nomme la version publiée qui lit les listes paginées [PROPOSITION — conséquence de Q-1].
- Aucun comportement du client ni du serveur ne change (`skip_specs: true`). Aucune migration.

## Capabilities — Capacités

### New Capabilities — Nouvelles capacités

Aucune.

### Modified Capabilities — Capacités modifiées

Aucune — intégration continue, dépendances de build et documentation de déploiement (`skip_specs: true` dans `.openspec.yaml`) ; NOT-07 à NOT-09 de `notifications-poste` restent portées par `securiser-publication-desktop`.

## Périmètre

### Inclus

- `.github/workflows/integration-continue.yml` (job `desktop`) : détection du changement des manifestes, étape d'empaquetage sans publication.
- `argos-desktop/package.json` : `overrides` seulement si l'empaquetage échoue ; `version` (et `package-lock.json`) montée à 0.2.1 pour l'étiquette `desktop-v0.2.1` (Q-1, Q-2).
- `/docs/deploiement/synology-et-pc.md` (« 6. Mettre à jour », note « Client desktop », `:306`) : version publiée nommée (Q-1) ; arc42 §8.11.

### Exclu

- Le workflow de publication (`publication-desktop.yml`), ses gardes, son environnement à approbation et la première publication vérifiée (attestation, recette R-8) : changement actif `securiser-publication-desktop`, tâches 4.3 et 6.2 non cochées. Ce changement ne modifie pas ce workflow et ne duplique pas ces preuves : les preuves de la nouvelle publication (attestation, recette R-8) sont consignées dans la tâche 6.2 de ce changement-là.
- L'approbation elle-même : acte du porteur dans GitHub, jamais exécuté par un agent.
- Les installeurs Windows dans la CI : l'empaquetage Linux exerce la même chaîne electron-builder et `tar` (design.md, D2).

## Acteurs et parties prenantes

| Acteur | Rôle dans ce changement | Statut |
|---|---|---|
| Intégration continue (job `desktop`) | construit l'installeur Linux sans publication quand les manifestes changent | [PROPOSITION] |
| Porteur du projet (mainteneur unique) | a tranché Q-1 (exécution 46705899615 non approuvée, nouvelle exécution) et Q-2 (version 0.2.1) le 2026-12-05 ; approuve, s'il le décide, la publication de la nouvelle exécution dans l'environnement protégé | [DÉCISION] |
| Exploitant qui met à jour le serveur | lit dans le guide quelle version publiée du client installer avec le serveur | [PROPOSITION] |

## Sources et preuves

| Élément | Statut | Source |
|---|---|---|
| Override `tar` `^8.0.5` | [EXISTANT] | `argos-desktop/package.json:77-79` ; commit `0ca0d3d` (2026-12-02) |
| app-builder-lib et node-gyp demandent `tar` 7 | [EXISTANT] | `argos-desktop/package-lock.json` (AUD-DEP-36 : app-builder-lib 26.18.1 `^7.5.7`, node-gyp 12.4.0 `^7.5.4`) |
| electron-builder lancé seulement par la publication, sur étiquette | [EXISTANT] | `.github/workflows/publication-desktop.yml:18-20`, `:129` (`--publish never`) |
| Job `desktop` de la CI : `npm ci`, `check`, licences, `npm audit` | [EXISTANT] | `.github/workflows/integration-continue.yml:97-118` |
| Script `dist` du desktop | [EXISTANT] | `argos-desktop/package.json:16` |
| Étiquettes `desktop-v0.1.0`, `desktop-v0.2.0` ; seule la 0.1.0 publiée | [EXISTANT] | `git tag -l "desktop-v*"` ; `gh release list` (2026-12-05) |
| Exécution 46705899615 : vérifications et installeurs réussis, « Release publiée » en attente | [EXISTANT] | `gh run view 46705899615` (2026-12-05) |
| L'étiquette 0.2.0 précède l'override | [EXISTANT] | AUD-DEP-36 (`fec0f06`, 2026-12-01, contre `0ca0d3d`, 2026-12-02) |
| La publication exige une étiquette égale à `desktop-v` + version de `argos-desktop/package.json` | [EXISTANT] | `.github/workflows/publication-desktop.yml:48-52` |
| Exécution 46705899615 non approuvée ; nouvelle exécution sur une nouvelle étiquette, avec l'override `tar` 8, soumise à l'approbation du porteur | [DÉCISION] | décision du porteur du projet, 2026-12-05 (Q-1) |
| Guide : installer la 0.2.0 en même temps que le serveur | [EXISTANT] | `/docs/deploiement/synology-et-pc.md:306` |
| Publication soumise à l'approbation du mainteneur | [DÉCISION] | porteur du projet, 2026-11-29, Q-3 de `securiser-publication-desktop` |
| Première publication vérifiée, recette R-8 | [PROPOSITION] | `openspec/changes/securiser-publication-desktop/tasks.md`, tâche 6.2 (non cochée) |

## Écarts constatés

- Le guide cite la 0.2.0 à la ligne `:306` (l'audit cite `:305`).
- `securiser-publication-desktop` tâche 6.2 parle de « première étiquette `desktop-v*` » et de la levée de la mesure conservatoire, alors que `desktop-v0.1.0` est publiée depuis le 2026-11-29 et que `desktop-v0.2.0` est posée : l'état de ce changement-là est à mettre à jour par son responsable ; signalé, non corrigé ici.
- Les installeurs 0.2.0 en attente ont été construits avant l'override `tar` 8 : leur approbation ne prouve pas l'empaquetage avec le `package-lock.json` actuel.

## Impact

- **Composants** (arc42 §5) : aucun composant du système ; chaîne de construction du client desktop Electron.
- **Contrats d'interface** : aucun.
- **Données et persistance** : aucune ; aucune migration.
- **Sécurité, confidentialité, droits** : l'étape d'empaquetage tourne dans le job `desktop`, jeton en lecture seule, sans secret, sans signature (`CSC_IDENTITY_AUTO_DISCOVERY=false`) ni publication.
- **Exploitation et observabilité** : job `desktop` plus long sur les pull requests qui changent les manifestes (Renovate compris) ; mesure à consigner.
- **Documentation durable à mettre à jour** : arc42 §8.11 (tableau « Intégration continue », ligne « Desktop ») ; guide de déploiement (note « Client desktop » : version publiée).
- **ADR** : aucun ; ADR-0042 (Accepté) inchangé.
- **Dépendances entre changements** : `securiser-publication-desktop` (publication, tâches 4.3 et 6.2) ; ce changement n'en touche ni le workflow ni les preuves. Les preuves de la nouvelle publication vont dans sa tâche 6.2.

## Conception requise

allégée — une étape conditionnelle de workflow ; la conception fixe la condition, la commande et la cible.

## Questions ouvertes

Aucune : Q-1 et Q-2 sont tranchées par le porteur du projet le 2026-12-05.

| ID | Question | Réponse consignée | Bloquante ? | Destinataire |
|---|---|---|---|---|
| Q-1 | La publication de `desktop-v0.2.0` (exécution 46705899615) est-elle approuvée, ou le guide dit-il qu'aucun serveur ne se met à jour tant que la 0.2.0 n'est pas publiée ? Si l'exécution n'est plus approuvable, une nouvelle exécution est-elle relancée (nouvelle étiquette, construite avec l'override `tar` 8) ? | tranchée [DÉCISION — décision du porteur du projet, 2026-12-05 ; design.md, D3] : l'exécution 46705899615 n'est pas approuvée ; une nouvelle exécution est relancée sur une nouvelle étiquette, construite avec l'override `tar` 8, puis soumise à l'approbation du porteur (environnement protégé). Approbation de 46705899615 et consigne seule au guide écartées (tâches 3.2, 3.3) | — | porteur du projet |
| Q-2 | Quel numéro de version porte la nouvelle étiquette ? La publication exige `desktop-v` + la version de `argos-desktop/package.json` (`publication-desktop.yml:48-52`), déjà `0.2.0` et étiquetée | tranchée [DÉCISION — décision du porteur du projet, 2026-12-05 ; design.md, D3] : version 0.2.1, correctif au même contenu fonctionnel que la 0.2.0, reconstruit avec l'override `tar` 8 ; étiquette `desktop-v0.2.1` (tâches 3.2, 3.3) | — | porteur du projet |
