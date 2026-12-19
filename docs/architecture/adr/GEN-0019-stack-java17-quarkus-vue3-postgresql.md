---
id: GEN-0019
title: "Retenir Java 17+, Quarkus, Vue.js 3 et PostgreSQL"
domain: general
rules: false
---

# Retenir Java 17+, Quarkus, Vue.js 3 et PostgreSQL

- **Statut** : Accepté
- **Date** : 2026-09-27
- **Décideurs** : cadrage ARGOS
- **Remplace** : —
- **Remplacé par** : —

## Context

Le framework backend et le frontend étaient encore ouverts dans la baseline v2.3. Le cadrage v2.4 fixe la stack pour lancer le POC sans choix flottants.

### Critères de décision

1. Java 17 minimum.
2. Stack maîtrisable en entreprise.
3. API REST/OpenAPI claire.
4. Frontend moderne séparé du backend.
5. Compatibilité avec PostgreSQL et le serveur MCP.
6. Déploiement simple en conteneurs.

### Alternatives

- **Option A — Java 17+ / Quarkus / Vue.js 3 / PostgreSQL** (retenue) : backend et API Quarkus ; IHM Vue.js 3 ; PostgreSQL comme stockage principal ; MCP via l'écosystème Quarkus/Quarkiverse ; compatible avec un monolithe modulaire et Docker Compose.
- **Option B — Spring Boot / frontend non déterminé** — écartée pour ARGOS : elle maintiendrait des choix non finalisés avant le POC.

## Decision

ARGOS utilise :

1. **Java 17 minimum** ;
2. **Quarkus** pour le backend et les API ;
3. **Vue.js 3** pour l'IHM ;
4. **PostgreSQL** pour le stockage principal.

Spring Boot et Spring AI ne font pas partie de la stack ARGOS.

Périmètre : `argos-server`, `argos-ui` et leur déploiement en conteneurs.

## Do's and Don'ts

### Do
- Écrire le backend et les API en Java 17 minimum avec Quarkus.
- Écrire l'IHM en Vue.js 3, séparée du backend.
- Stocker les données principales dans PostgreSQL.

### Don't
- Ne pas utiliser Spring Boot ni Spring AI dans ARGOS.
- Ne pas décrire ARGOS avec Spring dans un exemple ou un document : les exemples et documents existants qui le font se corrigent lorsqu'ils décrivent ARGOS lui-même.

## Consequences

### Positive
- Stack définie avant le premier commit applicatif.
- Cohérence entre API, MCP et déploiement.
- Moins de décisions techniques à prendre pendant le POC.
- Frontend explicitement séparé du backend.

### Negative
- Les exemples et documents mentionnant Spring doivent être corrigés lorsqu'ils décrivent ARGOS lui-même.
- Les extensions Quarkus choisies doivent être validées par le POC.

### Risks
- Aucun risque n'est consigné dans la source de cette décision.

## Compliance and Enforcement

### Automated Enforcement
- `maven-enforcer-plugin`, exécution `garde-jdk` (règle `requireJavaVersion`, `argos-server/pom.xml`) : refuse un JDK hors de la plage `argos.jdk.plage`, soit `[17,)` par défaut ; le profil `integration-continue` la resserre à `[17,18)`, sur le JDK de l'image d'exécution `eclipse-temurin:17-jre`.
- `maven.compiler.release` à 17 (`argos-server/pom.xml`) : le serveur est compilé pour Java 17.
- Build du serveur (`mvn -B -f argos-server/pom.xml clean verify`, job du workflow `.github/workflows/integration-continue.yml`) : compile et teste le serveur Quarkus sur PostgreSQL ; `argos-ui` est construit et testé par `npm --prefix argos-ui test` et `npm --prefix argos-ui run build`.
- Aucun contrôle automatique n'interdit Spring Boot ni Spring AI.

### Manual Enforcement
- La revue vérifie qu'aucune dépendance Spring n'entre dans la stack et que tout document décrivant ARGOS reflète la stack retenue.
- Méthode de validation de la décision par le POC : application Quarkus Java 17 minimale ; API REST/OpenAPI ; SPA Vue.js 3 ; connexion PostgreSQL et migrations ; Docker Compose local ; prototype MCP en lecture seule.

## References

- Baseline : [`../baseline-v2.4.md`](../baseline-v2.4.md)
- Contraintes : [`../arc42/02-contraintes.md`](../arc42/02-contraintes.md)
- Stratégie : [`../arc42/04-strategie-solution.md`](../arc42/04-strategie-solution.md)
- Vue des blocs : [`../arc42/05-vue-blocs.md`](../arc42/05-vue-blocs.md)
- Déploiement : [`../arc42/07-vue-deploiement.md`](../arc42/07-vue-deploiement.md)
