# Conception : suivre des sujets depuis un catalogue en vignettes

**Niveau de conception** : complète — nouvelle capacité ; nouveau filtre interprété par la restitution des abonnements et de « Ma veille » ; lecture du calendrier des sorties hors référentiel d'espace ; statistique agrégée entre comptes sous RLS.

## Contexte technique

- [EXISTANT] Abonnements : table `subscription` (V6), filtres `jsonb` `[{type, value}]`, RLS (un `PERSONAL` n'est visible que de son propriétaire) ; API `/api/v1/subscriptions` ; suppression ABO-08.
- [EXISTANT] `SignauxAbonnements.pour` interprète `TECHNOLOGY`, `PACKAGE`, `SOURCE` (signaux publics, `SignalQueries.search`) et `PROJECT` (impacts sous RLS), partagé par `GET /api/v1/me/watch` et `GET /api/v1/me/veille`.
- [EXISTANT] « Ma veille » (`VeilleProfilsResource`, `UnionProfils`) : union des profils actifs, rubriques par catégorie de source ; seules `avis-securite` et `textes-officiels` sont produites.
- [EXISTANT] Catalogue des profils : manifestes `catalog/profils/*.json`, `CatalogueProfils`, `ValidateurManifeste` (refus au démarrage d'un manifeste invalide).
- [EXISTANT] `release-radar` : copie locale d'endoflife.date (`CyclesDeVie`, synchronisation par produit avec état de fraîcheur) ; `CalendrierSorties` ne relie une technologie à un produit que par le référentiel des espaces demandés.
- [EXISTANT] Format de liste paginée commun `{items, page, size, total}` (ADR-0040, Accepté ; PERF-03).
- [EXISTANT] Quatre mises en page qui reçoivent le même modèle de données (`argos-ui/src/mises-en-page/modele.ts`, AFF-02).

## Exigences couvertes

| Exigence | Section(s) de conception | Diagramme(s) |
|---|---|---|
| SUJ-01 | Modèle de domaine ; D1 | DC-3 |
| SUJ-02 | Contrats d'interface ; Composants | DC-1 |
| SUJ-03 | Traitements et interactions ; Transactions | DC-2 |
| SUJ-04 | Traitements et interactions | DC-2 |
| SUJ-05 | Traitements et interactions | DC-2 |
| SUJ-06 | Persistance ; Sécurité et isolation ; D4 | DC-1 |
| SUJ-07 | Sécurité et isolation | — |
| SUJ-08 | Gestion des erreurs | — |
| SUJ-09 | Modèle de domaine ; Traitements et interactions ; D5 | DC-3 |
| SUJ-10 | Traitements et interactions ; Contrats d'interface | DC-1 |
| SUJ-11 | Traitements et interactions ; D3 | — |
| ABO-10 | Traitements et interactions ; D2 | DC-1 |
| PRF-15 | Traitements et interactions ; D3 | DC-1 |

## Objectifs et non-objectifs

**Objectifs :**
- suivre un sujet en un clic, sans réglage ;
- une fiche modifiée s'applique à tous ses abonnés sans migration de leurs abonnements ;
- aucune donnée d'un compte révélée par les indicateurs.

**Non-objectifs :**
- propositions « Pour vous » (lot 2) ; profil `culture` et sources culturelles (lot 3) ;
- édition du catalogue dans l'IHM (D-1).

## Composants impactés, responsabilités et frontières

**DC-1 — Type : C4, diagramme de composants. Question : quels modules participent au suivi d'un sujet et à sa restitution ? Statut : cible. Exigences : SUJ-02, SUJ-06, ABO-10, PRF-15.**

```mermaid
flowchart LR
    UI["IHM : page Découvrir, vignette"] -->|"GET /api/v1/sujets, POST et DELETE suivi"| API["api : SujetsResource"]
    UI -->|"GET /api/v1/me/veille"| VEILLE["api : VeilleProfilsResource"]
    API --> CAT["catalog : CatalogueSujets"]
    API --> SUB["workspace : SubscriptionService"]
    API --> STAT["catalog : StatistiquesSujets"]
    VEILLE --> SA["api : SignauxAbonnements"]
    SA --> CAT
    VEILLE --> CAL["release-radar : CalendrierSorties"]
    TACHE["tâche planifiée quotidienne"] --> STAT
    TACHE --> CYC["release-radar : CyclesDeVie"]
    CYC --> CAT
```

| Composant | Responsabilité dans ce changement | Ne doit pas | Statut |
|---|---|---|---|
| `catalog` — `CatalogueSujets` | charger et valider les fiches ; résoudre un identifiant de sujet en critères | lire les abonnements | nouveau |
| `catalog` — `StatistiquesSujets` | lire et recalculer activité et nombre de comptes par sujet | exposer un compte | nouveau |
| `workspace` — `SubscriptionService` | accepter le filtre `SUJET` (sujet connu), créer et supprimer les abonnements | interpréter les critères d'un sujet | modifié |
| `api` — `SujetsResource` | catalogue paginé, état de suivi de l'appelant, suivre, ne plus suivre, activer le profil | décider d'un droit à partir d'un sujet (ABO-05) | nouveau |
| `api` — `SignauxAbonnements` | déplier `SUJET` en technologies, paquets, sources | lire le calendrier | modifié |
| `api` — `VeilleProfilsResource` | produire les catégories `versions` et `fins-de-support` pour les produits des sujets suivis | — | modifié |
| `release-radar` — `CalendrierSorties`, `CyclesDeVie` | lire les échéances par produit ; synchroniser aussi les produits du catalogue | relier une technologie d'un espace à un produit par une fiche de sujet | modifié |
| IHM — page « Découvrir », vignette | onglets, recherche, filtre « Suivis », bouton à trois états, icônes embarquées | décider d'un état ; charger une image externe | nouveau |

Le paquet `catalog.sujet` n'importe aucune classe de `workspace` (le module `catalog` peut en dépendre : `catalog → workspace` figure dans `ALLOWED` de `ModuleBoundariesTest`, pour `LectureMembres`). Les dépendances utilisées existent déjà dans cette table : `api → catalog`, `api → workspace`, `api → releaseradar`, `impact → catalog` et `impact → releaseradar` (synchronisation des produits des fiches) ; `releaseradar` ne lit pas le catalogue des sujets ; aucune arête nouvelle.

- [DÉCISION] `workspace` ne dépend pas de `catalog` (`ModuleBoundariesTest` : `workspace` n'a aucune dépendance et `catalog → workspace` existe) : `SubscriptionService` vérifie un filtre `SUJET` par le port `workspace.subscription.SujetsConnus`, que la couche `api` implémente avec `CatalogueSujets` (`SujetsConnusDuCatalogue`) ; aucune arête nouvelle, et `workspace.subscription` reste isolé (`SubscriptionIsolationTest`).
- [DÉCISION] Les produits des fiches rejoignent la synchronisation quotidienne dans `RadarProjets.actualiser` (module `impact`, dépendances `catalog` et `releaseradar` existantes) ; `releaseradar` n'a pas besoin de lire `catalog`.

## Modèle de domaine et invariants

**DC-3 — Type : UML, diagramme de classes. Question : que contient une fiche de sujet et comment se rattache-t-elle à un abonnement ? Statut : cible. Exigences : SUJ-01, ABO-10.**

```mermaid
classDiagram
    class Sujet {
        identifiant
        libelle
        description
        categorie
        profil
        icone
        motsCles
    }
    class Criteres {
        technologies
        paquets
        sources
        produitsCalendrier
    }
    class RegleSelection {
        rubriquesSource
        termesInclus
        termesExclus
        exemplesPertinents
        exemplesHorsSujet
    }
    class Abonnement {
        portee PERSONAL ou TEAM
        filtres
        etat
    }
    class Statistique {
        elements30j
        comptes
        calculeLe
    }
    Sujet "1" *-- "1" Criteres
    Sujet "1" *-- "0..1" RegleSelection
    Abonnement "0..*" --> "1" Sujet : filtre SUJET
    Sujet "1" -- "0..1" Statistique
```

- INV-1 : un identifiant de sujet est unique dans le catalogue et stable dans le temps ; renommer un sujet change son libellé, jamais son identifiant.
- INV-2 : un compte a au plus un abonnement personnel dont l'unique filtre est `SUJET=<id>` pour un sujet donné.
- INV-3 : le nombre de comptes n'est restitué que s'il atteint 5.
- INV-4 : une fiche dont une source est partagée porte une règle de sélection, et sa règle classe correctement tous ses exemples (SUJ-09).
- INV-5 : un élément figure au plus une fois dans une restitution, avec l'ensemble de ses motifs (SUJ-10).

## Traitements et interactions

**DC-2 — Type : UML, diagramme de séquence. Question : que se passe-t-il quand un utilisateur suit puis ne suit plus un sujet ? Statut : cible. Exigences : SUJ-03, SUJ-04, SUJ-05.**

```mermaid
sequenceDiagram
    actor U as Utilisateur
    participant UI as IHM, page Découvrir
    participant API as api, SujetsResource
    participant CAT as catalog
    participant SUB as workspace, abonnements
    U->>UI: Suivre python
    UI->>API: POST /api/v1/sujets/python/suivi
    API->>CAT: sujet python connu ?
    alt sujet inconnu
        API-->>UI: 404
    else sujet connu
        API->>SUB: abonnement PERSONAL SUJET=python existant ?
        alt déjà suivi
            API-->>UI: 200, état suivi
        else non suivi
            API->>SUB: créer PERSONAL, SUJET=python, canal et fréquence par défaut
            API->>SUB: activer le profil developpeur si inactif
            API-->>UI: 201, état suivi
        end
    end
    U->>UI: Ne plus suivre
    UI->>API: DELETE /api/v1/sujets/python/suivi
    API->>SUB: supprimer l'abonnement PERSONAL SUJET=python s'il existe
    API-->>UI: 204
```

- État « inclus » (SUJ-05) : calculé par `SujetsResource` à partir des abonnements `TEAM` actifs visibles de l'appelant (RLS) dont un filtre est `SUJET=<id>`, moins ses renoncements ; aucun bouton n'est restitué.
- Restitution (ABO-10) : `SignauxAbonnements` remplace un filtre `SUJET` par les technologies, paquets et sources de la fiche courante, puis applique sa règle de sélection aux éléments venus d'une source partagée (SUJ-09) ; un sujet absent ne retient rien (SUJ-08).
- Motifs (SUJ-10) : la restitution regroupe les éléments par identifiant et réunit leurs motifs (sujets, abonnements) au lieu de répéter l'élément ; le regroupement s'applique après l'union des profils de « Ma veille ». « Actualités » (PRF-21) ne porte aucun motif (décision du porteur, Q-11).
- « Ma veille » (PRF-15) : `VeilleProfilsResource` réunit les produits du calendrier des sujets suivis (abonnements personnels et d'équipe actifs) et demande leurs échéances sur la fenêtre de restitution à `CalendrierSorties.echeancesProduits` ; chaque échéance devient un candidat de catégorie `versions` (sortie, correctif) ou `fins-de-support`, qui nomme son produit (par exemple la distribution du JDK) et n'est rattaché qu'aux sujets dont la fiche contient ce produit (SUJ-11).

## États et transitions

Non applicable — le suivi est un abonnement existant (actif, suspendu, supprimé : ABO-07, ABO-08) ; aucun état nouveau.

## Contrats d'interface

| Opération | Entrée | Sortie | Erreurs |
|---|---|---|---|
| `GET /api/v1/sujets` | `categorie`, `q`, `suivis` (booléen), `page`, `size` | `{items, page, size, total}` ; un item : `id`, `libelle`, `description`, `categorie`, `icone`, `etatSuivi` (`SUIVI`, `INCLUS`, `NON_SUIVI`), `elements30j`, `comptes` (absent sous 5) | 401 ; 400 paramètre invalide |
| `POST /api/v1/sujets/{id}/suivi` | — | 201 à la création, 200 si déjà suivi ; corps : l'item du sujet | 401 ; 404 sujet inconnu ; 409 sujet inclus par l'équipe |
| `DELETE /api/v1/sujets/{id}/suivi` | — | 204, y compris sans suivi existant | 401 ; 404 sujet inconnu |
| `GET /api/v1/subscriptions` | inchangée | chaque abonnement porte en plus `sujetsRetires` (liste d'identifiants de sujets absents du catalogue, vide sinon) ; champ optionnel ajouté (SUJ-08-S1) | inchangées |
| `POST /api/v1/subscriptions` | filtre `{"type":"SUJET","value":"<id>"}` désormais accepté | inchangé | 400 sujet inconnu (ABO-10-S2) |

Les éléments de `GET /api/v1/me/veille` et `GET /api/v1/me/watch` reçoivent un champ `motifs` (liste d'objets `{type, id, libelle}`, type `SUJET` ou `ABONNEMENT`) qui remplace la répétition d'un même élément (SUJ-10). Le contrat est ajouté à `argos-ui/src/api/openapi.json` et vérifié par le test de contrat du client.

## Persistance et intégrité

- Fiches : fichiers `argos-server/src/main/resources/catalog/sujets/*.json`, sans table.
- Migration Flyway : table `sujet_statistique (sujet text PRIMARY KEY, elements_30j integer NOT NULL, comptes integer NOT NULL, calcule_le timestamptz NOT NULL)`, lisible par `argos_app`, écrite par la seule fonction de recalcul.
- [DÉCISION] Unicité d'un abonnement personnel à filtre unique `SUJET` (INV-2) : contrôle applicatif sous verrou consultatif de transaction (`pg_advisory_xact_lock` sur le couple compte et sujet) dans `SubscriptionService.suivreSujet` et `create`, doublé en défense en profondeur par l'index unique partiel `subscription_suivi_sujet_uk` de la migration V42 (compte et sujet des abonnements personnels à filtre unique `SUJET`, quel que soit leur état). Un suivi simultané attend le verrou puis lit l'abonnement créé par l'autre ; `create` refuse un doublon par un 400 `ABONNEMENT_INVALIDE` ; la base refuse tout autre doublon (`ErreurBase.violationUnicite`). Preuve : `UniciteSuiviSujetTest`.
- [DÉCISION] Seuil de 5 comptes (SUJ-06) appliqué en base en deux endroits : la fonction `argos_recalculer_statistiques_sujets` écrit `comptes = 0` sous le seuil et la contrainte `sujet_statistique_comptes_ck` refuse toute valeur de 1 à 4 ; `0` signifie « aucun nombre à restituer » et l'API ne restitue `comptes` qu'au-delà de 0. Le nombre de comptes compte les comptes distincts dont un abonnement personnel actif a pour unique filtre `SUJET` ; le nombre d'éléments sur 30 jours est calculé par `api.CalculStatistiquesSujets` (signaux de `SignauxAbonnements.signauxDuSujet` et échéances du calendrier) et passé à la fonction. La tâche `argos-statistiques-sujets` (cron `argos.sujets.statistiques.cron`, 05:30) recalcule l'ensemble. Preuve : `StatistiquesSujetsTest`, `CalculStatistiquesSujetsTest`.
- La définition d'un suivi (abonnement personnel actif à filtre unique `SUJET`) figure en deux endroits : `SubscriptionService.suivreSujet` et la fonction de recalcul, qui lit `subscription` malgré la propriété du module `workspace` (`ProprieteTablesTest` ne lit que le SQL des classes Java) ; `StatistiquesSujetsTest` (`seulsLesAbonnementsPersonnelsActifsAFiltreUniqueComptent`) et `UniciteSuiviSujetTest` fixent les deux.
- Conservation : la statistique est un agrégat sans donnée personnelle ; elle est remplacée à chaque recalcul.

## Transactions, concurrence et idempotence

- Suivre : la vérification d'existence et la création s'exécutent dans une transaction ; deux demandes simultanées ne créent qu'un abonnement (INV-2), la seconde reçoit 200.
- Suivre et ne plus suivre ne partagent aucun verrou pour un même compte : un suivi et une fin de suivi simultanés du même sujet s'appliquent dans l'ordre d'arrivée des écritures, sans fuite ni abonnement dupliqué (le verrou de `suivreSujet` et l'index `subscription_suivi_sujet_uk` l'interdisent) ; l'issue se rejoue, chaque opération étant idempotente.
- Suivre active le profil du sujet par `PreferencesService.activerProfil`, qui lit et écrit sous le verrou de la ligne de préférences du compte : deux suivis simultanés de sujets de profils différents gardent chacun leur profil (`ActivationProfilAtomiqueTest`). L'abonnement et le profil s'écrivent dans deux transactions : un échec entre les deux laisse un abonnement dont le profil n'est pas activé ; rejouer le suivi (idempotent) active le profil.
- « Ma veille » restitue, pour tout produit que désigne un sujet suivi, un état de fraîcheur : `A_JOUR` ou `EN_ERREUR` d'après la synchronisation, `JAMAIS_SYNCHRONISE` pour un produit sans ligne de calendrier (fiche récente), sans échéance (`VeilleProfilsTest`). La valeur s'ajoute à celles de `EtatProduit.etat` (champ texte du contrat) ; le radar des espaces ne l'emploie pas.
- Ne plus suivre : idempotent (204 même sans abonnement).
- Activation du profil : idempotente (PRF-01).

## Sécurité et isolation

- Aucun droit tiré d'un sujet ni d'un suivi (ABO-05) ; les signaux restitués restent publics, les impacts restent sous RLS.
- Nombre de comptes : calculé par une fonction `SECURITY DEFINER` propriété du rôle propriétaire du schéma (ADR-0035), qui ne renvoie que des totaux par sujet et applique elle-même le seuil de 5 ; `argos_app` ne peut pas compter les abonnements des autres comptes autrement.
- Icônes : jeu de pictogrammes SVG embarqué dans `argos-ui` ; la CSP (`img-src 'self' data:`) reste inchangée ; aucun logo de marque.
- Fiches : contenu de confiance (dépôt, exploitant) ; les éléments restitués restent du contenu externe non fiable (WEB-04).
- Débit : `GET /api/v1/sujets` et les opérations de suivi passent par la limite de débit existante des points d'entrée authentifiés.

## Gestion des erreurs et reprise

- Fiche invalide : refus au démarrage avec fichier et champ (SUJ-01-S2, S3, S5).
- Sujet retiré : abonnement conservé, restitué comme « sujet retiré » dans les abonnements, aucun élément tiré (SUJ-08).
- Échec de synchronisation d'un produit : échéances connues conservées, état `EN_ERREUR` visible (PRF-15-S3).
- Échec du recalcul des statistiques : valeurs précédentes conservées avec leur date ; nouvel essai au passage suivant.

## Observabilité

- Recalcul des statistiques : durée et nombre de sujets traités au journal ; aucun identifiant de compte.
- Synchronisation : les produits des sujets apparaissent dans l'état de fraîcheur existant du radar.

## Performance et stratégie de mesure

- `GET /api/v1/sujets` : catalogue en mémoire (dizaines de fiches), statistiques lues en une requête, état de suivi de l'appelant en une requête ; nombre de requêtes fixe, indépendant du nombre de sujets — vérifié par un test de comptage comme RAD-10.
- « Ma veille » : une requête de plus pour les échéances des produits suivis ; cible de latence de PRF-07 inchangée, mesurée par le test existant.

## Compatibilité, migration et retour arrière

1. Migration Flyway additive (table de statistiques) ; aucun abonnement existant modifié.
2. Retour arrière : retirer la page et les fiches ; les abonnements `SUJET` restants deviennent des abonnements à sujet retiré (SUJ-08), sans erreur.

## Décisions, alternatives et compromis

### D1 — Fiches de sujets dans le dépôt, comme les profils

- **Statut** : [DÉCISION] (D-1 du 2026-11-29)
- **Choix** : fichiers JSON versionnés, validés au démarrage.
- **Justification** : revue par le dépôt, aucune interface d'administration à construire, même mécanisme que les profils (ADR-0024).
- **Alternatives écartées** : table éditable dans l'IHM — hors décision D-1 ; sujets saisis par les utilisateurs — idem.
- **Compromis** : un nouveau sujet demande une nouvelle version d'Argos.
- **ADR** : [ADR-0044](/docs/architecture/adr/0044-catalogue-de-sujets-suivables.md) (Accepté).

### D2 — Filtre `SUJET` résolu à la restitution

- **Statut** : [PROPOSITION]
- **Choix** : l'abonnement ne stocke que l'identifiant du sujet ; les critères sont lus dans la fiche courante.
- **Justification** : une fiche corrigée s'applique à tous ses abonnés sans migration (ABO-10-S1).
- **Alternatives écartées** : recopier les critères dans l'abonnement — chaque correction de fiche laisserait des abonnements périmés.
- **Compromis** : un sujet retiré laisse des abonnements inertes, signalés (SUJ-08).
- **ADR** : ADR-0044.

### D3 — Échéances par produit hors référentiel d'espace

- **Statut** : [PROPOSITION]
- **Choix** : `CalendrierSorties.echeancesProduits(produits, depuis, jusqua)` lit les cycles de produits désignés par des fiches de sujets ; la règle « une technologie n'a d'échéances que par le référentiel d'un espace » reste vraie pour le radar et la dette de version.
- **Justification** : les cycles d'endoflife.date sont des données publiques (copie locale lisible par tout compte) et la fiche est rédigée par l'exploitant.
- **Alternatives écartées** : exiger que chaque espace inscrive le produit dans son référentiel — impossible pour un suivi personnel.
- **Compromis** : deux chemins de lecture du calendrier, distingués par leur nom et leur test.
- **ADR** : ADR-0044.

### D5 — Règle de sélection déclarative, vérifiée sur des exemples

- **Statut** : [DÉCISION] (D-7 du 2026-11-29)
- **Choix** : la fiche déclare rubriques, termes inclus et exclus ; ses exemples pertinents et hors sujet sont rejoués par le contrôle du catalogue à chaque construction.
- **Justification** : une source partagée (journal des changements, blog multi-produits) rattacherait sinon une annonce à tous les sujets qu'elle mentionne ; l'exemple à écarter du catalogue fourni (annonce Copilot classée GitHub Actions) devient un test.
- **Alternatives écartées** : classement par l'IA — exclu par D-5 ; aucune règle — faux positifs dès qu'une source est partagée.
- **Compromis** : chaque fiche à source partagée demande quelques exemples réels à collecter.
- **ADR** : ADR-0044.

### D4 — Statistiques recalculées chaque jour par une fonction privilégiée

- **Statut** : [PROPOSITION]
- **Choix** : table d'agrégats remplie par une tâche planifiée qui appelle une fonction `SECURITY DEFINER` appliquant le seuil.
- **Justification** : la RLS empêche `argos_app` de compter les abonnements des autres comptes ; le seuil appliqué en base ne peut pas être contourné par l'API.
- **Alternatives écartées** : comptage à la volée sous un rôle sans RLS — élargit les droits de l'application ; aucun compteur — contraire à D-3.
- **Compromis** : indicateurs en retard d'au plus un jour.
- **ADR** : non : décision locale, conforme à ADR-0016 et ADR-0035.

## Risques

- Identifiants endoflife.date erronés dans une fiche → synchronisation en erreur visible ; tâche 2.2 de vérification.
- Catalogue trop pauvre au départ → dix sujets Développement, lots 2 et 3 ensuite.
- Confusion entre suivi personnel et abonnement d'équipe → état « Inclus » explicite.

## Écarts code / tests / specs / documentation

- Rubriques `versions` et `fins-de-support` du profil `developpeur` non remplies par « Ma veille » : comblé pour les sujets suivis (PRF-15), ouvert pour les composants des projets.
- L'IHM lit `sujetsRetires` (SUJ-08-S1), `motifs` (SUJ-10-S1) et le champ `echeance` des éléments `ECHEANCE_PRODUIT` (PRF-15) : tâche 7.5, décision Q-12 ci-dessous. Le fil des abonnements (`GET /api/v1/me/watch`) n'a pas de client dans l'IHM.
- `SujetsResource` porte un limiteur de débit propre (`argos.sujets.debit.requetes-par-minute`, 60) que la conception décrit comme la limite existante ; il compte une requête avant la validation de ses paramètres, et `LimiteDebitSujetsTest` vérifie son 429 (valeur de la limite : Q-14).

## Stratégie de vérification

| Exigence / scénario | Niveau de test | Moyen de preuve | État |
|---|---|---|---|
| SUJ-01-S1 à S5 | unitaire | `ValidateurSujetsTest` ; `CatalogueSujetsTest` (fiches réelles) | passé |
| SUJ-02-S1, S2, S4 | intégration | `SujetsResourceTest`, `SujetsRequetesConstantesTest` ; `decouvrir.spec.ts` (page) | passé |
| SUJ-02-S3, S5 | unitaire IHM | `decouvrir.spec.ts`, `mises-en-page-sujets.test.mjs` (quatre mises en page) | passé |
| SUJ-03-S1 à S3, SUJ-04-S1, S2 | intégration | `SujetsResourceTest` ; `UniciteSuiviSujetTest` (deux suivis simultanés) | passé |
| SUJ-05-S1 | intégration | `SujetsResourceTest` ; `decouvrir.spec.ts` (bouton à trois états) | passé |
| SUJ-06-S1, S2 | intégration | `StatistiquesSujetsTest` (seuil appliqué en base), `CalculStatistiquesSujetsTest`, `SujetsResourceTest` | passé |
| SUJ-07-S1 | unitaire, E2E | `icones-sujets.test.mjs` ; `sujets.spec.ts` (aucune requête d'image externe) | icônes passées ; E2E écrit, non exécuté |
| SUJ-08-S1 | intégration | `SujetsResourceTest` (fiche retirée) ; `VeilleAbonnementsPersonnelsTest` | passé |
| ABO-10-S1 à S4 | intégration | `VeilleAbonnementsPersonnelsTest` étendu ; `SubscriptionTest` | passé |
| PRF-15-S1 à S4 | intégration | `VeilleProfilsTest` étendu | passé |
| SUJ-09-S1 à S5 | unitaire | `ReglesSelectionSujetsTest` (exemples de chaque fiche rejoués) | passé |
| SUJ-10-S1 | intégration | `VeilleProfilsTest` (élément unique, motifs) | passé |
| SUJ-11-S1 | intégration | `VeilleProfilsTest` (distribution nommée) | passé |

## Documentation durable impactée

- Nouvelle fiche [`catalogue-sujets.md`](/docs/specifications/catalogue-sujets.md) ; registre des capacités de `/docs/specifications/README.md`.
- `/docs/specifications/abonnements-veille.md` (filtre `SUJET`) et `/docs/specifications/profils-veille.md` (PRF-15).
- `/docs/architecture/arc42/05-vue-blocs.md` (§5.3 responsabilités, §5.4 personnalisation) ; `/docs/architecture/diagrams/README.md` (DC-1 à DC-3).
- Guide d'exploitation : rédiger et publier une fiche de sujet.
- ADR-0044 et index.

## Questions ouvertes

- Q-1 et Q-2 de la proposition (identifiants endoflife.date, flux RSS officiels).
- [QUESTION] Q-5 : un signal ne porte pas de rubrique de source ; `SignauxAbonnements` applique la règle de sélection d'une fiche à la source du signal comme rubrique. À confirmer avec le porteur quand les journaux de changements et blogs multi-produits (sources partagées) seront collectés : rubrique propre à chaque publication.
- [QUESTION] Q-6 : le libellé du motif d'un abonnement (`motifs`, type `ABONNEMENT`) énumère ses filtres autres que `SUJET`, sous la forme `TYPE=valeur` ; le porteur n'a pas défini d'autre libellé.
- [QUESTION] Q-7 : la fenêtre des échéances de produits restituées par « Ma veille » pour les sujets suivis est celle du calendrier du radar, 30 jours avant et après la date du jour (`CalendrierSorties.HORIZON_COURT_JOURS`) ; aucune source ne fixe une autre fenêtre. À confirmer avec le porteur.
- [QUESTION] Q-8 : le canal (`in_app`) et la fréquence (`daily`) de l'abonnement créé par un suivi ne sont fixés par aucune source ; l'IHM ne les demande pas. À confirmer avec le porteur.
- [QUESTION] Q-9 : `elements30j` vient de la lecture bornée de `SignauxAbonnements` (au plus 100 signaux par recherche, les plus récemment modifiés, sans filtre de date en base) : un sujet de plus de 100 signaux sur 30 jours, ou dont des avis anciens ont été modifiés récemment, affiche un nombre sous-estimé. Un comptage borné par date dans `signal` lèverait cette limite ; à décider avec le porteur. La règle de sélection d'une fiche s'applique, elle aussi, après cette borne de 100 (`SignauxAbonnements.signauxDuSujet`) : les signaux conformes à la règle au-delà des 100 plus récents de leurs sources sont perdus, pour la veille comme pour `elements30j` ; latent, aucune fiche ne déclare de règle de sélection aujourd'hui.
- [QUESTION] Q-10 : au-delà du seuil de 5, le nombre exact de comptes est restitué, avec un décalage d'au plus un jour (SUJ-06) ; un compte qui suit puis cesse de suivre peut déduire les variations des autres. Un arrondi (« 10+ ») est possible ; le porteur n'a pas tranché.

- [DÉCISION] Q-12 (tranche IHM du 2026-12-08, tâche 7.5, à confirmer par le porteur) : l'IHM affiche ce que le serveur restitue, sans règle métier. (1) « Ma veille » ajoute à chaque élément retenu par des sujets la mention « Sujets suivis » (libellés des fiches, dans l'ordre reçu), dans les quatre mises en page par le composant commun `MentionsObligatoires.vue` ; les motifs de type `ABONNEMENT` ne sont pas répétés, la mention « Origine » nomme déjà les abonnements personnels par leurs critères, d'après le champ `abonnements` conservé pour les clients installés. (2) Une échéance de produit prend pour type sa nature (« Sortie », « Correctif », « Fin de support »), pour titre son produit puis sa version, et garde sa date et sa source dans les mentions ; une nature absente ou inconnue donne « Échéance de produit », jamais le type brut. (3) La page « Abonnements » ajoute sous un abonnement à un sujet retiré la phrase « Sujet retiré du catalogue : … L'abonnement est conservé, mais ce sujet ne retient plus aucun élément. » ; ses actions sont conservées. (4) Le fil des abonnements reste sans client (`API_SEULE`, décision du 2026-11-29). Preuve : tâche 7.5.
- [QUESTION] Q-13 : `compose.yaml` ne transmet pas `argos.catalogue.sujets.retires` ; retirer un sujet passe aujourd'hui par une nouvelle image. Faut-il l'exposer par une variable `ARGOS_*` (compose, `.env.example`, guide) ? À décider avec le porteur.
- [QUESTION] Q-14 : la limite de débit de `GET /api/v1/sujets` et des routes de suivi (60 par minute et par compte) et la cible de latence du catalogue ne sont fixées par aucune source ; à confirmer avec le porteur.
- [QUESTION] Q-15 : libellés et ordre des onglets des catégories à venir (cinéma, musique, autres) : seul « Développement » existe ; à décider avec le lot qui ajoute leurs fiches.
- [QUESTION] Q-16 : sur écran tactile et en lecteur d'écran, « Suivi » ne montre jamais « Ne plus suivre » et l'appui supprime l'abonnement sans avertissement ; envisager un libellé permanent, `aria-pressed` ou un « Annuler » (SUJ-02-S5) — porteur du projet
- [QUESTION] Q-17 : SUJ-06 compte les éléments « rapprochés sur les 30 derniers jours » sans dire de quelle date. `elements30j` retient un signal à sa date de publication, à défaut de sa date de modification, comme « Ma veille » date ses avis ; un avis publié il y a 60 jours et modifié il y a 2 jours n'est donc pas compté (`CalculStatistiquesSujetsTest`). Une date de modification ou de collecte donnerait un autre nombre ; à confirmer avec le porteur.
- [QUESTION] Q-18 : la fiche `java`, qui n'a plus de critère `technologies` (Q-4) et que le validateur refuserait vide, suit `openjdk-builds-from-oracle`, produit partagé avec `openjdk` ; « Ma veille » attribue alors au sujet `java` les fins de support d'une seule distribution, ce que D-7 sépare. Options : confirmer ce produit et amender D-7 (recommandée), retirer `java` du catalogue tant qu'aucune source JEP n'existe, ou choisir un autre produit ou des paquets précis.

- [DÉCISION] Q-11 (porteur du projet, 2026-12-08) : les motifs ne sont restitués que dans « Ma veille ». « Actualités » ne lit que les articles des sources web (`ActualitesWeb`) et n'en porte aucun ; aucune règle de rapprochement d'un article à un sujet n'existe.
