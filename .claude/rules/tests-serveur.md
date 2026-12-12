---
paths:
  - "argos-server/src/test/**"
---

# Tests du serveur

S'applique à `argos-server/src/test/` (JUnit 5, `@QuarkusTest`, ArchUnit, Testcontainers). Référence : [arc42 §8.11](../../docs/architecture/arc42/08-concepts-transverses.md#811-tests). Procédure : skill `ecrire-tests` ; agent `redacteur-tests` pour écrire des tests sans toucher à la production.

## Principes

- Ne jamais désactiver, supprimer, isoler (`@Disabled`, assertion retirée) ni affaiblir un test pour faire passer un build : corriger la cause, ou demander une décision au porteur.
- Un bug se corrige avec un test qui échoue avant la correction (skill `corriger-bug`).
- La logique se teste hors du conteneur quand elle le peut (test unitaire pur, plus rapide, sans Docker) ; `@QuarkusTest` pour ce qui exige CDI, la base ou HTTP.
- Chaque module garde ses propres classes de test, dans le paquet du code testé.

## Temps et attente

- Aucun `Thread.sleep` (`TestsSansSommeilTest`, hook) : attendre une condition observable avec Awaitility (verrou dans `pg_locks`, requête reçue par le serveur simulé, ligne écrite au journal) ou retenir une réponse par `StubServer.Stub.retenue` / `StubServer.liberer()`.
- Aucune assertion qui dépend de l'horloge réelle : `testsupport.HorlogeReglable`, installée par `QuarkusMock` (exemple : `chain/CorrelationDiffereeTest`).
- Aucun travail sur le pool commun de la JVM (`supplyAsync` ou `runAsync` sans exécuteur, `TestsSansPoolCommunTest`) : `testsupport.EnParallele.lancer`, puis `EnParallele.attendre` pour l'effet attendu, qui remonte l'échec du travail.

## Outils existants (`io.argos.testsupport`)

Les réutiliser avant d'en écrire un nouveau ; lire leur javadoc.

| Besoin | Outil |
|---|---|
| Base : remise à zéro, requêtes sous le propriétaire | `TestDb` |
| Appels REST et MCP authentifiés | `Api`, `Mcp` |
| Jeux de données | `Fixtures`, `JeuImpacts`, `JeuIsolation`, `JeuPurges`, `JeuRecherche`, `RadarFixtures`, `ReglementaireFixtures`, `ArtisteFixtures` |
| Serveur HTTP externe simulé | `ServeurHttpSimule`, `StubServer` |
| Remplacer une dépendance CDI | `Substitution` |
| Base injoignable, pannes, arrêt brutal d'une source | `DataSourceEnPanne`, `Pannes`, `CrashingFeed` |
| IA simulée | `SimulatedAnalysis`, `SimulatedResumeIa`, `SimulatedSyntheseIa` |
| Journaux émis | `JournalCapture` |
| Attente des observateurs asynchrones | `Asynchrone` |
| Travail lancé en parallèle du test | `EnParallele` |

## Base et cloisonnement

- `TestDb.reset()` vide toutes les tables sauf `TABLES_CONSERVEES` (`NettoyageBaseTest`) ; une table nouvelle de données de référence s'y ajoute avec son motif.
- La RLS se prouve sous le rôle `argos_app` (`SET LOCAL ROLE argos_app` ou passage par l'API), jamais sous le propriétaire des tables que `TestDb` utilise.
- Une opération nouvelle de l'API se déclare dans `src/test/resources/securite/` : `matrice-roles.tsv` (`MatriceRolesTest`), `matrice-isolation.tsv` pour une opération sur objet (`IsolationObjetsTest`), `matrice-outils-mcp.tsv` pour un outil MCP (`IsolationOutilsMcpTest`). Pour voir les rôles observés : `mvn -f argos-server/pom.xml clean test -Dtest=MatriceRolesTest -Dargos.matrice.ecrire=true`, puis relire `target/matrice-roles-observee.tsv` avant de recopier.
- Une migration qui transforme des données a un test qui part de l'état précédent (modèle : `chain/MigrationV18Test`).

## Docker

- Une classe qui exige Docker (`@QuarkusTest`, `@QuarkusIntegrationTest`, import `org.testcontainers`) figure dans `src/test/tests-docker.txt`, une ligne par classe, chemin relatif à `src/test/java` (`io/argos/module/NomTest.java`). Le fichier s'écrit à la main : `ListeTestsDockerTest` affiche la liste attendue en cas d'écart. Le profil `sans-docker` l'exclut.
- Un test `*IT` (failsafe) tourne sur le jar empaqueté.

## Tests d'architecture

- Dans `io.argos.architecture` (ArchUnit ou lecture des sources). Chaque règle qui détecte une construction est prouvée contre une classe d'exemple de `architecture/exemples/` qu'elle doit refuser.
- Une liste fermée d'exceptions (par exemple `SYNCHRONES_ADMIS`, la liste de `CapturesEtatIllegalTest`, `ALLOWED`) ne s'allonge que sur décision motivée dans la pull request.

## Couverture et données

- 85 % des lignes et 70 % des branches (JaCoCo `check`, phase `verify`) globalement, et par module (`node scripts/verifier-couverture-modules.mjs` après `mvn verify`). Un seuil ne baisse pas sans décision du porteur.
- Chaque frontière d'erreur a un test d'erreur imprévue (arc42 §8.5).
- Aucune donnée personnelle ni secret dans les fixtures. Une réponse enregistrée d'un service réel (avis OSV, GHSA…) indique sa provenance et sa licence dans `src/test/resources/fixtures/NOTICE`.
- Nommage : mêmes règles que la production (aucun identifiant d'une ou deux lettres, « espace »).

## Vérifier

- Un test : `mvn -f argos-server/pom.xml clean test -Dtest=NomDuTest`.
- Sans Docker : `mvn -B -f argos-server/pom.xml -P sans-docker clean test` (seuils JaCoCo non appliqués).
- Complet : `mvn -B -f argos-server/pom.xml clean verify`, puis `node scripts/verifier-couverture-modules.mjs`.
- Le profil `integration-continue` exige le JDK 17 : il ne passe pas sur un poste au JDK plus récent.
