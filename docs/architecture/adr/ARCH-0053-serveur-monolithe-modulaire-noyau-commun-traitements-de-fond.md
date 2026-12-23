---
id: ARCH-0053
title: "Serveur : monolithe modulaire, noyau commun, traitements de fond et planification"
domain: architecture
rules: false
---

# Serveur : monolithe modulaire, noyau commun, traitements de fond et planification

## Context

ARGOS couvre l'ingestion, la veille, l'activité des projets, la corrélation, la recherche, l'IA et les alertes. Il tourne en une seule instance sur le Synology du porteur ([GEN-0026](GEN-0026-hebergement-synology.md)), avec 8 Go de mémoire partagés.

Quatre besoins se tiennent :

- découper le serveur en domaines sans payer le coût d'un système distribué ;
- écrire une seule fois ce que tous les modules emploient : contexte RLS, transactions, accès JDBC, erreurs du domaine ;
- lancer des traitements périodiques qui survivent à un arrêt brutal ;
- répondre à une requête sans attendre une source externe, l'IA ni un envoi. L'audit du 2026-11-21 relève des appels réseau exécutés dans le fil de la requête ou dans une transaction ouverte (AUD-PER-01, AUD-PER-02, AUD-ARC-09).

### Critères de décision

1. Aucun service de plus à exploiter sur le NAS (critère décisif).
2. Frontières entre modules explicites, vérifiables et sans exception.
3. Un seul point d'application du contexte RLS, des transactions et du squelette JDBC.
4. Aucune dépendance livrée en plus ([GEN-0062](GEN-0062-produit-ouvert-licence-et-titularite.md)).
5. Aucune requête n'attend un traitement long ; aucun appel réseau dans une transaction.
6. Aucun traitement perdu ni dupliqué après un arrêt brutal ; aucune erreur imprévue absorbée.
7. Traitements testables sans attendre l'horloge ; cadences réglables sans recompiler.

### Alternatives

- **Microservices** — montée en charge indépendante, mais contrats réseau, observabilité et cohérence distribuées dès le départ. Étudiée à l'époque (ADR-0001).
- **Monolithe sans modules** — dette rapide, extraction difficile. Étudiée à l'époque (ADR-0001).
- **Noyau laissé dans `workspace` et `api.security`** — cinq exceptions permanentes dans le test des frontières. Étudiée à l'époque (ADR-0037).
- **Jdbi, ou module Maven séparé pour le noyau** — dépendance ou coût de build sans besoin démontré. Étudiée à l'époque (ADR-0037).
- **`quarkus-quartz` en grappe** — rattrape les exécutions manquées, mais tables à migrer et à sauvegarder, sans grappe prévue. Étudiée à l'époque (ADR-0031).
- **Ordonnanceur externe (cron de DSM, n8n)** — points d'entrée à protéger, arrêt invisible du serveur. Étudiée à l'époque (ADR-0031).
- **Broker de messages** — service de plus sur le NAS, sans besoin mesuré. Étudiée à l'époque (ADR-0039).
- **`ManagedExecutor` et pool par défaut de `fireAsync`** — pool partagé non borné par usage. Étudiée à l'époque (ADR-0039).

## Decision

**Statut : acceptée (2026-12-19).** Porteur du projet ; consolide ADR-0001 (2026-11-24), ADR-0031 (2026-11-18), ADR-0037 (2026-11-25) et ADR-0039 (2026-12-01).

Le serveur est un monolithe modulaire : un seul déploiement, un noyau technique commun, une planification interne et des traitements de fond possédés par des beans. C'est l'option qui n'ajoute aucun service au NAS.

1. **Modules.** Chaque domaine est un module à ports et adapters, avec une liste fermée de dépendances. Un module ne lit que ses tables, ou une vue ou un service que leur propriétaire publie.
2. **Noyau commun.** `io.argos.commun` porte seul le contexte RLS, la frontière transactionnelle (JTA), l'accès JDBC à SQL explicite, les erreurs du domaine, l'appelant et le limiteur de débit. Il ne dépend d'aucun module et ne connaît ni règle métier ni nom de table.
3. **Planification.** Les traitements périodiques emploient `quarkus-scheduler`. Une tâche a une identité stable, une cadence lue dans la configuration, `concurrentExecution = SKIP` et une méthode testable qui reçoit l'instant (la purge de l'activité reçoit le jour). Un verrou ou une réservation en base la protège dès qu'une action à la demande ou une seconde instance peut la concurrencer.
4. **Traitement long.** Une requête le démarre, répond `202 Accepted` avec son identifiant, et un exécuteur borné le poursuit.
5. **Appels réseau hors transaction.** Aucune méthode qui interroge une source d'avis ou d'enrichissement, ni aucun de ses appelants, n'est transactionnelle ni n'ouvre de transaction. Un travail qui doit survivre au redémarrage passe par une file persistante en base.
6. **Événements entre modules.** Trois styles, choisis selon le besoin de l'émetteur : synchrone (liste fermée), après validation, asynchrone. Le tableau d'[arc42 §8.9](../arc42/08-concepts-transverses.md#événements-entre-modules) les tient à jour.
7. **Appels sortants.** Tout client `java.net.http` vient de la fabrique de `io.argos.commun.http`, qui refuse les redirections et borne la taille des réponses. Le transport épinglé de la veille web ([BE-0028](BE-0028-collecteur-veille-web-integre.md)) garde le sien.
8. **Débit d'une source.** Une requête se réserve avant d'être émise ; au-delà de la limite, elle est différée sans être comptée comme un échec.

Périmètre : `argos-server`. Hors périmètre : contenu métier et inventaire des tâches ([arc42 §8.5](../arc42/08-concepts-transverses.md#tâches-planifiées)), cloisonnement RLS ([SEC-0055](SEC-0055-isolation-des-donnees-roles-rbac-et-rls.md)).

## Do's and Don'ts

### Do
- Déclarer un module et ses dépendances dans `ModuleBoundariesTest` avant de les écrire.
- Passer le SQL à `Jdbc` (`lister`, `unique`, `modifier`) dans une transaction ouverte par le noyau.
- Donner un verrou ou une réservation en base à toute tâche qu'une action à la demande peut concurrencer.
- Journaliser avec sa cause et compter l'erreur imprévue d'un traitement de fond.

### Don't
- Ne pas écrire `SET LOCAL ROLE`, `set_config('argos.…')` ni `prepareStatement` hors de `io.argos.commun`.
- Ne pas appeler `setAutoCommit`, `commit` ni `rollback` sur une connexion, noyau compris : JTA tient la transaction.
- Ne pas mettre une règle métier ou un nom de table dans le noyau.
- Ne pas ajouter d'ORM, de bibliothèque JDBC, de broker ni d'ordonnanceur externe.
- Ne pas faire attendre à une requête un appel réseau, l'IA ou un envoi.
- Ne pas construire de client HTTP hors de la fabrique commune.

## Consequences

### Positive
- Déploiement et débogage simples, cohérence transactionnelle locale, comportement identique sur le PC et le NAS.
- Un seul code pose le contexte RLS ; le test des frontières n'a aucune exception.
- Les requêtes répondent sans attendre les sources, et un enrichissement refusé est repris.

### Negative
- Les modules ne montent pas en charge séparément.
- L'utilitaire JDBC est à maintenir et chaque module écrit son SQL.
- Une tâche `cron` manquée pendant un arrêt attend l'horaire suivant.
- Les alertes et les impacts arrivent après la réponse de la requête qui les a causés ; un signal attend jusqu'à 30 secondes sa corrélation.

### Risks
- Le noyau peut devenir un fourre-tout : le test des frontières lui interdit de dépendre d'un module.
- Deux instances dépasseraient le limiteur NVD, tenu en mémoire, et doubleraient les tâches sans verrou : passer à plusieurs instances rouvre la décision, comme le besoin de rattraper une exécution manquée.

### Réversibilité
Un module s'extrait en service séparé si une mesure de charge le justifie. `quarkus-quartz` peut remplacer le planificateur, au prix de tables à migrer et à sauvegarder.

## Compliance and Enforcement

### Automated Enforcement
Tests de `argos-server/src/test/java/io/argos/architecture/`, chacun prouvé contre une classe d'exemple fautive :
- `ModuleBoundariesTest`, `ProprieteTablesTest` : modules, dépendances et propriété des tables (décision 1).
- `NoyauCommunSourceTest`, `TransactionsJtaTest`, `AccesJdbcCommunTest` : contexte RLS et JDBC dans le seul noyau, transactions tenues par JTA partout (décision 2).
- `AppelsReseauHorsTransactionTest`, `ObservateursEvenementsTest`, `ClientsHttpCommunsTest` : décisions 5, 6 et 7.
- `LectureSousEcheanceTest` : corps reçu en flux et lu sous échéance (décision 7).
- `HorlogeInjecteeTest` : aucune lecture directe de l'heure système.

Autres tests : `ResilienceTest` (reprise après un arrêt brutal), `LancementSynchronisationTest` (202 et 409), `CorrelationDiffereeTest`, `LimiteurNvdTest`. `concurrentExecution = SKIP` n'est contrôlé que pour deux tâches, par `SynchronisationPlanifieeTest` et `ImportPlanifieCadenceTest`.

### Manual Enforcement
- La revue vérifie l'identité, la cadence, `SKIP` et le verrou d'une nouvelle tâche, et le style d'un nouvel événement entre modules.
- Une extraction de module est précédée d'une mesure de charge et de volumétrie.

## References

- Changement OpenSpec : [`extraire-noyau-commun`](/openspec/changes/archive/2026-11-26-extraire-noyau-commun/design.md), [`rendre-ingestion-asynchrone`](/openspec/changes/archive/2026-11-26-rendre-ingestion-asynchrone/design.md)
- Vues arc42 : [§5.2 et §5.3](../arc42/05-vue-blocs.md#53-responsabilités-et-frontières), [§8.5 Résilience](../arc42/08-concepts-transverses.md#85-résilience), [§8.7 Persistance](../arc42/08-concepts-transverses.md#87-persistance), [§8.9 Messaging](../arc42/08-concepts-transverses.md#89-messaging)
- Étude ou PR : [audit du 2026-11-21](../../project/audits/2026-11-21/findings.md) ; limite de NVD ([`collecte-avis-securite`](../../specifications/collecte-avis-securite.md#limite-publique-de-nvd))
- Remplace : [ADR-0001](../../project/history/adr/0001-monolithe-modulaire.md), [ADR-0031](../../project/history/adr/0031-planification-quarkus-scheduler.md), [ADR-0037](../../project/history/adr/0037-noyau-commun-du-serveur.md), [ADR-0039](../../project/history/adr/0039-traitements-de-fond-evenements-et-appels-sortants.md) · Remplacé par : —
