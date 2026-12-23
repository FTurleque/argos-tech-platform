---
paths:
  - "argos-server/src/main/**/*.java"
  - "argos-server/pom.xml"
  - "argos-server/pmd-regles.xml"
---

# Serveur Java (argos-server)

S'applique au code de production du serveur Quarkus (Java 17). Références : [arc42 §5](../../docs/architecture/arc42/05-vue-blocs.md), [§8](../../docs/architecture/arc42/08-concepts-transverses.md) (§8.5 résilience, §8.6 observabilité, §8.7 persistance, §8.9 événements, §8.10 pagination, §8.16 conventions) ; ADR-0034, 0035, 0038, 0039, 0040, 0041 (acceptés). Les tests cités imposent ces invariants : corriger le code, jamais le test. Procédures : skills `nouvelle-fonctionnalite`, `point-api`, `source-externe`, `refactorer` ; relecture : agent `relecteur-serveur`.

## Modules

- Un paquet `io.argos.<module>` par module, chacun avec son `package-info.java`. Modules métier : `aigateway`, `alerting`, `api`, `audit`, `catalog`, `impact`, `ingestion`, `inventory`, `mcp`, `projectintel`, `regintel`, `releaseradar`, `scm`, `signal`, `vulnintel`, `workspace`. Transverses, accessibles à tous : `commun`, `conservation`, `execution`, `horloge`, `observabilite`.
- Toute classe appartient à un module déclaré. Une dépendance entre modules non prévue s'ajoute, dans la même pull request, à `ALLOWED` de `ModuleBoundariesTest`, au `package-info.java` du module (concordance testée) et au tableau d'arc42 §5.6 (non testé : à faire à la main).
- `commun` ne dépend d'aucun module, ne porte aucune règle métier et ne cite aucune table.
- Seul `aigateway` connaît le fournisseur de modèle (`aigateway.ollama`, `FournisseurModele*`, `QuotasIa`) : tout appel d'IA passe par la passerelle (`ModuleBoundariesTest`).
- Les sous-paquets `workspace.preference`, `workspace.subscription` et `workspace.suivi` restent isolés du reste de `workspace` et de la sécurité (`PreferencesIsolationTest`, `SubscriptionIsolationTest`, `SuiviIsolationTest`) : une préférence, un abonnement ou un suivi n'accorde jamais un droit.

## Données

- Chaque table a un module propriétaire, seul à l'écrire (`ProprieteTablesTest`, arc42 §5.3.1) ; toute table nouvelle y reçoit son propriétaire. Une lecture étrangère passe par un service du propriétaire ou une vue qu'il publie (`VUES_PUBLIEES`). Le test lit le SQL littéral : un SQL construit dynamiquement lui échappe, la règle s'applique quand même.
- JDBC par `commun.Jdbc` (`lister`, `unique`, `modifier`, `modifierParLot`) et `Conversions` ; aucun `prepareStatement` ni `prepareCall` hors de `commun` (`AccesJdbcCommunTest`).
- Le contexte RLS se pose par `commun.ContexteBase` ; aucun `SET LOCAL ROLE` ni `set_config('argos.…')` hors de `commun` (`NoyauCommunSourceTest`).
- Les contrôleurs REST (`api`) et les outils MCP (`mcp`) ne touchent pas à la base et ne portent aucune règle métier : ils appellent les services des modules.
- Un refus attendu de la base (unicité, clé étrangère, droit) se reconnaît par `ErreurBase.violationUnicite`, `violationCleEtrangere` ou `droitRefuse`, puis se traduit en erreur du domaine.
- Une table de journal, d'échec ou d'historique déclare sa purge par un bean `conservation.RegleConservation` ; toute table est classée dans `ConservationCompleteTest`. Purge par lots, lue par index (`PlansDesPurgesTest`, `IndexClesEtrangeresPurgeesTest`).
- Schéma : règle `migrations-sql` et skill `migration-flyway`.

## Autorisation et cloisonnement

- Contrôle du rôle avant toute écriture : `Access.administrator(espace)`, `Access.contributor(espace)` ; lecture : `Access.member`, `Access.memberOfProject`.
- Réponses de refus : non authentifié 401 ; non-membre ou ressource d'un autre espace 404 (l'existence n'est pas révélée) ; rôle insuffisant 403. Les refus `NON_MEMBRE` et `ROLE_INSUFFISANT` sont journalisés dans `refus_acces` par `audit.JournalRefus`.
- Toute opération nouvelle de l'API a sa ligne dans `src/test/resources/securite/matrice-roles.tsv` (`MatriceRolesTest`) ; une opération sur objet (paramètre de chemin ou identifiant uuid) aussi dans `matrice-isolation.tsv` (`IsolationObjetsTest`) ; un outil MCP ou un argument `*_id` dans `matrice-outils-mcp.tsv` (`IsolationOutilsMcpTest`).
- Seules les ressources statiques de l'IHM sont publiques (`CheminsPublicsTest`).
- Contrat : `argos-ui/src/api/openapi.json` reste égal à `/q/openapi` (`ContratClientIhmTest`) ; toute route ajoutée ou modifiée le régénère (règle `ihm-vue`). Le MCP reste en lecture seule (`ContratOutilsMcpTest`).

## Transactions, événements, appels sortants

- Un seul modèle transactionnel : JTA (`@Transactional`, `QuarkusTransaction`). Aucun `setAutoCommit`, `commit` ni `rollback` sur une `Connection` (`TransactionsJtaTest`).
- Aucun appel réseau transaction ouverte. `AppelsReseauHorsTransactionTest` ne vise que les sources d'enrichissement et d'avis ; la règle vaut pour tout appel sortant (forge, IA, sources).
- Événements CDI (arc42 §8.9) : `@Observes` synchrone entre modules seulement dans la liste fermée `SYNCHRONES_ADMIS` (`ObservateursEvenementsTest`) ; `AFTER_SUCCESS` pour un travail en base seulement ; travail long, réseau ou IA en `@ObservesAsync` publié par `execution.PublicationAsynchrone`. Un travail qui doit survivre au redémarrage passe par une table d'attente et une tâche planifiée.
- Clients HTTP construits par `commun.http.ClientsHttp` (`ClientsHttpCommunsTest`), corps lus par `commun.http.LectureBornee` sous le délai de la source (`LectureSousEcheanceTest`), délais explicites, reprises bornées.
- Toute adresse fournie par un utilisateur passe par le contrôle SSRF (`ingestion.web.GardeAdresses`) et la connexion se fait à l'adresse contrôlée (`DestinationControlee`, `TransportEpingle`).
- Aucune donnée `CONFIDENTIAL` ou `RESTRICTED` n'est remise à la passerelle IA (`aigateway.ClasseDonnee`) ; l'IA ne décide jamais d'un impact ni d'un indicateur.

## Erreurs (arc42 §8.5)

- Captures précises : les types que le code appelé lève réellement. Jamais `catch (Exception | Throwable | Error)` ; une erreur imprévue n'est jamais absorbée.
- Panne d'accès aux données : `commun.ErreurBase`, ou `QuarkusTransactionException` là où la frontière ouvre ou valide la transaction.
- `IllegalStateException` ne se capture pas hors de la liste fermée de `CapturesEtatIllegalTest`.
- `RuntimeException` ne se capture qu'à une frontière d'erreur : boucle d'unités indépendantes (journaliser, retenir, relancer en fin de passe) ou traitement sans appelant (journaliser avec la cause, compter). Utiliser `observabilite.ErreursImprevues` (`isolerHorsTransaction`, `isolerHorsTransactionAvecRepli`, `isolerAvecRepli`, `isolerAvantReprise`). Chaque frontière a un test d'erreur imprévue et une ligne dans l'inventaire d'arc42 §8.5.
- `InterruptedException` rétablit l'indicateur (`Thread.currentThread().interrupt()`) ; `Error` ne se capture pas.
- Une donnée externe illisible donne un résultat typé, jamais une exception non typée. Une valeur inconnue lue en base lève une erreur explicite.
- Variable de capture inutilisée : `ignoree`, ou un nom qui dit la cause.

## Journaux et métriques (arc42 §8.6)

- `LOG.errorf(erreur, "…")` : l'exception en premier argument ; pile écrite une seule fois. Jamais `printStackTrace` ni `System.out`.
- Ni jeton, ni mot de passe, ni adresse e-mail dans un journal (`observabilite.FiltreJetons`).
- Métriques préfixées `argos_`, étiquettes bornées : jamais un compte, un espace, un projet, un avis ni une adresse.

## Heure, exécuteurs, tâches planifiées

- Heure murale : `Clock` injecté, lu par `horloge.instant()` ou `LectureHeure.jour(horloge)` ; seul `io.argos.horloge` appelle `now(...)` (`HorlogeInjecteeTest`, hook). Une méthode statique ou un record reçoit l'instant en paramètre ; une comparaison de date en SQL reçoit l'instant Java en paramètre. Une durée se mesure avec `System.nanoTime()`.
- Exécuteur : `ExecuteurBorne`, porté par un bean `@ApplicationScoped` qui l'arrête en `@PreDestroy` ; aucun exécuteur statique ; file pleine = « indisponible ».
- Méthode `@Scheduled` : `@TacheObservee` (`TachesObserveesTest`), `concurrentExecution = SKIP`, cadence en configuration acceptant `off`, ligne dans le tableau d'arc42 §8.5 (contrôlé par `verifier-docs`). Une échéance manquée n'est pas rattrapée.

## Style (arc42 §8.16)

- Par méthode : au plus 60 instructions et complexité cyclomatique inférieure à 15 (PMD, `pmd-regles.xml`, phase `verify`). Fichier au-delà de 300 lignes : à découper (signalé par `scripts/signaler-fichiers-longs.mjs`). Fichier de test Java : moins de 800 lignes (`wc -l`) ; aucun contrôle ne le mesure, le script ne lit que le Java de production.
- Aucun identifiant d'une ou deux lettres hors `id` et paramètres de type ; « workspace » seulement dans le nom du module, le SQL et `@JsonProperty`, sinon « espace » (`scripts/verifier-nommage.mjs`).
- Valeur fermée : énumération, `switch` exhaustif sans `default` ; jamais une chaîne entre modules. Clé composite : `record`.
- Montants en `BigDecimal` ; nombres en constantes nommées ; lignes de 140 caractères au plus (convention du porteur, sans outil).
- Toute liste dont la taille croît avec les données est paginée (ARCH-0059) : `commun.Pagination`, `commun.Page<T>` (`items`, `page`, `size`, `total`), lecture REST par `api.ParametresPagination`, `size` 50 par défaut dans [1, 200], tri terminé par l'identifiant.
- Toute méthode publique de production est atteinte en production (`MethodesAtteintesEnProductionTest`) : pas de code mort gardé pour un test.
- Configuration nouvelle `ARGOS_*` : règle `deploiement-configuration`.

## Vérifier

- `mvn -B -f argos-server/pom.xml clean verify` (Docker ; toujours `clean`) : tests, PMD, JaCoCo.
- Sans Docker : `mvn -B -f argos-server/pom.xml -P sans-docker clean test`.
- Un test : `mvn -f argos-server/pom.xml clean test -Dtest=NomDuTest`.
- `node scripts/verifier-nommage.mjs`.
