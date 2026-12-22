# Tests

Stratégie complète : arc42 [§8.11](../architecture/arc42/08-concepts-transverses.md#811-tests).

## Choisir le niveau

| À prouver | Niveau | Docker |
|---|---|---|
| règle pure, analyseur, décision | JUnit sans conteneur, `node --test`, Vitest | non |
| SQL, politique RLS, transaction, route | `@QuarkusTest` | oui |
| règle d'architecture | ArchUnit ou lecture des sources, avec un exemple refusé | non |
| composant ou écran | Vitest, `argos-ui/tests/vues/` | non |
| jar empaqueté | classe `*IT` | oui |
| parcours entre plusieurs clients | Playwright | oui |

Prenez le niveau le plus bas qui prouve le comportement.

## Lancer

```bash
mvn -B -f argos-server/pom.xml clean verify                        # tout le serveur
mvn -B -f argos-server/pom.xml -P sans-docker clean test           # sans Docker
mvn -f argos-server/pom.xml clean test -Dtest=ContratClientIhmTest # une classe
npm --prefix argos-ui test
npm --prefix argos-desktop test
node --test "scripts/*.test.mjs"
npm --prefix e2e test -- -g recherche                              # un parcours
```

Maven se lance toujours avec `clean`.

## Écrire un bon test

- Tirez l'attente de l'exigence, pas de la sortie observée.
- Voyez le test échouer avant de le croire.
- Couvrez aussi le refus, un autre espace, l'entrée invalide, les bornes et la panne d'une dépendance.
- N'attendez jamais une durée : attendez une condition, avec Awaitility. `Thread.sleep` est refusé.
- Réglez le temps par `HorlogeReglable`, et lancez un travail parallèle par `EnParallele`.
- Aucun test n'appelle l'extérieur : `ServeurHttpSimule` et `StubServer` jouent les sources.

Les outils partagés sont dans `io.argos.testsupport` : cherchez-y avant d'en écrire un.

Une classe qui a besoin de Docker s'inscrit dans `argos-server/src/test/tests-docker.txt`.

## Bout en bout

La pile de Playwright emploie les ports 55432 (PostgreSQL), 8090 (serveur), 8099 (sources simulées), 5173 et 5174 (Vite) et 8180 (Keycloak). Un port occupé fait échouer le lancement, pour ne jamais tester par erreur une autre installation. Une installation réelle peut tenir 8180 : ne l'arrêtez pas, déplacez le Keycloak de test. La commande des [captures](../../e2e/README.md#captures-du-guide-utilisateur) montre les variables à poser.

Parcours, données et variantes : [guide E2E](../../e2e/README.md).

## Couverture

Le seuil est de 85 % des lignes et 70 % des branches, au total et pour chaque module. Après `clean verify` :

```bash
node scripts/verifier-couverture-modules.mjs
```

Un seuil ne baisse pas pour faire passer un build. Une ligne non couverte signale un chemin que personne n'a éprouvé : écrivez le cas, pas un test de complaisance.
