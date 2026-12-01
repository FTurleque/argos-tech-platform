---
paths:
  - "argos-server/src/test/**"
---

# Tests du serveur

Référence : [arc42 §8.11](../../docs/architecture/arc42/08-concepts-transverses.md#811-tests).

- Aucun `Thread.sleep` (`TestsSansSommeilTest`) : attendre une condition observable avec Awaitility (verrou dans `pg_locks`, requête reçue par le serveur simulé, ligne écrite au journal).
- Aucune assertion qui dépend de l'horloge réelle : `testsupport.HorlogeReglable` installée par `QuarkusMock`.
- Outils existants avant d'en créer : `testsupport.ServeurHttpSimule`, `StubServer`, `Substitution`, `DataSourceEnPanne`, `TestDb`, `Api`, `Mcp`, `Fixtures`.
- La logique se teste hors du conteneur quand elle le peut. Une classe qui exige Docker figure dans `src/test/tests-docker.txt` (`ListeTestsDockerTest`).
- Isolation : `TestDb.reset()` vide toutes les tables non listées comme conservées (`NettoyageBaseTest`).
- La RLS se prouve sous le rôle `argos_app`, jamais sous le propriétaire des tables.
- Chaque règle d'architecture qui détecte une construction est prouvée contre une classe d'exemple (`architecture/exemples/`).
- Chaque module garde ses propres tests : 85 % des lignes et 70 % des branches, globalement et par module. Un seuil ne baisse pas sans décision du porteur.
- Ne jamais désactiver, supprimer ni affaiblir un test pour faire passer un build : corriger la cause, ou demander une décision.
- Aucune donnée réelle ni secret dans les fixtures ; les réponses enregistrées indiquent leur provenance (`src/test/resources/fixtures/NOTICE`).
