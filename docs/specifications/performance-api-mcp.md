# Fiche capacité : `performance-api-mcp`

| Élément | Valeur |
|---|---|
| Préfixe d'exigences | `PERF` |
| Spec de référence | [`/openspec/specs/performance-api-mcp/spec.md`](/openspec/specs/performance-api-mcp/spec.md) |
| Changements archivés | [`2026-11-20-automatiser-chaine-veille`](/openspec/changes/archive/2026-11-20-automatiser-chaine-veille/specs/performance-api-mcp/spec.md) (PERF-01, PERF-02 ; campagne du volet C, première exécution datée du 2026-11-19, voir « Écarts constatés ») ; [`2026-11-27-retenir-importer-et-paginer`](/openspec/changes/archive/2026-11-27-retenir-importer-et-paginer/proposal.md) (PERF-03) |
| Changement du sprint 10 | [`2026-11-27-accelerer-requetes-chaudes`](/openspec/changes/archive/2026-11-27-accelerer-requetes-chaudes/proposal.md) (PERF-02 modifiée) — archivé |
| Changement archivé du 2026-12-01 | [`paginer-listes-restantes`](/openspec/changes/archive/2026-12-01-paginer-listes-restantes/proposal.md) (PERF-04, PERF-05) |
| Changement archivé du 2026-12-08 | [`borner-listes-mcp-et-invitations`](/openspec/changes/archive/2026-12-08-borner-listes-mcp-et-invitations/proposal.md) (PERF-07, PERF-08) |
| Changement archivé du 2026-12-27 | [`ecrire-exceptions-au-format-pagine`](/openspec/changes/archive/2026-12-27-ecrire-exceptions-au-format-pagine/proposal.md) (PERF-03 modifiée) |
| Statut de la capacité | livrée |
| Composants (arc42 §5) | `API & Security`, serveur MCP (`mcp`), `e2e/` (campagne de mesure) |
| Autres changements archivés | [`2026-12-01-appliquer-arbitrages-sprints-2-3`](/openspec/changes/archive/2026-12-01-appliquer-arbitrages-sprints-2-3/proposal.md) (PERF-06, archivé) |

## Objectif

Vérifier, par une mesure automatisée et gratuite, que les consultations de l'API REST et les outils du serveur MCP respectent la cible de latence d'arc42, et en garder une preuve datée et versionnée. Source : décision J8 du porteur du projet (2026-11-19) ; arc42 §8 (cibles initiales) ; arc42 §10.2 Q-05.

## Acteurs

| Acteur | Interaction | Statut |
|---|---|---|
| Développeur, exploitant | lance la campagne par une commande dédiée et lit le rapport | [EXISTANT] — `e2e/package.json` (`test:performance`), `e2e/performance/mesurer-p95.mjs` ; décision J8 |
| Pile de test locale (PostgreSQL de `e2e/compose.yaml`, serveur sur le port 8090, Keycloak des Dev Services) | reçoit les requêtes mesurées | [EXISTANT] — `e2e/README.md` |
| Client MCP de la campagne | appelle sept des huit outils en lecture seule (`explain_change` est exclu de la campagne) ; écart consigné : les huit outils ne sont appelés que par le parcours `e2e/mcp/parcours-mcp.spec.ts` (client `e2e/support/mcp.ts`), qui n'est pas la campagne de mesure | [EXISTANT] — `e2e/performance/mesurer-p95.mjs` (appel `tools/call`), `e2e/performance/mesure.mjs` (`OPERATIONS_EXCLUES`), `e2e/README.md` (sept outils, dix-sept opérations), `e2e/resultats/performance/rapport-2026-12-01.json` |

## Périmètre et exclusions

- **Inclus** : opérations de consultation de l'API REST (projets, inventaire, impacts, veille, recherche, abonnements, alertes) et outils MCP en lecture seule ; calcul de p50, p95 et maximum par opération ; rapport JSON et Markdown versionnés ; verdict par rapport à 500 ms.
- **Exclu** : opérations qui appellent une source externe ou un modèle d'IA (synchronisations, collectes, résumés IA), listées comme exclues dans le rapport ; environnement de production (Synology) ; outils sous licence non permissive (k6, AGPL) ou payants (J8, GEN-0062).

## Préconditions et déclencheurs

- Docker, JDK et Node.js disponibles, comme pour `npm --prefix e2e test` ; aucun accès Internet nécessaire.
- Déclencheur : la commande dédiée `npm --prefix e2e run test:performance` (proposition P-9), jamais le build ni les tests par défaut (PERF-02-S2).
- La pile E2E du poste n'est pas déjà utilisée par un autre lancement, aucun script du dépôt ne posant de verrou ([`e2e/README.md`](/e2e/README.md)).

## Entrées, sorties et validations

| Entrée / sortie | Contenu | Validation ou contrainte | Statut |
|---|---|---|---|
| Entrée : jeu de données de référence | espaces, projets, inventaires, signaux, impacts, éléments de veille | 20 projets × 100 composants, 1 000 avis [DÉCISION K3, 2026-11-19] ; valeur écrite dans le rapport | [EXISTANT] — `e2e/performance/donnees-performance.sql`, `e2e/performance/mesure.mjs` (`PARAMETRES_PAR_DEFAUT`), `e2e/resultats/performance/rapport-2026-12-01.json` |
| Entrée : paramètres de campagne | nombre d'appels par opération, concurrence, échauffement | 4 clients simultanés [DÉCISION K3, 2026-11-19] ; valeurs écrites dans le rapport | [EXISTANT] — `e2e/performance/mesure.mjs` (`PARAMETRES_PAR_DEFAUT`), `e2e/performance/mesure.test.mjs` |
| Sortie : rapport JSON | date, révision Git, environnement, volume, concurrence, mesures par opération, opérations exclues, verdict | `e2e/resultats/performance/` | [EXISTANT] — `e2e/resultats/performance/rapport-2026-12-01.json` |
| Sortie : rapport Markdown | mêmes informations, lisibles | `docs/architecture/quality/mesure-performance-api-mcp.md` | [EXISTANT] — `docs/architecture/quality/mesure-performance-api-mcp.md` |
| Sortie : code de sortie | 0 si tous les p95 < 500 ms, non nul sinon ou en cas de requête hors du poste | PERF-01-S2, PERF-02-S3 | [EXISTANT] — `e2e/performance/mesure.test.mjs` ; code 1 au rapport du 2026-11-19, code 0 à celui du 2026-12-01 |

## Règles métier

| Règle | Exigence(s) | Source | Statut |
|---|---|---|---|
| p95 < 500 ms par opération de consultation API ou outil MCP, hors appels externes et IA, sur la pile de test locale | PERF-01 | décision J8 du porteur du projet, 2026-11-19 ; arc42 §8 ; arc42 §10.2 Q-05 | [EXIGENCE] — PERF-01 ; la décision J8 du porteur ([DÉCISION], 2026-11-19) fixe la vérification de la cible, que la spec de référence reprend de la cible arc42 « initiale » |
| Commande dédiée, hors build par défaut ; outils gratuits sous licence permissive ; aucune requête hors du poste ; rapport versionné | PERF-02 | décision J8 du porteur du projet, 2026-11-19 ; GEN-0062 | [DÉCISION] |
| Outil retenu : script Node sans dépendance (`fetch`, `node:perf_hooks`) ; autocannon (MIT) ou Gatling (Apache-2.0) restent des alternatives permises | PERF-02 | proposition P-9 du changement | [EXISTANT] — `e2e/performance/mesurer-p95.mjs` (`fetch`, `node:perf_hooks`, aucune dépendance ajoutée) ; autocannon et Gatling ne sont pas employés |
| Le jeu de données de la campagne compte plusieurs espaces de tailles différentes, des abonnements `PERSONAL` par paquet et par technologie et au moins 500 000 impacts majoritairement résolus ; « Ma veille » est mesurée aussi pour le membre d'un petit espace | PERF-02 | critère de sortie du sprint 10 | [EXISTANT] — `e2e/performance/mesure.mjs`, `e2e/performance/donnees-performance.sql` ; campagne du 2026-11-27 (révision `496add9`) ; changement archivé `2026-11-27-accelerer-requetes-chaudes` |
| Toute liste de l'API REST qui croît avec les données collectées, importées ou journalisées est paginée : paramètres `page` (à partir de 0) et `size` (50 par défaut, de 1 à 200), réponse `{items, page, size, total}`, tri stable terminé par l'identifiant ; une valeur non entière donne 400 `DONNEE_INVALIDE`. Listes concernées : avis mis à l'écart et événements d'une source, échecs d'import, impacts et inventaire d'un projet, opportunités du profil artiste | PERF-03 | AUD-PER-10 ; ARCH-0059 (Accepté) | [EXISTANT] — `api/ListesPagineesTest`, `commun/PaginationTest`, `chain/ProfilArtisteTest` ; changement archivé `2026-11-27-retenir-importer-et-paginer` |
| Quatre listes sont exceptées du format commun : la recherche (`GET /api/v1/recherche` et `GET /api/v1/vues/{id}/resultats`) rend `page`, `taille` et `elements` ; les alertes (`GET /api/v1/alertes`), les fiches réglementaires (`GET /api/v1/reglementaire/fiches`) et les actualités web (`GET /api/v1/veille-web/actualites`) rendent un tableau d'au plus `limite` éléments (50 par défaut, 200 au plus). La page « Actualités » du portail (`GET /api/v1/actualites`) et le calendrier réglementaire (`GET /api/v1/reglementaire/calendrier`) suivent le format commun | PERF-03 | ARCH-0059 (Accepté), point 5 ; [DÉCISION — porteur du projet, 2026-11-26 et 2026-12-24] | [EXIGENCE] — PERF-03-S6 ; `api/ListesPagineesTest#alertesExcepteesDuFormatPagine`, `api/ParametresPaginationTest#chaqueListePagineeRefuseUnParametreNonEntierEtGardeSesBornes` |
| Les dettes de version d'un espace (`GET /api/v1/radar/espaces/{espaceId}/dettes`, tri fin de support, projet, technologie, identifiant) et la veille par abonnements (`GET /api/v1/me/watch`, tri modification décroissante puis identifiant, impacts lus pour les seuls avis de la page) sont des pages au format de PERF-03 ; un espace dont l'appelant n'est pas membre donne 404 | PERF-04 | AUD-PER-33 ; ARCH-0059 (Accepté) ; rupture de contrat : décision du porteur du projet, 2026-11-29 | [EXISTANT] — `api/DettesEtVeillePagineesTest#perf04S1DettesParPages`, `#perf04S2VeilleParAbonnementsParPages`, `#perf04S4EspaceDUnAutreUtilisateur` ; changement archivé `paginer-listes-restantes` |
| Le décompte par niveau de `get_project_context` est agrégé par la base ; `get_security_alerts` filtré par projet lit au plus le nombre demandé d'impacts actifs, les plus récemment mis à jour (décision du porteur du projet, 2026-11-29) ; un filtre `PROJECT` d'abonnement retient au plus 100 signaux, les plus récemment modifiés | PERF-05 | AUD-PER-33 | [EXISTANT] — `mcp/LecturesBorneesParProjetTest#perf05S1DecompteParNiveauInchange`, `#perf05S2AlertesDUnProjetLimiteesALaLecture`, `#perf05S3FiltreProjetBorne` ; changement archivé `paginer-listes-restantes` |
| Les invitations d'un espace (`GET /api/v1/espaces/{espaceId}/invitations`, administrateur de l'espace, tous états, tri date de création puis identifiant) sont une page au format de PERF-03 ; la réponse est un objet de page, non un tableau | PERF-07 | AUD-PER-41 ; ARCH-0059 (Accepté) ; rupture de contrat | [EXISTANT] — `api/comptes/InvitationsTest#perf07S1InvitationsParPages`, `#perf07S4ReponseAuFormatPage` ; changement archivé le 2026-12-08, [`borner-listes-mcp-et-invitations`](/openspec/changes/archive/2026-12-08-borner-listes-mcp-et-invitations/proposal.md) |
| Le nombre de lectures de la base de `check_dependency` ne dépend pas du nombre d'avis qui touchent le paquet : avis lus en une requête, enrichissements et exploitation des failles rendues lus en une requête | PERF-08 | AUD-PER-40 ; PERF-05 (même famille) | [EXISTANT] — `mcp/VerificationDependanceBorneeTest#perf08S1LecturesIndependantesDuNombreDAvis` ; changement archivé le 2026-12-08, [`borner-listes-mcp-et-invitations`](/openspec/changes/archive/2026-12-08-borner-listes-mcp-et-invitations/proposal.md) |
| L'historique d'une technologie du référentiel (`GET …/standards/historique`, tri modification décroissante puis identifiant) et les suggestions de l'IA d'un espace (`GET …/suggestions`, en attente d'abord, puis les plus récentes, puis identifiant) sont des pages au format de PERF-03 ; la page des suggestions porte en plus `enAttente`, et la réponse d'une décision a le même format | PERF-06 | ARCH-0059 ; [DÉCISION — porteur du projet, 2026-12-01] ; rupture de contrat | [EXISTANT] — `api/ListesRadarPagineesTest#perf06S1HistoriqueParPages`, `#perf06S2EtS3SuggestionsParPages`, `#perf06S4ValeurNonEntiereRefusee` ; changement archivé `appliquer-arbitrages-sprints-2-3` |

## Droits d'accès et restrictions

La campagne s'authentifie avec les comptes du royaume de test du dépôt (`argos-server/src/test/resources/keycloak/argos-realm.json`), jamais avec un secret réel ; elle mesure les opérations sous les mêmes contrôles (RBAC, RLS) que l'IHM.

## Effets de bord observables

- écriture des rapports JSON et Markdown ;
- démarrage puis arrêt de la pile de test locale lancée par la campagne, et d'elle seule.

## Qualités mesurables

| Qualité | Cible | Source | Statut |
|---|---|---|---|
| Latence API et MCP, p95, hors appels externes et IA | < 500 ms | arc42 §8 ; arc42 §10.2 Q-05 ; QS-06 ; PERF-01 | [EXIGENCE] — PERF-01 ; mesure de la recherche seule : p95 = 250 ms le 2026-11-16 (QS-13, [rapport](../architecture/quality/mesure-qs13-recherche.md)) [EXISTANT] ; campagne du 2026-12-01 (révision `0143ea8`) : 17 opérations API et MCP sur 17 dans la cible, `GET /api/v1/me/veille` p95 = 172,3 ms ([rapport](../architecture/quality/mesure-performance-api-mcp.md)) [EXISTANT] |

## Diagrammes

### DF-PERF-1 — Une campagne de mesure

- **Question** : comment une campagne aboutit-elle à un verdict et à un rapport, sans quitter le poste ?
- **Type** : organigramme (flowchart)
- **Portée** : comportement implémenté
- **Exigences** : PERF-01, PERF-02

```mermaid
flowchart TD
    A["Commande dédiée"] --> B["Pile de test locale<br/>et jeu de données de référence"]
    B --> C["Appels mesurés par opération<br/>(API en lecture, outils MCP)"]
    C --> D{"Requête vers un hôte<br/>hors du poste ?"}
    D -- oui --> E["Échec, hôte nommé,<br/>aucun rapport valide"]
    D -- non --> F["p50, p95, max par opération,<br/>opérations exclues listées"]
    F --> G{"Chaque p95 < 500 ms ?"}
    G -- oui --> H["Rapport versionné, code 0"]
    G -- non --> I["Rapport versionné,<br/>opérations « hors cible », code non nul"]
```

La campagne ne mesure que des opérations sans appel externe ni IA : les autres sont listées avec le motif de leur exclusion (PERF-01-S3). Le rapport écrit les paramètres de la campagne (volume, concurrence), fixés par la décision K3 et surchargeables.

### DF-PERF-2 — Une page de dettes de version, de l'API à la base

- **Question** : que traverse la demande d'une page d'une liste paginée, et où chaque refus est-il prononcé ?
- **Type** : UML séquence
- **Portée** : [EXISTANT] — `argos-server/src/main/java/io/argos/api/RadarResource.java` (`dettes`), `argos-server/src/main/java/io/argos/api/DemandePage.java`, `argos-server/src/main/java/io/argos/api/ParametresPagination.java` (`entier`), `argos-server/src/main/java/io/argos/api/security/Access.java` (`member`), `argos-server/src/main/java/io/argos/impact/RadarProjets.java` (`dettes`), `argos-server/src/main/java/io/argos/api/GestionErreurs.java` ; `argos-server/src/test/java/io/argos/api/DettesEtVeillePagineesTest.java`
- **Exigences** : PERF-03, PERF-04

```mermaid
%%{init: {"sequence": {"wrap": true, "width": 120, "actorMargin": 24}}}%%
sequenceDiagram
    actor Membre as Membre de l'espace
    participant Api as RadarResource
    participant Dem as DemandePage
    participant Acc as Access
    participant Rad as RadarProjets
    participant DB as PostgreSQL

    Membre->>Api: GET /api/v1/radar/espaces/{espaceId}/dettes (page, size)
    Api->>Dem: pagination()
    alt page ou size non entier
        Dem-->>Api: DonneeInvalide
        Api-->>Membre: 400 DONNEE_INVALIDE, attribut en cause (PERF-04-S3)
    else valeurs entières ou absentes
        Dem-->>Api: Pagination, page et taille ramenées dans leurs bornes
        Api->>Acc: member(espaceId)
        alt appelant non membre de l'espace
            Acc-->>Api: AccesRefuse NON_MEMBRE
            Api-->>Membre: 404 INTROUVABLE, refus journalisé (PERF-04-S4)
        else membre de l'espace
            Api->>Rad: dettes(compte, espace, pagination)
            Rad->>DB: ouvrir la transaction sous argos_app, compte courant (RLS)
            Rad->>DB: compter les dettes de l'espace
            Rad->>DB: lire la page triée, LIMIT taille OFFSET décalage
            Rad-->>Api: Page.depuis(dettes, pagination, total)
            Api-->>Membre: 200, items, page, size et total (PERF-04-S1)
        end
    end
```

| Étape | Précision | Preuve |
|---|---|---|
| Authentification | une requête sans jeton valide reçoit 401 avant la ressource (politique HTTP `authentifie` sur `/*`) | `argos-server/src/main/resources/application.properties` (`quarkus.http.auth.permission.authentifie`) |
| Ordre des contrôles | les paramètres de page sont lus avant l'appartenance : un non-membre qui envoie `page=abc` reçoit 400, pas 404 | `RadarResource#dettes` |
| Valeur absente ou vide | page 0, taille 50 | `ParametresPagination#entier`, `Pagination.TAILLE_DEFAUT` |
| Valeur entière hors bornes | saturée aux bornes de `int`, puis page négative ramenée à 0 et taille ramenée entre 1 et 200 ; la réponse porte les valeurs appliquées (PERF-03-S2) | `ParametresPagination#entier`, constructeur de `Pagination` |
| Réponses d'erreur | `DonneeInvalide` devient 400 avec `code` et `attribut` ; `AccesRefuse` de motif `NON_MEMBRE` devient 404 `INTROUVABLE` après écriture au journal des refus | `GestionErreurs#donneeInvalide`, `GestionErreurs#accesRefuse` |
| Cloisonnement | `ContexteBase` pose `SET LOCAL ROLE argos_app` et le compte courant : la politique RLS de `dette_version` s'applique en plus du filtre `workspace_id` | `argos-server/src/main/java/io/argos/commun/ContexteBase.java`, `RadarProjets#dettes` |
| Tri stable | fin de support, nom du projet, clé de la technologie, puis identifiant | `RadarProjets#dettes` |
| Total | compté par une requête distincte de la lecture de la page, dans la même transaction | `RadarProjets#dettes` |

Toutes les listes au format commun suivent ce trajet : la ressource lit `DemandePage` par `@BeanParam`, contrôle l'appelant, puis passe une `Pagination` au module propriétaire, qui rend une `Page`. Les dettes de version sont prises pour exemple parce qu'elles portent les deux refus (400 et 404) ; une liste réservée à un rôle, comme les invitations d'un espace (PERF-07), ajoute le 403 du rôle insuffisant entre le 404 et la lecture.

### DF-PERF-3 — Demande de page et page rendue

- **Question** : quels types portent la pagination commune, et quels invariants garantissent le format `{items, page, size, total}` ?
- **Type** : UML classes
- **Portée** : [EXISTANT] — `argos-server/src/main/java/io/argos/commun/Pagination.java`, `argos-server/src/main/java/io/argos/commun/Page.java`, `argos-server/src/main/java/io/argos/api/DemandePage.java`, `argos-server/src/main/java/io/argos/api/ParametresPagination.java`, `argos-server/src/main/java/io/argos/commun/DonneeInvalide.java`, `argos-server/src/main/java/io/argos/catalog/standard/LecturesReferentiel.java` (`PageSuggestions`) ; `argos-server/src/test/java/io/argos/commun/PaginationTest.java`, `argos-server/src/test/java/io/argos/api/ParametresPaginationUnitaireTest.java`
- **Exigences** : PERF-03, PERF-06

```mermaid
classDiagram
    class DemandePage {
        ~String page
        ~String taille
        +pagination() Pagination
    }
    class ParametresPagination {
        <<utility>>
        +pagination(page, taille) Pagination
        +entier(valeur, attribut, defaut) int
    }
    class Pagination {
        <<record>>
        +int page
        +int taille
        +decalage() long
    }
    class Page~T~ {
        <<record>>
        +List~T~ items
        +int page
        +int size
        +long total
        +depuis(items, pagination, total) Page~T~
        +extraire(tous, pagination) Page~T~
        +convertir(conversion) Page~R~
    }
    class PageSuggestions {
        <<record>>
        +long enAttente
    }
    class DonneeInvalide {
        +code
        +attribut
    }

    DemandePage ..> ParametresPagination : délègue la lecture
    ParametresPagination ..> Pagination : crée
    ParametresPagination ..> DonneeInvalide : lève si non entier
    Page ..> Pagination : reprend page et taille appliquées
    PageSuggestions ..> Pagination : reprend page et taille appliquées
    PageSuggestions .. Page : mêmes champs, sans héritage
```

| Invariant | Règle | Preuve |
|---|---|---|
| Page | à partir de 0 ; une valeur négative vaut 0 | constructeur de `Pagination`, `PaginationTest#pageNegativeRameneeAZero` |
| Taille | 50 par défaut, de 1 à 200 ; hors bornes, ramenée à la borne la plus proche | `Pagination.TAILLE_DEFAUT`, `TAILLE_MIN`, `TAILLE_MAX`, `PaginationTest#tailleRameneeDansLesBornes` |
| Décalage | `page × taille` calculé en `long` : la page la plus lointaine ne déborde pas | `Pagination#decalage`, `PaginationTest#decalageSansDepassementDEntier` |
| Valeur non entière | refusée par `DonneeInvalide` (`DONNEE_INVALIDE`, attribut `page` ou `size`), jamais par une conversion JAX-RS qui donnerait 404 | `ParametresPagination#entier` |
| Page rendue | porte la page et la taille appliquées, pas celles demandées ; `items` est une copie immuable | `Page#depuis`, `PaginationTest#pageReprendLaDemandeAppliquee`, `#pageImmuableEtConvertible` |
| Noms JSON | `items`, `page`, `size`, `total` sont les noms des composants du record ; le paramètre de requête de la taille s'appelle `size` | `Page`, `ParametresPagination.TAILLE` |
| Page des suggestions | `PageSuggestions` reprend les quatre champs et ajoute `enAttente` (PERF-06) ; c'est un record distinct, sans lien d'héritage avec `Page` | `LecturesReferentiel.PageSuggestions` |

`Pagination` et `Page` vivent dans `commun`, que tout module peut employer ; la lecture des paramètres HTTP reste dans `api`. `Page.extraire` sert une liste bornée en amont dont le filtre final s'applique hors de la base. La recherche (`page`, `taille`, `elements`) et les listes bornées par `limite` gardent leur propre format (PERF-03-S6, « Règles métier »).

## Critères d'acceptation

- Scénarios `PERF-01-S1` à `PERF-08-S1` de la spec de référence (PERF-02-S4, PERF-03-S5, PERF-03-S6 et PERF-04-S5 compris ; PERF-07 et PERF-08 : changement [`borner-listes-mcp-et-invitations`](/openspec/changes/archive/2026-12-08-borner-listes-mcp-et-invitations/proposal.md), archivé le 2026-12-08).
- QS-06 (« API p95 < 500 ms ») du registre `/docs/architecture/quality/scenarios.md`.

## Interprétations introduites par un changement

Choix du changement `automatiser-chaine-veille` :

- P-9 : script Node sans dépendance, commande `npm --prefix e2e run test:performance`, rapports dans `e2e/resultats/performance/` et `docs/architecture/quality/` [EXISTANT — `e2e/package.json`, `e2e/performance/mesurer-p95.mjs`] ;
- une opération mesurée au-dessus de la cible rend la campagne en échec (code de sortie non nul), sans bloquer le build par défaut [EXISTANT — `e2e/performance/mesure.test.mjs`, rapport du 2026-11-19 : code 1].

## Écarts constatés

- Campagne : `e2e/performance/mesurer-p95.mjs` (exécution), `e2e/performance/mesure.mjs` (garde réseau, centiles, verdict, rapports), `e2e/performance/donnees-performance.sql` (jeu de données paramétré), commande `npm --prefix e2e run test:performance` ; tests `node --test "e2e/performance/*.test.mjs"` (Node 24 n'accepte pas un dossier comme argument de `node --test`) [EXISTANT].
- Mesures datées de `GET /api/v1/me/veille` : le 2026-11-19 (révision `fbb04c9`, code du volet C, script de campagne non encore validé dans Git au moment de la mesure ; aucun rapport JSON versionné de cette exécution), p50 = 511 ms et p95 = 618 ms, hors cible, les quinze autres opérations sous 230 ms ; le 2026-11-19 sur la branche intégrée (révision `7c5b9d7`, volets A, B et C réunis, serveur démarré par la campagne, synchronisation horaire, import quotidien et IA désactivés), p50 = 509,3 ms et p95 = 533,8 ms, hors cible, les quinze autres opérations avec un p95 de 15,1 à 129,6 ms, code de sortie 1 ([rapport JSON](/e2e/resultats/performance/rapport-2026-11-19.json)). L'optimisation de « Ma veille » relève du changement `optimiser-ma-veille` [DÉCISION K2, 2026-11-19].
- Lecture de `GET /api/v1/me/veille` (exigence PRF-07 de `profils-veille`, changement archivé [`optimiser-ma-veille`](/openspec/changes/archive/2026-11-20-optimiser-ma-veille/proposal.md)) : lecture groupée des signaux des avis et index `project_impact_recents` (migration V21). Mesure du 2026-11-20 sur une pile de diagnostic équivalente (PostgreSQL 18 jetable sur le port 55433, jeu K3, 200 appels, 4 clients, même protocole que la campagne) : p95 = 531,6 et 536,4 ms sur `lot19/base`, 60,1 à 82,7 ms avec la correction, réponse identique octet pour octet ([conception](/openspec/changes/archive/2026-11-20-optimiser-ma-veille/design.md)). Campagne de référence du 2026-11-20 (révision `7e5e36d`) : `GET /api/v1/me/veille` p50 = 63,3 ms, p95 = 85 ms ; les seize opérations mesurées sont dans la cible, p95 de 18,1 à 176,5 ms ; code de sortie 0 ; PERF-01-S1 est constaté ([rapport JSON](/e2e/resultats/performance/rapport-2026-11-20.json)).
- Jeu de référence [DÉCISION K3, 2026-11-19] : 20 projets × 100 composants, 1 000 avis, 20 000 impacts dans un espace ; 200 appels par opération après 20 d'échauffement ; 4 clients simultanés ; surchargeables par `ARGOS_PERF_PROJETS`, `ARGOS_PERF_COMPOSANTS`, `ARGOS_PERF_SIGNAUX`, `ARGOS_PERF_APPELS`, `ARGOS_PERF_ECHAUFFEMENT`, `ARGOS_PERF_CONCURRENCE`. La campagne charge aussi un espace volumineux sans membre de la campagne (`ARGOS_PERF_PROJETS_VOLUMINEUX`, 500 par défaut, soit 500 000 impacts résolus ou écartés) et le petit espace de `bob` (`ARGOS_PERF_IMPACTS_PETIT_ESPACE`, 150 par défaut) [EXISTANT — `e2e/performance/mesure.mjs`].
- Le [rapport Markdown](../architecture/quality/mesure-performance-api-mcp.md) porte la seule dernière campagne : les chiffres datés des campagnes précédentes cités dans cette fiche n’y figurent pas.
- Sept outils MCP sur huit sont mesurés. `explain_change`, qui rédige son explication sans appeler de modèle (`mcp/OutilsSecurite`), relève de PERF-01 et n'est pas mesuré : le motif d'exclusion inscrit par `e2e/performance/mesure.mjs` (« consultation sans IA ») et repris par le [rapport de mesure](../architecture/quality/mesure-performance-api-mcp.md) le dit ; `rapport-2026-12-01.json`, produit par une version antérieure de ce script, porte encore le motif « synthèse d'un changement par le modèle d'IA » [DÉCISION — porteur du projet, 2026-12-05 ; sa mesure reste à faire]. La limite de débit MCP (60 requêtes par minute en développement) est relevée pour la campagne par `ARGOS_MCP_DEBIT_REQUETES_PAR_MINUTE`, comme dans le profil de test.
- `GET /api/v1/me/veille` suit le format de page commun (PRF-09, PRF-10).
- [DÉCISION — porteur du projet, 2026-12-01] La politique de cloisonnement reste évaluée ligne par ligne sur les grandes listes. Une lecture est retravaillée (requête, index) quand une mesure dépasse sa cible ; changer la politique relève d'SEC-0055.
- Campagne des pages profondes de « Ma veille » avec avis longs, 2026-12-06 (`node e2e/performance/pages-profondes.mjs`, changement [`fiabiliser-ma-veille`](/openspec/changes/archive/2026-12-06-fiabiliser-ma-veille/tasks.md), tâche 3.1 ; [rapport JSON](/e2e/resultats/performance/pages-profondes-2026-12-06.json)) : 1 000 avis aux résumés Markdown de plus de 20 000 caractères et 1 000 fiches validées. Avec le texte réduit enregistré (V37) et lu à la longueur de l'extrait, p95 de 91,7 à 185,2 ms pour les pages de 50 avis, 424,2 et 428,3 ms pour les pages de 200 avis, de 53,5 à 113,3 ms pour les pages de fiches : toutes dans la cible.

## Questions ouvertes

Aucune : Q-PERF-3 (`explain_change` dans la campagne) est tranchée, voir « Écarts constatés ».

## Traçabilité

| Exigence | Scénarios | Conception / diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| PERF-01 | PERF-01-S1, PERF-01-S2, PERF-01-S3 | design.md D8, DC-8 ; DF-PERF-1 | 3.6, 3.7 | campagne du 2026-11-20 (S1 constaté : seize opérations dans la cible, code 0 ; [rapport JSON](/e2e/resultats/performance/rapport-2026-11-20.json)) ; campagne du 2026-11-19 (S2 constaté : une opération hors cible, code 1) ; `e2e/performance/mesure.test.mjs` (S2, S3) |
| PERF-02 | PERF-02-S1, PERF-02-S2, PERF-02-S3 | design.md D8, DC-8 ; DF-PERF-1 | 3.6, 3.7 | `e2e/performance/mesure.test.mjs` (S1 à S3) ; rapport JSON du 2026-11-19 (`e2e/resultats/performance/rapport-2026-11-19.json`) |
| PERF-02 (modifiée) | PERF-02-S4 | `2026-11-27-accelerer-requetes-chaudes` D10 | 7.1 | `e2e/performance/mesure.test.mjs` ; campagne du 2026-11-27 (révision `496add9`) : dix-sept opérations dans la cible, code de sortie 0 ; [rapport JSON](/e2e/resultats/performance/rapport-2026-11-27.json) |
| PERF-03 | S1 à S5 | `2026-11-27-retenir-importer-et-paginer` design.md D6 | 1.1, 4.3, 6.1 à 6.4 | `api/ListesPagineesTest`, `commun/PaginationTest`, `chain/ProfilArtisteTest` |
| PERF-03 (modifiée) | S6 | `ecrire-exceptions-au-format-pagine` design.md D1 | 1.1, 1.2 | `api/ListesPagineesTest#alertesExcepteesDuFormatPagine` |
| PERF-04 | S1 à S5 | `paginer-listes-restantes` design.md D1, D2 | 2.1 à 2.4 | `api/DettesEtVeillePagineesTest` ; `argos-ui/tests/vues/radar.spec.ts` ; `e2e/tests/accessibilite-ecrans.spec.ts` (PERF-04-S5 : 51 dettes en deux pages dans le radar, audit d'accessibilité) |
| PERF-05 | S1 à S4 | `paginer-listes-restantes` design.md D3, D4 | 3.1 à 3.4 | `mcp/LecturesBorneesParProjetTest`, `mcp/CloisonnementMcpTest` |
| PERF-06 | S1 à S4 | `appliquer-arbitrages-sprints-2-3` design.md D1 à D3 | 1.1, 1.2 | `api/ListesRadarPagineesTest`, `chain/RadarStandardsTest` ; `argos-ui/tests/vues/radar.spec.ts` ; `e2e/tests/accessibilite-ecrans.spec.ts` (PERF-06-S2 : 51 suggestions en attente en deux pages, audit d'accessibilité) |
| PERF-07 | S1, S2, S4 (S3 inchangé) | `borner-listes-mcp-et-invitations` design.md D3 | 2.1, 2.2 | `api/comptes/InvitationsTest` ; `workspace/EspacesServiceTest` (S3) ; `api/comptes/ContratOpenApiTest` |
| PERF-08 | S1 | `borner-listes-mcp-et-invitations` design.md D1, DC-1 | 1.1 | `mcp/VerificationDependanceBorneeTest` (`perf08S1LecturesIndependantesDuNombreDAvis`) |

Matrice détaillée : [`tasks.md` du changement](/openspec/changes/archive/2026-11-20-automatiser-chaine-veille/tasks.md#matrice-de-traçabilité).
