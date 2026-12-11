# Fiche capacité : `recherche-veille`

| Élément | Valeur |
|---|---|
| Préfixe d'exigences | `RCH` |
| Spec de référence | [`/openspec/specs/recherche-veille/spec.md`](/openspec/specs/recherche-veille/spec.md) |
| Changements en cours | [`refondre-navigation-et-pages`](/openspec/changes/refondre-navigation-et-pages/proposal.md) (RCH-08, [PROPOSITION]) |
| Changements archivés | [`2026-11-18-rechercher-et-filtrer`](/openspec/changes/archive/2026-11-18-rechercher-et-filtrer/proposal.md) |
| Changements archivés, suite | [`durcir-autorisations-et-debits`](/openspec/changes/archive/2026-11-25-durcir-autorisations-et-debits/proposal.md) (RCH-06) |
| Changement du sprint 10 | [`2026-11-27-accelerer-requetes-chaudes`](/openspec/changes/archive/2026-11-27-accelerer-requetes-chaudes/proposal.md) (RCH-07) — archivé |
| Statut de la capacité | livrée |
| Composants (arc42 §5) | `signal`, `impact-engine`, `API & Security`, `workspace`, `mcp-server`, IHM — couche contenu |

## Objectif

[EXISTANT — `rechercher-et-filtrer`] Retrouver vite l'information utile et rappeler ses recherches habituelles, sans jamais voir ce qui ne nous est pas destiné.

## Acteurs

| Acteur | Interaction | Statut |
|---|---|---|
| Utilisateur | recherche, filtre, enregistre des vues par l'API REST (portail et client desktop, clients de cette API) | [EXISTANT] — `api/recherche/RechercheVeilleTest` |
| Utilisateur du portail ou du client desktop | recherche, filtre, enregistre, rappelle et supprime des vues dans l'écran « Recherche » de `argos-ui` (routes `/recherche` et `/recherche/vues/:id`) | [EXISTANT] — `argos-ui/tests/recherche.test.mjs` ; E2E `e2e/tests/recherche.spec.ts` (portail) et `e2e/desktop/recherche.spec.ts` (vue enregistrée sur le portail, rappelée dans le client desktop) |
| Assistant IA (client MCP) | recherche des signaux de sécurité par l'outil `search_signals` | [EXISTANT] — `mcp/RechercheMcpTest` |

## Périmètre et exclusions

Inclus :

- Éléments cherchés : signaux de sécurité (données publiques) et actualités web (articles de flux, changements de pages surveillées), cloisonnées par espace et par compte.
- Recherche par l'API REST (`GET /api/v1/recherche`), vues enregistrées (`/api/v1/vues`) et outil MCP `search_signals`, qui ne restitue que les signaux de sécurité [EXISTANT — `argos-server/src/main/java/io/argos/mcp/OutilsSecurite.java` (`criteres` : type `AVIS_SECURITE` seul), `mcp/RechercheMcpTest`].
- Écran de recherche de `argos-ui`, commun au portail et au client desktop : mots, période (dont « 30 derniers jours »), gravité minimale, technologies, type de contenu, projet, résultats paginés avec liens sources, vues enregistrées. L'écran exige une session ouverte (garde des vues) et appelle l'API avec le jeton porteur de l'utilisateur ; une recherche dispose d'un délai de 20 s et un nouveau chargement annule le précédent.

Exclus :

- La recherche sémantique et les embeddings (ADR-0015 : différés).
- La connexion OIDC de l'IHM (obtention et envoi du jeton), qui relève d'un autre changement.
- Le partage d'une vue entre utilisateurs.

## Préconditions et déclencheurs

Utilisateur authentifié par un jeton OIDC valide ; la recherche est déclenchée à chaque appel, sans index externe à synchroniser.

## Entrées, sorties et validations

| Entrée / sortie | Contenu | Validation ou contrainte | Statut |
|---|---|---|---|
| Recherche | `q` (mots, syntaxe web : mots, "expression", `or`, `-exclusion`), `projet`, `technologie`, `type`, `gravite`, `horizon`, `profil` (répétables sauf `q`, `gravite`, `horizon`), `page`, `taille` | `q` ≤ 500 caractères ; 20 valeurs par filtre ; `type` ∈ {`AVIS_SECURITE`, `ARTICLE`, `CHANGEMENT_PAGE`} ; `gravite` ∈ {`LOW`, `MODERATE`, `MEDIUM`, `HIGH`, `CRITICAL`} ; `horizon` de 1 à 3 650 jours ; `profil` publié au catalogue ; `projet` d'un espace de l'appelant ; `taille` de 1 à 100. Erreur 400 `CRITERE_INVALIDE` avec l'attribut en cause | [EXISTANT] — `api/recherche/RechercheVeilleTest#entreesNonFiables` |
| Résultats | page : éléments (type, identifiant, source, identifiant externe, titre, extrait de 300 caractères, gravité, date, lien, pertinence, projets visibles), `page`, `taille`, `total` (au plus 1 000), `totalPlafonne`, `message` | titre, extrait et lien sont des données externes à rendre comme texte ; seuls les liens `http` et `https` sont restitués | [EXISTANT] — `api/recherche/RechercheVeilleTest` |
| Vue enregistrée | `nom` (1 à 120 caractères, unique par utilisateur), `criteres` (mêmes mots et filtres que la recherche) | 100 vues par utilisateur (`argos.recherche.vues-max`) ; 409 `VUE_EXISTANTE` ou `LIMITE_VUES` | [EXISTANT] — `api/recherche/RechercheVeilleTest#rch04S1VueRappelee` |
| `search_signals` (MCP) | `query`, `technologies`, `packages`, `sources`, `project_ids`, `severity`, `horizon_days`, `limit` | au moins un mot ou un filtre ; `PARAMETRES_INVALIDES` sinon ; titre et résumé en `TexteExterne` | [EXISTANT] — `mcp/RechercheMcpTest`, `mcp/OutilsConsultationMcpTest` |

## Règles métier

| Règle | Exigence(s) | Source | Statut |
|---|---|---|---|
| Recherche plein texte PostgreSQL dans le titre, le résumé ou le contenu, analysée par les configurations `french`, `english` et `simple` (identifiants d'avis, noms de projets) ; tri par pertinence (`ts_rank`), puis du plus récent au plus ancien ; liste vide accompagnée du message « Aucun élément ne correspond à votre recherche. » | RCH-01 | ADR-0015 ; Q-1 | [EXISTANT] — `api/recherche/RechercheVeilleTest#rch01S1MotTrouve`, `rch01RechercheBilingue`, `rch01S2AucunResultat` |
| Filtres combinés par ET, valeurs d'un même filtre par OU : projet (impact ou rapprochement visible), technologie (mot du texte, écosystème ou paquet affecté, technologie rapprochée), type, gravité minimale (exclut les éléments sans gravité), horizon (éléments des N derniers jours), profil (types relevant des catégories de sources du profil) | RCH-02 | maquette « Fil de veille » ; PRF-02 | [EXISTANT] — `api/recherche/RechercheVeilleTest#rch02S1FiltresCombines` |
| Un élément, un impact, un rapprochement ou un nom de projet d'un espace dont l'utilisateur n'est pas membre n'est jamais renvoyé ni ne fait correspondre un élément ; un projet d'un autre espace en filtre est refusé (404) et le refus journalisé | RCH-03 | ACC-04 ; risque R-17 | [EXISTANT] — `api/recherche/RechercheVeilleTest#rch03S1MotPresentDansUnAutreEspace`, `rch03CloisonnementSousArgosApp`, `mcp/RechercheMcpTest` |
| Les projets filtrés sont contrôlés avant la lecture de `page` et `taille` : un projet inconnu et un projet d'un autre espace reçoivent la même réponse 404 (« Ressource introuvable. »), même avec un paramètre de pagination non entier ou hors bornes ; seul le second refus est journalisé | RCH-03 | [DÉCISION — porteur du projet, 2026-11-19 ; H5] (formaliser-chaine-securite-poc, design.md D7, révision H) | [EXISTANT] — `api/ParametresPaginationTest#rechercheControleLesProjetsAvantLaPagination` |
| Une vue n'est lue, rappelée et supprimée que par son auteur ; la vue d'un autre utilisateur est refusée (404) et le refus journalisé, avec la même réponse qu'une vue inexistante (« Ressource introuvable. ») ; une vue rappelée est rejouée sous les droits courants | RCH-04 | maquette « Mes vues » ; arc42 §8.2 | [EXISTANT] — `api/recherche/RechercheVeilleTest#rch04S1VueRappelee`, `rch04S2VueDUnAutreUtilisateur` |
| Latence API p95 sous la cible Q-05 (500 ms) pour une campagne de recherches filtrées sur le volume Q-2 | RCH-05 | arc42 §10.2 Q-05 ; QS-13 ; Q-2 | [EXISTANT] — mesure du 2026-11-16 : p95 = 250 ms, avant la migration V28 (sélection par `argos_rechercher_veille`, migration V11, tous les éléments correspondants classés) ([rapport QS-13](../architecture/quality/mesure-qs13-recherche.md)) |
| Un profil ne retient que les types d'éléments de ses catégories de sources : `avis-securite` pour les signaux ; les actualités web ne relèvent d'aucune catégorie publiée | RCH-02 | manifestes du catalogue | [EXISTANT] — `argos-server/src/main/java/io/argos/signal/recherche/RechercheVeille.java` (`CATEGORIES`, `typesDesCategories`) ; le filtre par profil lui-même est [EXIGENCE] (RCH-02) |
| L'horizon porte sur la date de l'élément (publication, sinon modification ou réception) : éléments des N derniers jours | RCH-02 | maquette « Fil de veille » | [EXISTANT] — `argos-server/src/main/resources/db/migration/V28__recherche_bornee.sql` (`argos_selectionner_veille` : `coalesce(published_at, modified_at)` pour les avis, `coalesce(publie_le, recu_le)` pour les actualités), `api/recherche/RechercheVeilleTest#rch02S1FiltresCombines` ; l'horizon lui-même est [EXIGENCE] (RCH-02) |
| Limite de débit par compte de 60 requêtes par minute (`argos.recherche.debit.requetes-par-minute`), commune à `GET /api/v1/recherche` et à `GET /api/v1/vues/{id}/resultats` ; au-delà, 429 avec `Retry-After`, refus journalisé `LIMITE_DEBIT`, aucune recherche exécutée | RCH-06 | AUD-SEC-09 ; décision du porteur, 2026-11-24 | [EXIGENCE] — `durcir-autorisations-et-debits` (archivé) ; `api/recherche/LimiteDebitRechercheVeilleTest`, `api/recherche/LimiteRechercheTest` |
| La sélection renvoie au plus 1 001 candidats, les plus récents ; la pertinence n'est calculée que pour les 1 000 plus récents ; le total restitué vaut au plus 1 000, avec `totalPlafonne` vrai au-delà (« plus de 1 000 résultats ») | RCH-07 | AUD-PER-07 ; décision du porteur du projet, 2026-11-26 | [EXIGENCE] — `2026-11-27-accelerer-requetes-chaudes` (archivé) ; `api/recherche/RechercheBorneeTest` (RCH-07-S1, S2) |

## Droits d'accès et restrictions

- Sélection : la fonction `argos_selectionner_veille` (migration V28), exécutée par le rôle `argos_app` avec le compte courant, applique explicitement les règles de visibilité des politiques RLS (espaces lisibles, actualité de son périmètre citée par une source visible, impacts et rapprochements d'un espace lisible) ; sans compte courant, elle ne renvoie rien.
- Restitution : chaque élément de la page est relu sous la RLS d'`argos_app` ; les projets cités sont limités, en plus, aux espaces de l'appelant.
- Les mots saisis ne sont que des paramètres liés : aucune saisie n'est concaténée au SQL.

## Effets de bord observables

Vues enregistrées (table `workspace_vue`) ; refus d'accès journalisés (`refus_acces`) ; appels MCP journalisés (`mcp_appel`). Aucune autre donnée modifiée.

## Qualités mesurables

| Qualité | Mesure | Statut |
|---|---|---|
| Latence API p95 d'une campagne de 11 recherches filtrées, 120 000 éléments visibles (100 000 actualités de l'espace et 20 000 signaux publics), 100 000 actualités d'un autre espace écartées | 250 ms le 2026-11-16, avant la migration V28 (cible Q-05 : 500 ms) | [EXISTANT] — `api/recherche/MesurePerformanceRechercheTest`, [rapport QS-13](../architecture/quality/mesure-qs13-recherche.md) |
| `GET /api/v1/recherche?q=performance`, jeu de 1 000 avis, 200 appels, 4 clients simultanés, révision `0143ea8` (postérieure à la migration V28) | p95 = 59,1 ms le 2026-12-01 (cible Q-05 : 500 ms) | [EXISTANT] — `e2e/performance/mesure.mjs` (requête `q=performance`), [rapport de la campagne](../architecture/quality/mesure-performance-api-mcp.md) |
| Mot présent dans tous les éléments (120 000 correspondances) | mesure d'avant la migration V28, qui classait les 120 000 éléments : p95 ≈ 3,7 s (3 722 ms le 2026-11-16, [rapport QS-13](../architecture/quality/mesure-qs13-recherche.md)). Depuis V28, `RechercheVeille.PLAFOND` limite le classement à 1 000 éléments : le cas n'est pas remesuré, ni par `api/recherche/MesurePerformanceRechercheTest` ni par la campagne du 2026-12-01 | [QUESTION] — risque R-16 : quelle latence p95 pour un mot présent dans tous les éléments avec le classement borné, et quand la mesurer ? (porteur du projet) |

## Diagrammes

### DF-RCH-1 — Une recherche filtrée

- **Question** : dans quel ordre droits, mots et filtres s'appliquent-ils ?
- **Type** : organigramme
- **Portée** : implémentation de `rechercher-et-filtrer`
- **Exigences** : RCH-01, RCH-02, RCH-03

```mermaid
flowchart LR
    A["Mots et filtres<br/>validés par l'API"] --> B["Éléments visibles :<br/>espaces lisibles du compte,<br/>signaux publics"]
    B --> C["Correspondance<br/>plein texte (index GIN)"]
    C --> D["Filtres projet, technologie,<br/>type, gravité, horizon, profil"]
    D --> E["Tri par pertinence<br/>puis date, page"]
    E --> F["Relecture sous RLS<br/>et projets visibles"]
```

Les droits limitent d'abord l'ensemble cherché : un élément d'un autre espace n'entre jamais dans les résultats, et la relecture sous RLS écarte tout élément que la sélection aurait retenu à tort.

## Critères d'acceptation

Scénarios RCH-01-S1 à RCH-05-S1 du changement ; QS-13 (recherche). Scénarios RCH-06-S1 à RCH-06-S3 (`api/recherche/LimiteDebitRechercheVeilleTest`, `api/recherche/LimiteRechercheTest`) et RCH-07-S1, RCH-07-S2 (`api/recherche/RechercheBorneeTest`) de la [spec de référence](/openspec/specs/recherche-veille/spec.md).

## Interprétations introduites par un changement

- Vues strictement personnelles, sans partage (RCH-04) : à faire valider.
- `search_signals` ne restitue que les signaux de sécurité : les actualités web restent hors du serveur MCP tant que leurs champs n'ont pas été réexaminés au regard de MCP-05 [EXISTANT — `OutilsSecurite#criteres`, `mcp/RechercheMcpTest`].
- `search_signals` combine tous ses critères par ET et trie par pertinence puis par date de publication (à défaut de modification), comme l'API REST ; `technologies`, `packages` et `sources` ne se combinent pas par OU [EXISTANT — `argos-server/src/main/resources/db/migration/V28__recherche_bornee.sql`, `RechercheVeille` (`ORDER BY rang DESC, date_ref DESC NULLS LAST, id`)].

## Écarts constatés

- Le point d'accès `GET /api/v1/projects` (liste des projets visibles, `io.argos.api.ProjectResource`, [inventaire-sbom](inventaire-sbom.md)) existe ; l'écran Recherche ne l'appelle pas (`argos-ui/src/views/RechercheView.vue`, `argos-ui/src/api/recherche-criteres.ts`) : son filtre projet propose les projets cités par les résultats affichés ou par une vue rappelée, et accepte l'identifiant d'un projet [EXISTANT — `argos-ui/src/views/RechercheView.vue` (`ajouterProjet`), `argos-ui/src/api/recherche-criteres.ts` (`projetsConnus`) ; D8 de `rechercher-et-filtrer`, archivé].
- La mesure QS-13 (`api/recherche/MesurePerformanceRechercheTest`) est lancée à la demande et non par `mvn verify`. Son rapport versionné date du 2026-11-16, avant la migration V28, et classe tous les éléments correspondants : la tenue de la cible pour un mot présent dans tous les éléments n'est pas mesurée avec le classement borné de RCH-07 (risque R-16, [QUESTION] des qualités mesurables).

## Questions ouvertes

| ID | Question | Impact | Destinataire |
|---|---|---|---|
| Q-1 | Faut-il une recherche bilingue français et anglais (racines des mots) ? | répondue le 2026-11-16 : oui : recherche plein texte PostgreSQL avec les configurations `french` et `english`, sans moteur externe [DÉCISION] | Product Owner |
| Q-2 | Quel volume d'éléments viser par espace pour mesurer la performance ? | répondue le 2026-11-16 : 100 000 éléments par espace pour la mesure de performance [DÉCISION] | porteur du projet |

## Traçabilité

| Exigence | Scénarios | Conception / diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| RCH-01 | RCH-01-S1, RCH-01-S2 | Composants, DF-RCH-1, Écran de recherche | 1.1, 1.3, 5.1, 5.2 | `api/recherche/RechercheVeilleTest`, `mcp/RechercheMcpTest`, `argos-ui/tests/recherche.test.mjs` |
| RCH-02 | RCH-02-S1 | Composants, DF-RCH-1, Écran de recherche | 1.2, 5.2 | `api/recherche/RechercheVeilleTest#rch02S1FiltresCombines`, `argos-ui/tests/recherche.test.mjs` |
| RCH-03 | RCH-03-S1 | Sécurité et isolation | 1.1, 1.3 | `api/recherche/RechercheVeilleTest#rch03S1MotPresentDansUnAutreEspace`, `rch03CloisonnementSousArgosApp`, `mcp/RechercheMcpTest#rch03MotPresentDansUnAutreEspace` |
| RCH-04 | RCH-04-S1, RCH-04-S2 | Composants, Écran de recherche | 2.1, 5.3, 4.2 | `api/recherche/RechercheVeilleTest#rch04S1VueRappelee`, `rch04S2VueDUnAutreUtilisateur`, `argos-ui/tests/recherche.test.mjs`, E2E `e2e/tests/recherche.spec.ts` (portail) et `e2e/desktop/recherche.spec.ts` (vue enregistrée sur le portail, rappelée dans le client desktop) |
| RCH-05 | RCH-05-S1 | Performance | 2.2 | `api/recherche/MesurePerformanceRechercheTest`, [rapport QS-13](../architecture/quality/mesure-qs13-recherche.md) |
| RCH-06 | RCH-06-S1 à RCH-06-S3 | `durcir-autorisations-et-debits` D3 | 3.1, 3.3 | `api/recherche/LimiteDebitRechercheVeilleTest`, `api/recherche/LimiteRechercheTest` (horloge injectée), `commun/securite/LimiteurDebitTest` |
| RCH-07 | RCH-07-S1, S2 | `2026-11-27-accelerer-requetes-chaudes` D9 | 6.1 | `api/recherche/RechercheBorneeTest` ; `argos-ui/tests/recherche.test.mjs` |
