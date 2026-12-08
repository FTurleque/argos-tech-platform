# Proposition : borner la vérification MCP d'une dépendance et paginer les invitations d'un espace

<!-- Statuts : [EXIGENCE] [EXISTANT] [DÉCISION] [PROPOSITION] [QUESTION] — légende : /docs/specifications/README.md#statuts-des-informations. -->

## Why — Pourquoi

Deux réponses croissent avec les données et sont bornées ou paginées [EXISTANT — `/docs/audit/2026-12-05/README.md`, constats AUD-PER-40 et AUD-PER-41, sprint 4 ; preuves sous « Preuves » de `tasks.md`].

- L'outil MCP `check_dependency` rend au plus 50 failles ; il lit les avis du paquet par une lecture groupée (`SignalQueries.findAll`) et les enrichissements des failles rendues par une seule lecture : le coût en requêtes ne dépend pas du nombre d'avis (AUD-PER-40, MCP-09, PERF-08).
- `GET /api/v1/espaces/{espaceId}/invitations` rend une page de l'historique des invitations (acceptées, révoquées, expirées), au format de pagination d'ADR-0040 (Accepté), qui s'applique à toute liste qui croît avec les données et n'exempte pas celle-ci (AUD-PER-41, PERF-07).

Le critère de sortie du sprint 4 demande que « check_dependency et la liste des invitations sont bornés ou paginés » [EXISTANT — `/docs/audit/2026-12-05/sprints.md`, « Sprint 4 »].

## What Changes — Changements

- `check_dependency` lit les avis d'un paquet, leurs enrichissements et leur indicateur d'exploitation par lectures groupées, en un nombre de requêtes indépendant du nombre d'avis [PROPOSITION — action d'AUD-PER-40].
- `check_dependency` rend au plus 50 failles, borne fixe de l'outil ; en cas de troncature, celles qui affectent la version passent d'abord, puis celles à vérifier, chacune par gravité décroissante puis identifiant [DÉCISION — décision du porteur du projet, 2026-12-05 ; Q-1, Q-2]. La réponse porte le nombre total de failles et un indicateur de troncature, et la phrase de constat compte toutes les failles [PROPOSITION — action d'AUD-PER-40].
- `GET /api/v1/espaces/{espaceId}/invitations` devient une liste paginée au format commun d'ADR-0040 (`page`, `size` 50 par défaut et 200 au plus, `{items, page, size, total}`), au tri actuel (date de création puis identifiant) [EXIGENCE — ADR-0040 (Accepté), PERF-03]. **BREAKING** : la réponse devient un objet au lieu d'un tableau ; aucun client de l'IHM, du desktop ni des E2E ne lit cette liste (seuls des `POST` sur ce chemin, dans `e2e/support/donnees.ts` et `e2e/performance/mesurer-p95.mjs`).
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
| Lecture groupée des avis d'un paquet | [EXISTANT] | `mcp/OutilsSecurite.java` (`verifier` : `signaux.findAll` sur les identifiants du paquet) |
| Enrichissements des failles rendues lus en une requête | [EXISTANT] | `mcp/OutilsSecurite.java` (`failles` : `enrichissements.forSignals`) |
| Identifiants des avis d'un paquet, sans borne | [EXISTANT] | `signal/SignalQueries.java` (`signalsAffecting` : `SELECT DISTINCT signal_id … WHERE package_key = ANY (?)`, sans `LIMIT`) |
| Phrase de constat calculée sur toutes les failles trouvées | [EXISTANT] | `mcp/OutilsSecurite.java` (`verifier` et `constat` : `trouvees.size()`) |
| Autres outils bornés par `limit` | [EXISTANT] | `mcp/OutilsSecurite.java` (`search_signals` : 1 à 50, 20 par défaut ; `get_security_alerts` : 1 à 200, 50 par défaut) |
| Liste des invitations paginée, tous états | [EXISTANT] | `workspace/EspacesService.java` (`invitations` : `LectureInvitations.PAR_ESPACE.sql + " LIMIT ? OFFSET ?"`, `ORDER BY i.cree_le, i.id`) |
| Réservée à l'administrateur de l'espace | [EXISTANT] | `workspace/EspacesService.java` (`invitations` : `exiger(compte, espaceId, Role.ADMINISTRATEUR)`) ; `workspace/EspacesServiceTest` |
| Format commun de pagination, toute liste qui croît avec les données | [EXIGENCE] | ADR-0040 (Accepté) ; PERF-03 (`openspec/specs/performance-api-mcp/spec.md`, exigence « PERF-03 Listes paginées au format commun ») |
| Aucune règle de conservation ne purge les invitations | [EXISTANT] | constat AUD-PER-41 ; `architecture/ConservationCompleteTest` (table `invitation` absente des tables purgées) |
| Aucun client de l'IHM pour les invitations | [EXISTANT] | `grep -rl invitations argos-ui/src` : seul `api/openapi.json` ; `/docs/specifications/comptes-acces.md` (décision sur `/api/v1/invitations`) |
| Borne de `check_dependency` (50 failles) et ordre en cas de troncature | [DÉCISION] | décision du porteur du projet, 2026-12-05 (Q-1, Q-2) ; ADR-0040 ne vise que l'API REST |

## Écarts constatés

- **Preuves** : les lectures citées ci-dessus sont désignées par leur symbole ; les numéros de ligne ne sont pas repris.
- **Constat sur une liste partielle** : si la réponse est bornée sans adapter `constat`, la phrase « N faille(s) connue(s) » compterait les seules failles rendues ; MCP-09-S1 l'interdit.
- **Fiche `comptes-acces`** : la ligne « Invitation » du modèle renvoie à PERF-07 pour la forme paginée de la liste ; la question Q-16 consigne la conservation des invitations closes.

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
