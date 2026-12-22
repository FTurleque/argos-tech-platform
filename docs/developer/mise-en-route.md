# Mise en route

## Prérequis

| Outil | Version | Sert à |
|---|---|---|
| JDK | 17 ou plus | serveur ; l'intégration continue exige un JDK 17 |
| Maven | 3.9 | construction du serveur |
| Node.js | 22.18 ou plus | IHM, desktop, scripts, E2E |
| Docker | démarré | PostgreSQL, Keycloak et tests d'intégration |

Sans Docker, vous pouvez encore construire l'IHM et le desktop, et lancer la majorité des tests du serveur : `mvn -B -f argos-server/pom.xml -P sans-docker clean test`.

## Lancer

Suivez [Démarrage local](../../README.md#démarrage-local) : base, serveur, puis portail ou desktop. Vous obtenez :

| Service | Adresse |
|---|---|
| portail | `http://localhost:5173` |
| API, contrat OpenAPI | `http://localhost:8080`, `/q/openapi` |
| santé | `/q/health/ready` |
| Keycloak de développement | `http://localhost:8180` |

Connectez-vous avec `alice` / `alice`, administratrice de la plateforme. `bob` et `carla` ont aussi leur identifiant pour mot de passe, mais n'entrent dans un espace que sur invitation.

Une installation d'ARGOS sur le même poste peut déjà tenir les ports 8080 ou 8180. Changez le port de votre serveur de développement plutôt que d'arrêter l'installation, qui porte de vraies données.

## Faire un premier changement

1. Partez de `main` à jour et créez une branche `feat/`, `fix/`, `docs/` ou `chore/`.
2. Lisez la spécification de la capacité dans `openspec/specs/`, puis les ADR qui s'appliquent.
3. Pour un défaut, écrivez d'abord le test qui échoue.
4. Changez le code, sa documentation et ses tests ensemble.
5. Demandez la liste des contrôles utiles à vos fichiers, puis lancez-les :

   ```bash
   node .claude/scripts/verifier-changements.mjs --liste
   node .claude/scripts/verifier-changements.mjs
   ```

6. Ouvrez une pull request : [Contrôles et livraison](controles-et-livraison.md).

## Pièges fréquents

| Symptôme | Cause |
|---|---|
| tests absents ou erreurs de classes incompréhensibles | build sans `clean`, ou IDE qui compile dans `argos-server/target/` |
| `mvn -P integration-continue` refuse de démarrer | ce profil impose un JDK 17 |
| des tests échouent quand deux Maven tournent dans la même copie de travail | ils partagent `target/` : un seul à la fois |
| Playwright refuse de démarrer | un port de sa pile est occupé ([liste](tests.md#bout-en-bout)) |
| un test vert en local, rouge en intégration continue | comparez le JDK, puis cherchez une dépendance à l'horloge ou à l'ordre des tests |
