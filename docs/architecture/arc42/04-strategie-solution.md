# 4. Stratégie de solution

## 4.1 Intention architecturale

ARGOS doit rester simple à exploiter au démarrage tout en préservant la capacité d’ajouter des sources, des analyses et des modes de restitution.

La stratégie repose sur un **monolithe modulaire Quarkus** avec des frontières métier explicites et des adapters pour les systèmes externes (ADR-0001, ADR-0037). La stack applicative est fixée par ADR-0019 : **Java 17 minimum, Quarkus, Vue.js 3 et PostgreSQL**.

Argos se déploie sous Docker Compose, sur un PC comme sur le serveur Synology du porteur (ADR-0026), avec Keycloak auto-hébergé (ADR-0027) et un modèle d’IA local facultatif (ADR-0029).

## 4.2 Principes

### P1 — Modularité avant distribution

Commencer avec un seul déploiement backend Quarkus, mais des modules métier séparés. Les microservices ne seront envisagés que si un besoin mesurable apparaît : indépendance de déploiement, scalabilité asymétrique, isolation sécurité ou ownership séparé.

### P2 — Modèle canonique interne

Aucune logique métier ne doit dépendre directement des payloads GitHub, GitLab, RSS/Atom ou des pages surveillées.

[DÉCISION] Les adapters transforment les formats externes en modèles normalisés propres au domaine (ADR-0003, Accepté). [EXISTANT] Le modèle normalisé de l'ingestion des avis est `NormalizedAdvisory` (`io.argos.ingestion`), produit par l'adaptateur `OsvNormalizer`.

[PROPOSITION] Le modèle conceptuel D-05 ([§5.7](05-vue-blocs.md#57-modèle-métier-conceptuel-d-05)) nomme cinq concepts de modélisation : `IntelligenceItem`, `ProjectActivity`, `SecuritySignal`, `ReleaseSignal` et `ProjectImpact`. Ce sont des noms de modélisation absents du code (`argos-server`, `argos-ui`, `argos-desktop`), qui ne sont ni des identifiants stables ni des classes. [EXISTANT] Leur correspondance dans le code : un avis normalisé est enregistré comme `signal` (`signal_version`), une actualité web comme `actualite`, l'activité d'un projet comme `activite_collecte`, `activite_compteur` et `activite_jalon`, un impact comme `project_impact`. `ReleaseSignal` n'a pas de correspondance directe établie : le calendrier des sorties est tenu par `cycle_vie` et `cycle_vie_produit`.

### P3 — Données sources traçables

Toute analyse doit conserver source, identifiant externe, date de collecte, payload brut ou référence d’audit et version de l’analyse/prompt lorsqu’un LLM intervient.

### P4 — IA non souveraine

L'IA (modèle local Ollama, ADR-0029) synthétise et classe, mais ne devient pas la source de vérité. Les métriques projet proviennent des données GitHub/GitLab et les décisions de sécurité restent déterministes ou humaines.

### P5 — Gratuit/self-hosted d’abord

Privilégier les composants sans licence payante obligatoire lorsque cela ne dégrade pas les objectifs qualité.

### P6 — Asynchronisme ciblé

L’ingestion et certaines analyses sont naturellement asynchrones. L’architecture doit permettre retry, idempotence et reprise, sans introduire une plateforme de messaging distribuée avant d’en avoir besoin.

### P7 — Personnalisation à deux niveaux

Chaque utilisateur hérite du **socle d’équipe** et peut ajouter une **veille personnelle**. Les préférences personnelles ne modifient jamais les autorisations sur les projets et données internes.

## 4.3 Technologies structurantes

| Domaine | Choix | Statut | Validation attendue |
|---|---|---|---|
| JDK | Java 17 minimum | Accepté | ADR-0019 |
| Backend/API | Quarkus | Accepté | ADR-0019 + POC |
| Architecture code | monolithe modulaire, noyau `commun` | Accepté | ADR-0001, ADR-0037 |
| Base principale | PostgreSQL | Accepté | ADR-0002 + ADR-0019 |
| Migrations | Flyway, migrations SQL appliquées au démarrage | Accepté | ADR-0032 |
| Recherche | PostgreSQL FTS en première intention | Accepté | ADR-0015 |
| Similarité | pgvector si cas d’usage démontré | Accepté (différé) | ADR-0015 |
| API | REST + OpenAPI | Accepté | ADR-0019 |
| Frontend | Vue.js 3 en SPA | Accepté | ADR-0019 |
| MCP | serveur MCP en lecture seule, Streamable HTTP | Accepté | ADR-0014 |
| IA | modèle local Ollama via la passerelle IA | Décision acceptée | ADR-0029 (remplace ADR-0004) |
| RSS | collecteur RSS/Atom intégré au serveur | Décision acceptée | ADR-0028 (remplace ADR-0006 pour la veille RSS/Atom et web) |
| Web watch | pages surveillées par le collecteur intégré au serveur | Décision acceptée | ADR-0028 |
| Automatisation | n8n périphérique uniquement | Décision proposée | ADR-0007 |
| IAM | OIDC, Keycloak auto-hébergé ; autorisation fine dans ARGOS | Accepté | ADR-0008, ADR-0027 |
| Diagrammes | Mermaid | Imposé | ADR-0005 |

## 4.4 Mécanismes par objectif qualité

Orientations de conception de la stratégie ; l'état réel de chaque mécanisme est décrit au §8 (concepts transverses) et au §10 (exigences qualité).

| Objectif | Mécanismes |
|---|---|
| Traçabilité | IDs externes, payload source, provenance, audit, version de prompt/modèle |
| Confidentialité | classification des données, filtrage avant LLM, RBAC, RLS, chiffrement, secrets externes |
| Maintenabilité | modules métier, ports/adapters, modèle canonique, ADR, tests de contrats, ArchUnit |
| Fiabilité | idempotence, retry borné, statut de traitement, DLQ logique ou table d’échec |
| Coût | préfiltrage déterministe, déduplication, cache, batch IA, quotas par workspace |
| Observabilité | journaux JSON avec identifiant de corrélation, métriques Prometheus, contrôles de santé (ADR-0036) |

## 4.5 Style de décomposition

```mermaid
flowchart LR
    UI["«Container»\nVue.js 3"]
    API["«Component»\nAPI Quarkus & Security"]
    DOMAIN["«Component»\nDomain Modules"]
    APP["«Component»\nApplication Services"]
    PORTS["«interface»\nPorts"]
    ADAPTERS["«adapter»\nExternal Adapters"]
    DATA["«adapter»\nPostgreSQL Adapter"]

    UI -->|REST/OpenAPI| API
    API -->|appelle| APP
    APP -->|orchestration| DOMAIN
    APP -->|dépend de| PORTS
    ADAPTERS -->|implémente| PORTS
    DATA -->|implémente| PORTS
```

## 4.6 ADR associés

- [ADR-0001 — Monolithe modulaire](../adr/0001-monolithe-modulaire.md)
- [ADR-0002 — PostgreSQL comme stockage principal](../adr/0002-postgresql-stockage-principal.md)
- [ADR-0003 — Modèle canonique d’événements](../adr/0003-modele-canonique-evenements.md)
- [ADR-0004 — AI Gateway Claude](../adr/archive/0004-ai-gateway-claude.md) (remplacé par ADR-0029)
- [ADR-0006 — FreshRSS et changedetection séparés](../adr/archive/0006-collecteurs-separes.md) (remplacé par ADR-0028 pour la veille RSS/Atom et web)
- [ADR-0028 — Collecteur RSS/Atom et pages surveillées intégré au serveur](../adr/0028-collecteur-veille-web-integre.md)
- [ADR-0029 — Passerelle IA servie par un modèle local Ollama](../adr/0029-passerelle-ia-ollama-local.md)
- [ADR-0007 — n8n périphérique](../adr/archive/0007-n8n-peripherique.md)
- [ADR-0008 — IAM OIDC](../adr/0008-iam-oidc.md)
- [ADR-0014 — MCP lecture seule](../adr/0014-mcp-readonly-streamable-http.md)
- [ADR-0017 — Déploiement POC/MVP](../adr/archive/0017-deploiement-vm-conteneurs.md) (cible VM remplacée par ADR-0026)
- [ADR-0026 — Hébergement sur le serveur Synology du porteur](../adr/0026-hebergement-synology.md)
- [ADR-0027 — Keycloak auto-hébergé](../adr/0027-keycloak-idp-auto-heberge.md)
- [ADR-0019 — Stack Java 17+/Quarkus/Vue.js 3/PostgreSQL](../adr/0019-stack-java17-quarkus-vue3-postgresql.md)

## 4.7 Questions ouvertes

- Un broker (Kafka/RabbitMQ/etc.) est-il nécessaire au-delà du POC ?
- Quels canaux de notification ajouter à l’e-mail et au client desktop ?
- Quelle pile de collecte des métriques et des journaux pour un hébergement en ligne ?

## 4.8 Preuves nécessaires

- manifests Maven/Quarkus et frontend Vue.js 3 ;
- structure de packages/modules ;
- tests d’architecture ;
- Docker Compose local ;
- `compose.yaml`, `Dockerfile` et guide de déploiement ;
- résultats de POC.
