# Architecture observée — mise à jour du 2026-12-05

Base : `origin/main` à 5be2c83 (PR #145). Le graphe des modules, recalculé par les imports de `src/main` à adc2ca0 et à 5be2c83, est **identique** : aucun module, aucune arête ni aucun cycle nouveau, et `ModuleBoundariesTest` est inchangé. Le delta grossit `ingestion/web` (bornes face à un serveur hostile), `api/veille` et `signal` (faits de la source). Une règle métier entre pourtant dans la couche api sans changer le graphe : `api/veille/FaitsSource` recalcule l'atteinte des versions par `MatchRules` (AUD-ARC-29), ce que la frontière d'arc42 §5 interdit ; le dessin ne peut pas le montrer. Le client desktop devient mono-instance, sans changement de son isolation. Le découpage, les volumes et le diagramme du 02/12 restent la référence : [../2026-12-02/architecture.md](../2026-12-02/architecture.md).

Rappel du 02/12, inchangé pour les modules : 21 modules de premier niveau, 98 arêtes (45 entre modules métier, 53 vers le socle technique), aucun cycle. Au 05/12 : 32 migrations Flyway ; 47 ADR (0044 à 0046 proposés par les spécifications de suivi ; le numéro 0043, réservé par une branche non fusionnée, manque aux index — AUD-DOC-51).

## Diagramme

`A --> B` signifie « A importe B ». Le nombre sur une flèche entre familles compte les arêtes module → module qu'elle résume. Le socle technique porte en outre 5 arêtes internes.

```mermaid
flowchart TB
  subgraph Clients
    ui[argos-ui]
    desk[argos-desktop]
  end
  subgraph Exposition
    api[api · 23 ressources]
    mcp[mcp · 8 outils]
  end
  subgraph Analyse
    impact
    alerting
  end
  subgraph Veille
    signal
    regintel
    vulnintel
    releaseradar
  end
  subgraph Referentiels[Référentiels]
    catalog
    inventory
    projectintel
  end
  subgraph Collecte
    ingestion
    scm
  end
  subgraph Transverse
    workspace
    aigateway
    audit
  end
  subgraph Technique[Socle technique]
    commun[commun · RLS, JDBC, erreurs, HTTP]
    techn[execution · horloge · observabilite · conservation]
  end
  ui -- "IHM servie ; émetteur lu à l'exécution" --> api
  desk -- "adresse du serveur lue à l'exécution" --> api
  Exposition -- 17 --> Analyse & Veille & Referentiels
  Exposition -- 4 --> Transverse
  alerting --> impact
  Analyse -- 3 --> Veille
  Analyse -- 2 --> Referentiels
  Analyse -- 3 --> Transverse
  vulnintel --> signal
  Veille -- 3 --> Referentiels
  Veille -- 3 --> Collecte
  Veille -- 2 --> Transverse
  inventory --> catalog
  projectintel --> inventory
  Referentiels -- 2 --> Collecte
  Referentiels -- 1 --> Transverse
  aigateway --> audit
  signal -. "vue publiée (purge)" .-> impact
  Exposition & Analyse & Veille & Referentiels & Collecte & Transverse -- 48 --> Technique
```

## Écarts avec la documentation

- Des deux écarts relevés le 02/12, AUD-DOC-01 est fermé et AUD-DOC-37 fermé avec réserve : la table d'arc42 §5.6 est égale à la table `ALLOWED` (21 modules, 46 dépendances) et `docs/architecture/README.md` renvoie aux listes qui font foi.
- La relecture en entier en trouve d'autres dans arc42, ses diagrammes et les ADR : frontières de confiance et droits (AUD-DOC-41), rôles de base et retour arrière (AUD-DOC-42), comportements et état de livraison (AUD-DOC-46), notes d'ADR (AUD-DOC-45).

## Ce que le graphe ne montre pas

Les défauts nouveaux sont internes aux modules ou hors du serveur : le défi PKCE de l'IHM hors contexte sécurisé (AUD-QUA-38) et la mention IA absente d'un outil de `mcp` (AUD-QUA-39).
