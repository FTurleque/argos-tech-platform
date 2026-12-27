# Fiche capacité : `recherche-veille`

| Élément | Valeur |
|---|---|
| Préfixe d'exigences | `RCH` |
| Spec de référence | [`/openspec/specs/recherche-veille/spec.md`](/openspec/specs/recherche-veille/spec.md) |
| Changements archivés du 2026-12-12 | [`refondre-navigation-et-pages`](/openspec/changes/archive/2026-12-12-refondre-navigation-et-pages/proposal.md) (RCH-08) |
| Changements archivés | [`2026-11-18-rechercher-et-filtrer`](/openspec/changes/archive/2026-11-18-rechercher-et-filtrer/proposal.md) |
| Changements archivés, suite | [`durcir-autorisations-et-debits`](/openspec/changes/archive/2026-11-25-durcir-autorisations-et-debits/proposal.md) (RCH-06) |
| Changement du sprint 10 | [`2026-11-27-accelerer-requetes-chaudes`](/openspec/changes/archive/2026-11-27-accelerer-requetes-chaudes/proposal.md) (RCH-07) — archivé |
| Changement archivé du 2026-12-27 | [`ecrire-ordre-des-resultats-de-recherche`](/openspec/changes/archive/2026-12-27-ecrire-ordre-des-resultats-de-recherche/proposal.md) (RCH-01 modifiée) |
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
- Écran de recherche de `argos-ui`, commun au portail et au client desktop, ouvert par « Recherche » du menu « S'abonner » : mots, période (dont « 30 derniers jours »), gravité minimale, technologies, type de contenu, projet, résultats paginés avec liens sources, vues enregistrées. L'écran exige une session ouverte (garde des vues) et appelle l'API avec le jeton porteur de l'utilisateur ; une recherche dispose d'un délai de 20 s et un nouveau chargement annule le précédent.
- [EXIGENCE — [`refondre-navigation-et-pages`](/openspec/changes/archive/2026-12-12-refondre-navigation-et-pages/proposal.md) (archivé), RCH-08 ; implémentée dans `argos-ui/src/views/RechercheView.vue` (écran) et `argos-ui/src/views/recherche/SectionSujets.vue`, `argos-ui/src/views/recherche/sujets-trouves.ts` (section)] Sujets à suivre : les mots de la recherche sont aussi envoyés, en parallèle, à la lecture du catalogue des sujets (`GET /api/v1/sujets`, catégorie par défaut, filtre `q`, page 0 de 6 sujets, `TAILLE_SUJETS_RECHERCHE` de `argos-ui/src/api/sujets-criteres.ts`). La section « Sujets à suivre » précède la section « Éléments de veille » : elle annonce le nombre de sujets trouvés, montre pour chacun son libellé, sa description, la précision « Inclus » le cas échéant et le bouton de suivi (SUJ-03, SUJ-04, SUJ-05), et, au-delà des 6 premiers, un lien vers « Gérer ma veille ». Sans mots, elle invite à en saisir ; sans résultat, elle dit qu'aucun sujet ne correspond ; son échec s'affiche dans la section sans masquer les éléments de veille. Un suivi met à jour le bouton sans relancer la recherche et s'annonce aux aides techniques.

Exclus :

- La recherche sémantique et les embeddings (DATA-0054 : différés).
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
| Recherche plein texte PostgreSQL dans le titre, le résumé ou le contenu, analysée par les configurations `french`, `english` et `simple` (identifiants d'avis, noms de projets) ; tri par pertinence (`ts_rank`), puis du plus récent au plus ancien, puis par identifiant ; liste vide accompagnée du message « Aucun élément ne correspond à votre recherche. » | RCH-01 | DATA-0054 ; Q-1 | [EXISTANT] — `api/recherche/RechercheVeilleTest#rch01S1MotTrouve`, `rch01RechercheBilingue`, `rch01S2AucunResultat`, `rch01S3PertinenceEgalePlusRecentDAbord`, `rch01PertinenceEtDateEgalesParIdentifiant` |
| Filtres combinés par ET, valeurs d'un même filtre par OU : projet (impact ou rapprochement visible), technologie (mot du texte, écosystème ou paquet affecté, technologie rapprochée), type, gravité minimale (exclut les éléments sans gravité), horizon (éléments des N derniers jours), profil (types relevant des catégories de sources du profil) | RCH-02 | maquette « Fil de veille » ; PRF-02 | [EXISTANT] — `api/recherche/RechercheVeilleTest#rch02S1FiltresCombines` |
| Un élément, un impact, un rapprochement ou un nom de projet d'un espace dont l'utilisateur n'est pas membre n'est jamais renvoyé ni ne fait correspondre un élément ; un projet d'un autre espace en filtre est refusé (404) et le refus journalisé | RCH-03 | ACC-04 ; risque R-17 | [EXISTANT] — `api/recherche/RechercheVeilleTest#rch03S1MotPresentDansUnAutreEspace`, `rch03CloisonnementSousArgosApp`, `mcp/RechercheMcpTest` |
| Les projets filtrés sont contrôlés avant la lecture de `page` et `taille` : un projet inconnu et un projet d'un autre espace reçoivent la même réponse 404 (« Ressource introuvable. »), même avec un paramètre de pagination non entier ou hors bornes ; seul le second refus est journalisé | RCH-03 | [DÉCISION — porteur du projet, 2026-11-19 ; H5] (formaliser-chaine-securite-poc, design.md D7, révision H) | [EXISTANT] — `api/ParametresPaginationTest#rechercheControleLesProjetsAvantLaPagination` |
| Une vue n'est lue, rappelée et supprimée que par son auteur ; la vue d'un autre utilisateur est refusée (404) et le refus journalisé, avec la même réponse qu'une vue inexistante (« Ressource introuvable. ») ; une vue rappelée est rejouée sous les droits courants | RCH-04 | maquette « Mes vues » ; arc42 §8.2 | [EXISTANT] — `api/recherche/RechercheVeilleTest#rch04S1VueRappelee`, `rch04S2VueDUnAutreUtilisateur` |
| Latence API p95 sous la cible Q-05 (500 ms) pour une campagne de recherches filtrées sur le volume Q-2 | RCH-05 | arc42 §10.2 Q-05 ; QS-13 ; Q-2 | [EXISTANT] — mesure du 2026-11-16 : p95 = 250 ms, avant la migration V28 (sélection par `argos_rechercher_veille`, migration V11, tous les éléments correspondants classés) ([rapport QS-13](../architecture/quality/mesure-qs13-recherche.md)) |
| Un profil ne retient que les types d'éléments de ses catégories de sources : `avis-securite` pour les signaux ; les actualités web ne relèvent d'aucune catégorie publiée | RCH-02 | manifestes du catalogue | [EXISTANT] — `argos-server/src/main/java/io/argos/signal/recherche/RechercheVeille.java` (`CATEGORIES`, `typesDesCategories`) ; le filtre par profil lui-même est [EXIGENCE] (RCH-02) |
| L'horizon porte sur la date de l'élément (publication, sinon modification ou réception) : éléments des N derniers jours | RCH-02 | maquette « Fil de veille » | [EXISTANT] — `argos-server/src/main/resources/db/migration/V28__recherche_bornee.sql` (`argos_selectionner_veille` : `coalesce(published_at, modified_at)` pour les avis, `coalesce(publie_le, recu_le)` pour les actualités), `api/recherche/RechercheVeilleTest#rch02S1FiltresCombines` ; l'horizon lui-même est [EXIGENCE] (RCH-02) |
| Limite de débit par compte de 60 requêtes par minute (`argos.recherche.debit.requetes-par-minute`), commune à `GET /api/v1/recherche` et à `GET /api/v1/vues/{id}/resultats` ; au-delà, 429 avec `Retry-After`, refus journalisé `LIMITE_DEBIT`, aucune recherche exécutée | RCH-06 | AUD-SEC-09 ; décision du porteur, 2026-11-24 | [EXIGENCE] — `durcir-autorisations-et-debits` (archivé) ; `api/recherche/LimiteDebitRechercheVeilleTest`, `api/recherche/LimiteRechercheTest` |
| Un même champ cherche les sujets du catalogue et les éléments de veille ; « Sujets à suivre », avec le bouton de suivi, précède « Éléments de veille » ; chaque section annonce son nombre et une section vide le dit sans masquer l'autre | RCH-08 | porteur du projet, 2026-12-11 ; SUJ-02-S2 ; RCH-01 | [EXIGENCE] — `2026-12-12-refondre-navigation-et-pages` (archivé) ; `argos-ui/src/views/RechercheView.vue`, `argos-ui/src/views/recherche/SectionSujets.vue`, `argos-ui/tests/vues/recherche-sujets.spec.ts`, `argos-ui/tests/sujets.test.mjs` |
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
    D --> E["Tri par pertinence, date<br/>puis identifiant, page"]
    E --> F["Relecture sous RLS<br/>et projets visibles"]
```

Les droits limitent d'abord l'ensemble cherché : un élément d'un autre espace n'entre jamais dans les résultats, et la relecture sous RLS écarte tout élément que la sélection aurait retenu à tort.

### DF-RCH-2 — Une recherche, de l'écran à la base

- **Question** : quels contrôles une recherche traverse-t-elle avant d'atteindre la base, et dans quel ordre tombent ses refus ?
- **Type** : UML séquence
- **Portée** : [EXISTANT] — `argos-ui/src/views/RechercheView.vue`, `RechercheResource` (`rechercher`), `LimiteRecherche` (`admettre`), `TraductionCriteres` (`executer`, `traduire`), `RechercheVeille` (`rechercher`), `ProjetsConcernes` (`completer`), fonction `argos_selectionner_veille` (migration `V28__recherche_bornee.sql`) ; `api/recherche/RechercheVeilleTest`, `api/recherche/LimiteDebitRechercheVeilleTest`, `api/recherche/RechercheBorneeTest`, `api/ParametresPaginationTest#rechercheControleLesProjetsAvantLaPagination`
- **Exigences** : RCH-01, RCH-02, RCH-03, RCH-06, RCH-07

```mermaid
%%{init: {"sequence": {"wrap": true, "width": 120, "actorMargin": 24}}}%%
sequenceDiagram
    actor Utilisateur
    participant Ihm as RechercheView.vue
    participant Api as RechercheResource
    participant Limite as LimiteRecherche
    participant Trad as TraductionCriteres
    participant Rech as RechercheVeille
    participant Base as PostgreSQL
    participant Proj as ProjetsConcernes

    Utilisateur->>Ihm: mots et filtres
    Ihm->>Api: GET /api/v1/recherche
    Api->>Limite: admettre(compte)
    alt plus de 60 recherches du compte dans la minute
        Api-->>Ihm: 429 LIMITE_DEBIT, Retry-After 60, refus journalisé
    else recherche admise
        Api->>Trad: executer(critères, appelant, page, taille)
        alt mot, filtre, page ou taille invalide
            Trad-->>Ihm: 400 CRITERE_INVALIDE avec l'attribut
        else projet filtré inconnu ou d'un autre espace
            Trad-->>Ihm: 404, refus journalisé pour l'autre espace
        else critères valides
            Trad->>Rech: rechercher(critères, compte, page, taille)
            Rech->>Base: argos_selectionner_veille sous argos_app, compte courant posé
            Base-->>Rech: page classée parmi 1 000 candidats au plus
            Rech->>Base: relire chaque élément de la page sous RLS
            Trad->>Proj: completer(résultats, compte, espaces du compte)
            Proj-->>Trad: projets visibles concernés
            Trad-->>Ihm: 200, éléments, total, totalPlafonne
            Ihm-->>Utilisateur: résultats, ou message d'absence
        end
    end
```

La limite de débit est comptée avant toute validation : une demande refusée pour un filtre invalide consomme aussi le compteur du compte. Les projets filtrés sont contrôlés avant la pagination (décision H5). Le rappel d'une vue enregistrée (`GET /api/v1/vues/{id}/resultats`) suit le même chemin à partir de `LimiteRecherche`, après la lecture de la vue ; ses projets ne sont pas recontrôlés, un projet devenu invisible ne fait que restreindre les résultats.

| Refus | Réponse | Preuve |
|---|---|---|
| Appelant sans jeton valide | 401 | `Access` (`authenticated`) |
| 61e recherche ou lecture de vue du compte dans la minute | 429 `LIMITE_DEBIT`, `Retry-After: 60`, aucune recherche exécutée | `api/recherche/LimiteDebitRechercheVeilleTest#rch06RechercheEtRappelDeVueLimitesParCompte` |
| `q` de plus de 500 caractères, plus de 20 valeurs dans un filtre, type ou gravité inconnus, horizon hors de 1 à 3 650 jours, profil absent du catalogue, `taille` hors de 1 à 100 | 400 `CRITERE_INVALIDE` | `api/recherche/RechercheVeilleTest#entreesNonFiables` |
| Projet filtré inconnu | 404, non journalisé | `TraductionCriteres` (`exigerProjetVisible`) |
| Projet filtré d'un espace dont l'appelant n'est pas membre | 404, journalisé | `api/recherche/RechercheVeilleTest#rch03S1MotPresentDansUnAutreEspace` |

### DF-RCH-3 — Vue enregistrée, critères et résultats

- **Question** : que conserve une vue enregistrée, et que produit son rappel ?
- **Type** : UML classes
- **Portée** : [EXISTANT] — table `workspace_vue` (migration `V11__recherche_veille.sql`), `VuesEnregistrees` (`creer`, `trouver`, `supprimer`), records `VuesResource.VueEnregistree`, `CriteresRecherche`, `RechercheVeille.Resultats`, `RechercheVeille.Element`, `RechercheVeille.ProjetVise` ; `api/recherche/RechercheVeilleTest#rch04S1VueRappelee`, `rch04S2VueDUnAutreUtilisateur`, `api/recherche/RechercheBorneeTest`
- **Exigences** : RCH-02, RCH-04, RCH-07

```mermaid
classDiagram
    class Compte
    class VueEnregistree {
        nom : 1 à 120 caractères
        creeLe
    }
    class CriteresRecherche {
        texte : 500 caractères au plus
        projets
        technologies
        types
        gravite
        horizonJours : 1 à 3 650
        profils
    }
    class Resultats {
        page
        taille : 1 à 100
        total : 1 000 au plus
        totalPlafonne
        message
    }
    class Element {
        type
        titre
        extrait : 300 caractères
        gravite
        date
        lien : http ou https
        pertinence
    }
    class ProjetVise {
        projetId
        projet
    }

    Compte "1" *-- "0..100" VueEnregistree : auteur, nom unique
    VueEnregistree "1" *-- "1" CriteresRecherche
    CriteresRecherche "1" ..> "0..1" Resultats : recherche ou rappel
    Resultats "1" *-- "0..*" Element
    Element "1" o-- "0..*" ProjetVise : projets visibles
```

Une vue ne conserve que des critères, jamais de résultats : son rappel rejoue la recherche sous les droits courants de son auteur. Elle n'accorde aucun droit et n'est jamais lue pour une autorisation.

| Élément | Invariant | Preuve |
|---|---|---|
| `VueEnregistree` | visible, rappelée et supprimée par son seul auteur (politique `workspace_vue_compte`) ; la vue d'un autre compte et une vue inexistante reçoivent le même 404, seul le premier refus est journalisé | `VuesEnregistrees` (`trouver`, `refus`), `api/recherche/RechercheVeilleTest#rch04S2VueDUnAutreUtilisateur` |
| `VueEnregistree.nom` | unique par compte (`workspace_vue_nom_uk`), sinon 409 `VUE_EXISTANTE` | `VuesEnregistrees` (`controlerNomEtPlafond`) |
| Nombre de vues | 100 par compte (`argos.recherche.vues-max`), sinon 409 `LIMITE_VUES` ; créations concurrentes sérialisées par compte | `VuesEnregistrees` (`creer`) |
| `Resultats.total` | au plus 1 000, `totalPlafonne` vrai au-delà | `RechercheVeille` (`PLAFOND`), `api/recherche/RechercheBorneeTest` |
| `ProjetVise` | limité aux espaces de l'appelant, ajouté par le module `impact` | `ProjetsConcernes` (`completer`) |

## Critères d'acceptation

Scénarios RCH-01-S1 à RCH-05-S1 de `rechercher-et-filtrer` ; RCH-01-S3 (`api/recherche/RechercheVeilleTest#rch01S3PertinenceEgalePlusRecentDAbord`) ; QS-13 (recherche). Scénarios RCH-06-S1 à RCH-06-S3 (`api/recherche/LimiteDebitRechercheVeilleTest`, `api/recherche/LimiteRechercheTest`) et RCH-07-S1, RCH-07-S2 (`api/recherche/RechercheBorneeTest`) de la [spec de référence](/openspec/specs/recherche-veille/spec.md) ; RCH-08-S1 à S3 de la même spec ; [delta de `refondre-navigation-et-pages`](/openspec/changes/archive/2026-12-12-refondre-navigation-et-pages/specs/recherche-veille/spec.md).

## Interprétations introduites par un changement

- Vues strictement personnelles, sans partage (RCH-04) : à faire valider.
- `search_signals` ne restitue que les signaux de sécurité : les actualités web restent hors du serveur MCP tant que leurs champs n'ont pas été réexaminés au regard de MCP-05 [EXISTANT — `OutilsSecurite#criteres`, `mcp/RechercheMcpTest`].
- [PROPOSITION — `refondre-navigation-et-pages` (archivé)] La section « Sujets à suivre » cherche dans la catégorie par défaut du catalogue (« Développement », seul onglet de `ONGLETS_SUJETS`) et montre 6 sujets au plus, avec un lien vers « Gérer ma veille » au-delà : ni la catégorie ni le nombre ne figurent dans RCH-08.
- `search_signals` combine tous ses critères par ET et trie par pertinence, puis par date de publication (à défaut de modification), puis par identifiant, comme l'API REST ; `technologies`, `packages` et `sources` ne se combinent pas par OU [EXISTANT — `argos-server/src/main/resources/db/migration/V28__recherche_bornee.sql`, `RechercheVeille` (`ORDER BY rang DESC, date_ref DESC NULLS LAST, id`)].

## Écarts constatés

- Le point d'accès `GET /api/v1/projects` (liste des projets visibles, `io.argos.api.ProjectResource`, [inventaire-sbom](inventaire-sbom.md)) existe ; l'écran Recherche ne l'appelle pas (`argos-ui/src/views/recherche/SectionCriteres.vue`, `argos-ui/src/api/recherche-criteres.ts`) : son filtre projet propose les projets cités par les résultats affichés ou par une vue rappelée, et accepte l'identifiant d'un projet [EXISTANT — `argos-ui/src/views/recherche/SectionCriteres.vue` (`ajouterProjet`), `argos-ui/src/api/recherche-criteres.ts` (`projetsConnus`) ; D8 de `rechercher-et-filtrer`, archivé].
- RCH-08 n'a pas de parcours E2E : `e2e/tests/recherche.spec.ts` ne lit pas la section « Sujets à suivre ». Ses trois scénarios sont couverts par les tests de vue `argos-ui/tests/vues/recherche-sujets.spec.ts`.
- La mesure QS-13 (`api/recherche/MesurePerformanceRechercheTest`) est lancée à la demande et non par `mvn verify`. Son rapport versionné date du 2026-11-16, avant la migration V28, et classe tous les éléments correspondants : la tenue de la cible pour un mot présent dans tous les éléments n'est pas mesurée avec le classement borné de RCH-07 (risque R-16, [QUESTION] des qualités mesurables).

## Questions ouvertes

| ID | Question | Impact | Destinataire |
|---|---|---|---|
| Q-1 | Faut-il une recherche bilingue français et anglais (racines des mots) ? | répondue le 2026-11-16 : oui : recherche plein texte PostgreSQL avec les configurations `french` et `english`, sans moteur externe [DÉCISION] | Product Owner |
| Q-2 | Quel volume d'éléments viser par espace pour mesurer la performance ? | répondue le 2026-11-16 : 100 000 éléments par espace pour la mesure de performance [DÉCISION] | porteur du projet |

## Traçabilité

| Exigence | Scénarios | Conception / diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| RCH-01 | RCH-01-S1 à RCH-01-S3 | Composants, DF-RCH-1, Écran de recherche | 1.1, 1.3, 5.1, 5.2 | `api/recherche/RechercheVeilleTest` (S3 : `rch01S3PertinenceEgalePlusRecentDAbord` ; départage par identifiant : `rch01PertinenceEtDateEgalesParIdentifiant`), `mcp/RechercheMcpTest`, `argos-ui/tests/recherche.test.mjs` |
| RCH-02 | RCH-02-S1 | Composants, DF-RCH-1, Écran de recherche | 1.2, 5.2 | `api/recherche/RechercheVeilleTest#rch02S1FiltresCombines`, `argos-ui/tests/recherche.test.mjs` |
| RCH-03 | RCH-03-S1 | Sécurité et isolation | 1.1, 1.3 | `api/recherche/RechercheVeilleTest#rch03S1MotPresentDansUnAutreEspace`, `rch03CloisonnementSousArgosApp`, `mcp/RechercheMcpTest#rch03MotPresentDansUnAutreEspace` |
| RCH-04 | RCH-04-S1, RCH-04-S2 | Composants, Écran de recherche | 2.1, 5.3, 4.2 | `api/recherche/RechercheVeilleTest#rch04S1VueRappelee`, `rch04S2VueDUnAutreUtilisateur`, `argos-ui/tests/recherche.test.mjs`, E2E `e2e/tests/recherche.spec.ts` (portail) et `e2e/desktop/recherche.spec.ts` (vue enregistrée sur le portail, rappelée dans le client desktop) |
| RCH-05 | RCH-05-S1 | Performance | 2.2 | `api/recherche/MesurePerformanceRechercheTest`, [rapport QS-13](../architecture/quality/mesure-qs13-recherche.md) |
| RCH-06 | RCH-06-S1 à RCH-06-S3 | `durcir-autorisations-et-debits` D3 | 3.1, 3.3 | `api/recherche/LimiteDebitRechercheVeilleTest`, `api/recherche/LimiteRechercheTest` (horloge injectée), `commun/securite/LimiteurDebitTest` |
| RCH-07 | RCH-07-S1, S2 | `2026-11-27-accelerer-requetes-chaudes` D9 | 6.1 | `api/recherche/RechercheBorneeTest` ; `argos-ui/tests/recherche.test.mjs` |
| RCH-08 | RCH-08-S1 à S3 | [`refondre-navigation-et-pages`](/openspec/changes/archive/2026-12-12-refondre-navigation-et-pages/design.md) « Recherche combinée » | 3.3 | `argos-ui/tests/vues/recherche-sujets.spec.ts` (S1 à S3), `argos-ui/tests/sujets.test.mjs` (requête réduite du catalogue) — exécutés le 2026-12-11 (`npm --prefix argos-ui test`) |
