# Tâches : borner la vérification MCP d'une dépendance et paginer les invitations d'un espace

<!--
Sprint 4 (AUD-PER-40, AUD-PER-41). Aucune migration Flyway, aucun ADR.
Constats : /docs/audit/2026-12-05/findings.md.
-->

## 1. check_dependency borné et groupé (AUD-PER-40)

- [x] 1.1 Écrire le test de PERF-08-S1 (nombre de requêtes de `check_dependency` à 5 puis 50 avis du paquet, avec enrichissements) puis grouper les lectures (design.md D1 : avis par `SignalQueries.findAll`, enrichissements et indicateurs d'exploitation des avis rendus en une lecture chacun) — couvre PERF-08-S1 — vérification : le test échoue avant (requêtes proportionnelles au nombre d'avis) et passe après ; `mcp/OutilsConsultationMcpTest` passe sans modification
- [x] 1.2 Écrire d'abord les tests de MCP-09-S1 (51 failles, une seule affectée placée en dernier dans l'ordre des identifiants) et MCP-09-S4 (ordre : affectées puis à vérifier, chacune par gravité décroissante puis identifiant), puis trier, borner à 50 failles, ajouter `totalFailles` et `tronquee`, faire compter toutes les failles par la phrase de constat (design.md D2, RB-1 à RB-3) ; borne de 50 citée dans la description de l'outil — constat AUD-PER-40 ; Q-1 et Q-2, décision du porteur du projet, 2026-12-05 — couvre MCP-09-S1 à S4 — vérification : tests de S1 et S4 en échec avant le code (toutes les failles rendues, sans total), verts après ; `mcp/ContratOutilsMcpTest` adapté et vert
- [x] 1.3 Fiche `/docs/specifications/serveur-mcp.md` (règle de `check_dependency` : borne, ordre, total, troncature ; MCP-09 [PROPOSITION] `borner-listes-mcp-et-invitations` ; borne de 50 failles et ordre décidés par le porteur du projet, 2026-12-05) et `/docs/specifications/performance-api-mcp.md` (PERF-08, traçabilité) — vérification : `node scripts/verifier-docs.mjs` sans erreur

## 2. Invitations d'un espace paginées (AUD-PER-41)

- [x] 2.1 Écrire dans `api/comptes/InvitationsTest` les cas PERF-07-S1, S2 et S4 (60 invitations de tous états), puis paginer `EspacesService.invitations` et `EspacesResource.invitations` (design.md D3, `Page<Invitation>`, `ParametresPagination`) ; `EXPLAIN` de la page employant `invitation_espace_idx` — couvre PERF-07-S1, S2, S4 — vérification : tests en échec avant (tableau de 60), verts après ; `workspace/EspacesServiceTest` (PERF-07-S3, cas `:97`) et `api/comptes/MatriceRolesTest` verts
- [x] 2.2 Régénérer l'instantané `argos-ui/src/api/openapi.json` — couvre PERF-07-S4 — vérification : `api/comptes/ContratOpenApiTest`, `ContratClientIhmTest` et `npm --prefix argos-ui test` verts
- [x] 2.3 Fiches `/docs/specifications/performance-api-mcp.md` (PERF-07, règle « listes paginées ») et `/docs/specifications/comptes-acces.md:61` (forme de la liste des invitations, renvoi à PERF-07 ; question ouverte de la conservation des invitations closes, renvoyée à plus tard par le porteur du projet le 2026-12-05, Q-3 de ce changement, AUD-PER-41) ; arc42 §8.10 (`/docs/architecture/arc42/08-concepts-transverses.md`, listes paginées) ; note de version de la rupture dans `/docs/deploiement/synology-et-pc.md` — vérification : `node scripts/verifier-docs.mjs` sans erreur

## 3. Vérifications d'intégration

- [x] 3.1 Valider le changement et vérifier que MCP-09, PERF-07 et PERF-08 restent libres dans les autres changements actifs (`grep -r "MCP-09\|PERF-07\|PERF-08" openspec/changes`) — vérification : `openspec validate borner-listes-mcp-et-invitations --strict` réussit ; aucun autre changement ne porte ces identifiants
- [x] 3.2 CI locale serveur (`mvn -B -f argos-server/pom.xml clean verify`), IHM (`npm --prefix argos-ui test`, `run typecheck`), outils (`node scripts/verifier-docs.mjs`, `verifier-configuration.mjs`) et `archgate check` — vérification : tout est vert

## Matrice de traçabilité

| Exigence | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| MCP-09 | MCP-09-S1 | D2, RB-1 à RB-3, DC-1 | 1.2 | `mcp/VerificationDependanceBorneeTest` (51 failles) | prouvée |
| MCP-09 | MCP-09-S2 | D2, RB-1 | 1.2 | `mcp/VerificationDependanceBorneeTest` (paquet sous la borne) | prouvée |
| MCP-09 | MCP-09-S3 | D2 | 1.2 | `mcp/VerificationDependanceBorneeTest` (dépendance inconnue) ; `mcp/ContratOutilsMcpTest` | prouvée |
| MCP-09 | MCP-09-S4 | D2, RB-3 | 1.2 | `mcp/VerificationDependanceBorneeTest` (ordre d'une réponse tronquée) | prouvée |
| PERF-08 | PERF-08-S1 | D1, DC-1 | 1.1 | `mcp/VerificationDependanceBorneeTest` (comptage des instructions SQL à 5 puis 50 avis) | prouvée |
| PERF-07 | PERF-07-S1 | D3 | 2.1 | `api/comptes/InvitationsTest` | prouvée |
| PERF-07 | PERF-07-S2 | D3 | 2.1 | `api/comptes/InvitationsTest` | prouvée |
| PERF-07 | PERF-07-S3 | D3 | 2.1 | `workspace/EspacesServiceTest` (`:97`), `api/comptes/MatriceRolesTest` | prouvée |
| PERF-07 | PERF-07-S4 | D3, « Contrats d'interface » | 2.1, 2.2 | `api/comptes/InvitationsTest`, `api/comptes/ContratOpenApiTest` | prouvée |

## Preuves

- 2026-12-07 : `mvn -B -f argos-server/pom.xml clean verify` : BUILD SUCCESS (tests, PMD, seuils JaCoCo). Les nouveaux tests ont d'abord échoué sur l'ancien code : MCP-09-S1 (`51` rendues au lieu de `50`), PERF-08-S1 (nombre d'instructions différent à 5 et à 50 avis), MCP-09-S2 et S3 (champs `totalFailles` et `tronquee` absents).
- 2026-12-07 : `openspec validate borner-listes-mcp-et-invitations --strict` réussit ; MCP-09, PERF-07 et PERF-08 ne figurent dans aucun autre changement actif.
- 2026-12-07 : `node scripts/verifier-docs.mjs`, `verifier-nommage.mjs`, `verifier-configuration.mjs` et `archgate check` sans erreur.

## Motif du maintien

Changement livré, maintenu actif jusqu'à la demande explicite d'archivage du porteur du projet (règle d'archivage d'OpenSpec) : toutes les tâches sont cochées et leurs preuves consignées ci-dessus (tests `mcp/VerificationDependanceBorneeTest` et `api/comptes/InvitationsTest` présents sur `main`, borne `FAILLES_MAX` dans `OutilsSecurite`).

## Workflow follow-up

- Basculer dans les fiches durables les statuts [PROPOSITION] de ce changement en [EXIGENCE] ou [EXISTANT] selon les preuves obtenues.
- Mettre à jour le statut d'AUD-PER-40 et d'AUD-PER-41 dans le prochain état d'audit.
- Archiver le changement uniquement sur demande explicite, après revue (`openspec archive borner-listes-mcp-et-invitations`).
- Après archivage, remplacer dans les fiches les liens vers `/openspec/changes/borner-listes-mcp-et-invitations/` par la spec principale ou le dossier d'archive, puis exécuter `node scripts/verifier-docs.mjs`.
