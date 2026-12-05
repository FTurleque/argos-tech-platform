# Proposition : borner la vérification MCP d'une dépendance et paginer les invitations d'un espace

<!-- Statuts : [EXIGENCE] [EXISTANT] [DÉCISION] [PROPOSITION] [QUESTION] — légende : /docs/specifications/README.md#statuts-des-informations. -->

## Why — Pourquoi

Deux réponses grossissent sans limite avec les données [EXISTANT — `/docs/audit/2026-12-05/README.md`, constats AUD-PER-40 et AUD-PER-41, sprint 4].

- L'outil MCP `check_dependency` rend toutes les failles d'un paquet, lit chaque avis par une requête, puis ses enrichissements et son indicateur d'exploitation par deux requêtes de plus : pour un paquet très touché, la réponse est volumineuse pour l'assistant et le coût croît avec le nombre d'avis (AUD-PER-40).
- `GET /api/v1/espaces/{espaceId}/invitations` rend tout l'historique des invitations (acceptées, révoquées, expirées), sans page ni purge, alors qu'ADR-0040 (Accepté) impose la pagination de toute liste qui croît avec les données et n'exempte pas celle-ci (AUD-PER-41).

Le critère de sortie du sprint 4 demande que « check_dependency et la liste des invitations sont bornés ou paginés » [EXISTANT — `/docs/audit/2026-12-05/sprints.md`, « Sprint 4 »].

## What Changes — Changements

- `check_dependency` lit les avis d'un paquet, leurs enrichissements et leur indicateur d'exploitation par lectures groupées, en un nombre de requêtes indépendant du nombre d'avis [PROPOSITION — action d'AUD-PER-40].
- `check_dependency` rend au plus 50 failles, borne fixe de l'outil ; en cas de troncature, celles qui affectent la version passent d'abord, puis celles à vérifier, chacune par gravité décroissante puis identifiant [DÉCISION — décision du porteur du projet, 2026-12-05 ; Q-1, Q-2]. La réponse porte le nombre total de failles et un indicateur de troncature, et la phrase de constat compte toutes les failles [PROPOSITION — action d'AUD-PER-40].
- `GET /api/v1/espaces/{espaceId}/invitations` devient une liste paginée au format commun d'ADR-0040 (`page`, `size` 50 par défaut et 200 au plus, `{items, page, size, total}`), au tri actuel (date de création puis identifiant) [EXIGENCE — ADR-0040 (Accepté), PERF-03]. **BREAKING** : la réponse devient un objet au lieu d'un tableau ; aucun client de l'IHM, du desktop ni des E2E ne lit cette liste (seuls des `POST` sur ce chemin, `e2e/support/donnees.ts:160`, `:173`, `e2e/performance/mesurer-p95.mjs:189`).
- Alternative écartée pour les invitations : borner la liste aux invitations en attente — elle retire de la réponse l'historique que l'administrateur lit aujourd'hui (changement de contenu, non demandé) et ne borne pas le nombre d'invitations en attente (design.md D3).
- Aucune migration Flyway ; aucune purge d'invitations ajoutée (hors périmètre, voir « Exclu »).

## Capabilities — Capacités

### New Capabilities — Nouvelles capacités

Aucune.

### Modified Capabilities — Capacités modifiées

- `serveur-mcp` : nouvelle exigence MCP-09 (réponse de `check_dependency` bornée, avec total et indicateur de troncature).
- `performance-api-mcp` : nouvelles exigences PERF-07 (invitations d'un espace paginées) et PERF-08 (lectures de `check_dependency` indépendantes du nombre d'avis).
- `comptes-acces` : non modifiée — ACC-05 (inviter, révoquer) ne change pas ; seule sa fiche renvoie à PERF-07 pour la forme de la liste (et ACC-16 est déjà pris par le changement actif `exiger-https-portail-distant`).

## Périmètre

### Inclus

- `argos-server/src/main/java/io/argos/mcp/OutilsSecurite.java` (`checkDependency`, `verifier`, `faille`), lectures groupées de `signal` et `vulnintel`.
- `argos-server/src/main/java/io/argos/workspace/EspacesService.java` (`invitations`, `LectureInvitations.PAR_ESPACE`), `api/EspacesResource.java` (`invitations`).
- Instantané `argos-ui/src/api/openapi.json` ; fiches `serveur-mcp`, `performance-api-mcp`, `comptes-acces`.

### Exclu

- Une règle de conservation des invitations (purge des invitations acceptées, révoquées ou expirées) : décision de durée absente des sources ; renvoyée à plus tard, hors de ce changement [DÉCISION — décision du porteur du projet, 2026-12-05 ; Q-3, qui reste ouverte et est consignée dans la fiche `comptes-acces`].
- Les autres outils MCP, déjà bornés par `limit` (`search_signals`, `get_security_alerts`).
- La règle de rapprochement de `check_dependency` (inchangée) ; le rangement des règles métier relève de `ranger-regles-dans-modules-metier`.

## Acteurs et parties prenantes

| Acteur | Rôle dans ce changement | Statut |
|---|---|---|
| Assistant IA (client MCP) | reçoit une réponse bornée, avec le total et l'indicateur de troncature | [PROPOSITION] |
| Administrateur d'espace | lit les invitations de son espace par pages | [PROPOSITION] |
| Client tiers de l'API | lit une page au lieu d'un tableau (rupture) | [PROPOSITION] |
| Porteur du projet | a fixé la borne de `check_dependency` à 50 failles (Q-1) et leur ordre (Q-2) ; renvoie la conservation des invitations closes à plus tard (Q-3) | [DÉCISION — décision du porteur du projet, 2026-12-05] |

## Sources et preuves

| Élément | Statut | Source |
|---|---|---|
| Lecture d'un avis par identifiant, dans une boucle | [EXISTANT] | `mcp/OutilsSecurite.java:188-191` (`signaux.find(id)` pour chaque signal de `signalsAffecting`) |
| Enrichissements et exploitation lus par faille | [EXISTANT] | `mcp/OutilsSecurite.java:249-252` (`enrichissements.forSignal`, `enrichissements.exploited`) |
| Identifiants des avis d'un paquet, sans borne | [EXISTANT] | `signal/SignalQueries.java:147-154` (`SELECT DISTINCT signal_id … WHERE package_key = ANY (?)`, sans `LIMIT`) |
| Phrase de constat calculée sur les failles rendues | [EXISTANT] | `mcp/OutilsSecurite.java:207-229` (`constat`) |
| Autres outils bornés par `limit` | [EXISTANT] | `mcp/OutilsSecurite.java:273` (`search_signals` : 1 à 50, 20 par défaut), `:383` (`get_security_alerts` : 1 à 200, 50 par défaut) |
| Liste des invitations sans borne, tous états | [EXISTANT] | `workspace/EspacesService.java:177-180` (`invitations`) et `:268-276` (`PAR_ESPACE`, `ORDER BY i.cree_le, i.id`, sans `LIMIT`) |
| Réservée à l'administrateur de l'espace | [EXISTANT] | `workspace/EspacesService.java:178` (`exiger(compte, espaceId, Role.ADMINISTRATEUR)`) ; `EspacesServiceTest.java:97` |
| Format commun de pagination, toute liste qui croît avec les données | [EXIGENCE] | ADR-0040 (Accepté) ; PERF-03 (`openspec/specs/performance-api-mcp/spec.md:56`) |
| Aucune règle de conservation ne purge les invitations | [EXISTANT] | constat AUD-PER-41 ; `architecture/ConservationCompleteTest` (table `invitation` absente des tables purgées) |
| Aucun client de l'IHM pour les invitations | [EXISTANT] | `grep -rl invitations argos-ui/src` : seul `api/openapi.json` ; `/docs/specifications/comptes-acces.md:40` |
| Borne de `check_dependency` (50 failles) et ordre en cas de troncature | [DÉCISION] | décision du porteur du projet, 2026-12-05 (Q-1, Q-2) ; ADR-0040 ne vise que l'API REST |

## Écarts constatés

- **Preuves revérifiées au HEAD 8ec6271** : tiennent ; lignes déplacées : `EspacesService.java:177-180` et `:268-276` (l'audit cite `:172-176` et `:269-275`), enrichissements par faille aux lignes `OutilsSecurite.java:249-252` (l'audit cite `:252`).
- **Constat sur une liste partielle** : si la réponse est bornée sans adapter `constat`, la phrase « N faille(s) connue(s) » compterait les seules failles rendues ; MCP-09-S1 l'interdit.
- **Fiche `comptes-acces`** (`:61`) cite le chemin des invitations sans préciser sa forme ; elle n'annonce aucune pagination.

## Impact

- **Composants** (arc42 §5) : `mcp-server`, `API & Security`, `Workspace`, `signal`, `vuln-intel` (lectures groupées).
- **Contrats d'interface** : schéma de sortie de `check_dependency` (deux champs ajoutés, compatibles) ; OpenAPI de `GET /api/v1/espaces/{espaceId}/invitations` (**BREAKING**, tableau → page).
- **Données et persistance** : aucune migration ; une requête de comptage des invitations par espace (index existant sur `invitation(espace_id)` à vérifier, design.md « Persistance »).
- **Sécurité, confidentialité, droits** : inchangés (périmètre de l'appelant MCP, rôle administrateur pour les invitations).
- **Exploitation et observabilité** : aucune.
- **Documentation durable à mettre à jour** : `/docs/specifications/serveur-mcp.md`, `/docs/specifications/performance-api-mcp.md`, `/docs/specifications/comptes-acces.md:61` ; arc42 §8.10 (liste des listes paginées) ; note de version (rupture de contrat).
- **ADR** : ADR-0040 (Accepté) appliqué ; ADR-0014 (serveur MCP) inchangé ; aucun nouvel ADR.

## Conception requise

allégée — deux bornes locales sur des lectures existantes, au format déjà décidé pour la liste REST.

## Questions ouvertes

| ID | Question | Bloquante ? | Destinataire |
|---|---|---|---|
| Q-1 | Combien de failles `check_dependency` rend-il au plus ? [DÉCISION — décision du porteur du projet, 2026-12-05] : au plus 50 failles, avec indication de troncature (MCP-09). | tranchée | — |
| Q-2 | Ordre des failles quand la réponse est tronquée ? [DÉCISION — décision du porteur du projet, 2026-12-05] : celles qui affectent la version, puis celles à vérifier ; chacune par gravité décroissante puis identifiant (MCP-09-S4). | tranchée | — |
| Q-3 | Faut-il une règle de conservation des invitations closes (ADR-0041) ? [DÉCISION — décision du porteur du projet, 2026-12-05] : hors de ce changement, plus tard ; la question reste ouverte et est renvoyée à la fiche `comptes-acces` (tâche 2.3). [QUESTION] | non | porteur du projet |
