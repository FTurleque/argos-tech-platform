---
id: GEN-0019
title: "Retenir Java 17+, Quarkus, Vue.js 3 et PostgreSQL"
domain: general
rules: false
---

# Retenir Java 17+, Quarkus, Vue.js 3 et PostgreSQL

## Context

ARGOS a besoin d'une pile technique unique, connue avant le premier commit applicatif, pour que le POC ne porte pas de choix flottants. La [baseline v2.3](../../project/history/baseline-v2.3.md) laisse ouverts le framework du serveur et celui de l'IHM ; la [baseline v2.4](../../project/history/baseline-v2.4.md) les fixe. La pile doit reposer sur Java 17 au minimum, rester maîtrisable en entreprise, publier une API REST décrite par OpenAPI, séparer l'IHM du serveur, s'accorder avec PostgreSQL et un serveur MCP, et se déployer simplement en conteneurs.

Alternative envisagée : Spring Boot, avec un framework d'IHM à choisir plus tard. Écartée au cadrage v2.4, parce qu'elle laisse un choix ouvert pendant le POC.

## Decision

**Statut : acceptée (2026-09-27).** Cadrage ARGOS v2.4.

ARGOS utilise, sans autre framework de serveur ni d'IHM :

1. **Java 17 minimum** ;
2. **Quarkus** pour le serveur, l'API et le serveur MCP ;
3. **Vue.js 3** pour l'IHM ;
4. **PostgreSQL** pour le stockage principal.

Cette pile répond à tous les critères sans laisser de choix ouvert. Spring Boot et Spring AI n'en font pas partie.

Périmètre : `argos-server`, `argos-ui` et leur déploiement en conteneurs. Hors périmètre : le client desktop ([ARCH-0061](ARCH-0061-client-desktop-electron.md)) et l'usage de PostgreSQL ([DATA-0054](DATA-0054-postgresql-stockage-recherche-et-migrations.md)).

## Do's and Don'ts

### Do
- Écrire le serveur et ses API en Java 17 minimum avec Quarkus.
- Écrire l'IHM en Vue.js 3, séparée du serveur, qui ne la connaît que par l'API.
- Stocker les données principales dans PostgreSQL.

### Don't
- Ne pas ajouter Spring Boot ni Spring AI, même pour un module isolé.
- Ne pas décrire ARGOS avec Spring dans un exemple ou un document.

## Consequences

### Positive
- Une seule pile pour l'API, le serveur MCP et le déploiement.
- Le serveur et l'IHM évoluent et se testent séparément.

### Negative
- Java 17 borne les versions de Quarkus utilisables : Quarkus 4 exige Java 21 (arc42 [§8.11](../arc42/08-concepts-transverses.md#intégration-continue)).
- Chaque extension Quarkus se valide avant d'être retenue.

### Risks
- La fin de maintenance de la version LTS de Quarkus en service rouvre la question de la version de Java. Changer l'un des quatre composants demande un nouvel ADR.

## Compliance and Enforcement

### Automated Enforcement
- `argos-server/pom.xml` : `maven.compiler.release` à 17, et `maven-enforcer-plugin` (exécution `garde-jdk`) qui refuse un JDK antérieur à 17 ; le profil `integration-continue` resserre la plage à `[17,18)`.
- `mvn -B -f argos-server/pom.xml clean verify` construit et teste le serveur Quarkus sur PostgreSQL ; `npm --prefix argos-ui test` et `npm --prefix argos-ui run build` testent et construisent l'IHM.
- Aucun contrôle automatique n'interdit Spring Boot ni Spring AI.

### Manual Enforcement
- La revue vérifie qu'aucune dépendance Spring n'entre dans le dépôt et qu'un document qui décrit ARGOS cite la pile retenue.

## References

- Changement OpenSpec : —
- Vues arc42 : [§2 Contraintes](../arc42/02-contraintes.md), [§4 Stratégie](../arc42/04-strategie-solution.md), [§5 Blocs](../arc42/05-vue-blocs.md), [§7 Déploiement](../arc42/07-vue-deploiement.md)
- Étude ou PR : [baseline v2.4](../../project/history/baseline-v2.4.md)
- Remplace : — · Remplacé par : —
