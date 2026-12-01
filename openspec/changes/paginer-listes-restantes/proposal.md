# Proposition : Paginer ou borner les listes encore non bornées et donner à « Ma veille » un total exact

## Why — Pourquoi

ADR-0040 (Proposé) pose qu'aucune liste de l'API ne grossit avec les données importées, et le changement archivé `2026-11-27-retenir-importer-et-paginer` a paginé les listes d'exploitation et les impacts d'un projet (PERF-03). Trois lectures restent pourtant non bornées : les dettes de version d'un espace (`GET /api/v1/radar/espaces/{espaceId}/dettes`), la veille par abonnements (`GET /api/v1/me/watch`) et la lecture des impacts actifs d'un projet sans page, appelée par les outils MCP `get_project_context` et `get_security_alerts` et par le filtre `PROJECT` d'un abonnement [EXISTANT — `/docs/audit/2026-11-28/findings.md`, AUD-PER-33 ; réserve du 28/11 d'AUD-PER-10]. « Ma veille » compose ses avis à partir des 200 impacts actifs les plus récents seulement, puis annonce comme `total` la taille de cette union tronquée : un utilisateur qui suit beaucoup de projets ne voit pas les avis au-delà et croit en avoir moins [EXISTANT — `/docs/audit/2026-11-28/findings.md`, AUD-PER-37]. Le sprint 4 fixe le critère de sortie : toutes les listes de l'API, les abonnements `PROJECT` et les lectures d'impacts par projet sont paginés ou bornés, et « Ma veille » annonce un total exact [EXIGENCE — `/docs/audit/2026-11-28/sprints.md`, « Sprint 4 »].

## What Changes — Changements

- **BREAKING** `GET /api/v1/radar/espaces/{espaceId}/dettes` rend une page au format commun (`page`, `size`, `{items, page, size, total}`) au lieu d'un tableau ; l'IHM du radar lit cette page (PERF-04) [PROPOSITION — action d'AUD-PER-33 ; pagination et rupture de contrat : DÉCISION — porteur du projet, 2026-11-29, Q-1 ; design.md, D1].
- **BREAKING** `GET /api/v1/me/watch` rend une page au format commun au lieu d'un tableau (PERF-04) [PROPOSITION — action d'AUD-PER-33 ; pagination et rupture de contrat : DÉCISION — porteur du projet, 2026-11-29, Q-1 ; design.md, D2].
- Le décompte par niveau des impacts actifs d'un projet (`get_project_context`) et la liste des alertes d'un projet (`get_security_alerts` avec `project_id`) ne lisent plus tous les impacts actifs du projet : décompte agrégé par la base, nombre maximal demandé appliqué à la lecture ; `get_security_alerts` filtré par projet rend les N impacts actifs les plus récemment mis à jour, comme sans filtre (PERF-05) [PROPOSITION — action d'AUD-PER-33 ; ordre : DÉCISION — porteur du projet, 2026-11-29, Q-2 ; design.md, D3].
- Un filtre `PROJECT` d'abonnement retient au plus autant de signaux que les autres critères d'un abonnement (borne existante de 100 par abonnement), dans `GET /api/v1/me/watch` comme dans `GET /api/v1/me/veille` (PERF-05) [PROPOSITION — action d'AUD-PER-33].
- `GET /api/v1/me/veille` ne tronque plus en silence : `total` compte tous les éléments de l'union des profils actifs et des abonnements `PERSONAL`, et chaque élément est atteignable par pagination, quel que soit le nombre d'impacts actifs des espaces de l'utilisateur, sans profondeur de page maximale (PRF-10) [PROPOSITION — action d'AUD-PER-37, option « paginer réellement » ; absence de profondeur maximale : DÉCISION — porteur du projet, 2026-11-29, Q-3 ; design.md, D5].

## Capabilities — Capacités

### New Capabilities — Nouvelles capacités

Non applicable — chaque comportement complète une capacité existante.

### Modified Capabilities — Capacités modifiées

- `performance-api-mcp` : ajout de PERF-04 (dettes d'un espace et veille par abonnements paginées) et de PERF-05 (lectures d'impacts par projet et filtre `PROJECT` bornés).
- `profils-veille` : ajout de PRF-10 (total exact de « Ma veille », sans troncature silencieuse).

## Périmètre

### Inclus

- Pagination au format ADR-0040 de `/dettes` et de `/me/watch`, client IHM du radar adapté.
- Bornage des trois lectures d'impacts par projet sans page (`get_project_context`, `get_security_alerts` filtré par projet, filtre `PROJECT` des abonnements).
- Total exact et pagination effective de « Ma veille » ; test au-delà de 200 impacts actifs.
- Mise à jour des fiches `performance-api-mcp`, `profils-veille`, `radar-standards`, `abonnements-veille` et `serveur-mcp`, d'arc42 §8.10 et des diagrammes touchés (tâches).

### Exclu

- Toute migration autre que l'index des avis impactants (`V34`, `project_impact_actifs_avis`, requis par la mesure de « Ma veille ») : un index sur `dette_version (workspace_id, fin_support_le)` n'est créé que si la mesure (tâche 4.3) le montre, et son numéro de migration n'est réservé qu'à ce moment [DÉCISION — porteur du projet, 2026-11-29, Q-4 ; design.md, D6].
- Listes bornées par la configuration (abonnements, vues, membres, sources) : hors périmètre d'ADR-0040 [EXISTANT — ADR-0040 (Proposé), « Périmètre »].
- Recherche (`page`/`taille`/`elements`) et listes bornées par `limite` (alertes, fiches, actualités) : formats conservés [DÉCISION — porteur du projet, 2026-11-26, rappelée par ADR-0040].
- Fiches réglementaires validées lues par « Ma veille » sans borne (`VeilleProfilsResource.fichesValidees`) : leur nombre suit des validations humaines par espace ; signalé en écart, non traité ici [PROPOSITION].
- Acceptation d'ADR-0040 : sprint 5 (AUD-ARC-14) [EXISTANT — `/docs/audit/2026-11-28/sprints.md`, « Sprint 5 »].
- Conservation et index des purges : changement `completer-conservation-donnees`.

## Acteurs et parties prenantes

| Acteur | Rôle dans ce changement | Statut |
|---|---|---|
| Membre d'un espace | Lit les dettes de version et « Ma veille » par pages, avec un total exact | [PROPOSITION] |
| Client tiers de `GET /api/v1/me/watch` | Subit la rupture de contrat (tableau → page) ; aucun client de l'IHM ni du desktop n'appelle cette opération | [EXISTANT — recherche de `me/watch` dans `argos-ui/src` et `argos-desktop`, aucun appel] |
| Assistant MCP | Reçoit le même décompte et des alertes de projet bornées dès la lecture | [PROPOSITION] |
| Porteur du projet | A tranché Q-1 à Q-4 le 2026-11-29 | [DÉCISION] |

## Sources et preuves

| Élément | Statut | Source |
|---|---|---|
| Dettes d'un espace sans `LIMIT`, réponse `List<DetteVersion>` | [EXISTANT] | `argos-server/src/main/java/io/argos/api/RadarResource.java:197-205` ; `argos-server/src/main/java/io/argos/impact/RadarProjets.java:251-257` ; client `argos-ui/src/api/radar.ts:101-103` |
| `/me/watch` rend `List<WatchItem>` sans page | [EXISTANT] | `argos-server/src/main/java/io/argos/api/WatchResource.java:58-77` |
| `ImpactQueries.forProject` sans `LIMIT`, tri `created_at, id` | [EXISTANT] | `argos-server/src/main/java/io/argos/impact/ImpactQueries.java:268-289` |
| Décompte par niveau en Java | [EXISTANT] | `argos-server/src/main/java/io/argos/mcp/OutilsProjets.java:101-104` |
| `.limit(nombreMax)` après lecture complète | [EXISTANT] | `argos-server/src/main/java/io/argos/mcp/OutilsSecurite.java:385-388` |
| Filtre `PROJECT` non borné par `PAR_ABONNEMENT = 100` | [EXISTANT] | `argos-server/src/main/java/io/argos/api/SignauxAbonnements.java:36`, `:60-62`, `:116-117` |
| « Ma veille » limitée à 200 impacts, `total` = taille de l'union tronquée | [EXISTANT] | `argos-server/src/main/java/io/argos/api/veille/VeilleProfilsResource.java:92` (`LIMITE_IMPACTS = 200`), `:265-268`, `:221` (`Page.extraire` sur l'union) |
| Format commun de pagination, périmètre « toute liste qui croît avec les données » | [PROPOSITION] | ADR-0040 (Proposé) ; PERF-03, PRF-09 (`/openspec/specs/performance-api-mcp/spec.md`, `/openspec/specs/profils-veille/spec.md`) |
| Critère de sortie du sprint 4 | [EXIGENCE] | `/docs/audit/2026-11-28/sprints.md`, « Sprint 4 » |
| Constats | [EXISTANT] | `/docs/audit/2026-11-28/findings.md`, AUD-PER-10 (Partiel), AUD-PER-33, AUD-PER-37 |
| Paginer `/dettes` et `/me/watch` au format d'ADR-0040, rupture de contrat assumée ; « tableau borné documenté » écarté | [DÉCISION] | porteur du projet, 2026-11-29, Q-1 |
| `get_security_alerts` filtré par projet : N impacts actifs les plus récents | [DÉCISION] | porteur du projet, 2026-11-29, Q-2 |
| Aucune profondeur de page maximale pour « Ma veille » tant que la mesure n'en montre pas le besoin | [DÉCISION] | porteur du projet, 2026-11-29, Q-3 |
| Index des dettes et numéro de migration seulement si la mesure le montre | [DÉCISION] | porteur du projet, 2026-11-29, Q-4 |

## Écarts constatés

- Les preuves d'AUD-PER-33 et d'AUD-PER-37 tiennent sur l'arbre du 2026-11-29, aux mêmes lignes à une ou deux près (`RadarProjets.dettes` 251-257, `forProject` 268-289, `OutilsSecurite` 387-388). AUD-PER-37 ne citait pas de ligne ; la troncature est à `VeilleProfilsResource.java:92` et `:267`.
- `get_security_alerts` avec `project_id` rend les N impacts actifs **les plus anciens** du projet (tri `created_at, id` puis `.limit`), alors que sans `project_id` il rend les N **plus récents** (`ImpactQueries.pourEspaces`, tri `updated_at DESC`). La spec `serveur-mcp` ne fixe pas cet ordre. Ce changement aligne l'ordre filtré sur l'ordre global [DÉCISION — porteur du projet, 2026-11-29, Q-2].
- `VeilleProfilsResource` documente « `total` est la taille de l'union » (ligne 74) et la fiche `profils-veille` le reprend, alors que l'union est composée à partir de 200 impacts au plus : la documentation décrit le comportement voulu par PRF-09, pas le comportement réel.
- `fichesValidees` (« Ma veille ») et `ImpactQueries.forSignals` (`/me/watch`, abonnements `PERSONAL`) lisent sans `LIMIT` ; `forSignals` est borné en pratique par le nombre de signaux retenus (100 par critère d'abonnement, filtre `PROJECT` compris après ce changement).

## Impact

- **Composants** (noms de arc42 §5) : API & Security (`RadarResource`, `WatchResource`, `api.veille`, `SignauxAbonnements`), impact-engine (`ImpactQueries`, `RadarProjets`), mcp-server (`OutilsProjets`, `OutilsSecurite`), Vue.js 3 SPA (client du radar).
- **Contrats d'interface** : deux ruptures OpenAPI (`/dettes`, `/me/watch`) ; instantané OpenAPI de l'IHM régénéré ; outils MCP : schéma inchangé, ordre de `get_security_alerts` filtré par projet modifié (plus récents d'abord, Q-2) ; `GET /api/v1/me/veille` : schéma inchangé, `total` corrigé.
- **Données et persistance** : `V34` crée un index partiel de `project_impact` (avis impactants), sans donnée ni politique modifiée ; requêtes nouvelles sous la RLS existante ; un index des dettes (numéro non réservé) seulement si la mesure le montre [DÉCISION — porteur du projet, 2026-11-29, Q-4].
- **Sécurité, confidentialité, droits** : aucun droit nouveau ; lectures toujours sous `ContexteBase.duCompte` et limitées aux espaces de l'appelant (COR-08, PRF-05).
- **Exploitation et observabilité** : mesure de `get_project_context` et de « Ma veille » par la campagne de performance (PERF-02).
- **Documentation durable à mettre à jour** : fiches `/docs/specifications/performance-api-mcp.md`, `/docs/specifications/profils-veille.md`, `/docs/specifications/radar-standards.md`, `/docs/specifications/abonnements-veille.md`, `/docs/specifications/serveur-mcp.md` ; arc42 §8.10 ; inventaire des diagrammes si un diagramme change.
- **ADR** : ADR-0040 (Proposé), dont ce changement applique le périmètre ; aucune nouvelle décision structurante.

## Conception requise

Complète — contrats d'API rompus, performance de lectures partagées par l'API et le MCP, et algorithme de pagination de « Ma veille » à concevoir avant de coder.

## Questions ouvertes

Aucune : Q-1 à Q-4 sont tranchées par le porteur du projet le 2026-11-29.

| ID | Question | Réponse consignée | Destinataire |
|---|---|---|---|
| Q-1 | `/dettes` et `/me/watch` : paginer au format ADR-0040 (rupture de contrat) ou garder un tableau et documenter la borne (dettes : une par composant en fin de support ; `/me/watch` : 100 signaux par abonnement) ? | tranchée [DÉCISION — porteur du projet, 2026-11-29, Q-1 ; design.md, D1, D2] : pagination au format d'ADR-0040 (`page`, `size`, `{items, page, size, total}`), rupture de contrat assumée, client IHM du radar adapté dans ce changement. « Tableau borné documenté » écarté (PERF-04) | porteur du projet |
| Q-2 | `get_security_alerts` filtré par projet : rendre les N impacts actifs les plus récents (`updated_at` décroissant, comme sans filtre) au lieu des N plus anciens ? | tranchée [DÉCISION — porteur du projet, 2026-11-29, Q-2 ; design.md, D3] : oui, les N impacts actifs les plus récemment mis à jour (`updated_at DESC, id`), comme sans filtre (PERF-05-S2) | porteur du projet |
| Q-3 | « Ma veille » : faut-il une profondeur maximale (numéro de page au-delà duquel la réponse est refusée ou vide) ? | tranchée [DÉCISION — porteur du projet, 2026-11-29, Q-3 ; design.md, D5] : aucune profondeur maximale tant que la mesure de performance (tâche 4.3) ne montre pas de besoin (PRF-10-S3) | porteur du projet |
| Q-4 | Après mesure, un index sur `dette_version (workspace_id, fin_support_le)` est-il nécessaire ? | tranchée [DÉCISION — porteur du projet, 2026-11-29, Q-4 ; design.md, D6] : seulement si la mesure (tâche 4.3) le montre ; le numéro de migration (V34) n'est réservé qu'à ce moment, aucun numéro n'est réservé aujourd'hui | porteur du projet |
