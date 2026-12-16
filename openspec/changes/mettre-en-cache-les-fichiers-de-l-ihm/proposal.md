# Proposition : mettre en cache les fichiers de l'IHM selon leur nature

## Why — Pourquoi

Le serveur sert `index.html` avec `Cache-Control: public, immutable, max-age=86400`, valeur par défaut des ressources statiques de Quarkus [EXISTANT — `EnTetesCacheTest`, en échec avant le changement]. Après une mise à jour du serveur, un navigateur peut reprendre sa copie pendant un jour : la page demande alors des fichiers qui n'existent plus. La correction est décidée [DÉCISION — porteur du projet, 2026-12-16].

## What Changes — Changements

- La page de l'IHM (`/`, `/index.html`) est servie avec `Cache-Control: no-cache` : gardée par le navigateur, revalidée à chaque ouverture.
- Les fichiers de `/assets/`, nommés d'après l'empreinte de leur contenu, sont servis avec `Cache-Control: public, max-age=31536000, immutable` quand la réponse aboutit [PROPOSITION — durée d'un an, « cache long » de la décision].
- L'absence d'un fichier de `/assets/` ne reçoit pas cette conservation.
- `theme-initial.js` et `licences-polices.txt`, sans empreinte dans leur nom, sont servis avec `Cache-Control: no-cache` [PROPOSITION — Q-1].
- **BREAKING** : aucun. Aucune migration Flyway, aucun contrat REST ni IPC modifié.

## Capabilities — Capacités

### New Capabilities — Nouvelles capacités

Non applicable — aucune capacité nouvelle.

### Modified Capabilities — Capacités modifiées

- `comptes-acces` : exigence ajoutée ACC-26, à côté d'ACC-12 (ressources statiques servies et leurs en-têtes).

## Périmètre

### Inclus

- En-têtes de cache de la page, des fichiers sans empreinte et des fichiers de `/assets/`, servis par `argos-server`.

### Exclu

- Client desktop : son IHM est locale, servie par `app://argos/`, et ne change qu'à l'installation (ADR-0042).
- Reverse proxy de DSM : aucun réglage.

## Acteurs et parties prenantes

| Acteur | Rôle dans ce changement | Statut |
|---|---|---|
| Utilisateur du portail web | reçoit la page à jour dès sa première ouverture après une mise à jour | [EXIGENCE] |

## Sources et preuves

| Élément | Statut | Source |
|---|---|---|
| Pas de cache sur `index.html`, cache long `immutable` sur `assets/` | [DÉCISION] | porteur du projet, 2026-12-16 |
| En-tête par défaut des ressources statiques | [EXISTANT] | `argos-server/src/test/java/io/argos/api/EnTetesCacheTest.java` |
| Empreinte dans le nom des fichiers construits | [EXISTANT] | `argos-ui/tests/noms-a-empreinte.test.mjs` |

## Écarts constatés

La demande décrit `index.html` sans en-tête de cache ; le serveur en pose un, qui autorise un jour de conservation sans revalidation. La correction couvre les deux lectures.

## Impact

- **Composants** (arc42 §5) : `argos-server`, module `api`.
- **Contrats d'interface** : aucun contrat REST, MCP ou IPC ; en-têtes HTTP des fichiers statiques.
- **Données et persistance** : aucune.
- **Sécurité, confidentialité, droits** : inchangés ; fichiers déjà publics (ACC-12).
- **Exploitation et observabilité** : aucune.
- **Documentation durable** : `/docs/specifications/comptes-acces.md`, arc42 §8.1, `e2e/README.md`.
- **ADR** : non, décision locale.

## Conception requise

Allégée — un filtre d'en-têtes dans `argos-server`.

## Questions ouvertes

| ID | Question | Bloquante ? | Destinataire |
|---|---|---|---|
| Q-1 | `theme-initial.js` et `licences-polices.txt`, sans empreinte, sont-ils revalidés comme la page ? Décision appliquée par défaut : oui, `no-cache`. | non | porteur du projet, à confirmer |
