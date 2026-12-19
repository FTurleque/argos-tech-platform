---
id: ARCH-0059
title: "Surfaces exposées : API paginée au format unique, MCP en lecture seule"
domain: architecture
rules: false
---

# Surfaces exposées : API paginée au format unique, MCP en lecture seule

- **Statut** : Accepté
- **Date** : 2026-12-19
- **Décideurs** : porteur du projet (consolidation validée le 2026-12-19, sens des décisions inchangé) ; décisions d'origine : ADR-0014 (acceptation du 2026-11-24, proposition du 2026-09-27), ADR-0040 (acceptation du 2026-11-29, proposition du 2026-11-26)
- **Remplace** : [ADR-0014](archive/0014-mcp-readonly-streamable-http.md), [ADR-0040](archive/0040-pagination-des-listes-de-l-api.md)
- **Remplacé par** : —
- **Précise** : arc42 [§8.10](../arc42/08-concepts-transverses.md#810-performance) (pagination des collections)

## Context

ARGOS expose deux surfaces : l'API REST, lue par l'IHM, le desktop et les clients tiers, et un serveur MCP, lu depuis Claude Code et les IDE.

- Trois formats de liste coexistent dans l'API REST :
  - `page`/`size` → `{items, page, size, total}` : projets, composants d'un projet, impacts d'un signal (50 par défaut, 200 au plus) ;
  - `page`/`taille` → `{elements, page, taille, total, message}` : recherche (100 au plus) ;
  - `limite` → tableau : alertes, fiches réglementaires, actualités web.
- D'autres listes sont renvoyées en entier. Leur taille croît avec les données collectées, importées ou journalisées : avis mis à l'écart, événements d'exploitation, échecs d'import, impacts d'un projet, inventaire d'un projet, opportunités (audit du 2026-11-21, AUD-PER-10, AUD-PER-18).
- L'IHM lit déjà le premier format (`PageImpactsApi`, pages de projets et de composants).
- La lecture des paramètres (`api.ParametresPagination`) refuse une valeur non entière par une réponse 400 `DONNEE_INVALIDE` plutôt que par le 404 d'une conversion JAX-RS.
- Les informations d'ARGOS doivent être consultables depuis Claude Code et les IDE sans exposer de capacité de modification au MVP.

### Critères de décision

1. Un seul format pour toute liste paginée, que l'IHM, le desktop et un client tiers lisent de la même façon.
2. Aucune liste non bornée renvoyée par l'API.
3. Coût de migration des listes paginées existantes et de l'IHM.
4. Mémoire bornée sur le NAS ([GEN-0026](GEN-0026-hebergement-synology.md)).
5. Compatibilité avec les clients MCP modernes.
6. Authentification et autorisation d'entreprise.
7. Faible complexité d'exploitation.
8. Aucun effet de bord au MVP.

### Alternatives

Pagination :

- **Curseur sur la clé de tri** — pages stables sous insertion et coût constant en profondeur, mais romprait les trois listes paginées et l'IHM, sans total ni accès direct à une page. Coût moyen.
- **Statu quo, un format par liste** — chaque client apprend chaque format et les listes non bornées restent.

MCP :

- **Serveur MCP séparé ou transport historique HTTP+SSE** — isolement plus fort, mais déploiement supplémentaire et duplication potentielle des politiques d'accès.

## Decision

### API : pagination par décalage au format unique

1. Les paramètres de requête sont `page` (entier à partir de 0, 0 par défaut ; une valeur négative vaut 0) et `size` (50 par défaut ; ramenée dans [1, 200]). Une valeur non entière donne 400 `DONNEE_INVALIDE`, l'attribut en cause étant le nom du paramètre.
2. La réponse est un objet portant `items` (éléments de la page), `page` et `size` appliqués, `total` (nombre d'éléments de la liste). Une liste peut ajouter des champs qui la décrivent ; elle ne renomme ni ne retire les quatre champs communs.
3. Le tri est propre à chaque liste, stable, terminé par l'identifiant. Un journal se lit du plus récent au plus ancien.
4. Toute liste dont la taille croît avec les données collectées, importées ou journalisées est paginée. Une liste bornée par la configuration (catalogue, espaces de l'appelant, membres, abonnements, vues, sources) ne l'est pas. `GET /api/v1/me/veille` est une liste au sens de cette décision.
5. Le code partagé est `io.argos.commun.Pagination` (bornes, décalage) et `io.argos.commun.Page<T>` ([ARCH-0053](ARCH-0053-serveur-monolithe-modulaire-noyau-commun-traitements-de-fond.md)) ; la lecture REST passe par `io.argos.api.ParametresPagination.pagination`.
6. Exceptions conservées (décisions du porteur du projet, 2026-11-26) : la recherche garde son format (`page`, `taille`, `elements`) ; les listes d'alertes, de fiches réglementaires et d'actualités web gardent le paramètre `limite`. Elles sont écartées de la conséquence « toutes les listes paginées de la même façon » et de la revue de `/q/openapi`.

### MCP : module intégré, lecture seule, Streamable HTTP

7. Le MVP expose un **module MCP intégré**, en **lecture seule**, via **Streamable HTTP**.
8. L'authentification s'appuie sur OAuth/OIDC et les droits sont identiques à ceux du portail.
9. Les outils sont bornés et auditables ; ils réutilisent les contrats métier du monolithe.

Périmètre : routes `GET` de collection de l'API REST, module `mcp` et son exposition. Hors périmètre : le format de la recherche et les listes à `limite` (point 6).

## Do's and Don'ts

### Do

- Paginer toute liste qui croît avec les données collectées, importées ou journalisées, en `page`, `size` et `{items, page, size, total}`.
- Lire `page` et `size` par `io.argos.api.ParametresPagination` et refuser une valeur non entière par 400 `DONNEE_INVALIDE`.
- Terminer le tri de chaque liste par l'identifiant.
- Garder les outils MCP en consultation seule et sous les mêmes droits que le portail.

### Don't

- Ne pas renommer ni retirer `items`, `page`, `size`, `total` dans une liste paginée.
- Ne pas renvoyer une liste non bornée par la configuration sans la paginer.
- Ne pas paginer une liste bornée par la configuration.
- Ne pas exposer d'outil MCP de modification au MVP.
- Ne pas déployer de serveur MCP séparé ni de transport HTTP+SSE historique.

## Consequences

### Positive

- Un client lit toutes les listes paginées de la même façon.
- Aucune réponse ne grossit avec l'historique.
- L'IHM et les IDE accèdent aux standards, alertes et contextes projet par une surface d'action réduite.
- La politique d'accès est unifiée entre portail et MCP.

### Negative

- Rupture de contrat pour chaque liste qui rendait un tableau.
- Un `count(*)` par page ; une insertion pendant la lecture décale les pages.
- Le MCP exige des tests spécifiques, dont la prompt injection indirecte, et dépend de l'évolution de la spécification MCP.

### Risks

- La pagination par décalage convient à des tables bornées par la conservation des données ([DATA-0056](DATA-0056-conservation-et-purge-des-donnees-journalisees.md)).

## Compliance and Enforcement

### Automated Enforcement

- `argos-server/src/test/java/io/argos/api/ParametresPaginationUnitaireTest.java` : lecture des paramètres (valeur non entière refusée avec l'attribut, valeur absente ou vide au défaut, saturation).
- `argos-server/src/test/java/io/argos/api/ParametresPaginationTest.java` : câblage de la lecture commune dans chaque liste paginée (400 `DONNEE_INVALIDE`, bornes propres à chaque liste, contrat OpenAPI).
- `argos-server/src/test/java/io/argos/api/OpenApiContractTest.java` : le schéma de la veille par profils expose `items`, `page`, `size`, `total`.
- `argos-server/src/test/java/io/argos/api/ContratClientIhmTest.java` et `argos-ui/tests/contrat-api.test.mjs` : l'instantané `argos-ui/src/api/openapi.json` est identique au document servi par `/q/openapi` et l'IHM vérifie chacun de ses appels sur lui.
- `argos-ui/tests/pagination.test.mjs` : nombre de pages partagé par les listes paginées de l'IHM.
- `argos-server/src/test/java/io/argos/mcp/ContratOutilsMcpTest.java` : seuls des outils de consultation sont proposés (`readOnlyHint`), schémas d'entrée et de sortie publiés, outil d'écriture inconnu refusé.
- `argos-server/src/test/java/io/argos/mcp/CouvertureOutilsMcpTest.java` : la matrice des outils MCP couvre chaque outil et chaque argument d'identifiant.
- `argos-server/src/test/java/io/argos/mcp/AuthentificationMcpTest.java` (jeton OIDC), `CloisonnementMcpTest.java` (aucune fuite de périmètre sous RLS), `LimiteDebitMcpTest.java` (limitation de débit et journal des appels), `ContenuExterneMcpTest.java` (contenu externe balisé et tronqué).

### Manual Enforcement

- La revue de `/q/openapi` vérifie qu'aucune opération `GET` de collection n'existe sans `page` et `size`, hors listes bornées par la configuration et exceptions du point 6.
- La revue vérifie que chaque liste nouvelle a un tri stable terminé par l'identifiant et un test d'intégration (page par défaut, pages disjointes).
- La revue vérifie qu'un outil MCP nouveau ou modifié reste en lecture seule et sous les droits du portail.

## References

- Exigences : PERF-03, PERF-04, PERF-05, PRF-09, PRF-10 (pagination) ; F10 (MCP)
- Scénarios qualité : arc42 §10 ; p95 < 500 ms hors IA ; refus inter-workspace journalisé
- Changement OpenSpec : `openspec/changes/archive/2026-11-27-retenir-importer-et-paginer/design.md` (D6)
- Fichiers source : `argos-server/src/main/java/io/argos/commun/Pagination.java`, `argos-server/src/main/java/io/argos/commun/Page.java`, `argos-server/src/main/java/io/argos/api/ParametresPagination.java`
- Vues arc42 : [§8.10](../arc42/08-concepts-transverses.md#810-performance), `arc42/08-concepts-transverses.md`
- Remplace : [ADR-0014](archive/0014-mcp-readonly-streamable-http.md), [ADR-0040](archive/0040-pagination-des-listes-de-l-api.md)
