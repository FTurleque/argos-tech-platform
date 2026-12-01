# Conception : Paginer ou borner les listes encore non bornées et donner à « Ma veille » un total exact

**Niveau de conception** : complète — deux contrats d'API rompus, lectures partagées par l'API et le MCP, et algorithme de pagination de « Ma veille » à fixer avant de coder (proposal.md, « Conception requise »).

## Contexte technique

- [DÉCISION — porteur du projet, 2026-11-29, Q-1 à Q-4] `/dettes` et `/me/watch` paginés au format d'ADR-0040, rupture assumée (D1, D2) ; `get_security_alerts` filtré par projet rend les plus récents (D3) ; aucune profondeur maximale pour « Ma veille » (D5) ; index des dettes seulement après mesure, numéro non réservé (D6).
- [EXISTANT] Format commun : `commun.Pagination`, `commun.Page<T>` (dont `Page.extraire` pour une liste en mémoire), lecture REST `api.ParametresPagination.pagination` et `DemandePage` (ADR-0040, Proposé ; PERF-03).
- [EXISTANT] `RadarProjets.dettes` (`impact/RadarProjets.java:251-257`) lit toutes les dettes de l'espace sous la RLS, tri `fin_support_le, p.name, d.cle`, sans `LIMIT` ; `RadarResource.dettes` rend `List<DetteVersion>` ; l'IHM l'appelle par `fetchDettes` (`argos-ui/src/api/radar.ts:101-103`).
- [EXISTANT] `WatchResource.watch` (`api/WatchResource.java:58-77`) compose tous les signaux retenus par les abonnements actifs (`SignauxAbonnements.pour`), lit leurs impacts visibles (`ImpactQueries.forSignals`) et rend `List<WatchItem>` dans l'ordre de première correspondance.
- [EXISTANT] `SignauxAbonnements.pour` borne chaque recherche de critères à `PAR_ABONNEMENT = 100` (`:36`, `:68`), mais un filtre `PROJECT` lit tous les impacts actifs du projet (`:60-62` → `projectSignals` `:116-117` → `ImpactQueries.forProject`).
- [EXISTANT] `ImpactQueries.forProject` (`impact/ImpactQueries.java:268-289`) : `WHERE i.project_id = ? AND i.workspace_id = ANY (?) AND i.state = ANY (?) ORDER BY i.created_at, i.id`, sans `LIMIT`. Appelants sans page : `OutilsProjets.alertesParNiveau` (`mcp/OutilsProjets.java:101-104`, `groupingBy` en Java), `OutilsSecurite.getSecurityAlerts` (`mcp/OutilsSecurite.java:385-388`, `.limit(nombreMax)` après lecture), `SignauxAbonnements.projectSignals`. Index disponible : `project_impact_projet_etat (project_id, state)` (V20).
- [EXISTANT] « Ma veille » (`api/veille/VeilleProfilsResource.java`) : `avis` lit au plus `LIMITE_IMPACTS = 200` impacts récents (`:92`, `:265-268`, `ImpactQueries.pourEspaces`, index `project_impact_actifs_recents` V27), compose l'union entière en mémoire avec les fiches validées et les avis des abonnements `PERSONAL`, trie par `ORDRE` (date décroissante, sans date en dernier, puis type, puis identifiant) et extrait la page (`:221`). `total` est la taille de cette union tronquée.
- [EXISTANT] `UnionProfils.unir` : un profil actif bloque ou admet un candidat selon sa catégorie et la validation par un expert (`profil.diffusable(valideParUnExpert)`) ; un avis de sécurité n'est jamais « validé par un expert ». Le filtre est donc uniforme pour tous les avis : soit tous sont admissibles, soit aucun.

## Exigences couvertes

| Exigence | Section(s) de conception | Diagramme(s) |
|---|---|---|
| PERF-04 | Contrats d'interface ; D1, D2 | — |
| PERF-05 | Traitements ; D3, D4 | — |
| PRF-10 | Traitements ; D5 ; INV-1 à INV-3 | DC-1 |

## Objectifs et non-objectifs

**Objectifs :**
- Aucune lecture d'impacts par projet ni aucune liste de l'API ne grossit avec le nombre d'impacts.
- « Ma veille » : `total` exact, chaque élément atteignable, mémoire bornée par la page demandée et non par le nombre d'impacts.

**Non-objectifs :**
- Pagination par curseur (ADR-0040, option B écartée).
- Borne des fiches réglementaires validées de « Ma veille » (proposal.md, « Exclu »).
- Nouvel index, sauf si la mesure le montre (D6).

## Composants impactés, responsabilités et frontières

| Composant | Responsabilité dans ce changement | Ne doit pas | Statut |
|---|---|---|---|
| API & Security (`RadarResource`, `WatchResource`) | Lire `page`/`size` par `DemandePage`, rendre `Page<…>` | Paginer en mémoire une liste lue sans borne (dettes) | modifié |
| API & Security (`SignauxAbonnements`) | Borner le filtre `PROJECT` à `PAR_ABONNEMENT` | Lire les impacts d'un projet hors des espaces de l'appelant | modifié |
| API & Security (`api.veille.VeilleProfilsResource`) | Fusionner des sources triées et bornées, compter l'union par la base | Composer l'union entière en mémoire | modifié |
| impact-engine (`ImpactQueries`, `RadarProjets`) | Nouvelles lectures bornées : dettes par page, décompte par niveau, impacts récents d'un projet, signaux d'un projet, clés et total des avis de « Ma veille » | Lever la RLS ; changer les impacts restitués | modifié |
| mcp-server (`OutilsProjets`, `OutilsSecurite`) | Appeler les lectures agrégées ou limitées | Changer le schéma des outils | modifié |
| Vue.js 3 SPA (`argos-ui/src/api/radar.ts`, vue radar) | Lire la page de dettes, afficher total et pages | — | modifié |

## Modèle de domaine et invariants

Aucun changement du modèle. Invariants testables :

- **INV-1** — La page `p` de taille `s` de « Ma veille » est identique à la tranche `[p·s, (p+1)·s)` de l'union complète triée par `ORDRE` (PRF-09-S2, PRF-10-S1).
- **INV-2** — `total` = |avis impactant un projet actif des espaces de l'appelant ∪ avis des abonnements `PERSONAL`| + |fiches validées admises|, chaque avis compté une fois (PRF-10-S2, S4), quand la catégorie `avis-securite` est rangée par un profil actif et non bloquée ; sinon seuls les avis des abonnements non bloqués comptent.
- **INV-3** — Les projets affichés pour un avis sont ceux de tous ses impacts actifs dans les espaces de l'appelant (plus seulement ceux des 200 impacts lus).
- **INV-4** — Le décompte par niveau de `get_project_context` est égal à celui calculé avant ce changement sur le même jeu (PERF-05-S1).

## Traitements et interactions

### DC-1 — Composition d'une page de « Ma veille » (UML séquence, cible ; PRF-10)

Question : comment produire une page exacte sans lire tous les impacts ?

```mermaid
sequenceDiagram
    participant R as VeilleProfilsResource
    participant A as SignauxAbonnements
    participant Q as ImpactQueries
    participant F as FichesReglementaires
    R->>A: signaux des abonnements PERSONAL (au plus 100 par critère)
    A-->>R: ensemble borné B d'avis
    R->>Q: clés des avis impactés, triées, limitées à (page+1) x size
    Q-->>R: clés K (identifiant, date)
    R->>Q: total des avis impactés hors de B
    Q-->>R: nombre N
    R->>F: fiches validées des espaces
    F-->>R: fiches
    R->>R: fusion triée de K, B et des fiches, sans doublon, puis tranche de la page
    R->>Q: impacts actifs des seuls avis de la page
    Q-->>R: projets concernés par avis
    R-->>R: total = N + taille de B admise + fiches admises
```

Explication : chaque source est lue triée selon `ORDRE` et limitée à `(page+1)·size` clés ; la tranche de la page est contenue dans l'union de ces préfixes, car chaque élément des `(page+1)·size` premiers de l'union figure parmi les `(page+1)·size` premiers de sa source. Le total vient d'un décompte SQL qui exclut les avis déjà présents dans `B` (`NOT EXISTS`/`<> ALL (?)`), ce qui compte une seule fois un avis présent dans les deux sources. Le contenu complet (signal, projets) n'est lu que pour les éléments de la page.

### Lectures d'impacts par projet (PERF-05)

- Décompte : `SELECT i.level, count(*) FROM project_impact i WHERE i.project_id = ? AND i.workspace_id = ANY (?) AND i.state IN ('OUVERT','CONFIRME') GROUP BY i.level`, sous `ContexteBase.duCompte` ; `OutilsProjets.alertesParNiveau` construit la même `TreeMap`.
- Alertes d'un projet : variante de `forProject` avec `ORDER BY i.updated_at DESC, i.id LIMIT ?` [DÉCISION — porteur du projet, 2026-11-29, Q-2], appelée avec `nombreMax`.
- Signaux d'un projet : `SELECT s.id FROM signal s WHERE EXISTS (SELECT 1 FROM project_impact i WHERE i.signal_id = s.id AND i.project_id = ? AND i.workspace_id = ANY (?) AND i.state IN (…)) ORDER BY s.modified_at DESC, s.id LIMIT ?`, limite `PAR_ABONNEMENT`.

## États et transitions

Non applicable — aucun cycle de vie modifié.

## Contrats d'interface

Contrat exécutable : `/q/openapi` et l'instantané de l'IHM. Changements :

| Élément | `GET /api/v1/radar/espaces/{espaceId}/dettes` | `GET /api/v1/me/watch` |
|---|---|---|
| Authentification / autorisations | membre de l'espace (inchangé ; 404 sinon) | authentifié (inchangé) |
| Paramètres | `page` (≥ 0, défaut 0), `size` (défaut 50, [1, 200]) ; non entier → 400 `DONNEE_INVALIDE` | idem |
| Réponse | `{items: DetteVersion[], page, size, total}` | `{items: WatchItem[], page, size, total}` |
| Tri | `fin_support_le, p.name, d.cle, d.id` (existant complété par l'identifiant) | `modifiedAt` décroissant, puis `signalId` (remplace l'ordre de première correspondance) |
| Compatibilité | **BREAKING** (tableau → objet), assumé [DÉCISION — porteur du projet, 2026-11-29, Q-1] ; client IHM du radar adapté dans le même changement | **BREAKING**, assumé [DÉCISION — porteur du projet, 2026-11-29, Q-1] ; aucun client IHM ni desktop |

`GET /api/v1/me/veille` : schéma inchangé (PRF-09) ; `total` et contenu des pages corrigés (PRF-10), projets concernés complets (INV-3). Outils MCP : schéma inchangé ; `get_security_alerts` filtré par projet rend les plus récents [DÉCISION — porteur du projet, 2026-11-29, Q-2]. Aucune profondeur de page maximale : une page au-delà du total rend `items` vide [DÉCISION — porteur du projet, 2026-11-29, Q-3].

## Persistance et intégrité

Une migration d'index, `V34__index_avis_impactants.sql` : `project_impact_actifs_avis (workspace_id, signal_id)`, partiel sur les impacts `OUVERT` et `CONFIRME` (D5) ; aucune donnée, aucun droit ni aucune politique modifiés. Autres index utilisés : `project_impact_projet_etat` (V20) pour les lectures par projet, `dette_version_workspace` (V12) pour les dettes d'un espace. Un index `dette_version (workspace_id, fin_support_le)` n'est ajouté que si la mesure (tâche 4.3) montre un besoin ; son numéro de migration est réservé à ce moment, pas avant [DÉCISION — porteur du projet, 2026-11-29, Q-4 ; D6].

## Transactions, concurrence et idempotence

Lectures seules. Pagination par décalage : une insertion entre deux pages peut décaler un élément (compromis accepté par ADR-0040, option A). Les lectures d'une même page de « Ma veille » ne sont pas dans une transaction commune : `total` et la tranche peuvent différer d'une collecte concurrente ; aucune garantie de plus n'est proposée.

## Sécurité et isolation

Toutes les nouvelles requêtes s'exécutent sous `ContexteBase.duCompte` (RLS, ADR-0016) et filtrent `workspace_id = ANY (espaces de l'appelant)` (COR-08, PRF-05). Le filtre `PROJECT` d'un projet hors périmètre ne retient rien (PERF-05-S3). La matrice des rôles (`MatriceRolesTest`) doit rester inchangée.

## Gestion des erreurs et reprise

Inchangée : `DONNEE_INVALIDE` pour un paramètre non entier ; erreur SQL → `IllegalStateException` remontée (ADR-0039).

## Observabilité

Aucune métrique nouvelle. La campagne de performance (PERF-02) mesure `get_project_context`, `get_security_alerts` et `GET /api/v1/me/veille`.

## Performance et stratégie de mesure

- [EXISTANT] `get_project_context` : p95 124,6 ms sur 1 000 impacts actifs par projet (`docs/architecture/quality/mesure-performance-api-mcp.md`, cité par AUD-PER-33).
- [EXIGENCE] PRF-07 : « Ma veille » p95 < 500 ms sur le jeu de référence et sur la grande table ; ce changement ne doit pas la dégrader.
- [EXISTANT] Mesures du 2026-12-01 (`e2e/resultats/performance/`) : « Ma veille » p95 170 ms (186 ms avant le changement) ; dernière page p95 155 ms et pages de 200 éléments p95 372 ms au plus, sur 1 000 avis impactants ; dettes d'un espace de 2 000 dettes p95 75 ms, dont environ 40 ms dans ses deux lectures, la politique RLS étant évaluée sur chacune de ses 2 000 lignes (`EXPLAIN`). Conclusions : aucune profondeur maximale (Q-3) ; pas d'index des dettes (Q-4), le décompte lit toutes les dettes de l'espace quel que soit l'index.
- Méthode : rejouer la campagne (`e2e/resultats/performance/`) avant et après ; aucune nouvelle cible chiffrée n'est proposée. La mesure porte deux conditions : une profondeur maximale de « Ma veille » n'est envisagée que si les pages profondes dégradent PRF-07 (Q-3) ; un index des dettes n'est créé que si la lecture paginée des dettes le montre (Q-4).

## Compatibilité, migration et retour arrière

Déploiement unique serveur + IHM (même image, `compose.yaml`). Rupture assumée pour les clients tiers de `/dettes` et `/me/watch` (tableau → page), signalée dans la note de version [DÉCISION — porteur du projet, 2026-11-29, Q-1]. Retour arrière : revenir au commit précédent ; aucune donnée modifiée. V34 n'ajoute qu'un index : `DROP INDEX project_impact_actifs_avis` et retrait de sa ligne de `flyway_schema_history`.

## Décisions, alternatives et compromis

### D1 — Paginer `/dettes` par la base

- **Statut** : [DÉCISION — porteur du projet, 2026-11-29, Q-1] ; mise en œuvre [PROPOSITION]
- **Choix** : `LIMIT ? OFFSET ?` et `count(*)` sous la RLS, tri existant complété par `d.id`.
- **Justification** : la liste croît avec les inventaires (périmètre d'ADR-0040).
- **Alternatives écartées** : garder un tableau et documenter la borne — écarté [DÉCISION — porteur du projet, 2026-11-29, Q-1] : aucune borne de configuration n'existe (une dette par composant en fin de support).
- **Compromis** : rupture de contrat, client IHM à adapter.
- **ADR** : application d'ADR-0040 (Proposé).

### D2 — Paginer `/me/watch` en mémoire après composition bornée

- **Statut** : [DÉCISION — porteur du projet, 2026-11-29, Q-1] ; mise en œuvre [PROPOSITION]
- **Choix** : les signaux retenus restent bornés par `PAR_ABONNEMENT` × nombre d'abonnements (D4) ; tri `modifiedAt` décroissant puis identifiant, tranche par `Page.extraire`, impacts lus pour les seuls signaux de la page.
- **Justification** : l'ensemble est déjà borné par la configuration ; seule la réponse et la lecture des impacts grossissaient.
- **Alternatives écartées** : garder un tableau et documenter la borne (100 signaux par abonnement) — écarté [DÉCISION — porteur du projet, 2026-11-29, Q-1] ; pagination SQL — l'union de critères hétérogènes n'est pas une requête unique.
- **Compromis** : l'ordre de première correspondance disparaît.
- **ADR** : non : décision locale.

### D3 — Décompte agrégé et limite dans la requête pour le MCP

- **Statut** : [PROPOSITION] ; ordre « plus récents » : [DÉCISION — porteur du projet, 2026-11-29, Q-2]
- **Choix** : `GROUP BY level` ; `ORDER BY updated_at DESC, id LIMIT ?`.
- **Justification** : action d'AUD-PER-33 ; aligne l'ordre filtré sur l'ordre global (`ImpactQueries.pourEspaces`, `updated_at DESC`).
- **Alternatives écartées** : paginer `forProject` sans changer l'ordre — écarté [DÉCISION — porteur du projet, 2026-11-29, Q-2] : rendrait toujours les plus anciens.
- **Compromis** : ordre visible modifié pour `get_security_alerts` filtré.
- **ADR** : non : décision locale.

### D4 — Filtre `PROJECT` borné à `PAR_ABONNEMENT`

- **Statut** : [PROPOSITION]
- **Choix** : les 100 signaux les plus récemment modifiés qui impactent activement le projet.
- **Justification** : même borne et même ordre que la recherche par critères (`SignalQueries.search`).
- **Alternatives écartées** : borne propre au filtre `PROJECT` — aucune source ne la fixe.
- **Compromis** : un projet impacté par plus de 100 avis n'en remonte que 100 dans `/me/watch` ; « Ma veille » les restitue tous par la voie des profils (avis impactant un projet des espaces).
- **ADR** : non : décision locale.

### D5 — « Ma veille » par fusion de sources triées et total compté par la base

- **Statut** : [PROPOSITION]
- **Choix** : DC-1 ; clés d'avis triées par `coalesce(published_at, modified_at) DESC NULLS LAST, 'AVIS_SECURITE', id::text`, limitées à `(page+1)·size` ; total par `count(DISTINCT signal_id)` hors abonnements. Les deux lectures partent des couples (espace, avis) lus par sauts dans l'index `project_impact_actifs_avis` (V34), un impact par couple : la politique `project_impact_lecture` (`argos_espace_lisible`, non intégrable) est évaluée sur ces seules lignes.
- **Justification** : total exact (sprint 4), mémoire bornée par la profondeur de page et non par le nombre d'impacts (ADR-0040, critère 4) ; le filtre des profils est uniforme sur les avis (contexte), donc compatible avec un décompte SQL.
- **Alternatives écartées** : (a) lire toutes les clés d'avis en mémoire — exact mais mémoire proportionnelle au nombre d'avis impactés ; (b) annoncer la troncature (`tronque`) — laissée par l'audit mais contraire au critère de sortie du sprint 4 ; (c) relever `LIMITE_IMPACTS` — recule le problème.
- **Alternatives écartées (lecture des avis)** : lire tous les impacts actifs (`EXISTS` et `count(DISTINCT signal_id)` directs) — la politique est évaluée sur chaque impact : sur 20 150 impacts actifs, 222 ms pour le décompte contre 11 ms sans la politique ; réécrire la politique pour l'évaluer une fois par requête — non retenu : touche au cloisonnement (ADR-0016) alors que les requêtes suffisent à tenir la cible.
- **Compromis** : coût proportionnel au nombre d'avis impactants (une descente d'index par couple) ; coût d'une page profonde proportionnel à `(page+1)·size`, sans profondeur maximale [DÉCISION — porteur du projet, 2026-11-29, Q-3] tant que la mesure (tâche 4.3) n'en montre pas le besoin ; trois lectures au lieu d'une.
- **Alternatives écartées (profondeur)** : profondeur maximale (page refusée ou vide au-delà d'un seuil) — écartée [DÉCISION — porteur du projet, 2026-11-29, Q-3] faute de besoin mesuré.
- **ADR** : non : application d'ADR-0040 et de PRF-09.

### D6 — Index des dettes conditionné à la mesure

- **Statut** : [DÉCISION — porteur du projet, 2026-11-29, Q-4]
- **Choix** : aucun index des dettes ni migration pour eux dans ce changement ; si la mesure (tâche 4.3) montre que la lecture paginée des dettes d'un espace dégrade la latence, ajouter `dette_version (workspace_id, fin_support_le)` par une migration dont le numéro (premier libre, V34 portant l'index des avis impactants) est réservé à ce moment.
- **Justification** : la RLS filtre `workspace_id` et `dette_version_composant` (V27) existe ; aucun besoin mesuré aujourd'hui.
- **Alternatives écartées** : créer l'index d'emblée ou réserver son numéro dès maintenant — écarté [DÉCISION — porteur du projet, 2026-11-29, Q-4].
- **Compromis** : un index ajouté après coup demande une tâche et une migration supplémentaires.
- **ADR** : non : décision locale.

## Risques

- Régression de latence de « Ma veille » (PRF-07) → mesure avant/après, plan d'exécution vérifié sur la grande table ; une profondeur maximale n'est réexaminée qu'au vu de cette mesure (D5).
- Écart d'ordre entre SQL et `ORDRE` Java (dates nulles, comparaison des identifiants) → test d'égalité page par page avec l'union calculée en mémoire sur un petit jeu (INV-1).

## Écarts code / tests / specs / documentation

- `get_security_alerts` : ordre « plus anciens » avec projet, « plus récents » sans projet ; la spec `serveur-mcp` ne le fixe pas → aligné par D3 [DÉCISION — porteur du projet, 2026-11-29, Q-2].
- Javadoc de `VeilleProfilsResource` (ligne 74) et fiche `profils-veille` : « `total` est la taille de l'union », faux au-delà de 200 impacts → corrigés par la tâche documentaire.
- Fiche `profils-veille` (ligne 192) : cite encore l'index `project_impact_recents` (V21), remplacé par `project_impact_actifs_recents` (V27) → corrigé par la même tâche.

## Stratégie de vérification

| Exigence / scénario | Niveau de test | Moyen de preuve | État |
|---|---|---|---|
| PERF-04-S1, S3, S4 | intégration | test des dettes paginées (`RadarResource`), 70 dettes | à écrire |
| PERF-04-S2, S3, S5 | intégration | test de `/me/watch` paginé, 60 avis, réponse objet ; tests `argos-ui` | à écrire |
| PERF-05-S1 | intégration | `get_project_context` sur 1 000 impacts, décompte comparé | à écrire |
| PERF-05-S2 | intégration | `get_security_alerts` avec projet et `limit=5` | à écrire |
| PERF-05-S3 | intégration | abonnement `PROJECT` sur 150 signaux | à écrire |
| PERF-05-S4 | intégration | tests MCP existants (projet introuvable) | existant, à relancer |
| PRF-10-S1 à S4 | intégration | test « Ma veille » au-delà de 200 impacts, comparaison avec l'union en mémoire (INV-1), page 100 vide | à écrire |
| PRF-07 | mesure | campagne de performance avant/après | exécutée (2026-12-01) : cible tenue |

## Documentation durable impactée

- `/docs/specifications/performance-api-mcp.md` (PERF-04, PERF-05), `/docs/specifications/profils-veille.md` (PRF-10, corrections), `/docs/specifications/radar-standards.md` (contrat des dettes), `/docs/specifications/abonnements-veille.md` (`/me/watch`, filtre `PROJECT`), `/docs/specifications/serveur-mcp.md` (ordre de `get_security_alerts`).
- arc42 §8.10 (liste des opérations paginées) ; inventaire `/docs/architecture/diagrams/README.md` si DC-1 est reporté dans une fiche.

## Questions ouvertes

Aucune : Q-1 à Q-4 sont tranchées le 2026-11-29 (D1 à D3, D5, D6).
