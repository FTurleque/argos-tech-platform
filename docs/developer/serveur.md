# Serveur

Conventions du code : arc42 [§8.16](../architecture/arc42/08-concepts-transverses.md#816-conventions-de-code). Cette page donne les recettes courantes.

## Ajouter une route REST

1. Écrivez la ressource dans `io.argos.api` : elle valide l'entrée, contrôle le rôle et délègue au module propriétaire.
2. Avant toute écriture, appelez `Access.contributor` ou `Access.administrator`. Une personne étrangère à l'espace reçoit 404, un rôle insuffisant 403.
3. Bornez chaque entrée. Une valeur invalide donne 400 `DONNEE_INVALIDE`.
4. Paginez une liste qui croît : `ParametresPagination` en entrée, `Page` en sortie, tri terminé par l'identifiant ([ARCH-0059](../architecture/adr/ARCH-0059-surfaces-exposees-api-paginee-et-mcp-lecture-seule.md)).
5. Déclarez l'opération dans `argos-server/src/test/resources/securite/` : `matrice-roles.tsv` et, si elle vise un objet, `matrice-isolation.tsv`.
6. Régénérez le contrat, puis relisez son diff :

   ```bash
   mvn -f argos-server/pom.xml clean test -Dtest=ContratClientIhmTest -Dargos.contrat.regenerer=true
   ```

Un champ retiré ou renommé casse les clients desktop installés : voir [Surfaces publiques](surfaces-publiques.md).

## Ajouter un outil MCP

Un outil lit, et n'écrit jamais. Il passe par les services du portail, avec les droits de l'appelant.

1. Déclarez-le avec `readOnlyHint` et des paramètres décrits et bornés.
2. Enveloppez tout texte venu de l'extérieur dans `TexteExterne`.
3. Ajoutez sa ligne à `matrice-outils-mcp.tsv`, et couvrez succès, refus, autre espace et contenu hostile.

## Ajouter une tâche planifiée

1. Donnez à `@Scheduled` une identité écrite en toutes lettres et une cadence réglable, qui accepte `off`.
2. Observez-la par `@TacheObservee` : elle obtient sa métrique et son contrôle de santé.
3. Travaillez par lots courts, et ne gardez aucune transaction ouverte pendant un appel réseau.
4. Isolez chaque unité : l'échec d'un élément se journalise et ne bloque pas les suivants ([frontières d'erreur](../architecture/arc42/08-concepts-transverses.md#frontières-derreur)).
5. Ajoutez sa ligne au tableau des [tâches planifiées](../architecture/arc42/08-concepts-transverses.md#tâches-planifiées) : la documentation est comparée au code.

## Brancher une source externe

Classes du socle : [D-27](../architecture/arc42/05-vue-blocs.md#d-27--collecter-une-source).

1. Vérifiez d'abord ses conditions d'usage et sa licence. Un nouveau fournisseur est une décision du porteur.
2. Créez le paquet `io.argos.ingestion.<source>` sur le socle commun : `AppelBorne`, `EtatSource`, `SanteSource`, `AdresseSource`, `DebitSortant`. Une source ne dépend d'aucune autre.
3. Construisez le client par `ClientsHttp` et lisez la réponse par `LectureBornee`.
4. Convertissez la réponse en modèle du domaine. Aucune règle métier ne lit le format de la source.
5. Testez avec `ServeurHttpSimule` : succès, refus, panne, lenteur, réponse trop grande, contenu malformé. Aucun test n'appelle l'extérieur.
6. Ajoutez le flux au tableau et à la vue D-12.3 des [frontières de confiance](../architecture/diagrams/d-12-frontieres-confiance.md).

Une adresse saisie par un utilisateur passe en plus par la garde contre les accès au réseau interne ([BE-0028](../architecture/adr/BE-0028-collecteur-veille-web-integre.md)).

## Ajouter une dépendance entre modules

Déclarez-la aux trois endroits, dans la même pull request : `ALLOWED` de `ModuleBoundariesTest`, le `package-info.java` du module et le tableau d'arc42 [§5.6](../architecture/arc42/05-vue-blocs.md#56-c4-code). Expliquez dans la pull request pourquoi un événement ou un port ne suffit pas.

## Ajouter une variable de configuration

Donnez-lui le même défaut dans `application.properties`, `compose.yaml` et `.env.example`, et décrivez-la dans le [guide de déploiement](../user/deploiement/synology-et-pc.md#réglages-env). `node scripts/verifier-configuration.mjs` refuse tout écart. Un secret n'a jamais de valeur dans un fichier suivi.
