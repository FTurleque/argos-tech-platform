# Proposition : corriger la dépendance vulnérable livrée avec le client desktop

<!-- Statuts : [EXIGENCE] [EXISTANT] [DÉCISION] [PROPOSITION] [QUESTION] — légende : /docs/specifications/README.md#statuts-des-informations. -->

## Why — Pourquoi

Le client desktop livre `semver` 7.7.4 sous `electron-updater` 6.8.12, touché par GHSA-rfgr-cjwv-66j6 (déni de service par expression régulière, gravité modérée, versions 7.0.0 à 7.8.5) [EXISTANT — `npm audit --omit=dev` dans `argos-desktop`, 2026-12-22 : 2 vulnérabilités modérées ; AUD-DEP-40 (Faible), `/docs/project/audits/2026-12-22/findings.md`]. L'intégration continue ne le voit pas : son seuil est `high` [DÉCISION — porteur du projet, 2026-11-24]. L'atteinte depuis `electron-updater` n'est pas démontrée : il lit les versions publiées par le mainteneur.

## What Changes — Changements

- `argos-desktop/package.json` impose `semver` 7.8.6 ou plus sous `electron-updater` [DÉCISION — porteur du projet, 2026-12-22].
- L'intégration continue et la publication du desktop échouent dès une vulnérabilité `moderate` dans une dépendance livrée de l'IHM ou du desktop ; le seuil `high` reste celui de l'arbre complet, outillage compris [DÉCISION — porteur du projet, 2026-12-22, qui complète celle du 2026-11-24].
- `scripts/verifier-licences-npm.mjs` échoue si une dépendance obligatoire livrée porte `dev` ou `devOptional` dans le verrou : `npm audit --omit=dev` tait un paquet marqué `dev` [PROPOSITION].
- Aucun comportement du produit ne change. **BREAKING** : aucun.

## Capabilities — Capacités

### New Capabilities — Nouvelles capacités

Aucune.

### Modified Capabilities — Capacités modifiées

Aucune — dépendance et outillage (`skip_specs: true`). La recherche d'une nouvelle version (NOT-08) garde son comportement.

## Périmètre

### Inclus

- `argos-desktop/package.json` et `argos-desktop/package-lock.json`.
- `.github/workflows/integration-continue.yml` (jobs de l'IHM et du desktop), `.github/workflows/publication-desktop.yml`.
- `scripts/verifier-licences-npm.mjs` et son test : marques de développement du verrou.
- `.claude/scripts/verifier-changements.mjs`, `.claude/hooks/hooks.test.mjs` et `.claude/skills/maintenance-dependances/SKILL.md` : mêmes commandes d'audit que la CI.
- arc42 §8.11, guide de déploiement (publication du desktop), `README.md` (vérifications locales), `.claude/rules/deploiement-configuration.md`.

### Exclu

- `npm audit fix --force`, qui ramène `electron-updater` à 6.6.8.
- Les avis modérés de l'outillage (8 au desktop et 5 à l'IHM, dépendances de développement) : non livrés.
- `e2e`, qui ne livre rien : son contrôle à `high` est inchangé.
- La publication d'une nouvelle version du client : décision du porteur du projet.

## Acteurs et parties prenantes

| Acteur | Rôle dans ce changement | Statut |
|---|---|---|
| Utilisateur du client desktop | reçoit un client sans vulnérabilité connue à la prochaine version | [PROPOSITION] |
| Porteur du projet | fixe les deux seuils, décide de la publication | [DÉCISION — 2026-12-22] |

## Sources et preuves

| Élément | Statut | Source |
|---|---|---|
| `electron-updater` 6.8.12 demande `semver ~7.7.3` ; `semver` 7.7.4 installé dessous | [EXISTANT] | `argos-desktop/package-lock.json` |
| `semver` 7.8.6 publié, déjà résolu à la racine pour l'outillage | [EXISTANT] | `npm view semver@7 version` ; `argos-desktop/package-lock.json` |
| Surcharges existantes (`tar`, `plist`) | [EXISTANT] | `argos-desktop/package.json:81-85` |
| Seuil unique `high` dans les deux workflows | [EXISTANT] | `integration-continue.yml:31`, `:107`, `:135`, `:259` ; `publication-desktop.yml:38`, `:80-83` |
| Dépendances livrées de l'IHM sans vulnérabilité | [EXISTANT] | `npm audit --omit=dev` dans `argos-ui`, 2026-12-22 : 0 |

## Écarts constatés

- La version imposée (7.8.6) sort de la plage demandée par `electron-updater` (`~7.7.3`) : la compatibilité est à prouver par les tests et par une application emballée, pas à supposer.

## Impact

- **Composants** : client desktop (dépendance) ; intégration continue.
- **Contrats d'interface** : aucun.
- **Données et persistance** : aucune.
- **Sécurité, confidentialité, droits** : ferme AUD-DEP-40 et rend visible le prochain avis modéré livré.
- **Exploitation et observabilité** : une pull request peut échouer à la publication d'un nouvel avis, sans changement du dépôt.
- **Documentation durable à mettre à jour** : celle du périmètre.
- **ADR** : ARCH-0061 (Accepté) inchangé ; aucun nouvel ADR. La règle des seuils est tenue par arc42 §8.11.
- **Dépendances entre changements** : avant les tâches 2.2 et 2.3 de `recetter-deploiement-nas-et-postes`, qui se jouent sur la version finale du client.

## Conception requise

allégée — une surcharge de dépendance et deux étapes de contrôle.

## Questions ouvertes

Aucune.
