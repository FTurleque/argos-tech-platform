---
paths:
  - "compose.yaml"
  - "Dockerfile"
  - ".dockerignore"
  - "deploiement/**"
  - "argos-server/src/main/resources/application.properties"
  - "scripts/*.sh"
  - ".github/**"
  - "renovate.json"
---

# Déploiement, configuration et intégration continue

Références : ADR-0026, ADR-0027, ADR-0034, ADR-0035, [arc42 §8.12](../../docs/architecture/arc42/08-concepts-transverses.md#812-déploiement).

- Parité : une variable lue par le serveur figure dans `application.properties`, dans le service `argos` de `compose.yaml`, dans `.env.example` et, si elle est `ARGOS_*` de production, dans le guide. Contrôle : `node scripts/verifier-configuration.mjs`.
- Chaque service de `compose.yaml` fusionne `x-durcissement` (`read_only`, `cap_drop: [ALL]`, `no-new-privileges`), sans `cap_add`.
- Aucun secret ni mot de passe par défaut dans un fichier suivi par Git.
- Les actions GitHub sont épinglées par empreinte de commit ; les installations npm utilisent `--ignore-scripts` ; jeton en lecture seule.
- Java 17 et Node.js 22 : les versions majeures de ces images se décident avec le porteur.
- PostgreSQL : la version majeure est épinglée ; sa montée suit la procédure du guide de déploiement. La garde de version se prouve par `sh scripts/essai-garde-version-base.sh` (Docker).
- Scripts `*.sh` en LF ; un changement de sauvegarde ou de restauration se prouve par `scripts/essai-sauvegarde-restauration.sh`, que l'intégration continue lance aussi à chaque pull request et chaque semaine sur `main` ; un fichier monté par `postgres` ou `age` se range sous `deploiement/postgres/` ou `deploiement/age/`, dossiers que l'essai copie entiers.
- La pile du poste du porteur tourne réellement (profil `idp-local`, Argos sur 8088) : jamais de `docker compose down -v`, de suppression de volume ni de `docker system prune --volumes`.
