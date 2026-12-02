# Architecture observée — mise à jour du 2026-12-02

Base : `origin/main` à cb0c1f0 (PR #120). Découpage tiré du code (imports et noms qualifiés de `src/main`, commentaires et littéraux retirés), comparé à la base du 30/11 (8c6c5b3) par la même méthode. Le delta n’ajoute aucun module ; il ajoute six arêtes, toutes vers le socle technique, n’en retire aucune, et la table `ALLOWED` de `ModuleBoundariesTest` est inchangée. Aucun cycle entre modules Java.

## Découpage réel

| Famille | Module | Fichiers | Lignes (30/11 → 02/12) | Rôle observé |
|---|---|---|---|---|
| Clients | argos-ui | 85 | 10 038 → 10 371 | IHM Vue 3 ; session OIDC Authorization Code + PKCE, point d’appel unique, types et chemins vérifiés contre l’OpenAPI par tests de contrat |
| Clients | argos-desktop | 12 | 1 694 (inchangé) | Electron durci ; connexion OIDC par le navigateur du système ; adresse du serveur lue à l’exécution (ADR-0047) ; annonce des versions sans installation automatique (ADR-0048) |
| Exposition | api | 44 | 5 179 → 5 318 | 23 ressources REST et sécurité ; aucun accès JDBC ni SQL |
| Exposition | mcp | 12 | 1 250 → 1 265 | 8 outils en lecture seule, garde d’appels, journal |
| Analyse | impact | 29 | 3 179 → 3 590 | Corrélation différée par file persistante, traitement des impacts, radar, purge des impacts résolus |
| Analyse | alerting | 22 | 2 664 → 2 643 | Alertes, résumés, rappels, purge des alertes |
| Veille | signal | 26 | 2 962 → 3 049 | Signaux, recherche plein texte, veille web, opportunités, purge des versions d’avis |
| Veille | regintel | 14 | 2 242 → 2 094 | Veille réglementaire, fiches, demandes d’évolution vers les forges |
| Veille | vulnintel | 15 | 832 → 1 103 | Enrichissement KEV, EPSS, NVD, CERT-FR ; file à reprises et limiteur NVD |
| Veille | releaseradar | 5 | 574 → 524 | endoflife.date |
| Référentiels | catalog | 22 | 1 808 → 1 788 | Standards, profils, mises en page, dictionnaire métier ; lectures publiées |
| Référentiels | inventory | 21 | 2 404 → 2 363 | Projets, dépôts, composants, import planifié, pré-lecture bornée |
| Référentiels | projectintel | 12 | 991 → 916 | Activité des dépôts |
| Collecte | ingestion | 37 | 4 004 → 4 073 | OSV, RSS et pages web, data.culture, archives JORF |
| Collecte | scm | 16 | 1 699 (inchangé) | GitHub et GitLab en lecture seule |
| Transverse | workspace | 21 | 1 796 → 1 558 | Comptes, espaces, rôles, abonnements, suivis, préférences |
| Transverse | aigateway | 15 | 1 311 → 1 275 | Passerelle Ollama |
| Transverse | audit | 5 | 285 → 274 | Journaux d’appels et de refus |
| Socle technique | commun | 19 | 757 → 874 | Contexte RLS unique, transaction, JDBC, erreurs du domaine, clients HTTP |
| Socle technique | execution, horloge, observabilite, conservation | 30 | 1 271 → 1 601 | Exécuteurs bornés, horloge injectée, santé et métriques, frontières d’erreur, purges |

Serveur : 21 modules de premier niveau, 365 fichiers, 36 007 lignes (340 et 35 208 le 30/11) ; 32 migrations Flyway (prochaine : V35) ; 44 ADR (38 acceptés, 2 proposés : 0007 et 0012, 4 remplacés ; prochain : 0049). Déploiement : `compose.yaml` avec PostgreSQL 18 derrière une garde de version, Argos (IHM servie), Ollama (profil `ia`) et Keycloak (profil `idp-local`).

## Graphe de dépendances

`A --> B` signifie « A importe B ». Le nombre sur une flèche entre familles compte les arêtes module → module qu’elle résume. Le socle technique porte en outre 5 arêtes internes.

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

## Ce qui a changé depuis le 30/11

- **Lectures SQL entre modules** : aucune lecture ni écriture directe d’une table étrangère ; elles passent par un service du propriétaire ou par l’une des 12 vues publiées `security_invoker`, sous le contrôle de `ProprieteTablesTest` (AUD-ARC-06).
- **Erreurs** : le JDBC hors `commun` a disparu et les frontières capturent la hiérarchie `ErreurBase` ; trois règles d’architecture le gardent (`AccesJdbcCommunTest`, `CapturesEtatIllegalTest`, concordance des `package-info`).
- **Traitements différés** : la corrélation et l’enrichissement passent par des files persistantes à reprises ; les purges quotidiennes couvrent versions d’avis, alertes et impacts résolus.
- **Socle technique** : `execution` porte l’enregistrement `SignalEnAttente`, une notion métier (AUD-ARC-27).
- **98 arêtes, aucun cycle** : 45 entre modules métier (inchangées) et 53 vers le socle technique ; nouvelles : `alerting → conservation`, `api → observabilite`, `execution → commun`, `impact → conservation`, `observabilite → commun`, `vulnintel → execution`.

## Écarts avec la documentation

- arc42 §5 annonce « 50 dépendances autorisées » pour une table de 46, et attribue à `inventory` un service de lecture qu’il n’emploie pas ; l’autorisation `inventory → workspace` ne sert qu’à une vue (AUD-DOC-37, réserve d’AUD-ARC-07).
- `docs/architecture/README.md` présente six ADR acceptés comme proposés (AUD-DOC-01).

## Ce que le graphe ne montre pas

Les vues publiées créent des dépendances de données absentes de la table Java, dont une boucle `signal` / `impact` (AUD-ARC-28, observation). Les défauts qui restent sont internes aux modules ou hors du serveur : la mise en file de la corrélation (AUD-QUA-31), la troncature des fiches dans « Ma veille » (AUD-PER-37), l’index absent de `signal.current_version_id` (AUD-PER-39), l’essai de sauvegarde cassé (AUD-TST-34) et le hook de l’assistant (AUD-SEC-40).
