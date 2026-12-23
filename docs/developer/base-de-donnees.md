# Base de données

PostgreSQL porte le stockage, la recherche et une partie de la sécurité. Décisions : [DATA-0054](../architecture/adr/DATA-0054-postgresql-stockage-recherche-et-migrations.md), [SEC-0055](../architecture/adr/SEC-0055-isolation-des-donnees-roles-rbac-et-rls.md), [DATA-0056](../architecture/adr/DATA-0056-conservation-et-purge-des-donnees-journalisees.md). Schéma : [modèle physique](../architecture/diagrams/d-13-modele-physique.md).

## Écrire une migration

1. Demandez le numéro. Le script lit toutes les branches et copies de travail :

   ```bash
   node .claude/scripts/numeros-libres.mjs
   ```

2. Créez `argos-server/src/main/resources/db/migration/V<n>__<sujet>.sql`. L'en-tête nomme l'exigence et dit comment revenir en arrière.
3. Pensez à une base déjà remplie : une colonne `NOT NULL` a un défaut ou une reprise, et aucun verrou ne dure.
4. Lancez la chaîne complète : `mvn -B -f argos-server/pom.xml clean verify`.

Une migration fusionnée ne change plus, même pour une faute de frappe. La correction est une nouvelle migration.

## Créer une table

Dans la **même migration** :

- clé étrangère vers `espace (id)` et `ENABLE ROW LEVEL SECURITY` si la table appartient à un espace ;
- droits accordés un par un à `argos_app`, et politiques d'accès ;
- politique `<table>_technique`, pour les traitements sans utilisateur ;
- index des clés étrangères, des filtres et de la purge.

Dans la **même pull request** :

| À déclarer | Où |
|---|---|
| module propriétaire | `ProprieteTablesTest`, arc42 [§5.3.1](../architecture/arc42/05-vue-blocs.md#531-propriété-des-tables) |
| purge, ou raison de ne pas purger | `ConservationCompleteTest`, une `RegleConservation` |
| migration et retour arrière | arc42 [§8.7](../architecture/arc42/08-concepts-transverses.md#87-persistance) |
| table au modèle physique, dans le diagramme de son sous-domaine | `docs/architecture/diagrams/d-13-modele-physique.md` |

Ces déclarations sont presque toutes contrôlées : une table oubliée fait échouer le build.

## Comprendre qui se connecte

| Rôle | Emploi |
|---|---|
| propriétaire | applique les migrations |
| compte de connexion | n'a aucun droit sur le schéma |
| `argos_app` | rôle d'une transaction d'utilisateur, soumis aux politiques |
| `argos_technique` | droits des traitements de plateforme, seulement sans utilisateur courant |

Une requête qui rend zéro ligne sans erreur est souvent une requête sans contexte d'utilisateur, ou une politique qui manque.

## Mesurer une requête

Mesurez sous `argos_app`, pas sous le propriétaire : les politiques changent le plan. Employez un volume réaliste, et lisez `EXPLAIN (ANALYZE, BUFFERS)`. Les mesures de référence sont dans `docs/architecture/quality/`.

N'essayez jamais une migration non fusionnée sur une installation réelle.
