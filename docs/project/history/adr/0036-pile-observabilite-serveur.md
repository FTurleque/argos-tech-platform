---
id: ADR-0036
title: "Pile d'observabilité du serveur"
domain: architecture
rules: false
---

# ADR-0036 — Pile d'observabilité du serveur

> **Archivé le 2026-12-19** (consolidation du registre, changement `consolider-registre-adr`). Reclassé : la pile d'observabilité est décrite par [arc42 §8.6](../../../architecture/arc42/08-concepts-transverses.md#86-observabilité). Ce document est conservé pour l'historique ; Archgate ne le lit plus.

- **Statut** : Accepté
- **Date** : 2026-11-25 (acceptation ; proposition du 2026-11-24)
- **Décideurs** : porteur du projet (décisions Q-1, Q-2 et Q-4 du changement `instrumenter-observabilite`, 2026-11-24 ; acceptation du 2026-11-25 ; décision Q-2 du changement `durcir-sante-et-sauvegardes`, 2026-11-29, pour la portée publique de la santé)
- **Remplace** : —
- **Remplacé par** : —

## Contexte

- Constat AUD-DEP-07 de l'audit du 2026-11-21 (révision `b142695`) : le serveur n'a ni journaux structurés, ni métriques, ni traçage ; `/q/health` ne reflète que la base de données. arc42 §8.6 prévoit « logs structurés, métriques et traces lorsque pertinent ».
- Le sprint 8 de l'audit du 2026-11-21 (« Ingestion asynchrone », [`sprints.md`](/docs/project/audits/2026-11-21/sprints.md)) déplace la chaîne d'ingestion vers un traitement asynchrone : sans mesure préalable des exécutions planifiées et de l'état des sources, une régression ne se verrait pas.
- Argos s'exploite sur le Synology du porteur ([ADR-0026](../../../architecture/adr/GEN-0026-hebergement-synology.md)) avec Docker Compose ; aucun collecteur de métriques ni de traces n'y tourne.
- Les traitements périodiques sont des méthodes `@Scheduled` du serveur ([ADR-0031](0031-planification-quarkus-scheduler.md)) ; un conteneur dont le contrôle de santé échoue est redémarré (changement `completer-configuration-conteneurs`).
- Dépendances sous licences permissives ([ADR-0021](0021-double-licence.md)).

## Critères de décision

1. Journaux exploitables par un outil (une ligne JSON par événement) et corrélés à leur requête ou à leur exécution planifiée.
2. Métriques techniques et métier lisibles sans infrastructure supplémentaire, refusées à un appelant anonyme, sans donnée personnelle dans les étiquettes.
3. Une dépendance externe dégradée ne rend pas le serveur indisponible.
4. Aucune dépendance hors de la plateforme Quarkus ; licences Apache-2.0.
5. Journaux lisibles en développement.

## Options considérées

### Option A — Micrometer avec registre Prometheus, journaux JSON de Quarkus, traçage différé

- avantages : extensions de la plateforme Quarkus (`quarkus-micrometer-registry-prometheus`, `quarkus-logging-json`) ; format Prometheus lisible par une simple requête ou par tout collecteur ultérieur ; métriques HTTP, JVM et pool fournies ;
- inconvénients : un passage ultérieur à OpenTelemetry pour les traces ajoutera une seconde dépendance ;
- risques : cardinalité des étiquettes, tenue par une règle de nommage ;
- coûts/complexité : faibles.

### Option B — OpenTelemetry pour les métriques, les traces et les journaux

- avantages : une seule pile pour les trois signaux ;
- inconvénients : exporte vers un collecteur OTLP absent du NAS ; sans collecteur, rien n'est lisible ;
- risques : un conteneur de plus sur un NAS de 8 Go ;
- coûts/complexité : élevés pour l'usage actuel.

### Option C — Journaux texte enrichis, sans métriques

- avantages : aucune dépendance ;
- inconvénients : non exploitable par un outil ; aucune mesure de référence avant la refonte de l'ingestion ;
- risques : régressions invisibles ;
- coûts/complexité : nuls.

## Décision

Option A :

1. **Journaux** : `quarkus-logging-json` ; une ligne JSON par événement en production (`%prod`), texte en développement et en test. Le MDC porte l'identifiant de corrélation (`correlation`) de chaque requête HTTP (API, MCP, points d'exploitation) et de chaque exécution planifiée, et le nom de la tâche (`tache`). Le serveur crée toujours l'identifiant et le restitue dans l'en-tête de réponse `X-Request-Id` ; aucune valeur reçue n'est reprise (décision Q-4). Une erreur est journalisée avec l'exception en premier argument (type, message, pile, causes). Tout jeton JWT cité dans un message, dans le message d'une exception journalisée ou dans ses causes, est masqué par le filtre de journal `masquage-jetons`.
2. **Métriques** : `quarkus-micrometer-registry-prometheus`, exposition sur `/q/metrics`, réservée à l'administrateur plateforme par la politique HTTP `admin-plateforme` sur le port publié (décision Q-1). Métriques métier préfixées `argos_`, étiquettes bornées (`tache`, `resultat`, `etat`, `issue`), jamais un compte, un espace, un projet, un avis ni une adresse.
3. **Santé** : contrôles nommés, un par tâche planifiée active (`tache-<identité>`), et un par dépendance facultative (`sources-avis`, `envoi-alertes`, `passerelle-ia`) ; ils restent `UP` et publient leur état dégradé dans leurs données. Ils forment le groupe de santé `exploitation` (`@HealthGroup`, `/q/health/group/exploitation`), réservé, comme `/q/metrics`, à l'administrateur plateforme par la politique `admin-plateforme` sur le port publié. Seuls `/q/health/live` et `/q/health/ready` sont publics : ils ne disent que l'état global et le contrôle des connexions à la base, seul à rendre le serveur indisponible (décision Q-2 de `durcir-sante-et-sauvegardes`, EXP-19). Une tâche est en retard au-delà de deux intervalles de son déclencheur sans exécution terminée (`argos.observabilite.taches.facteur-retard`, décision Q-2).
4. **Traçage distribué** (OpenTelemetry) : différé jusqu'à l'existence d'un collecteur.

## Conséquences positives

- Exécutions planifiées, sources, file d'envoi et appels IA mesurés avant la refonte asynchrone de l'ingestion.
- Un incident se suit d'une ligne de journal à toutes celles de la même requête ou exécution.
- Aucun redémarrage du conteneur pour une panne externe.

## Conséquences négatives

- Les journaux de production passent du texte au JSON : l'exploitant qui lit `docker compose logs` doit s'y adapter (guide de déploiement).
- La lecture des métriques demande un jeton OIDC d'administrateur plateforme ; un collecteur futur devra en obtenir un.
- Le détail de santé (état des sources, file d'envoi, tâches) demande, comme les métriques, un jeton OIDC d'administrateur plateforme ; un outil de supervision anonyme n'a que l'état global et celui de la base. Le nom du contrôle de la base reste visible sans jeton.

## Conséquences neutres / compromis

- L'état des tâches est tenu en mémoire et repart à vide au redémarrage : une tâche est « jamais exécutée » jusqu'à sa première exécution, sans être signalée en retard avant le délai toléré compté depuis le démarrage.
- Jauges des sources et de la file d'envoi relevées à chaque contrôle de santé et après chaque passage planifié, sans requête à la base pendant l'exposition des métriques.

## Méthode de validation

- Tests d'intégration `io.argos.observabilite` : journal JSON de production capturé dans un fichier (`JournauxJsonTest`), métriques et contrôles de santé (`MetriquesEtSanteTest`), base injoignable (`BaseInjoignableTest`).
- Test d'architecture `TachesObserveesTest` : toute méthode `@Scheduled` porte `@TacheObservee`.
- Contrôle des licences : `mvn -B -f argos-server/pom.xml -P licences validate`.
- Campagne de performance PERF-01 rejouée après instrumentation.

## Traçabilité

- **Exigences** : EXP-13, EXP-14, EXP-15, EXP-19 (fiche [`exploitation-plateforme`](../../../specifications/exploitation-plateforme.md)).
- **Scénarios qualité** : QS-06 (absence de régression de la latence ; exigence PERF-01 de la fiche [`performance-api-mcp`](/docs/specifications/performance-api-mcp.md)) ; QS-09 (aucun jeton dans les journaux : filtre `masquage-jetons`, EXP-13-S4, `FiltreJetonsTest`).
- **Diagrammes** : DF-EXP-3 ; DC-1 et DC-2 du changement `instrumenter-observabilite`.
- **Tickets/PR** : constats AUD-DEP-07 et AUD-SEC-36 ; changements `instrumenter-observabilite` et `durcir-sante-et-sauvegardes`.
- **Fichiers source** : `argos-server/src/main/java/io/argos/observabilite/`, `argos-server/src/main/java/io/argos/api/security/PolitiqueAdminPlateforme.java`, groupe `observabilite.SanteDetaillee`, contrôles `Sante*` des modules `ingestion`, `alerting` et `aigateway`, section « Observabilité » d'`application.properties`.

## Notes

Toute décision remplacée doit rester versionnée et pointer vers son successeur.
