---
id: ARCH-0059
title: "Surfaces exposées : API paginée au format unique, MCP en lecture seule"
domain: architecture
rules: false
---

# Surfaces exposées : API paginée au format unique, MCP en lecture seule

## Context

ARGOS expose deux surfaces : l'API REST, lue par l'IHM, le desktop et les clients tiers, et un serveur MCP, lu depuis Claude Code et les IDE.

L'audit du 2026-11-21 relève dans l'API trois formats de liste différents (`page`/`size`, `page`/`taille`, `limite`) et des listes renvoyées en entier, dont la taille croît avec les données collectées ou journalisées (AUD-PER-10, AUD-PER-18). Le NAS a une mémoire limitée ([GEN-0026](GEN-0026-hebergement-synology.md)). Côté MCP, la veille doit être consultable depuis un IDE sans donner de moyen de la modifier.

### Critères de décision

1. Aucune liste non bornée (critère décisif pour l'API).
2. Un seul format de page pour tous les clients, au moindre coût de migration.
3. Aucun effet de bord par le MCP (critère décisif pour le MCP).
4. Mêmes droits que le portail, par OIDC, compatibles avec les clients MCP modernes.
5. Aucun service de plus à exploiter.

### Alternatives

- **Pagination par curseur** — pages stables sous insertion et coût constant en profondeur, mais rupture des listes paginées et de l'IHM, sans total ni accès direct à une page. Étudiée à l'époque (ADR-0040).
- **Un format par liste** — chaque client apprend chaque format, et les listes non bornées restent. Étudiée à l'époque (ADR-0040).
- **Serveur MCP séparé, ou transport HTTP+SSE historique** — meilleur isolement, mais un déploiement de plus et des règles d'accès copiées. Étudiée à l'époque (ADR-0014).

## Decision

**Statut : acceptée (2026-12-19).** Porteur du projet ; consolide ADR-0014 (2026-11-24) et ADR-0040 (2026-11-29).

L'API pagine par décalage, dans le format que l'IHM lit déjà. Le MCP est un module du serveur, en lecture seule.

**API**

1. Une page se demande par `page` (à partir de 0) et `size` (50 par défaut, de 1 à 200). Une valeur non entière donne 400 `DONNEE_INVALIDE`.
2. La réponse porte `items`, `page`, `size` et `total`. Une liste peut ajouter des champs, jamais renommer ni retirer ces quatre-là.
3. Le tri de chaque liste est stable et se termine par l'identifiant.
4. Toute liste qui croît avec les données collectées, importées ou journalisées est paginée. Une liste bornée par la configuration ne l'est pas.
5. Exceptions décidées le 2026-11-26 : la recherche garde `page`, `taille`, `elements` ; les alertes, les fiches réglementaires et les actualités web gardent `limite`.

**MCP**

6. Le module `mcp` expose des outils de consultation par Streamable HTTP.
7. L'accès passe par OIDC, avec les droits du portail et les mêmes services métier. Chaque appel est borné et journalisé.

Périmètre : routes `GET` de collection et module `mcp`. Hors périmètre : le format des listes citées au point 5.

## Do's and Don'ts

### Do
- Lire les paramètres par `api.ParametresPagination` et rendre une `commun.Page<T>`.
- Déclarer chaque outil MCP avec `readOnlyHint`, sous les droits de l'appelant.

### Don't
- Ne pas renvoyer une liste qui croît sans la paginer.
- Ne pas paginer une liste bornée par la configuration.
- Ne pas exposer un outil MCP qui écrit, ni une donnée que le portail refuserait.

## Consequences

### Positive
- Un client lit toutes les listes paginées de la même façon, et aucune réponse ne grossit avec l'historique.
- Les IDE accèdent à la veille par une surface d'action réduite, sous une seule politique d'accès.

### Negative
- Chaque liste qui rendait un tableau change de contrat.
- Une page coûte un `count(*)`, et une insertion pendant la lecture décale les pages.
- Le MCP demande ses propres tests, dont l'injection d'instructions par un contenu collecté.

### Risks
- Le décalage ne convient qu'à des tables bornées par la conservation ([DATA-0056](DATA-0056-conservation-et-purge-des-donnees-journalisees.md)). Une liste trop lente en profondeur rouvre le choix du curseur.
- La spécification MCP évolue : une montée de version se vérifie avec les clients visés.

### Réversibilité
Changer le format de page casse tous les clients, dont les postes desktop déjà installés. Le module MCP se désactive sans effet sur l'API.

## Compliance and Enforcement

### Automated Enforcement
- `argos-server/src/test/java/io/argos/api/ParametresPaginationTest.java` et `ParametresPaginationUnitaireTest.java` (même dossier) : lecture des paramètres et bornes de chaque liste.
- `argos-server/src/test/java/io/argos/api/ContratClientIhmTest.java`, `argos-ui/tests/contrat-api.test.mjs` : contrat OpenAPI et appels de l'IHM.
- `argos-server/src/test/java/io/argos/mcp/` : outils en lecture seule (`ContratOutilsMcpTest`), couverture (`CouvertureOutilsMcpTest`), jeton (`AuthentificationMcpTest`), cloisonnement (`CloisonnementMcpTest`), débit (`LimiteDebitMcpTest`), contenu externe (`ContenuExterneMcpTest`).

### Manual Enforcement
- La revue de `/q/openapi` vérifie qu'aucune collection qui croît n'échappe à `page` et `size`, et qu'une liste nouvelle a un tri terminé par l'identifiant.
- La revue vérifie qu'un outil MCP reste en lecture seule et sous les droits du portail.

## References

- Changement OpenSpec : [`retenir-importer-et-paginer`](/openspec/changes/archive/2026-11-27-retenir-importer-et-paginer/design.md) (D6) ; exigences PERF-03 à PERF-05, PRF-09, PRF-10
- Vues arc42 : [§8.4 Interfaces](../arc42/08-concepts-transverses.md#84-interfaces-et-versionnement), [§8.10 Performance](../arc42/08-concepts-transverses.md#810-performance)
- Étude ou PR : [audit du 2026-11-21](../../project/audits/2026-11-21/findings.md)
- Remplace : [ADR-0014](../../project/history/adr/0014-mcp-readonly-streamable-http.md), [ADR-0040](../../project/history/adr/0040-pagination-des-listes-de-l-api.md) · Remplacé par : —
