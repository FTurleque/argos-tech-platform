---
id: ARCH-0053
title: "Serveur : monolithe modulaire, noyau commun, traitements de fond et planification"
domain: architecture
rules: false
---

# Serveur : monolithe modulaire, noyau commun, traitements de fond et planification

- **Statut** : Accepté
- **Date** : 2026-12-19
- **Décideurs** : porteur du projet (consolidation validée le 2026-12-19, sens des décisions inchangé) ; décisions d'origine : ADR-0001 (acceptation du 2026-11-24, proposition du 2026-09-24), ADR-0031 (acceptation du 2026-11-18, proposition du 2026-11-17), ADR-0037 (choix du modèle transactionnel et de l'outil JDBC le 2026-11-24, acceptation du 2026-11-25), ADR-0039 (périmètre des observateurs asynchrones, alertes comprises, suppression de `AlerteEmise` et réponse 409 pour une synchronisation en cours le 2026-11-26 ; file persistante de corrélation et clé d'API NVD facultative le 2026-11-29 ; acceptation du 2026-12-01)
- **Remplace** : [ADR-0001](archive/0001-monolithe-modulaire.md), [ADR-0031](archive/0031-planification-quarkus-scheduler.md), [ADR-0037](archive/0037-noyau-commun-du-serveur.md), [ADR-0039](archive/0039-traitements-de-fond-evenements-et-appels-sortants.md)
- **Remplacé par** : —
- **Précise** : [SEC-0055](SEC-0055-isolation-des-donnees-roles-rbac-et-rls.md) (contexte RLS porté par le noyau commun)

## Context

ARGOS couvre ingestion, veille, Project Intelligence, corrélation, recherche, IA et alertes. Les distribuer en microservices augmenterait le coût de développement, de test, de déploiement et d'observabilité sans preuve de besoin. La cible est une instance unique du conteneur `argos` sur le Synology ([GEN-0026](GEN-0026-hebergement-synology.md)) ; le serveur ne dépend pas de n8n ([ADR-0007](archive/0007-n8n-peripherique.md), rejeté).

- **Noyau technique.** Tous les modules emploient le contexte RLS, les erreurs du domaine partagées (`DonneeInvalide`, `RegleViolee`, `Introuvable`, `AccesRefuse`, `MotifRefus`), l'appelant (`Caller`) et le limiteur de débit. Le protocole RLS (`SET LOCAL ROLE argos_app` puis les paramètres `argos.*`) a un seul point d'écriture s'il est unique ; une copie partielle ne réinitialise ni le sujet ni le courriel courants. Le squelette JDBC se recopie fichier par fichier sans utilitaire commun. JTA est le modèle déjà employé par la grande majorité du code ; une transaction manuelle (`setAutoCommit`, `commit`) échoue quand un appelant ouvre une transaction JTA autour d'elle.
- **Planification.** Le serveur emploie `quarkus-scheduler` (Apache-2.0). Les tâches `cron` s'exécutent au fuseau `argos.alerting.fuseau` (Europe/Paris par défaut). La reprise et l'exclusion mutuelle reposent sur PostgreSQL, pas sur le planificateur : réservation `FOR UPDATE SKIP LOCKED` des alertes à envoyer, verrous consultatifs (`pg_try_advisory_lock` pour la collecte d'une source web, `pg_advisory_xact_lock` pour la corrélation), index unique `sync_run_one_running` et battement de cœur `heartbeat_at` pour la collecte des avis, échéances persistées. La liste des tâches est tenue en arc42 [§8.5](../arc42/08-concepts-transverses.md#tâches-planifiées). La synchronisation des sources d'avis (`signal-synchronisation-sources`) et l'import des inventaires (`inventory-import-quotidien`) sont planifiés et restent déclenchables à la demande.
- **Traitements de fond.** Une synchronisation lancée par l'exploitant, l'enrichissement d'un signal (NVD, EPSS, KEV, CERT-FR), l'annonce d'un changement de standard et l'évaluation des alertes s'exécutent dans le fil de leur déclencheur (audit du 2026-11-21, AUD-PER-01, AUD-PER-02, AUD-ARC-09). Un appel à une source dans une transaction ouverte occupe une connexion : le délai de source (PT30S) approche le délai de transaction par défaut. Trois manières d'observer un événement CDI existent sans règle écrite : `@Observes` synchrone, `@Observes(during = AFTER_SUCCESS)`, `@ObservesAsync` ; hors transaction JTA, un observateur `AFTER_SUCCESS` est appelé immédiatement sur le fil de l'émetteur. La corrélation d'un signal n'a pas à précéder l'avis suivant d'une synchronisation et doit survivre à un redémarrage (AUD-PER-02). NVD borne son débit : 5 requêtes par fenêtre glissante de 30 s sans clé d'API, 50 avec une clé (fiche [`collecte-avis-securite`](../../specifications/collecte-avis-securite.md#limite-publique-de-nvd)). Les exécuteurs bornés possédés par un bean (`io.argos.execution.ExecuteurBorne`) existent ; aucun broker n'est retenu (arc42 §8.9).

### Critères de décision

1. Simplicité d'exploitation : aucun service ni composant de plus sur le NAS (8 Go partagés).
2. Frontières métier explicites et vérifiables, sans règle d'exception au cas par cas.
3. Un seul point d'application du contexte RLS, de la frontière transactionnelle et du squelette JDBC.
4. Composants gratuits sous licence permissive, aucune dépendance livrée en plus ([GEN-0062](GEN-0062-produit-ouvert-licence-et-titularite.md)).
5. Aucune requête HTTP n'attend un traitement long, un appel réseau, l'IA ou un envoi ; aucun appel réseau dans une transaction.
6. Aucun traitement perdu ni dupliqué après un arrêt brutal (QS-07, COL-05) ; aucune erreur imprévue absorbée.
7. Traitements testables sans attendre l'horloge réelle ; cadences réglables sans recompiler.

### Alternatives

- **Microservices dès le départ** — scalabilité indépendante, mais complexité distribuée immédiate (contrats réseau, observabilité, sécurité, cohérence). Étudiée à l'époque (ADR-0001).
- **Monolithe non modulaire** — dette structurelle rapide, extraction difficile. Étudiée à l'époque (ADR-0001).
- **Noyau laissé dans `workspace` et `api.security`, avec exceptions** — maintient cinq exceptions dans le test des frontières et les copies du protocole RLS. Étudiée à l'époque (ADR-0037).
- **Module Maven séparé pour le noyau** — coût de build et de version sans besoin démontré. Étudiée à l'époque (ADR-0037).
- **Jdbi** — dépendance livrée en plus, deuxième style d'accès pendant la migration, intégration du contexte RLS et de JTA à valider. Écartée (ADR-0037).
- **Transaction JDBC manuelle gérée par le noyau** — laisserait deux modèles transactionnels. Écartée (ADR-0037).
- **`quarkus-quartz` avec stockage JDBC en grappe** — rattrape les exécutions manquées, mais tables à migrer et à sauvegarder, configuration plus lourde, aucune grappe prévue. Étudiée à l'époque (ADR-0031).
- **Ordonnanceur externe (cron de DSM, n8n)** — points d'entrée à protéger, dépendance à l'hôte ou à n8n, tâches arrêtées à l'insu du serveur. Étudiée à l'époque (ADR-0031).
- **Broker de messages** — service de plus à exploiter sur le NAS, exclu par arc42 §8.9 sans besoin mesuré. Étudiée à l'époque (ADR-0039).
- **`ManagedExecutor` et pool par défaut de `fireAsync`** — extension supplémentaire, pool partagé non borné par usage, corrélation des journaux non propagée. Étudiée à l'époque (ADR-0039).

## Decision

**Monolithe modulaire, noyau commun, planification dans le serveur, exécuteurs possédés par des beans.**

1. **Monolithe modulaire.** Le backend est un déploiement unique, structuré en modules métier explicites avec ports et adapters. L'extraction d'un module en service séparé reste possible si une métrique le justifie, après mesure de charge et de volumétrie.
2. **Noyau commun.** Les paquets `io.argos.commun` et `io.argos.commun.securite` portent :
   - le contexte RLS : un seul point qui pose `SET LOCAL ROLE argos_app` et les quatre paramètres (compte, sujet, courriel, espace) ; un paramètre absent vaut la chaîne vide ;
   - le modèle transactionnel : tout en JTA (`QuarkusTransaction` ou `@Transactional`) ; le noyau offre la frontière qui ouvre la transaction et applique le contexte RLS ; aucune classe du serveur n'appelle `Connection.setAutoCommit`, `commit` ni `rollback` ;
   - l'utilitaire JDBC interne, sans dépendance nouvelle : `lister`, `unique`, `modifier` prennent le SQL, une liaison de paramètres et une lecture de ligne ; convertisseurs communs (dates, troncature) ; une seule traduction de `SQLException` ; le SQL reste explicite, sans ORM ; la liaison de paramètres par nom n'est pas fournie ;
   - les erreurs du domaine partagées ;
   - dans `io.argos.commun.securite` : l'appelant (`Caller`) et le limiteur de débit ; la résolution OIDC reste dans `api.security`.

   Le noyau est autorisé à tous les modules et ne dépend d'aucun module métier. N'y entrent pas : une règle métier, l'accès à une table d'un module, un nom de table. Un module propriétaire de ses tables en publie les lectures étrangères par un service de lecture ou une vue SQL nommée.
3. **Planification.** Les traitements périodiques s'exécutent dans le serveur par `quarkus-scheduler`. Chaque tâche :
   - porte une identité stable et une cadence ou un `cron` lu dans la configuration ;
   - déclare `concurrentExecution = SKIP` ;
   - délègue à une méthode testable qui reçoit l'instant courant ; le planificateur est désactivé en test (`%test.quarkus.scheduler.enabled=false`) ;
   - persiste son échéance et son état dans PostgreSQL et s'exclut des exécutions concurrentes par un verrou ou une réservation en base dès qu'une action à la demande ou une seconde instance peut la concurrencer.

   `collecte-veille-web` (`CollecteWeb.collecterSourcesEchues(Instant)`) et `vulnintel-rattrapage` (`Enricher.retryMissing(Instant, int)`) délèguent à une méthode qui reçoit l'instant lu par la tâche. Dans `CollecteWeb`, cet instant fixe la borne de durée d'un passage, que la boucle contrôle contre le `Clock` injecté du serveur, remplaçable en test ; `StockActualites` lit les échéances des sources sur ce même `Clock`. `argos-activite-purge` transmet le jour courant et non l'instant (décision D3 du porteur, 2026-12-05). Le passage à plusieurs instances, ou le besoin de rattraper une exécution manquée, rouvre la décision (`quarkus-quartz`).
4. **Traitement long déclenché par une requête.** La requête démarre le traitement et en rend l'identifiant (`202 Accepted`) ; un exécuteur borné possédé par un bean le poursuit (`ExecuteurBorne.lancer`). Une erreur imprévue qui sort d'une tâche de fond est journalisée au niveau erreur avec sa cause et comptée (`argos_traitements_fond_echecs_total`). La synchronisation planifiée et le lancement manuel exécutent le même traitement ; un lancement pendant une synchronisation en cours reçoit 409.
5. **Appels réseau hors transaction.** Aucune méthode qui appelle une source externe d'avis ou d'enrichissement, ni aucun de ses appelants, n'est transactionnelle ni n'ouvre de transaction ; chaque écriture qui suit est une transaction courte. Le travail en attente qui doit survivre au redémarrage est tenu dans une file persistante traitée par une tâche planifiée : enrichissement des signaux à CVE, et corrélation des signaux enregistrés ou modifiés, toutes les 30 secondes.
6. **Événements entre modules**, trois styles :
   - `@Observes` synchrone : travail court, local, sans appel réseau, dont l'émetteur ou sa réponse a besoin avant de continuer, ou invalidation en mémoire ; chaque observateur synchrone d'un événement d'un autre module figure dans une liste fermée vérifiée par un test ;
   - `@Observes(during = AFTER_SUCCESS)` : travail court en base qui suit une modification validée ;
   - `@ObservesAsync`, publié par `PublicationAsynchrone` sur un exécuteur dédié (file pleine : exécution sur le fil émetteur) : travail long, réseau, IA, envoi, ou tout travail qu'une requête ne doit pas attendre. Une erreur imprévue d'un observateur asynchrone est journalisée avec sa cause et comptée (`argos_evenements_asynchrones_echecs_total`).
7. **Appels sortants.** `io.argos.commun.http` construit tous les clients `java.net.http` (redirections refusées, `User-Agent` fixe, délai de connexion fourni par l'appelant) et lit chaque corps sous une taille maximale (`LectureBornee`) ; chaque client garde sa classification d'erreurs. Le transport épinglé de la veille web garde son propre transport et son plafond.
8. **Débit d'une source qui le borne.** Chaque requête se réserve avant d'être émise (NVD : au plus 5 par fenêtre glissante de 30 secondes sans clé d'API, 50 avec la clé facultative, secret de déploiement). Une requête au-delà est différée à la fin de la fenêtre, sans sommeil, sans tentative comptée ni source déclarée indisponible.

Périmètre : `argos-server`. Hors périmètre : le contenu métier des tâches, la liste des tâches planifiées (arc42 §8.5), le cloisonnement RLS lui-même ([SEC-0055](SEC-0055-isolation-des-donnees-roles-rbac-et-rls.md)).

## Do's and Don'ts

### Do
- Déclarer tout module et toute dépendance entre modules dans la table de `ModuleBoundariesTest` avant de les écrire.
- Poser le contexte RLS par le noyau commun et ouvrir les transactions en JTA.
- Écrire le SQL explicitement et le passer à `Jdbc` (`lister`, `unique`, `modifier`).
- Publier les lectures étrangères d'un module par un service de lecture ou une vue SQL nommée.
- Donner à chaque tâche planifiée une identité stable, une cadence ou un `cron` configurable, `concurrentExecution = SKIP` et une méthode qui reçoit l'instant ; persister son échéance en base, avec un verrou ou une réservation si une action à la demande peut la concurrencer.
- Répondre `202 Accepted` avec l'identifiant d'un traitement long et le poursuivre sur un exécuteur borné.
- Déclarer chaque observateur synchrone d'un événement d'un autre module dans la liste fermée.
- Construire les clients HTTP sortants par la fabrique de `io.argos.commun.http` et lire les corps par `LectureBornee`.
- Réserver chaque requête vers une source qui borne son débit avant de l'émettre.

### Don't
- Ne pas faire dépendre le noyau d'un module métier ni y mettre de règle métier, d'accès à une table ou de nom de table.
- Ne pas écrire `SET LOCAL ROLE` ni `set_config('argos.` hors du noyau.
- Ne pas appeler `Connection.setAutoCommit`, `commit` ni `rollback`, ni `prepareStatement` ou `prepareCall` hors de `io.argos.commun`.
- Ne pas ajouter d'ORM ni de bibliothèque JDBC.
- Ne pas faire attendre à une requête HTTP un traitement long, un appel réseau, l'IA ou un envoi.
- Ne pas appeler une source d'avis ou d'enrichissement dans une transaction, ni depuis un appelant transactionnel.
- Ne pas absorber une erreur imprévue d'une tâche de fond ou d'un observateur asynchrone.
- Ne pas construire de client `java.net.http` hors de la fabrique commune (hors transport épinglé de la veille web).
- Ne pas supposer plusieurs instances du serveur : le limiteur NVD est tenu en mémoire.
- Ne pas déclencher une tâche périodique par un ordonnanceur externe ni par n8n.

## Consequences

### Positive
- Déploiement et débogage simples, cohérence transactionnelle locale.
- Un seul code pour le contexte RLS ; un seul modèle transactionnel : un appelant peut ouvrir une transaction autour d'un service sans le casser.
- Le test des frontières n'a aucune règle d'exception au cas par cas.
- Aucun composant de plus à déployer, sauvegarder ou superviser ; comportement identique sur le PC et sur le NAS ; tests déterministes.
- Les requêtes répondent sans attendre les sources, l'IA ni les envois ; un enrichissement refusé est repris ; aucune connexion n'est tenue pendant un appel réseau.
- Un nouvel observateur synchrone inter-modules ou un nouveau client HTTP hors fabrique fait échouer un test.

### Negative
- Scalabilité indépendante non immédiate ; discipline nécessaire contre les dépendances circulaires.
- Code d'utilitaire JDBC à maintenir ; chaque module écrit son SQL.
- Un arrêt pendant l'horaire d'une tâche `cron` la reporte à l'horaire suivant, sauf si la tâche relit ses échéances en retard ; chaque tâche prévoit son verrou en base.
- Les tests d'alertes et d'annonces attendent les observateurs asynchrones (Awaitility) ; une alerte arrive après la réponse de la requête qui l'a déclenchée, et les impacts d'un signal jusqu'à une cadence de corrélation (30 secondes) après son enregistrement, hors arriéré de plus d'un lot.

### Risks
- Le noyau devient un fourre-tout : il reste petit et le test des frontières lui interdit de dépendre d'un module.
- Deux instances exécuteraient chacune les tâches sans verrou en base et dépasseraient le limiteur NVD : le passage à plusieurs instances rouvre la décision.
- Une exécution manquée pendant un arrêt n'est pas rejouée par le planificateur : ce besoin rouvre la décision.
- Les attentes de reprise d'une synchronisation dorment sur un fil de fond dédié, sous l'exclusion du traitement.

### Réversibilité
Une extraction d'un module en service séparé reste possible si une métrique le justifie. Le remplacement du planificateur par `quarkus-quartz` demande des tables Quartz à migrer et à sauvegarder.

## Compliance and Enforcement

### Automated Enforcement
Tests dans `argos-server/src/test/java/io/argos/architecture/`, chacun prouvé contre une classe d'exemple qui viole sa règle :
- `ModuleBoundariesTest` : liste fermée des modules et de leurs dépendances, concordance avec les `package-info.java`, `leNoyauCommunNeDependDAucunModule`, transverses hors `commun` sans JDBC.
- `NoyauCommunSourceTest` : aucun `SET LOCAL ROLE` ni `set_config('argos.` hors de `io.argos.commun`.
- `TransactionsJtaTest` : aucun appel à `Connection.setAutoCommit`, `commit`, `rollback`.
- `AccesJdbcCommunTest` : aucun `prepareStatement` ni `prepareCall` sur une connexion hors du noyau.
- `ProprieteTablesTest` : chaque table ou vue des migrations a un module propriétaire ; un module ne lit que ses tables ou une vue publiée par leur propriétaire.
- `AppelsReseauHorsTransactionTest`, `ObservateursEvenementsTest`, `ClientsHttpCommunsTest` : décisions 5, 6 et 7.
- `HorlogeInjecteeTest` : aucune lecture de l'heure système sans le `Clock` commun.

Autres tests :
- `SynchronisationPlanifieeTest` et `ImportPlanifieCadenceTest` : identité, configuration et `concurrentExecution = SKIP` des tâches `signal-synchronisation-sources` et `inventory-import-quotidien` ; aucun test ne contrôle `concurrentExecution` pour les autres tâches.
- `ResilienceTest#col05S2ArretBrutalDuBackendPuisReprise`, `LancementSynchronisationTest` (202, 409, exclusivité pendant l'attente de reprise), `EnrichmentTest`, `CorrelationDiffereeTest`, `LimiteurNvdTest`, `EnrichissementCleNvdTest`, `RadarStandardsTest` (annonce asynchrone, échec compté).

### Manual Enforcement
- La revue vérifie qu'une nouvelle méthode `@Scheduled` déclare identité, cadence configurable, `concurrentExecution = SKIP`, instant en paramètre et verrou en base quand une seconde exécution est possible.
- La revue vérifie qu'un nouveau mécanisme partagé va dans le noyau sans règle métier ni nom de table, qu'un nouveau traitement long suit le schéma `202` + exécuteur borné, et le style d'observateur d'un nouvel événement entre modules.
- Avant toute extraction d'un module, mesure de charge et de volumétrie.

## References

- Remplace : [ADR-0001](archive/0001-monolithe-modulaire.md), [ADR-0031](archive/0031-planification-quarkus-scheduler.md), [ADR-0037](archive/0037-noyau-commun-du-serveur.md), [ADR-0039](archive/0039-traitements-de-fond-evenements-et-appels-sortants.md)
- Exigences : COL-04, COL-05, COL-12, COL-15 à COL-17, COR-08, COR-14, ACC-04, ALR-06, RAD-07 ; fiches [`veille-rss-web`](../../specifications/veille-rss-web.md), [`veille-reglementaire`](../../specifications/veille-reglementaire.md)
- Scénarios qualité : QS-07, Q-04 ; arc42 §10
- Vues arc42 : [§4](../arc42/04-strategie-solution.md), [§5](../arc42/05-vue-blocs.md) (§5.2, §5.3), [§8.5](../arc42/08-concepts-transverses.md#tâches-planifiées), §8.7, §8.9 ; diagrammes D-11 ([`d-11-deploiement-cible.md`](../diagrams/d-11-deploiement-cible.md)), D-16, D-18, D-19
- Changements OpenSpec : [`formaliser-chaine-securite-poc`](/openspec/changes/archive/2026-11-20-formaliser-chaine-securite-poc/design.md), [`extraire-noyau-commun`](/openspec/changes/archive/2026-11-26-extraire-noyau-commun/design.md), [`rendre-ingestion-asynchrone`](/openspec/changes/archive/2026-11-26-rendre-ingestion-asynchrone/design.md) (DC-1 à DC-5)
- Fichiers source : `argos-server/src/main/java/io/argos/commun/`, `argos-server/src/main/java/io/argos/execution/`, `argos-server/src/main/java/io/argos/commun/http/`, `argos-server/src/main/java/io/argos/vulnintel/TraitementEnrichissements.java`, `argos-server/src/main/java/io/argos/vulnintel/LimiteurNvd.java`, `argos-server/src/main/java/io/argos/impact/TraitementCorrelations.java`, `argos-server/src/main/java/io/argos/ingestion/LancementSynchronisation.java`, `argos-server/pom.xml`, `argos-server/src/main/resources/application.properties`
