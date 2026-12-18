# Conception : mettre en cache les fichiers de l'IHM selon leur nature

**Niveau de conception** : allégée — évolution locale d'`argos-server`, sans donnée ni contrat.

## Contexte technique

Les fichiers de l'IHM sont des ressources statiques de Quarkus (`META-INF/resources`, copiés par le `Dockerfile`) [EXISTANT]. Quarkus leur pose `public, immutable, max-age=86400`, sans distinction. `EnTetesSecurite` pose les en-têtes de sécurité par un filtre Vert.x [EXISTANT].

## Exigences couvertes

| Exigence | Section(s) de conception | Diagramme(s) |
|---|---|---|
| ACC-26 | D1, D2, D3 | aucun |

## Sécurité et isolation

Inchangées : mêmes fichiers publics (ACC-12), aucun en-tête de sécurité modifié. Les réponses de l'API ne sont pas concernées.

## Gestion des erreurs et reprise

Un fichier absent de `/assets/` répond 404 sans conservation d'un an : un retour arrière du serveur le rend de nouveau disponible.

## Compatibilité, migration et retour arrière

Un navigateur qui tient déjà `index.html` sous l'ancien en-tête le garde au plus un jour après sa dernière réception. Retour arrière : revenir à l'image précédente.

## Décisions, alternatives et compromis

### D1 — Un filtre qui pose l'en-tête à l'écriture de la réponse

- **Statut** : [DÉCISION]
- **Choix** : `io.argos.api.EnTetesCache`, filtre Vert.x dont l'en-tête est posé par un gestionnaire de fin d'en-têtes.
- **Justification** : l'en-tête remplace alors celui des ressources statiques, et le statut de la réponse est connu.
- **Alternatives écartées** : `quarkus.http.filter.*` — Quarkus 3.40.2 ignore `apply-on-success`, un 404 de `/assets/` recevrait la conservation d'un an ; `quarkus.http.static-resources.*` — un seul réglage pour tous les fichiers.
- **Compromis** : une classe de plus, aucune propriété de configuration.
- **ADR** : non, décision locale.

### D2 — `no-cache` pour la page, un an pour `/assets/`

- **Statut** : [PROPOSITION] (durée) ; la distinction est une [DÉCISION — porteur du projet, 2026-12-16].
- **Choix** : `no-cache`, qui garde la copie et la revalide (304 sans corps) ; `public, max-age=31536000, immutable` pour les fichiers à empreinte.
- **Alternatives écartées** : `no-store` — recharge la page entière à chaque fois sans bénéfice.

### D3 — Revalider les fichiers sans empreinte

- **Statut** : [PROPOSITION], appliquée par défaut le 2026-12-16 (Q-1).
- **Choix** : `theme-initial.js` et `licences-polices.txt`, copiés tels quels de `argos-ui/public/`, reçoivent `no-cache` comme la page.
- **Justification** : leur nom ne change pas avec leur contenu ; gardé un jour, l'ancien script s'exécuterait dans la page neuve.
- **Alternatives écartées** : revalider tout fichier hors de `/assets/` — le filtre traiterait aussi l'API et l'outillage de Quarkus.
- **Compromis** : la liste est écrite dans le filtre ; un test refuse un fichier de `public/` qui n'y figure pas.
- **ADR** : non, décision locale.

## Risques

- [Un fichier sans empreinte déposé sous `assets/` serait figé un an] → `argos-ui/tests/noms-a-empreinte.test.mjs` et `bundle.test.mjs`, qui lit les noms d'un build réel, l'interdisent.
- [Une route ajoutée sous `/assets/` verrait sa réponse gardée un an] → `noms-a-empreinte.test.mjs` refuse un tel chemin dans le contrat de l'API.

## Stratégie de vérification

| Exigence / scénario | Niveau de test | Moyen de preuve | État |
|---|---|---|---|
| ACC-26-S1 à S4 | intégration | `argos-server/src/test/java/io/argos/api/EnTetesCacheTest.java` | exécuté |
| ACC-26-S1, S2 sur l'image | E2E | `e2e/tests/cache-ihm.spec.ts`, job « E2E et accessibilité sur l'image construite » | écrit |

## Documentation durable impactée

- `/docs/specifications/comptes-acces.md`, arc42 §8.1, `e2e/README.md`.
