# Proposition : prouver l'isolation entre espaces

<!-- Statuts : [EXIGENCE] [EXISTANT] [DÉCISION] [PROPOSITION] [QUESTION] — légende : /docs/specifications/README.md#statuts-des-informations. -->

## Why — Pourquoi

La matrice des droits `MatriceRolesTest` garantit qu'aucune opération de l'API n'est oubliée et vérifie le contrôle de rôle au niveau de l'espace et du projet, mais pas l'isolation par objet : 49 opérations sur 103 rendent le même code à tous les rôles authentifiés, dont 19 appelées sur un identifiant inexistant, qui répondent 404 à tout le monde ; les huit outils MCP, absents du document OpenAPI, sont hors matrice [EXISTANT — `/docs/audit/2026-11-28/findings.md`, AUD-SEC-37, fusionné avec AUD-TST-29]. Une régression d'IDOR (lecture ou modification d'un objet d'un autre espace ou d'un autre compte) sur ces opérations passerait la matrice ; elle n'est couverte que de façon dispersée par d'autres tests d'isolation. Le constat relève du sprint 4 de l'audit (« Données, isolation et contrats », `/docs/audit/2026-11-28/sprints.md`), dont le critère de sortie demande que « la matrice des rôles prouve l'isolation entre deux espaces pour chaque opération sur objet (y compris MCP) ». Le changement ajoute des tests sur des exigences existantes, sans comportement nouveau.

## What Changes — Changements

- Chaque opération REST qui prend l'identifiant d'un objet (impact, signal, version, alerte, abonnement, vue, actualité, source web, invitation…) est appelée sur un objet réel appartenant à l'espace E, ou au compte du lecteur pour les objets personnels, par les rôles qui n'y ont pas droit ; le test attend le refus sans donnée (404, convention de la matrice pour un non-membre) et vérifie que l'objet est inchangé après une opération à effet.
- Les opérations aujourd'hui appelées sur un identifiant inexistant restent couvertes par la matrice actuelle (contrôle de rôle) ; l'isolation par objet est prouvée par une matrice dédiée dans le fichier distinct `securite/matrice-isolation.tsv`, versionné comme le premier [DÉCISION — porteur du projet, 2026-11-29, Q-1 ; design.md, D1].
- Une matrice des huit outils MCP : chaque outil qui reçoit un projet, un espace ou un signal est appelé par un compte membre et par un compte d'un autre espace ; aucune information de l'objet étranger ne figure dans la réponse.
- Aucun code de production modifié ; un écart découvert (IDOR réel) est consigné et traité dans un changement correctif séparé.
- Aucune exigence nouvelle : ACC-04 suffit, le test apporte la preuve du refus sans effet ; pas d'exigence ACC-16 [DÉCISION — porteur du projet, 2026-11-29, Q-2 ; design.md, D3].
- **BREAKING** : aucun.

## Capabilities — Capacités

### New Capabilities — Nouvelles capacités

Aucune.

### Modified Capabilities — Capacités modifiées

Aucune — changement de tests sur des exigences existantes et inchangées (ACC-04, MCP-04, RCH-04, ABO-08) : `skip_specs: true` dans `.openspec.yaml` [DÉCISION — porteur du projet, 2026-11-29, Q-2].

## Périmètre

### Inclus

- `argos-server/src/test/java/io/argos/api/comptes/` : matrice d'isolation par objet (nouveau test et fichier de matrice), jeu d'objets réels dans l'espace E et pour le compte lecteur.
- `argos-server/src/test/java/io/argos/mcp/` : matrice d'isolation des outils MCP.
- `argos-server/src/test/resources/securite/` : fichier `matrice-isolation.tsv` (distinct de `matrice-roles.tsv`, inchangé) [DÉCISION — porteur du projet, 2026-11-29, Q-1] et matrice des outils MCP.
- arc42 §8.1 (paragraphe « Matrice des droits ») et §8.11 (stratégie de tests).

### Exclu

- Toute correction de code de production : si un test révèle une fuite, elle est consignée (« Écarts constatés » de ce changement) et corrigée dans un changement dédié, pour ne pas mêler tests et comportement.
- Les 54 opérations dont les codes diffèrent déjà selon le rôle : leur contrôle de rôle est prouvé par la matrice actuelle.
- Le SQL construit dynamiquement et les politiques RLS elles-mêmes : couverts par `CouvertureRlsTest` et `RolesBaseTest`.

## Acteurs et parties prenantes

| Acteur | Rôle dans ce changement | Statut |
|---|---|---|
| Membre d'un autre espace (`AUTRE_ESPACE`) | ne lit ni ne modifie aucun objet de l'espace E, par l'API comme par MCP | [EXIGENCE] — ACC-04 |
| Autre compte du même espace | ne lit ni ne supprime la vue ou l'abonnement personnel d'un autre | [EXIGENCE] — RCH-04, ABO-08 |
| Exploitant (`EXPLOITANT`) | aucun accès implicite aux espaces dont il n'est pas membre | [EXISTANT] — `MatriceRolesTest.java:54-55` |
| Développeur (humain ou agent) | toute nouvelle opération sur objet force à décider de son isolation | [PROPOSITION] — AUD-SEC-37 |
| Porteur du projet | a tranché Q-1 et Q-2 le 2026-11-29 | [DÉCISION] |

## Sources et preuves

| Élément | Statut | Source |
|---|---|---|
| Cloisonnement par espace, API, MCP et base | [EXIGENCE] | `/openspec/specs/comptes-acces/spec.md`, ACC-04 (ADR-0016, Proposé ; spec de référence au statut [EXIGENCE]) |
| Aucune fuite de périmètre par MCP | [PROPOSITION] | `/openspec/specs/serveur-mcp/spec.md`, MCP-04 |
| Vue visible de son seul auteur ; abonnement non supprimable par un autre | [EXIGENCE] | `/openspec/specs/recherche-veille/spec.md` RCH-04-S2 ; `/openspec/specs/abonnements-veille/spec.md` ABO-08-S2 |
| 103 opérations dans la matrice, 49 au même code pour les cinq rôles authentifiés | [EXISTANT] | `argos-server/src/test/resources/securite/matrice-roles.tsv` (décompte par script à `f441c47`) |
| 19 opérations à 404 pour tous les rôles authentifiés | [EXISTANT] | même fichier : `GET /api/v1/alertes/{id}`, `POST …/remise`, `GET /api/v1/impacts/{id}`, `POST …/transitions`, `POST /api/v1/invitations/{invitationId}/acceptation`, `GET /api/v1/signals/{id}` (et `/impacts`, `/versions/{versionId}/raw`), quatre opérations `/api/v1/subscriptions/{id}…`, deux `/api/v1/veille-web/actualites/{id}…`, deux `/api/v1/veille-web/sources/{id}…`, trois `/api/v1/vues/{id}…` |
| Identifiants remplacés par une ressource inconnue hors fiches et sources d'exploitation | [EXISTANT] | `argos-server/src/test/java/io/argos/api/comptes/MatriceRolesTest.java:285-301` (`resoudre`) |
| Matrice limitée aux opérations du document OpenAPI | [EXISTANT] | `MatriceRolesTest.java:202-210` (`operationsOpenApi`) |
| Huit outils MCP | [EXISTANT] | `argos-server/src/main/java/io/argos/mcp/` : `get_project_context`, `get_technology_standard`, `upcoming_releases`, `get_regulatory_changes`, `check_dependency`, `search_signals`, `get_security_alerts`, `explain_change` |
| Isolation déjà testée de façon dispersée | [EXISTANT] | `api/comptes/CloisonnementTest.java`, `mcp/CloisonnementMcpTest.java` (MCP-04), `api/comptes/CouvertureRlsTest.java` |
| Non-membre d'un espace : 404 | [EXISTANT] | `matrice-roles.tsv`, par exemple `GET /api/v1/espaces/{espaceId}` → 404 pour `EXPLOITANT` et `AUTRE_ESPACE` |
| Action de l'audit : objets réels de l'espace E, 404 pour les autres, matrice MCP | [PROPOSITION] | AUD-SEC-37, champ « action » |
| Matrice d'isolation dans un fichier distinct `matrice-isolation.tsv` | [DÉCISION] | porteur du projet, 2026-11-29, Q-1 |
| Pas d'exigence ACC-16 : ACC-04 suffit, le test en apporte la preuve | [DÉCISION] | porteur du projet, 2026-11-29, Q-2 |

## Écarts constatés

- Preuves de l'audit tenues à `f441c47` : 103 opérations, 49 au même code, 19 à 404 pour tous ; `resoudre` aux lignes 285-301 et `operationsOpenApi` aux lignes 202-210, comme cité. Le test ne nomme pas MCP : il l'exclut par construction en ne lisant que le document OpenAPI.
- ACC-04 interdit de « restituer une donnée » d'un autre espace ; il ne dit pas explicitement qu'une opération à effet (transition d'impact, suppression de source web, remise d'alerte) d'un non-membre est refusée sans effet. Le test vérifie l'absence d'effet, comportement attendu d'après ADR-0016 (RLS) et couvert par ACC-04, sans exigence nouvelle [DÉCISION — porteur du projet, 2026-11-29, Q-2].
- MCP-04 est au statut [PROPOSITION] dans la spec de référence alors qu'ACC-04, qui couvre aussi MCP, est [EXIGENCE] : aucune incohérence de comportement, seulement de statut ; hors périmètre.

## Impact

- **Composants** (noms de arc42 §5) : aucun composant de production ; tests de `API & Security` et `mcp-server`.
- **Contrats d'interface** : aucun ; OpenAPI et MCP identiques.
- **Données et persistance** : aucune migration ; objets de test créés par les jeux de données des tests.
- **Sécurité, confidentialité, droits** : preuve renforcée d'ACC-04 (IDOR) ; aucun droit modifié.
- **Exploitation et observabilité** : aucun ; durée de la suite Docker allongée (mesurée en tâche 4.2).
- **Dépendances entre changes** : aucune ; à exécuter après les changements du même sprint qui ajoutent des opérations (`paginer-listes-restantes`) pour éviter une double régénération de matrice — ordre recommandé, non bloquant.
- **Documentation durable à mettre à jour** : arc42 §8.1 (« Matrice des droits » : isolation par objet et MCP), §8.11 (liste des tests de sécurité) ; fiche `/docs/specifications/comptes-acces.md` (Traçabilité d'ACC-04) et `/docs/specifications/serveur-mcp.md` (Traçabilité de MCP-04).
- **ADR** : ADR-0016 (Proposé) inchangé ; aucune décision candidate à un ADR.

## Conception requise

allégée — changement de tests ; la conception fixe la forme de la matrice d'isolation, le jeu d'objets et la règle de complétude.

## Questions ouvertes

Aucune : Q-1 et Q-2 sont tranchées par le porteur du projet le 2026-11-29.

| ID | Question | Réponse consignée | Destinataire |
|---|---|---|---|
| Q-1 | La matrice d'isolation par objet est-elle un fichier distinct (`matrice-isolation.tsv`, opération × rôle non autorisé, objets réels) ou une colonne de plus dans `matrice-roles.tsv` ? | tranchée [DÉCISION — porteur du projet, 2026-11-29, Q-1 ; design.md, D1] : fichier distinct `argos-server/src/test/resources/securite/matrice-isolation.tsv` ; colonne de `matrice-roles.tsv` écartée | porteur du projet |
| Q-2 | Faut-il écrire en exigence le refus sans effet d'une opération à effet sur un objet d'un autre espace (identifiant réservé ACC-16, dans un changement dédié) ? | tranchée [DÉCISION — porteur du projet, 2026-11-29, Q-2 ; design.md, D3] : non ; ACC-04 suffit, le test en apporte la preuve ; pas d'exigence ACC-16, le changement reste `skip_specs: true` | porteur du projet |
