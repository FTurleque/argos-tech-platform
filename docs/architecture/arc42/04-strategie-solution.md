# 4. Stratégie de solution

## 4.1 Intention architecturale

ARGOS doit rester simple à exploiter au démarrage tout en préservant la capacité d’ajouter des sources, des analyses et des modes de restitution.

La stratégie repose sur un **monolithe modulaire Quarkus** avec des frontières métier explicites et des adapters pour les systèmes externes (ARCH-0053). La stack applicative est fixée par GEN-0019 : **Java 17 minimum, Quarkus, Vue.js 3 et PostgreSQL**.

Argos se déploie sous Docker Compose, sur un PC comme sur le serveur Synology du porteur (GEN-0026), avec Keycloak auto-hébergé (SEC-0057) et un modèle d’IA local facultatif (BE-0029).

## 4.2 Principes

### P1 — Modularité avant distribution

Commencer avec un seul déploiement backend Quarkus, mais des modules métier séparés. Les microservices ne seront envisagés que si un besoin mesurable apparaît : indépendance de déploiement, scalabilité asymétrique, isolation sécurité ou ownership séparé.

### P2 — Modèle canonique interne

Aucune logique métier ne doit dépendre directement des payloads GitHub, GitLab, RSS/Atom ou des pages surveillées.

[DÉCISION] Les adapters transforment les formats externes en modèles normalisés propres au domaine (BE-0058, Accepté). [EXISTANT] Le modèle normalisé de l'ingestion des avis est `NormalizedAdvisory` (`io.argos.ingestion`), produit par l'adaptateur `OsvNormalizer`.

[PROPOSITION] Le modèle conceptuel D-05 ([§5.7](05-vue-blocs.md#57-modèle-métier-conceptuel-d-05)) nomme cinq concepts de modélisation : `IntelligenceItem`, `ProjectActivity`, `SecuritySignal`, `ReleaseSignal` et `ProjectImpact`. Ce sont des noms de modélisation absents du code (`argos-server`, `argos-ui`, `argos-desktop`), qui ne sont ni des identifiants stables ni des classes. [EXISTANT] Leur correspondance dans le code : un avis normalisé est enregistré comme `signal` (`signal_version`), une actualité web comme `actualite`, l'activité d'un projet comme `activite_collecte`, `activite_compteur` et `activite_jalon`, un impact comme `project_impact`. `ReleaseSignal` n'a pas de correspondance directe établie : le calendrier des sorties est tenu par `cycle_vie` et `cycle_vie_produit`.

### P3 — Données sources traçables

Toute analyse doit conserver source, identifiant externe, date de collecte, payload brut ou référence d’audit et version de l’analyse/prompt lorsqu’un LLM intervient.

### P4 — IA non souveraine

L'IA (modèle local Ollama, BE-0029) synthétise et classe, mais ne devient pas la source de vérité. Les métriques projet proviennent des données GitHub/GitLab et les décisions de sécurité restent déterministes ou humaines.

### P5 — Gratuit/self-hosted d’abord

Privilégier les composants sans licence payante obligatoire lorsque cela ne dégrade pas les objectifs qualité.

### P6 — Asynchronisme ciblé

L’ingestion et certaines analyses sont naturellement asynchrones. L’architecture doit permettre retry, idempotence et reprise, sans introduire une plateforme de messaging distribuée avant d’en avoir besoin.

### P7 — Personnalisation à deux niveaux

Chaque utilisateur hérite du **socle d’équipe** et peut ajouter une **veille personnelle**. Les préférences personnelles ne modifient jamais les autorisations sur les projets et données internes.

## 4.3 Technologies structurantes

| Domaine | Choix | Statut | Validation attendue |
|---|---|---|---|
| JDK | Java 17 minimum | Accepté | GEN-0019 |
| Backend/API | Quarkus | Accepté | GEN-0019 + POC |
| Architecture code | monolithe modulaire, noyau `commun` | Accepté | ARCH-0053 |
| Base principale | PostgreSQL | Accepté | DATA-0054 + GEN-0019 |
| Migrations | Flyway, migrations SQL appliquées au démarrage | Accepté | DATA-0054 |
| Recherche | PostgreSQL FTS en première intention | Accepté | DATA-0054 |
| Similarité | pgvector si cas d’usage démontré | Accepté (différé) | DATA-0054 |
| API | REST + OpenAPI | Accepté | GEN-0019 |
| Frontend | Vue.js 3 en SPA | Accepté | GEN-0019 |
| MCP | serveur MCP en lecture seule, Streamable HTTP | Accepté | ARCH-0059 |
| IA | modèle local Ollama via la passerelle IA | Décision acceptée | BE-0029 (remplace ADR-0004) |
| RSS | collecteur RSS/Atom intégré au serveur | Décision acceptée | BE-0028 (remplace ADR-0006 pour la veille RSS/Atom et web) |
| Web watch | pages surveillées par le collecteur intégré au serveur | Décision acceptée | BE-0028 |
| Automatisation | n8n périphérique uniquement | Rejeté (2026-12-19) | ADR-0007 |
| IAM | OIDC, Keycloak auto-hébergé ; autorisation fine dans ARGOS | Accepté | SEC-0057 |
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

- [ARCH-0053](../adr/ARCH-0053-serveur-monolithe-modulaire-noyau-commun-traitements-de-fond.md)
- [DATA-0054](../adr/DATA-0054-postgresql-stockage-recherche-et-migrations.md)
- [BE-0058](../adr/BE-0058-veille-des-vulnerabilites-modele-osv-sbom-correlation.md)
- [ADR-0004 — AI Gateway Claude](../../project/history/adr/0004-ai-gateway-claude.md) (remplacé par BE-0029)
- [ADR-0006 — FreshRSS et changedetection séparés](../../project/history/adr/0006-collecteurs-separes.md) (remplacé par BE-0028 pour la veille RSS/Atom et web)
- [BE-0028](../adr/BE-0028-collecteur-veille-web-integre.md)
- [BE-0029](../adr/BE-0029-passerelle-ia-ollama-local.md)
- [ADR-0007 — n8n périphérique](../../project/history/adr/0007-n8n-peripherique.md) (rejeté)
- [SEC-0057](../adr/SEC-0057-authentification-oidc-keycloak-session-et-configuration-ihm.md)
- [ARCH-0059](../adr/ARCH-0059-surfaces-exposees-api-paginee-et-mcp-lecture-seule.md)
- [ADR-0017 — Déploiement POC/MVP](../../project/history/adr/0017-deploiement-vm-conteneurs.md) (cible VM remplacée par GEN-0026)
- [GEN-0026](../adr/GEN-0026-hebergement-synology.md)
- [SEC-0057](../adr/SEC-0057-authentification-oidc-keycloak-session-et-configuration-ihm.md)
- [GEN-0019](../adr/GEN-0019-stack-java17-quarkus-vue3-postgresql.md)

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
