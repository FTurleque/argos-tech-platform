---
name: maintenance-dependances
description: Mettre à jour les dépendances, images, actions GitHub d'ARGOS, traiter les pull requests Renovate et les vulnérabilités. À utiliser pour une montée de version, un npm audit en échec, une CVE sur une dépendance ou un contrôle de licence refusé.
---

# Maintenance des dépendances

## Contraintes

- Java 17 minimum (GEN-0019) et Node.js 22 (workflow et `Dockerfile`) : une version majeure au-delà se décide avec le porteur. Quarkus est sur la LTS 3.40 (`README.md`) ; Quarkus 4 exige Java 21.
- `jacoco-maven-plugin` suit l'agent JaCoCo du BOM Quarkus.
- Renovate ne propose pas les majeures des images Java, Node.js et `postgres` ni de `@types/node` ([arc42 §8.11](../../../docs/architecture/arc42/08-concepts-transverses.md#811-tests)) ; la montée de PostgreSQL suit le guide de déploiement.
- Licences permissives d'office, tout copyleft sur décision (GEN-0062) ; outils et services gratuits.
- Actions épinglées par empreinte de commit ; `npm ci --ignore-scripts` ; une version publiée depuis trois jours au moins.

## Déroulement

1. Une montée par pull request, sauf paquets indissociables.
2. Lis les notes de version entre l'ancienne et la nouvelle (documentation officielle), ruptures et correctifs de sécurité compris.
3. Cherche les valeurs répétées : image dans `Dockerfile`, `compose.yaml`, `.env.example`, `e2e/compose.image.yaml`, guide de déploiement.
4. Vérifie :
   ```bash
   mvn -B -f argos-server/pom.xml clean verify
   mvn -B -f argos-server/pom.xml -P licences validate
   node scripts/verifier-licences-npm.mjs --paquet argos-ui --paquet argos-desktop
   npm --prefix argos-ui audit --omit=dev --audit-level=moderate
   npm --prefix argos-desktop audit --omit=dev --audit-level=moderate
   npm --prefix argos-ui audit --audit-level=high
   npm --prefix argos-desktop audit --audit-level=high
   npm --prefix e2e audit --audit-level=high
   ```
   puis `/verifier`.
5. Montée de PostgreSQL, Keycloak ou Electron : migration des données, royaume, client installé et recette (`docs/project/validation/recette-poste.md`) se vérifient à part. Annonce ce qui ne l'est pas.

Une pull request Renovate ne se fusionne pas automatiquement : elle passe par la CI et une relecture (arc42 §8.11). Une montée préparée dans une branche de travail suit la livraison habituelle (`pr-autopilot`).
