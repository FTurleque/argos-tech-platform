# Architecture observée — mise à jour du 2026-11-30

Base : `origin/main` à 8c6c5b3 (PR #97). Découpage tiré du code (imports et noms qualifiés de `src/main`), comparé aux bases précédentes (17/11 : 9d96406 ; 21/11 : b142695 ; 28/11 : f441c47). Le delta du 28 au 29/11 n'ajoute aucun module et une seule arête, `aigateway → observabilite`, vers un module transverse autorisé ; `ModuleBoundariesTest` est inchangé et aucun cycle n'apparaît. Les modules qui grossissent sont ceux des sprints 1 et 2 : `inventory` (propriétaires admis, bornes d'import), `scm` (contrôle avant chaque lecture), `ingestion` (archives OSV sur le volume de synchronisation).

## Découpage réel

| Famille | Module | Fichiers | Lignes (17/11 → 30/11) | Rôle observé |
|---|---|---|---|---|
| Clients | argos-ui | 63 | ~1 600 → ~10 000 | IHM Vue 3 ; session OIDC Authorization Code + PKCE (ADR-0033), point d'appel unique `appelerApi`, configuration lue à l'exécution (ADR-0038) ; chemins vérifiés contre l'OpenAPI (ContratClientIhmTest), types encore écrits à la main (AUD-ARC-12) |
| Clients | argos-desktop | 12 | ~860 → ~1 690 | Electron durci ; connexion OIDC par le navigateur du système et une écoute 127.0.0.1 ; adresse du serveur lue à l'exécution par le pont preload (ADR-0047) ; vérification de version sans téléchargement ni installation automatique, installation manuelle après vérification de l'attestation (ADR-0048) |
| Exposition | api | 43 | 2 997 → 5 179 | 23 ressources REST, sécurité ; toujours aucun accès SQL |
| Exposition | mcp | 12 | 1 000 → 1 250 | 8 outils en lecture seule |
| Analyse | impact | 23 | 2 159 → 3 179 | Corrélation (désormais nocturne sur tous les projets), état de traitement des impacts, recherche plein texte jusqu'à 01fea6d (déplacée dans signal à ae4a2da) |
| Analyse | alerting | 21 | 2 051 → 2 664 | Alertes, résumés, rappels radar, opportunités et réglementaires |
| Veille | signal | 25 | 2 550 → 2 962 | Signaux, veille web, opportunités, abonnements ; recherche plein texte de la veille depuis ae4a2da |
| Veille | regintel | 14 | 73 → 2 242 | Veille réglementaire (LEGI, JORF), fiches, demandes d'évolution vers les forges |
| Veille | vulnintel | 13 | 528 → 832 | Enrichissement KEV, EPSS, NVD, CERT-FR |
| Veille | releaseradar | 5 | 530 → 574 | endoflife.date |
| Référentiels | catalog | 20 | 1 292 → 1 808 | Standards, profils, mises en page, dictionnaire métier |
| Référentiels | inventory | 20 | 821 → 2 404 | Projets, composants, dépôts, import planifié — sans point d'entrée de création (AUD-QUA-01) |
| Référentiels | projectintel | 12 | 863 → 991 | Activité des dépôts |
| Collecte | ingestion | 36 | 2 020 → 4 004 | OSV (synchronisation horaire planifiée), RSS/pages web, data.culture, LEGI |
| Collecte | scm | 16 | 754 → 1 699 | GitHub/GitLab, factorisé, contrats enregistrés |
| Transverse | workspace | 21 | 1 693 → 1 796 | Comptes, espaces, rôles, abonnements, suivis |
| Transverse | aigateway | 15 | 1 057 → 1 311 | Passerelle Ollama |
| Transverse | audit | 5 | 186 → 285 | Journaux |
| Socle technique | commun | 18 | 757 → 757 | Noyau commun : contexte RLS unique, erreurs, utilitaire JDBC, fabrique HTTP (ADR-0037) |
| Socle technique | execution, horloge, observabilite, conservation | 20 | 1 252 | Exécuteurs bornés, Clock injecté, métriques et santé, rétention (ADR-0036, ADR-0041) |

Serveur : 21 modules de premier niveau, environ 35 200 lignes ; 28 migrations Flyway. Déploiement : `compose.yaml` avec PostgreSQL (image passée de 18 à 19 sans procédure de montée, AUD-DEP-35) (rôles distincts par base, ADR-0035), Argos (IHM servie, émetteur lu à l'exécution, ADR-0038), Ollama (profil `ia`) et Keycloak (profil `idp-local`, royaume durci).

## Graphe de dépendances

`A --> B` signifie « A importe B ». Le nombre sur une flèche entre familles compte les arêtes module → module qu'elle résume.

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
    commun[commun · RLS, JDBC, HTTP]
    techn[execution · horloge · observabilite · conservation]
  end
  ui -- "IHM servie ; émetteur lu à l'exécution" --> api
  desk -. "installeur publié figé sur localhost (DEP-29)" .-> api
  Exposition -- 17 --> Analyse & Veille & Referentiels
  Exposition -- 4 --> Transverse
  alerting --> impact
  Analyse -- 3 --> Veille
  Analyse -- 2 --> Referentiels
  Analyse -- 3 --> Transverse
  Analyse -. "lectures SQL directes (ARC-06)" .-> Veille
  vulnintel --> signal
  Veille -- 3 --> Referentiels
  Veille -- 3 --> Collecte
  Veille -- 2 --> Transverse
  inventory --> catalog
  projectintel --> inventory
  Referentiels -- 2 --> Collecte
  Referentiels -- 1 --> Transverse
  aigateway --> audit
  Exposition & Analyse & Veille & Referentiels & Collecte & Transverse -- 46 --> Technique
```

## Ce qui a changé depuis le 21/11

- **Noyau commun extrait** (ADR-0037, Accepté) : `io.argos.commun` porte le contexte RLS unique, les erreurs, l'utilitaire JDBC et la fabrique HTTP ; les cinq règles ArchUnit d'exception ont disparu (AUD-ARC-04 et AUD-ARC-05 fermés).
- **Socle technique** : `execution`, `horloge`, `observabilite` et `conservation` sont déclarés comme transverses dans `ModuleBoundariesTest` (dépendables par tous, sans dépendance vers les modules métier).
- **91 arêtes, aucun cycle** : 45 entre modules métier (aucune nouvelle) et 46 vers le socle technique ; 6 arêtes ont disparu (signal, regintel, projectintel, impact et inventory vers workspace, mcp vers api).
- **Lectures SQL croisées** : les trois lectures sans dépendance autorisée ont disparu et `ProprieteTablesTest` existe, mais 13 lectures étrangères directes subsistent sur 12 tables, contre la règle « service de lecture ou vue » d'ADR-0037 (AUD-ARC-06, partiel).
- **Événements** (ADR-0039, encore Proposé) : un seul style, traitements de fond sur exécuteurs bornés ; quand l'exécuteur est saturé, l'observateur s'exécute dans le fil appelant (réserve d'AUD-ARC-09).
- 9 package-info sur 16 décrivent encore l'ancienne table des dépendances, et les modules du socle n'en ont pas (AUD-ARC-25).

## Écarts avec la documentation

- arc42 annonce « 50 dépendances, toutes utilisées » alors que la table en compte 46 et qu'une autorisation (inventory → workspace) ne sert qu'à une lecture SQL (réserve d'AUD-ARC-07).
- Six ADR appliqués par le code restent « Proposé » : 0034, 0035 et 0038 à 0041 (AUD-ARC-14) ; ADR-0042 manque à arc42 §9.1 (AUD-DOC-24).

## Ce que le graphe ne montre pas

Les défauts qui restent sont internes aux modules ou aux chaînes de publication : la délégation confuse des routes d'inventaire (AUD-SEC-34), l'installeur desktop publié figé et non authentifié (AUD-DEP-29, AUD-SEC-33), les frontières d'erreur fondées sur IllegalStateException (AUD-QUA-26, AUD-QUA-25) et la file d'enrichissement bloquable (AUD-QUA-24).
