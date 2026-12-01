# Tâches : Paginer ou borner les listes encore non bornées et donner à « Ma veille » un total exact

## 1. Décisions préalables

- [x] 1.1 Faire trancher Q-1 (paginer `/dettes` et `/me/watch`, ou documenter leur borne) et Q-2 (ordre de `get_security_alerts` filtré par projet) par le porteur du projet — tranchées le 2026-11-29 : pagination au format d'ADR-0040, rupture assumée, client IHM du radar adapté, « tableau borné documenté » écarté (design.md, D1, D2) ; N impacts actifs les plus récents, comme sans filtre (D3) — couvre AUD-PER-33, PERF-04, PERF-05-S2 — vérification : réponses datées dans proposal.md
- [x] 1.2 Faire trancher Q-3 (profondeur maximale de « Ma veille ») et Q-4 (index des dettes) — tranchées le 2026-11-29 : aucune profondeur maximale tant que la mesure n'en montre pas le besoin (D5) ; index et numéro de migration (V34) seulement si la mesure le montre, rien de réservé aujourd'hui (D6) ; conditions portées par la tâche 4.3 — couvre PRF-10-S3 — vérification : réponses datées dans proposal.md

## 2. Dettes et veille par abonnements paginées (AUD-PER-33)

- [x] 2.1 `RadarProjets.dettes` paginée par la base (`LIMIT ? OFFSET ?`, `count(*)`, tri complété par `d.id`) ; `RadarResource.dettes` lit `DemandePage` et rend `Page<DetteVersion>` — couvre PERF-04-S1, S3, S4 (D1) — vérification : test d'intégration des dettes paginées (70 dettes, pages disjointes, `page=abc` → 400, non-membre → 404) passe — preuve (2026-11-30) : `api/DettesEtVeillePagineesTest` (70 dettes, `page=abc` → 400, non-membre → 404), 4 tests, 0 échec
- [x] 2.2 Client IHM : `fetchDettes` (`argos-ui/src/api/radar.ts`) lit la page, vue radar affiche le total et passe d'une page à l'autre ; instantané OpenAPI de l'IHM régénéré — couvre PERF-04-S1, S5 — vérification : `npm test` et `npm run typecheck` dans `argos-ui`, test du contrat OpenAPI de l'IHM passe — preuve (2026-11-30) : `argos-ui` : `npm test` (225 tests Node, 60 tests Vitest dont `tests/vues/radar.spec.ts`), `npm run typecheck` et `npm run build` verts ; instantané régénéré, `ContratClientIhmTest` passe
- [x] 2.3 `WatchResource.watch` : tri `modifiedAt` décroissant puis identifiant, `Page.extraire`, impacts lus pour les seuls signaux de la page — couvre PERF-04-S2, S3, S5 (D2) — vérification : test d'intégration de `/me/watch` paginé (60 avis, réponse objet et non tableau) passe ; tests existants de `/me/watch` adaptés — preuve (2026-11-30) : `DettesEtVeillePagineesTest.perf04S2VeilleParAbonnementsParPages` (60 avis, réponse objet) ; `SubscriptionTest`, `ProfilsDeVeilleTest`, `AlertesTest`, `VeilleAbonnementsPersonnelsTest` adaptés et verts
- [x] 2.4 Fiches `/docs/specifications/radar-standards.md` (contrat des dettes), `/docs/specifications/abonnements-veille.md` (`/me/watch` paginé) et `/docs/specifications/performance-api-mcp.md` (PERF-04, [PROPOSITION] `paginer-listes-restantes`) ; note de version : rupture de contrat de `/dettes` et `/me/watch` (tableau → page) [DÉCISION Q-1] — vérification : `node scripts/verifier-docs.mjs` sans erreur — preuve (2026-11-30) : fiches et note de version dans `docs/deploiement/synology-et-pc.md` (« Mettre à jour ») ; `verifier-docs.mjs` sans erreur

## 3. Lectures d'impacts par projet bornées (AUD-PER-33, réserve d'AUD-PER-10)

- [x] 3.1 `ImpactQueries` : décompte par niveau des impacts actifs d'un projet (`GROUP BY level`) ; `OutilsProjets.alertesParNiveau` l'appelle — couvre PERF-05-S1, INV-4 (D3) — vérification : test d'intégration `get_project_context` sur 1 000 impacts actifs, décompte égal à l'ancien calcul, passe — preuve (2026-11-30) : `mcp/LecturesBorneesParProjetTest.perf05S1DecompteParNiveauInchange` (1 000 impacts actifs ; classe `impact.ImpactsDUnProjet`)
- [x] 3.2 `ImpactQueries` : impacts actifs récents d'un projet (`ORDER BY updated_at DESC, id LIMIT ?`) ; `OutilsSecurite.getSecurityAlerts` avec `project_id` l'appelle avec `nombreMax` — couvre PERF-05-S2, S4 (D3, Q-2) — vérification : test `get_security_alerts` avec projet et `limit=5` passe ; tests MCP existants (projet introuvable) passent — preuve (2026-11-30) : `LecturesBorneesParProjetTest.perf05S2AlertesDUnProjetLimiteesALaLecture` ; tests MCP (`CloisonnementMcpTest`, `OutilsConsultationMcpTest`) verts
- [x] 3.3 `ImpactQueries` : signaux d'un projet, triés par `modified_at` décroissant, limités à `PAR_ABONNEMENT` ; `SignauxAbonnements.projectSignals` l'appelle ; `forProject` sans page n'a plus d'appelant hors `ProjectResource` paginé, sinon il est supprimé — couvre PERF-05-S3 (D4) — vérification : test d'un abonnement `PROJECT` sur 150 signaux (100 retenus, projet hors périmètre : 0) passe ; `grep -rn "forProject(" argos-server/src/main` ne montre que des appels bornés — preuve (2026-11-30) : `LecturesBorneesParProjetTest.perf05S3FiltreProjetBorne` (150 signaux, 100 retenus, 0 hors périmètre) ; `forProject` sans page supprimé, seul `ProjectResource` appelle la lecture paginée
- [x] 3.4 Fiches `/docs/specifications/performance-api-mcp.md` (PERF-05), `/docs/specifications/serveur-mcp.md` (ordre de `get_security_alerts`), `/docs/specifications/abonnements-veille.md` (borne du filtre `PROJECT`) — vérification : `node scripts/verifier-docs.mjs` sans erreur — preuve (2026-11-30) : `verifier-docs.mjs` sans erreur

## 4. « Ma veille » au total exact (AUD-PER-37)

- [x] 4.1 `ImpactQueries` : clés des avis impactant un projet actif des espaces (triées comme `ORDRE`, limitées à `(page+1)·size`), décompte des avis distincts hors d'un ensemble donné, impacts actifs d'un ensemble d'avis restreint aux espaces — couvre PRF-10-S1, S4 (D5) — vérification : tests d'intégration de ces lectures sous la RLS passent — preuve (2026-11-30) : lectures `impact.AvisImpactants` et `impacts.forSignals` ; `CloisonnementMcpTest.rlsSousLeRoleApplicatif` les couvre sous la RLS
- [x] 4.2 `VeilleProfilsResource` : suppression de `LIMITE_IMPACTS`, fusion triée des sources (DC-1), total = décompte SQL + avis des abonnements admis + fiches admises, contenu lu pour la seule page ; Javadoc corrigée — couvre PRF-10-S1, S2, S3, S4, INV-1, INV-2, INV-3 (D5) — vérification : nouveau test au-delà de 200 impacts (260 avis, 450 impacts, pages 0 à 6 et page 100 vide, sans refus) et test d'égalité page par page avec l'union calculée en mémoire passent ; `VeillePagineeTest`, `VeilleProfilsTest`, `VeilleAbonnementsPersonnelsTest`, `UnionProfilsTest` passent — preuve (2026-11-30) : `api/veille/VeilleTotalExactTest` (6 tests : 260 avis et 450 impacts, pages 0 à 6 et page 100, égalité page par page avec l'union complète) ; `VeillePagineeTest`, `VeilleProfilsTest`, `VeilleAbonnementsPersonnelsTest`, `UnionProfilsTest`, `VeilleLectureGroupeeTest` verts
- [ ] 4.3 Mesure : rejouer la campagne de performance avant/après pour `GET /api/v1/me/veille` (pages 0 et profondes), `get_project_context`, `get_security_alerts` et les dettes paginées d'un espace ; conditions (D5, D6) : une profondeur maximale de « Ma veille » n'est proposée au porteur que si les pages profondes dégradent PRF-07 ; un index `dette_version (workspace_id, fin_support_le)` n'est créé que si la mesure le montre, par une migration dont le numéro (V34) est réservé à ce moment, avec une tâche ajoutée ici — couvre PRF-07, PERF-05, Q-3, Q-4 — vérification : rapport versionné dans `e2e/resultats/performance/` avec p95 de « Ma veille » < 500 ms (PRF-07-S1, S3) et conclusion explicite sur les deux conditions
- [x] 4.5 Latence de « Ma veille » : la politique `project_impact_lecture` évaluée sur chaque impact actif double la latence (p50 376 ms au lieu de 153 ms) ; `AvisImpactants` lit les couples (espace, avis) par sauts sur l'index `project_impact_actifs_avis` (`V34__index_avis_impactants.sql`) ; arc42 §8.7, D-13 et fiche `profils-veille` — couvre PRF-07, PRF-10 (D5) — vérification : test qui échoue sans la correction (impacts examinés bornés par le nombre de couples espace-avis, sous le rôle applicatif) et tests de « Ma veille » inchangés — preuve (2026-12-01) : `impact/AvisImpactantsTest` (960 impacts examinés sans la correction pour 80 couples ; avis sur deux espaces compté une fois, étrangers, résolus et écartés exclus) ; `VeilleTotalExactTest`, `VeillePagineeTest`, `VeilleProfilsTest`, `VeilleAbonnementsPersonnelsTest`, `CloisonnementMcpTest` verts ; `EXPLAIN (ANALYZE)` sur le jeu de la campagne : décompte 222 ms puis 16 ms, premiers avis 58 ms puis 16 ms
- [x] 4.4 Fiche `/docs/specifications/profils-veille.md` : PRF-10 ([PROPOSITION] `paginer-listes-restantes`), correction de la règle « `total` compte les éléments de l'union » et de la mention de l'index V21, diagramme DC-1 si retenu dans la fiche — vérification : `node scripts/verifier-docs.mjs` sans erreur — preuve (2026-11-30) : fiche `profils-veille` (PRF-10, DF-PRF-3, inventaire) ; `verifier-docs.mjs` sans erreur

## 5. Documentation durable et décisions

- [x] 5.1 arc42 §8.10 (`/docs/architecture/arc42/08-concepts-transverses.md`) : ajouter `/dettes` et `/me/watch` aux opérations paginées et la borne du filtre `PROJECT` ; inventaire `/docs/architecture/diagrams/README.md` si un diagramme est ajouté à une fiche — vérification : `node scripts/verifier-docs.mjs` sans erreur — preuve (2026-11-30) : arc42 §8.10 ; DF-PRF-3 inventorié dans `docs/specifications/README.md` ; `verifier-docs.mjs` sans erreur
- [x] 5.2 ADR-0040 (Proposé) : compléter « Traçabilité » (PERF-04, PERF-05, PRF-10) sans changer son statut — vérification : `node scripts/verifier-docs.mjs` sans erreur — preuve (2026-11-30) : ADR-0040 « Traçabilité », statut inchangé ; `verifier-docs.mjs` sans erreur

## 6. Vérifications d'intégration

- [x] 6.1 Valider le changement — vérification : `openspec validate paginer-listes-restantes --strict` réussit — preuve (2026-11-30) : `openspec validate paginer-listes-restantes --strict` : valide
- [x] 6.2 CI locale serveur (`mvn verify`, `MatriceRolesTest` inchangé), IHM (`npm test`, `npm run typecheck`) et `archgate check` — vérification : tout est vert — preuve (2026-11-30) : `mvn clean verify` (1 327 tests, 0 échec, 1 ignoré ; PMD et JaCoCo tenus ; `MatriceRolesTest` sans modification de la matrice), `argos-ui` (`npm test`, `npm run typecheck`, `npm run build`), `archgate check` sans violation

## Matrice de traçabilité

| Exigence | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| PERF-04 | PERF-04-S1 | D1 | 2.1, 2.2 | test d'intégration des dettes paginées ; tests `argos-ui` | à écrire |
| PERF-04 | PERF-04-S2 | D2 | 2.3 | test d'intégration de `/me/watch` paginé | à écrire |
| PERF-04 | PERF-04-S3 | D1, D2 | 2.1, 2.3 | mêmes tests, `page=abc` | à écrire |
| PERF-04 | PERF-04-S4 | Sécurité et isolation | 2.1 | test des dettes, non-membre | à écrire |
| PERF-04 | PERF-04-S5 | D1, D2 | 2.2, 2.3 | test de `/me/watch` (objet) ; tests `argos-ui` (vue radar) | à écrire |
| PERF-05 | PERF-05-S1 | D3, INV-4 | 3.1 | test `get_project_context` 1 000 impacts | à écrire |
| PERF-05 | PERF-05-S2 | D3 | 3.2 | test `get_security_alerts` `limit=5` | à écrire |
| PERF-05 | PERF-05-S3 | D4 | 3.3 | test abonnement `PROJECT` 150 signaux | à écrire |
| PERF-05 | PERF-05-S4 | Sécurité et isolation | 3.2 | tests MCP existants (projet introuvable) | existant, à relancer |
| PRF-10 | PRF-10-S1 | D5 / DC-1, INV-1 | 4.1, 4.2 | test « Ma veille » au-delà de 200 impacts | à écrire |
| PRF-10 | PRF-10-S2 | D5, INV-2 | 4.2 | test avis retenu par profil et abonnement | à écrire |
| PRF-10 | PRF-10-S3 | D5, INV-1 | 4.2 | test dernière page et page 100 vide | à écrire |
| PRF-10 | PRF-10-S4 | D5, INV-2 | 4.1, 4.2 | test hors périmètre et impacts résolus | à écrire |

## Workflow follow-up

- Basculer dans les fiches durables les statuts [PROPOSITION] de ce changement en [EXIGENCE] ou [EXISTANT] selon les preuves obtenues.
- Archiver le changement uniquement sur demande explicite, après revue (openspec archive paginer-listes-restantes).
- Après archivage, remplacer dans les fiches les liens vers /openspec/changes/paginer-listes-restantes/ par la spec principale ou le dossier d'archive, puis exécuter node scripts/verifier-docs.mjs (il signale ces liens cassés).
