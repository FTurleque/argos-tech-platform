---
paths:
  - "compose.yaml"
  - "Dockerfile"
  - ".dockerignore"
  - ".env.example"
  - ".gitattributes"
  - "deploiement/**"
  - "docs/user/deploiement/**"
  - "argos-server/src/main/resources/application.properties"
  - "scripts/*.sh"
  - ".github/**"
  - "renovate.json"
---

# Déploiement, configuration et intégration continue

S'applique à l'image, à `compose.yaml`, à la configuration du serveur, aux scripts d'exploitation, aux workflows GitHub et à Renovate. Références : GEN-0026 (Synology, même `compose.yaml` sur PC et NAS), SEC-0057 (Keycloak), ADR-0034 (GitHub Actions, Renovate), SEC-0055 (comptes des bases), [arc42 §8.11 et §8.12](../../docs/architecture/arc42/08-concepts-transverses.md#812-déploiement), [guide de déploiement](../../docs/user/deploiement/synology-et-pc.md). Dépendances : skill `maintenance-dependances`.

## Configuration

- Une variable lue par le serveur figure, avec le même défaut, dans `application.properties` (`${ARGOS_X:défaut}`), dans le service `argos` de `compose.yaml`, dans `.env.example` et, pour une `ARGOS_*` de production ou interpolée par compose, dans le guide `docs/user/deploiement/synology-et-pc.md` (`scripts/verifier-configuration.mjs`).
- Un secret figure dans `.env.example` sans valeur ; un mot de passe de `compose.yaml` est obligatoire (`${VAR:?message}`) ; aucun secret, jeton ni mot de passe par défaut dans un fichier suivi. Les valeurs fictives des tests E2E restent sous `e2e/`.
- `.env` ne se lit pas et ne s'écrit pas (hooks) : la configuration du poste ne se devine pas, elle se demande au porteur.
- Les options `KC_*` de `deploiement/keycloak/Dockerfile` et du service `keycloak` restent identiques ; la même majeure PostgreSQL figure dans `compose.yaml`, `e2e/compose.yaml` et l'image des Dev Services d'`application.properties` (même script).

## compose.yaml et image

- Services : `postgres` (sans profil), `argos` (sans profil), `keycloak` (profil `idp-local`), `ollama` (profil `ia`), `age` (profil `outils`).
- Chaque service fusionne `x-durcissement` (`read_only`, `cap_drop: [ALL]`, `no-new-privileges`) sans redéfinir ces clés ni ajouter `cap_add` ; chacun reprend `logging: *journaux`, une limite mémoire et un contrôle de santé (sauf `age`).
- Ports publiés sur `127.0.0.1` par défaut (`${ARGOS_BIND:-127.0.0.1}`) : aucun port ouvert au réseau sans réglage explicite.
- `Dockerfile` multi-étapes : IHM (`node:22-slim`, `npm ci --ignore-scripts`, licences), serveur (Maven + Temurin 17, `-P licences validate`), exécution `eclipse-temurin:17-jre` sous l'utilisateur 1001, code propriété de root, `HEALTHCHECK` sur `/q/health/ready`. `.dockerignore` est une liste blanche : un dossier nouveau nécessaire au build s'y ajoute.
- Versions majeures de Java (17), Node.js (22) et PostgreSQL : décision du porteur (Renovate les désactive). La majeure PostgreSQL est épinglée ; sa montée suit la procédure du guide ; la garde de version se prouve par `sh scripts/essai-garde-version-base.sh`.
- Fichier monté par `postgres` ou `age` : sous `deploiement/postgres/` ou `deploiement/age/`, que l'essai de sauvegarde copie entiers.

## Scripts d'exploitation (`scripts/*.sh`)

- POSIX `sh`, fins de ligne LF (`.gitattributes`), Docker Compose v2.
- Un changement de sauvegarde ou de restauration se prouve par `sh scripts/essai-sauvegarde-restauration.sh`, que la CI lance à chaque pull request, à chaque push sur `main` et chaque lundi (`essai-sauvegarde-hebdomadaire.yml`). Un essai utilise son propre projet Compose et ses volumes jetables, jamais ceux du projet `argos`.

## Workflows GitHub

- `integration-continue.yml` : jobs `serveur`, `ihm`, `desktop`, `outils`, `e2e`, `changements`, `licences`. Une commande ajoutée ici s'ajoute aussi à `CONTROLES` de `.claude/scripts/verifier-changements.mjs` et à arc42 §8.11.
- Chaque `uses:` est épinglé par l'empreinte complète du commit (40 caractères), commentaire de version à côté.
- `permissions: contents: read` au niveau du workflow ; un droit d'écriture se donne au seul job qui en a besoin, derrière un environnement à approbation (modèle : job `publication` de `publication-desktop.yml`).
- Installations `npm ci --ignore-scripts` ; outils lancés par `node node_modules/…`, sans `npx`. Maven toujours avec `clean`, profil `integration-continue` (JDK `[17,18)`).
- `npm audit` bloquant à deux seuils, de mêmes valeurs dans `integration-continue.yml` et `publication-desktop.yml` : `moderate` pour les dépendances livrées de l'IHM et du desktop (`--omit=dev`, `NPM_AUDIT_NIVEAU_LIVRE`, décision du 2026-12-22), `high` pour l'arbre complet, outillage et `e2e` compris (`NPM_AUDIT_NIVEAU`, décision du 2026-11-24). Un avis sans correctif appelle une surcharge, un remplacement ou une décision du porteur, jamais une baisse du seuil ; licences contrôlées par `scripts/verifier-licences-npm.mjs`, qui refuse aussi une dépendance obligatoire livrée marquée `dev` ou `devOptional` dans le verrou (`npm audit --omit=dev` tait un paquet marqué `dev`), et par le profil Maven `licences`.
- Aucun secret dans un journal ; aucune donnée externe (titre de PR, nom de branche) interpolée directement dans un `run:` : la passer par `env:`.

## Renovate

- `minimumReleaseAge` de 3 jours, actions regroupées, épinglage des empreintes ; majeures de `node`, `maven`, `eclipse-temurin` et `postgres` désactivées. Les pull requests Renovate ne se fusionnent jamais automatiquement (arc42 §8.11).

## Pile du poste

- La pile installée sur le poste du porteur tourne réellement (profil `idp-local`, Argos sur 8088) et porte des données réelles : jamais de `docker compose down -v`, de `docker volume rm`, de `docker system prune --volumes`, ni de restauration sans accord (hooks).

## Vérifier

- `node scripts/verifier-configuration.mjs`.
- `node scripts/verifier-docs.mjs` (versions recopiées dans le guide et le README).
- Docker : `sh scripts/essai-garde-version-base.sh`, `sh scripts/essai-sauvegarde-restauration.sh`, `docker build .` pour le `Dockerfile`.
- `deploiement/keycloak/` : `node scripts/verifier-royaume.mjs`.
- `node .claude/scripts/verifier-changements.mjs --liste` pour la liste exacte selon les fichiers touchés.
