# Architecture du code

ARGOS est un monolithe modulaire : un seul serveur déployé, découpé en modules dont les frontières sont vérifiées par des tests. La description complète est dans arc42, [§5 Vue des blocs](../architecture/arc42/05-vue-blocs.md) ; cette page aide à s'y repérer depuis le code.

## Le dépôt

| Dossier | Contenu |
|---|---|
| `argos-server/` | serveur Quarkus : API REST, MCP, tâches planifiées |
| `argos-ui/` | IHM Vue.js 3, servie par le serveur et embarquée par le desktop |
| `argos-desktop/` | client Electron, sans logique métier |
| `e2e/` | parcours Playwright et campagne de performance |
| `scripts/` | contrôles Node, sauvegarde et restauration |
| `deploiement/`, `compose.yaml`, `Dockerfile` | images et pile d'exploitation |
| `openspec/` | exigences et changements en cours |

## Le parcours d'une requête

```mermaid
flowchart LR
    client["IHM ou desktop"] --> ressource["io.argos.api<br/>valide, contrôle le rôle"]
    assistant["Assistant IA"] --> outil["io.argos.mcp<br/>lecture seule"]
    ressource --> service["Module propriétaire<br/>règle métier"]
    outil --> service
    service --> contexte["io.argos.commun<br/>transaction et contexte RLS"]
    contexte --> base[("PostgreSQL<br/>politiques RLS")]
```

La ressource ne porte pas la règle métier et n'écrit pas elle-même en base. Le service vérifie l'espace, puis la base le revérifie : l'oubli d'un contrôle ne suffit pas à faire fuir une donnée ([SEC-0055](../architecture/adr/SEC-0055-isolation-des-donnees-roles-rbac-et-rls.md)).

## Le parcours d'un avis de sécurité

```mermaid
flowchart LR
    source["Source externe"] --> ingestion["ingestion<br/>lecture bornée, normalisation"]
    ingestion --> signal["signal<br/>enregistrement idempotent"]
    signal --> impact["impact<br/>paquet et version"]
    sbom["inventory<br/>SBOM du projet"] --> impact
    impact --> alerte["alerting<br/>règles, résumés"]
    alerte --> personne["E-mail, poste"]
```

Chaque étape reprend là où elle s'est arrêtée. L'IA n'intervient dans aucune : elle résume après coup.

## Les modules du serveur

Un module est un paquet `io.argos.<module>`, décrit par son `package-info.java`.

| Domaine | Modules |
|---|---|
| Entrées | `api`, `mcp` |
| Collecte | `ingestion`, `scm`, `signal`, `vulnintel` |
| Projets | `inventory`, `impact`, `projectintel` |
| Équipes et préférences | `workspace`, `catalog` |
| Veilles spécialisées | `regintel`, `releaseradar`, `entites`, `emploi` |
| Diffusion et IA | `alerting`, `aigateway` |
| Journaux | `audit` |
| Socle technique, ouvert à tous | `commun`, `conservation`, `execution`, `horloge`, `observabilite` |

Les dépendances descendent, des entrées vers le socle :

```mermaid
flowchart TB
    entrees["Entrées<br/>api, mcp"] --> diffusion["Diffusion<br/>alerting"]
    entrees --> metier["Métier<br/>impact, inventory, entites…"]
    diffusion --> metier
    metier --> signal["signal"]
    metier --> collecte["Collecte<br/>ingestion, scm"]
    signal --> collecte
    metier --> partages["Partagés<br/>workspace, catalog,<br/>aigateway, audit"]
    signal --> partages
```

Le rôle de chacun, et ce qu'il ne doit pas faire, est en [§5.3](../architecture/arc42/05-vue-blocs.md#53-responsabilités-et-frontières).

## Les diagrammes utiles

| Vous voulez comprendre… | Diagramme |
|---|---|
| de quels modules un module dépend | [D-04](../architecture/arc42/05-vue-blocs.md#52-c4-component--quarkus-backend) |
| qui réagit à un événement | [D-26](../architecture/arc42/08-concepts-transverses.md#d-26--qui-publie-qui-observe) |
| les classes de la collecte d'une source | [D-27](../architecture/arc42/05-vue-blocs.md#d-27--collecter-une-source) |
| comment une requête est autorisée, puis filtrée en base | [D-14](../architecture/arc42/08-concepts-transverses.md#d-14--contrôle-dune-requête-authentifiée) et [D-28](../architecture/arc42/05-vue-blocs.md#d-28--contrôler-lappelant-et-ouvrir-une-transaction) |
| ce que traverse une demande à l'IA | [D-29](../architecture/arc42/08-concepts-transverses.md#d-29--classes-de-la-passerelle-ia) |
| les couches de l'IHM et les processus du desktop | [D-30](../architecture/arc42/05-vue-blocs.md#d-30--couches-de-lihm) et [D-31](../architecture/arc42/05-vue-blocs.md#d-31--processus-du-client-desktop) |
| les tables et leurs liens | [D-13](../architecture/diagrams/d-13-modele-physique.md) |
| le déroulé d'un scénario complet | [arc42 §6](../architecture/arc42/06-vue-execution.md) |

L'inventaire complet est dans [`docs/architecture/diagrams/README.md`](../architecture/diagrams/README.md).

## Les frontières

| Règle | Contrôlée par |
|---|---|
| un module n'emploie que les modules qu'il déclare | `ModuleBoundariesTest` |
| `commun` ne dépend d'aucun module et ne cite aucune table | `ModuleBoundariesTest`, revue |
| une table n'a qu'un module propriétaire, seul à l'écrire | `ProprieteTablesTest` |
| seul `aigateway` appelle un modèle d'IA | `ModuleBoundariesTest` |
| une préférence ou un abonnement ne donne aucun droit | `PreferencesIsolationTest`, `SubscriptionIsolationTest`, `SuiviIsolationTest` |

Quand une frontière gêne, le besoin est souvent un événement, une lecture publiée par le module propriétaire ou un port. Raisons et alternatives : [ARCH-0053](../architecture/adr/ARCH-0053-serveur-monolithe-modulaire-noyau-commun-traitements-de-fond.md).
