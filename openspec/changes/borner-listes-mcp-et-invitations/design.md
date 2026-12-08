# Conception : borner la vérification MCP d'une dépendance et paginer les invitations d'un espace

<!-- Statuts : [EXIGENCE] [EXISTANT] [DÉCISION] [PROPOSITION] [QUESTION] — légende : /docs/specifications/README.md#statuts-des-informations. -->

**Niveau de conception** : allégée — deux bornes sur des lectures existantes ; le format de la liste REST est déjà décidé (ADR-0040).

## Contexte technique

- `OutilsSecurite.verifier` obtient les identifiants des avis du paquet (`SignalQueries.signalsAffecting`, sans borne), lit les avis par une lecture groupée (`SignalQueries.findAll`), applique la règle de rapprochement, trie les failles, en rend au plus `FAILLES_MAX` et lit les enrichissements des failles rendues en une requête (`enrichissements.forSignals`) [EXISTANT — `mcp/OutilsSecurite.java` : `verifier`, `failles`]. Les autres lectures (rapprochement avec les standards et le calendrier de fin de support) sont inchangées.
- `EspacesService.invitations` exige le rôle administrateur puis lit une page des invitations de l'espace (`LIMIT ? OFFSET ?`), triées par date de création puis identifiant [EXISTANT — `workspace/EspacesService.java` : `invitations`, `LectureInvitations.PAR_ESPACE`]. La pagination commune est `commun.Pagination`, `commun.Page<T>`, `api.ParametresPagination.pagination` [EXIGENCE — ADR-0040]. Index `invitation_espace_idx` sur `invitation(espace_id)` [EXISTANT — `db/migration/V2__comptes_et_acces.sql`].

Motivation : proposal.md.

## Exigences couvertes

| Exigence | Section(s) de conception | Diagramme(s) |
|---|---|---|
| MCP-09 | D1, D2, « Contrats d'interface » | DC-1 |
| PERF-08 | D1, « Performance » | DC-1 |
| PERF-07 | D3, « Contrats d'interface », « Persistance » | — |

## Objectifs et non-objectifs

**Objectifs :**
- Réponse de `check_dependency` de taille bornée, coût en requêtes constant.
- Liste des invitations au format commun, sans changer son contenu.

**Non-objectifs :**
- Purger les invitations closes : renvoyé à plus tard, hors de ce changement [DÉCISION — décision du porteur du projet, 2026-12-05 ; Q-3, ouverte, consignée dans la fiche `comptes-acces`].
- Ajouter un paramètre `limit` à `check_dependency` (D2, alternative écartée).
- Changer la règle de rapprochement ou les champs existants d'une faille.

## Composants impactés, responsabilités et frontières

| Composant | Responsabilité dans ce changement | Ne doit pas | Statut |
|---|---|---|---|
| `mcp-server` (`io.argos.mcp`) | lectures groupées, tri, borne, total et troncature | écrire ; lire hors du périmètre de l'appelant | modifié |
| `signal` | lecture groupée des avis d'une liste d'identifiants (existante, réutilisée) | — | existant |
| `vuln-intel` | enrichissements et indicateurs d'exploitation d'une liste d'avis en une lecture chacun | — | modifié |
| `Workspace` (`io.argos.workspace`) | page d'invitations (décalage, total) | exposer les invitations à un non-administrateur | modifié |
| API & Security | paramètres `page`, `size` de la liste des invitations | — | modifié |

## Modèle de domaine et invariants

- RB-1 : `total` ≥ nombre de failles rendues ; `tronquee` vrai si et seulement si `total` > failles rendues.
- RB-3 : au plus 50 failles rendues ; ordre : celles qui affectent la version, puis celles à vérifier, chacune par gravité décroissante puis identifiant [DÉCISION — décision du porteur du projet, 2026-12-05 ; Q-1, Q-2].
- RB-2 : la phrase de constat compte les failles qui affectent la version et celles à vérifier sur l'ensemble trouvé, pas sur la part rendue.

## Traitements et interactions

### DC-1 — check_dependency après le changement

Question : quelles lectures pour un appel, quel que soit le nombre d'avis ? Type : UML, séquence. Cible. Concerne MCP-09, PERF-08.

```mermaid
sequenceDiagram
    participant A as Assistant MCP
    participant O as mcp OutilsSecurite
    participant S as signal SignalQueries
    participant V as vulnintel enrichissements
    A->>O: check_dependency(écosystème, nom, version)
    O->>S: identifiants des avis du paquet
    O->>S: avis de ces identifiants, en une lecture
    O->>O: rapprochement, tri, borne, total
    O->>V: enrichissements et exploitation des avis rendus, en une lecture chacun
    O-->>A: failles bornées, total, tronquée, constat
```

Explication : le rapprochement porte sur tous les avis (le total en dépend) ; les enrichissements ne sont lus que pour les failles rendues. Les lectures du référentiel et du calendrier restent inchangées.

## États et transitions

Non applicable.

## Contrats d'interface

**`check_dependency` (MCP)** — sortie structurée `VerificationDependance` : champs existants inchangés ; ajout de `totalFailles` (entier) et `tronquee` (booléen) [PROPOSITION, noms indicatifs ; vérifiés par `mcp/ContratOutilsMcpTest`]. Compatible : un client qui ignore les champs inconnus n'est pas rompu.

**Invitations d'un espace (REST)** :

| Élément | Valeur |
|---|---|
| Opération et chemin | `GET /api/v1/espaces/{espaceId}/invitations` |
| Authentification / autorisations | jeton OIDC ; administrateur de l'espace (inchangé) |
| Paramètres | `page` (≥ 0, 0 par défaut), `size` (50 par défaut, ramenée dans [1, 200]) ; valeur non entière → 400 `DONNEE_INVALIDE` (ADR-0040) |
| Réponse | `{items: Invitation[], page, size, total}` ; `Invitation` inchangée |
| Tri | `cree_le`, puis `id` (inchangé) |
| Compatibilité | **BREAKING** (tableau → objet) ; aucun client connu dans le dépôt ; instantané `argos-ui/src/api/openapi.json` à régénérer ; note de version |

## Persistance et intégrité

Aucune migration. La page lit `LIMIT/OFFSET` sur `invitation` filtrée par `espace_id` et un `count(*)` ; l'index `invitation_espace_idx` couvre le filtre. Plan à vérifier par un `EXPLAIN` dans le test d'intégration (tâche 2.1).

## Transactions, concurrence et idempotence

Inchangées : une transaction en lecture par appel ; une invitation créée entre deux pages peut décaler la suivante (compromis d'ADR-0040).

## Sécurité et isolation

Inchangées : RLS par espace courant, rôle administrateur exigé avant la lecture ; périmètre de l'appelant MCP pour les standards et le calendrier.

## Gestion des erreurs et reprise

Inchangée : une panne d'accès aux données fait échouer l'outil sans donnée partielle (MCP-08).

## Observabilité

Non applicable — le journal des appels MCP enregistre déjà chaque appel.

## Performance et stratégie de mesure

PERF-08 : nombre de requêtes compté par test d'intégration à 5 puis 50 avis (même méthode que les tests de PERF-05). Aucune cible de latence nouvelle ; la campagne `e2e/performance` couvre déjà `check_dependency` (PERF-01).

## Compatibilité, migration et retour arrière

Déploiement simple. La rupture de la liste des invitations est annoncée dans la note de version ; retour arrière : `git revert`.

## Décisions, alternatives et compromis

### D1 — Lectures groupées

- **Statut** : [PROPOSITION] — action d'AUD-PER-40.
- **Choix** : lire les avis du paquet en une lecture groupée ; lire enrichissements et indicateurs d'exploitation des seuls avis rendus, une lecture groupée chacun.
- **Justification** : coût constant ; les lectures groupées existent déjà côté `signal`.
- **Alternatives écartées** : borner `signalsAffecting` par `LIMIT` — le total et l'ordre « affectent d'abord » ne seraient plus exacts, la règle de rapprochement s'appliquant après la lecture.
- **Compromis** : tous les avis du paquet sont lus en mémoire pour le rapprochement ; leur nombre reste celui des avis d'un seul paquet.
- **ADR** : non : décision locale.

### D2 — Borne fixe, total et indicateur de troncature

- **Statut** : [PROPOSITION] ; borne de 50 failles et ordre : [DÉCISION — décision du porteur du projet, 2026-12-05] (Q-1, Q-2).
- **Choix** : borne fixe de 50 failles (constante documentée dans la description de l'outil), failles triées : affectées, puis à vérifier, chacune par gravité décroissante puis identifiant ; `totalFailles` et `tronquee` dans la réponse.
- **Justification** : l'assistant sait qu'il manque des failles et combien ; aucune entrée nouvelle à valider.
- **Alternatives écartées** : paramètre `limit` comme `search_signals` — la question « cette version est-elle sûre ? » n'appelle pas de page, et un paramètre ajoute une validation et un cas d'erreur ; pagination par curseur — sans objet pour un outil de diagnostic.
- **Compromis** : un assistant ne peut pas obtenir les failles au-delà de la borne par cet outil ; `search_signals` (filtre `packages`) reste disponible.
- **ADR** : non : décision locale.

### D3 — Invitations paginées au format commun

- **Statut** : [EXIGENCE] — ADR-0040 (Accepté) ; application [PROPOSITION].
- **Choix** : `EspacesService` rend une `Page<Invitation>` ; `EspacesResource` lit `page` et `size` par `ParametresPagination`.
- **Justification** : ADR-0040 exige la pagination de toute liste qui croît avec les données ; contenu et tri inchangés.
- **Alternatives écartées** : borner la liste aux invitations en attente — retire l'historique lu aujourd'hui et ne borne pas les invitations en attente ; écrire une exception à ADR-0040 — contraire à son critère 2 (« aucune liste non bornée »).
- **Compromis** : rupture de contrat pour un éventuel client tiers.
- **ADR** : ADR-0040 appliqué, sans modification.

## Risques

- Un client tiers non connu lit le tableau → note de version, instantané OpenAPI régénéré.
- Collision de l'identifiant MCP-09 avec un autre changement actif sur `serveur-mcp` (par exemple `mentionner-ia-dans-mcp`, rédigé en parallèle) → vérifier les identifiants libres avant l'archivage.

## Écarts code / tests / specs / documentation

Voir proposal.md, « Écarts constatés ».

## Stratégie de vérification

| Exigence / scénario | Niveau de test | Moyen de preuve | État |
|---|---|---|---|
| MCP-09-S1 | intégration | `mcp/VerificationDependanceBorneeTest` : paquet avec 51 failles (une seule affectée, en dernier dans l'ordre des identifiants) | prouvé (tâche 1.2, 2026-12-07) |
| MCP-09-S4 | intégration | `mcp/VerificationDependanceBorneeTest` : plus de 50 failles affectées et à vérifier de gravités différentes ; ordre affectées puis à vérifier, gravité décroissante puis identifiant | prouvé (tâche 1.2, 2026-12-07) |
| MCP-09-S2, S3 | intégration | `mcp/VerificationDependanceBorneeTest` (paquet sous la borne, dépendance inconnue) | prouvé (tâche 1.2, 2026-12-07) |
| MCP-09 (contrat) | contrat | `mcp/ContratOutilsMcpTest` | prouvé (tâche 1.2, 2026-12-07) |
| PERF-08-S1 | intégration | comptage des requêtes à 5 puis 50 avis | prouvé (tâche 1.1, 2026-12-07) |
| PERF-07-S1, S2, S4 | intégration REST | `api/comptes/InvitationsTest` (cas ajoutés) ; `api/comptes/ContratOpenApiTest` ; `api/comptes/MatriceRolesTest` et `ParcoursComptesEtAccesTest` relus s'ils lisent le tableau | prouvé (tâche 2.1, 2.2, 2026-12-07) |
| PERF-07-S3 | unitaire | `workspace/EspacesServiceTest` (cas existant `:97`, adapté à la page) | prouvé (tâche 2.1, 2026-12-07) |

## Documentation durable impactée

- `/docs/specifications/serveur-mcp.md` (règle de `check_dependency` : borne de 50 failles, ordre, MCP-09), `/docs/specifications/performance-api-mcp.md` (PERF-07, PERF-08, traçabilité), `/docs/specifications/comptes-acces.md:61` (forme de la liste).
- arc42 §8.10 (`/docs/architecture/arc42/08-concepts-transverses.md`, listes paginées) ; note de version de `docs/deploiement/synology-et-pc.md`.
- Aucun diagramme d'arc42 ne change ; DC-1 reste dans ce document.

## Questions ouvertes

Q-1 (borne : 50 failles) et Q-2 (ordre) sont tranchées [DÉCISION — décision du porteur du projet, 2026-12-05]. Q-3 (conservation des invitations closes) reste ouverte : renvoyée à plus tard, hors de ce changement, et consignée dans la fiche `comptes-acces`.
