---
paths:
  - "argos-server/src/main/**/*.java"
  - "argos-server/pom.xml"
---

# Serveur Java (argos-server)

Source de référence : [arc42 §5](../../docs/architecture/arc42/05-vue-blocs.md) et [§8](../../docs/architecture/arc42/08-concepts-transverses.md). Les tests cités imposent ces invariants ; ne jamais assouplir un test pour faire passer du code. ADR-0039 est `Proposé` : le code le suit, son acceptation reste au porteur.

## Modules et données

- Un paquet `io.argos.<module>` par module. Une nouvelle dépendance entre modules s'ajoute à la table `ALLOWED` de `ModuleBoundariesTest` et à arc42 §5.6, dans la même pull request, avec le `package-info.java` du module (concordance vérifiée par le même test).
- `commun` ne dépend d'aucun module, ne porte aucune règle métier et ne cite aucune table.
- Chaque table a un module propriétaire, seul à l'écrire (`ProprieteTablesTest`, arc42 §5.3.1). Une lecture étrangère passe par un service du propriétaire ou par une vue qu'il publie.
- Les contrôleurs REST ne parlent pas à la base et ne contiennent pas de règle métier.

## Autorisation et cloisonnement

- Contrôle du rôle avant toute écriture demandée (`Access.administrator`, `Access.contributor`).
- Réponses de refus : non authentifié 401 ; non-membre ou ressource d'un autre espace 404 (l'existence n'est pas révélée) ; rôle insuffisant 403. Chaque refus d'accès est journalisé dans `refus_acces`.
- Le contexte RLS se pose uniquement par `ContexteBase` (`NoyauCommunSourceTest`).
- Une préférence ou un abonnement n'accorde jamais un droit.
- Toute opération nouvelle de l'API figure dans `src/test/resources/securite/matrice-roles.tsv` (`MatriceRolesTest`) ; une opération sur objet figure aussi dans `matrice-isolation.tsv` (`IsolationObjetsTest`), un outil MCP dans `matrice-outils-mcp.tsv` (`IsolationOutilsMcpTest`).

## Transactions, événements, appels sortants

- Un seul modèle transactionnel : JTA. Aucun `setAutoCommit`, `commit` ni `rollback` (`TransactionsJtaTest`).
- Aucun appel réseau transaction ouverte (`AppelsReseauHorsTransactionTest`).
- Événements CDI : `@Observes` (liste fermée), `AFTER_SUCCESS` (base seulement), `@ObservesAsync` par `PublicationAsynchrone` (long, réseau, IA). Voir arc42 §8.9.
- Clients HTTP construits par `commun.http.ClientsHttp`, corps lus par `LectureBornee` (`ClientsHttpCommunsTest`).
- Toute adresse proposée par un utilisateur passe par le contrôle SSRF du collecteur web et par la connexion à l'adresse contrôlée.
- Seule la passerelle IA appelle le modèle ; aucune donnée `CONFIDENTIAL` ou `RESTRICTED` ne lui est remise ; l'IA ne décide jamais d'un impact ni d'un indicateur.

## Erreurs

- Captures précises : les types que le code appelé lève réellement. Une erreur imprévue n'est jamais absorbée.
- La panne d'accès aux données est `commun.ErreurBase`, ou `QuarkusTransactionException` là où la frontière ouvre ou valide la transaction. `IllegalStateException` est une erreur imprévue : sa capture est refusée hors d'une liste fermée et motivée (`CapturesEtatIllegalTest`).
- `RuntimeException` n'est capturée qu'à une frontière d'erreur (arc42 §8.5) : boucle d'unités indépendantes (journaliser, retenir, relancer en fin de passe) ou traitement sans appelant (journaliser avec la cause, compter). Chaque frontière a un test d'erreur imprévue.
- `LOG.errorf(erreur, "…")` : l'exception en premier argument. Ni jeton, ni mot de passe, ni adresse e-mail dans les journaux.
- `InterruptedException` rétablit l'indicateur d'interruption ; `Error` n'est pas capturée.
- Une donnée externe illisible donne un résultat typé, jamais une erreur d'exécution non typée.

## Heure, exécuteurs, tâches planifiées

- L'heure murale vient du `Clock` injecté (`HorlogeInjecteeTest`) ; une durée se mesure avec `System.nanoTime()`.
- Chaque exécuteur appartient à un bean `@ApplicationScoped` qui l'arrête (`@PreDestroy`) ; aucun exécuteur statique.
- Méthode `@Scheduled` : `@TacheObservee`, sans chevauchement (`SKIP`), cadence en configuration avec `off`, ligne dans le tableau d'arc42 §8.5.

## Style

- Au plus 60 instructions et complexité cyclomatique inférieure à 15 par méthode (PMD en phase `verify`) ; fichier au-delà de 300 lignes signalé.
- Aucun identifiant d'une ou deux lettres hors `id` et paramètres de type générique ; l'espace de travail se dit « espace ».
- Valeur fermée = énumération ; `switch` sans `default` sur elle ; clé composite = `record`.
- Montants en `BigDecimal` ; nombres en constantes nommées ; lignes de 140 caractères au plus.
- Toute liste dont la taille croît avec les données est paginée (`commun.Pagination`, `commun.Page<T>`, ADR-0040).
- Une table de journal, d'échec ou d'historique déclare sa purge (`conservation.RegleConservation`, `ConservationCompleteTest`).
- Une méthode de production est atteinte en production (`MethodesAtteintesEnProductionTest`).
