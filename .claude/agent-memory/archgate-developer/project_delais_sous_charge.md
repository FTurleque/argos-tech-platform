---
name: delais-sous-charge
description: clean verify dépasse des délais (Keycloak Testcontainers, lecture HTTP) quand d'autres builds tournent sur le poste
metadata:
  type: project
---

Quand d'autres sessions construisent en même temps, `mvn clean verify` échoue en local sur des délais : démarrage de Keycloak (`Timed out waiting for log output`, classes à profil Quarkus propre comme `LimiteDebitMcpTest` ou `BaseInjoignableTest`) ou `SocketTimeout` d'un appel REST de test. La classe en échec change d'un essai à l'autre, et le build s'allonge (40 à 65 minutes).

**Why:** le poste partage Docker et le processeur entre les sessions ; ces échecs ne disent rien du code.

**How to apply:** lire la cause dans le journal avant de rejouer. Quand Keycloak n'a pas démarré à temps, préfixer `mvn` ou le lancement E2E de `QUARKUS_DEVSERVICES_TIMEOUT=5M` (pour `mvn`, `-Dquarkus.devservices.timeout=5M` convient aussi). Lire le journal d'un lancement E2E même quand son code de sortie est 0. Compter les autres JVM et conteneurs de test sans les arrêter. Sur un changement sans rapport avec la classe en échec, le job `serveur` de la CI, qui lance le même `clean verify`, tranche : dire alors que le build vert est celui de la CI. Voir [[maven-partage-worktree]] et [[relance-ci]].
