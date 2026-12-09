# Conception : suivre des entités du cinéma et des séries

**Niveau de conception** : complète — nouvelle capacité ; nouveau module et nouveau connecteur externe soumis à conditions d'utilisation ; nouveau filtre interprété par la restitution ; nouvelles tables sous RLS.

## Contexte technique

- [PROPOSITION] Lot 1 (changement `suivre-des-sujets`) : page « Découvrir », filtre `SUJET`, élément unique avec ses motifs (SUJ-10), règle de sélection d'une source partagée (SUJ-09). Ce changement s'appuie sur ces mécanismes ; il ne peut être implémenté qu'après eux.
- [EXISTANT] Abonnements : table `subscription`, filtres `jsonb` `[{type, value}]`, RLS ; `SignauxAbonnements` partagé par `GET /api/v1/me/watch` et `GET /api/v1/me/veille`.
- [EXISTANT] Catalogue des profils (`catalog/profils/*.json`, `ValidateurManifeste`) ; profils `developpeur`, `expert-metier`, `artiste`.
- [EXISTANT] Collecte : `ingestion` (`HttpSourceClient`, `RetryPolicy`, `SanteSources`), flux RSS lus par `ingestion/web` ; appels sortants encadrés (ADR-0039, Accepté).
- [EXISTANT] Table de dépendances des modules : `ModuleBoundariesTest`.

## Exigences couvertes

| Exigence | Section(s) de conception | Diagramme(s) |
|---|---|---|
| ENT-01 | Modèle de domaine ; Persistance ; D1 | DC-2 |
| ENT-02 | Contrats d'interface ; Gestion des erreurs | DC-1 |
| ENT-03 | Traitements et interactions ; Transactions | DC-3 |
| ENT-04 | Modèle de domaine ; D2 | DC-2 |
| ENT-05 | Modèle de domaine ; États et transitions | DC-2, DC-4 |
| ENT-06 | Traitements et interactions | DC-1 |
| ENT-07 | Traitements et interactions | — |
| ENT-08 | Composants ; D3 | DC-1 |
| ENT-09 | Traitements et interactions ; D4 | DC-1 |
| ENT-10 | Traitements et interactions ; Sécurité ; Performance | DC-1 |
| ENT-11 | Sécurité et isolation | — |
| ABO-11 | Traitements et interactions ; D1 | DC-3 |
| PRF-16 | Composants | DC-1 |

## Objectifs et non-objectifs

**Objectifs :**
- suivre une personne, une œuvre, un univers ou un média en un clic, avec des options par défaut raisonnables ;
- ne jamais confondre deux homonymes ni une sortie numérique avec une sortie en salle ;
- expliquer chaque élément restitué par ses motifs.

**Non-objectifs :**
- musique (E2), agendas et concerts (E3) ;
- moissonnage de pages (DE-3) ; images externes ; signalement par les utilisateurs (DE-6).

## Composants impactés, responsabilités et frontières

**DC-1 — Type : C4, diagramme de composants. Question : quels modules participent à la recherche, au suivi et à la restitution d'une entité ? Statut : cible. Exigences : ENT-02, ENT-06, ENT-08 à ENT-10, PRF-16.**

```mermaid
flowchart LR
    UI["IHM : Découvrir, vignette d'entité, options"] -->|"recherche, suivi"| API["api : EntitesResource"]
    UI -->|"GET /api/v1/me/actualites"| ACTU["api : ActualitesResource"]
    API --> REG["entites : RegistreEntites"]
    API --> SUB["workspace : SubscriptionService"]
    REG --> TMDB["ingestion : ClientTmdb"]
    REG --> CAT["catalog : univers et médias"]
    ACTU --> SA["api : SignauxAbonnements"]
    SA --> EVT["entites : EvenementsEntites"]
    TACHE["tâche planifiée"] --> COL["entites : CollecteEntites"]
    COL --> TMDB
    COL --> RSS["ingestion : flux des médias"]
    COL --> EVT
```

| Composant | Responsabilité dans ce changement | Ne doit pas | Statut |
|---|---|---|---|
| `ingestion` — `ClientTmdb` | appels TMDB (recherche, détails, crédits, dates de sortie, fournisseurs), clé en secret, débit borné | décider d'un rattachement | nouveau |
| `catalog` — univers et médias | charger et valider `catalog/univers/*.json` et `catalog/medias/*.json` | appeler une source externe | nouveau |
| `entites` — `RegistreEntites` | rechercher, résoudre un identifiant, tenir la copie locale | lire les abonnements d'autrui | nouveau module |
| `entites` — `CollecteEntites` | collecter une fois par entité suivie ; produire et mettre à jour les événements ; rattacher les articles | restituer à un compte | nouveau |
| `entites` — `EvenementsEntites` | lire les événements et articles d'une entité selon des options | — | nouveau |
| `workspace` — `SubscriptionService` | accepter le filtre `ENTITE` et ses options dans un abonnement personnel ; le refuser pour une équipe | interpréter une entité | modifié |
| `api` — `EntitesResource` | recherche, détail, suivre, ne plus suivre, signalement (exploitant) | — | nouveau |
| `api` — `SignauxAbonnements`, `ActualitesResource` | déplier `ENTITE` ; restituer dans « Actualités », thème « Cinéma et séries », les rubriques du profil `culture` avec motifs (question Q-3) | restituer un de ces éléments dans « Ma veille » (PRF-21) | modifié |
| IHM | recherche, vignette d'entité, panneau d'options, mentions TMDB et JustWatch | charger une image externe | nouveau |

Nouvelles arêtes dans `ModuleBoundariesTest` : `entites → catalog`, `entites → ingestion`, `api → entites`. Le module `entites` ne dépend pas de `workspace` : il reçoit les entités suivies et leurs options en paramètre.

## Modèle de domaine et invariants

**DC-2 — Type : UML, diagramme de classes. Question : comment se rattachent entités, univers, événements et abonnements ? Statut : cible. Exigences : ENT-01, ENT-04, ENT-05, ABO-11.**

```mermaid
classDiagram
    class Entite {
      identifiant : source et identifiant externe
      type
      nom
      alias
      misAJourLe
    }
    class Univers {
      identifiant
      libelle
      alias
      membres : identifiants TMDB
    }
    class Evenement {
      entite
      pays
      typeSortie
      date
      statut
    }
    class HistoriqueEvenement {
      dateAvant
      dateApres
      observeLe
    }
    class Abonnement {
      filtre ENTITE
      options
    }
    Univers "1" --> "1..*" Entite : regroupe
    Entite "1" --> "0..*" Evenement
    Evenement "1" --> "0..*" HistoriqueEvenement
    Abonnement "0..*" --> "1" Entite : désigne
```

- INV-1 : un identifiant d'entité est unique ; deux homonymes ont deux identifiants (ENT-01).
- INV-2 : un événement est unique par entité, pays et type de sortie ; un report le modifie et ajoute une ligne d'historique (ENT-05).
- INV-3 : un abonnement `ENTITE` est toujours `PERSONAL` (ABO-11).
- INV-4 : une entité n'est collectée que si au moins un abonnement actif la désigne, directement ou par un univers (ENT-10).

## Traitements et interactions

**DC-3 — Type : UML, diagramme de séquence. Question : que se passe-t-il quand une personne suit une entité ? Statut : cible. Exigences : ENT-03, ABO-11.**

```mermaid
sequenceDiagram
    actor U as Utilisateur
    participant API as EntitesResource
    participant REG as RegistreEntites
    participant SUB as SubscriptionService
    U->>API: POST suivi (identifiant, options)
    API->>REG: résoudre l'identifiant
    REG-->>API: entité (copie locale créée au besoin)
    API->>SUB: créer l'abonnement PERSONAL ENTITE et ses options
    API->>API: activer le profil culture
    API-->>U: 201, vignette suivie
```

- Restitution : `SignauxAbonnements` déplie chaque `ENTITE` en entités (un univers en ses membres courants), demande à `EvenementsEntites` les événements et articles qui respectent les options, puis regroupe par élément avec ses motifs (SUJ-10).
- Collecte : la tâche planifiée liste les entités désignées par au moins un abonnement actif (fonction privilégiée qui ne renvoie que des identifiants d'entités), interroge TMDB une fois par entité, compare aux événements connus et enregistre les changements.
- Disponibilités : la réponse des fournisseurs de visionnage produit un élément « repéré le » à la première observation d'un couple œuvre-plateforme-pays (ENT-06).
- Fonctions : les crédits combinés d'une personne portent la fonction de chaque œuvre ; le filtre retient les fonctions cochées (ENT-07).
- Rattachement des articles : comparaison du titre et de l'extrait aux noms, alias, œuvres et fonctions des entités suivies ; au moins deux indices ; motif listant les indices (ENT-09, D4). Nom et alias comptent pour un seul indice, plusieurs fonctions citées pour un seul ; pour une personne, le nom ou un alias doit être cité, ses œuvres et sa fonction étant communes à beaucoup d'autres. Les œuvres d'une entité viennent du port `ReferentielOeuvres`, sans source branchée tant que les crédits TMDB ne le sont pas. Un média suivi restitue tous ses articles collectés, sans indice, son nom étant le motif.
- Collecte des médias : une tâche planifiée (`entites-collecte-medias`, cadence `argos.entites.medias.cadence`) lit le flux de chaque fiche de `catalog/medias` par le collecteur web (adresse contrôlée, redirections vérifiées, délai et taille bornés) ; la lecture du flux occupe la place d'analyse commune à la veille web (R-19) ; l'article garde le titre, un extrait de 300 caractères au plus, son lien et le nom du média (« rapporté par », ENT-08-S2) ; un média en erreur laisse ses articles déjà collectés.
- Signalement : l'exploitant signale un rattachement (`POST /api/v1/entites/signalements`) ; le titre de l'article signalé complète les exemples hors sujet de la règle du média : la collecte ne garde plus un article de même titre.

## États et transitions

**DC-4 — Type : UML, diagramme d'états. Question : comment évolue un événement de sortie ? Statut : cible. Exigences : ENT-05.**

```mermaid
stateDiagram-v2
    [*] --> Annonce
    Annonce --> Reporte : nouvelle date
    Reporte --> Reporte : nouvelle date
    Annonce --> Passe : date atteinte
    Reporte --> Passe : date atteinte
    Annonce --> Retire : disparaît de la source
    Reporte --> Retire : disparaît de la source
```

## Contrats d'interface

| Opération | Entrée | Sortie | Erreurs |
|---|---|---|---|
| `GET /api/v1/entites` | `q` (2 caractères au moins), `type`, `page`, `size` | `{items, page, size, total}` ; un item : `id`, `type`, `nom`, `indice`, `etatSuivi`, `comptes` (univers et médias seulement, absent sous 5), `externeIndisponible` | 401 ; 400 |
| `GET /api/v1/entites/{id}` | — | détail et options disponibles pour le type | 401 ; 404 |
| `POST /api/v1/entites/{id}/suivi` | `{evenements, territoire, fonctions}` (facultatifs) | 201 ou 200 si déjà suivi | 401 ; 400 option inconnue ; 404 |
| `DELETE /api/v1/entites/{id}/suivi` | — | 204, y compris sans suivi | 401 ; 404 |
| `POST /api/v1/entites/signalements` | `{element, entite, motif}` | 201 | 401 ; 403 sans rôle d'exploitant |
| `POST /api/v1/subscriptions` | filtre `{"type":"ENTITE","value":"<source>:<id>","options":{…}}` | inchangé | 400 identifiant mal formé ou abonnement d'équipe |

Les éléments d'« Actualités » (`GET /api/v1/me/actualites`) portent `motifs`, `attribution` (`TMDB`, `JustWatch`) et, pour un article, `rapportePar`. Contrat ajouté à `argos-ui/src/api/openapi.json`.

## Persistance et intégrité

- Migration Flyway : tables `entite` (identifiant, type, nom, alias, identifiants externes, mis à jour le), `entite_evenement` (entité, pays, type de sortie, date, statut, observé le ; unicité INV-2), `entite_evenement_historique`, `entite_article` (identifiant d'élément, entité, indices), `entite_signalement` (unique par élément et entité) et `media_article` (articles des médias : unique par média et clé, extrait de 300 caractères au plus, lien http(s), nom du média).
- Les tables d'entités et d'événements ne contiennent aucune donnée de compte : elles sont hors RLS et sans aucun droit pour `argos_app` : le module `entites` les lit et les écrit sous le rôle technique (droits par défaut de V22, migration V43) ; seuls les abonnements sont sous RLS.
- Fiches `catalog/univers/*.json` et `catalog/medias/*.json` : fichiers du dépôt, sans table.
- Conservation : une entité qui n'est plus suivie depuis 90 jours et ses événements sont purgés par une règle de conservation du module (ADR-0041, Accepté), tâche 1.10. La règle lit les abonnements, sous RLS, par une fonction `SECURITY DEFINER` (modèle V38) ; elle retire aussi les rattachements dont l'article a été purgé par son module.

## Transactions, concurrence et idempotence

- Suivre : création de la copie locale et de l'abonnement dans une transaction ; un second suivi identique renvoie 200 (unicité par compte et entité).
- Collecte : mise à jour d'un événement et ajout de son historique dans une transaction ; une collecte rejouée sans changement n'écrit rien.
- Ne plus suivre : idempotent.

## Sécurité et isolation

- Abonnements `PERSONAL` sous RLS ; la liste des entités à collecter est obtenue par une fonction `SECURITY DEFINER` qui ne renvoie que des identifiants d'entités (ADR-0035).
- Nombre de personnes : même fonction de comptage que SUJ-06, restreinte aux univers et médias, seuil de 5 appliqué en base (ENT-11).
- Clé d'API TMDB : secret de configuration, jamais journalisée ni renvoyée.
- Images : aucune ; la CSP reste inchangée (ENT-10).
- Contenu des flux et de TMDB : donnée non fiable, affichée comme citation (WEB-04) ; extrait borné à 300 caractères.
- Signalement : rôle d'exploitant vérifié côté serveur (ENT-09-S3).

## Gestion des erreurs et reprise

- TMDB indisponible : recherche restreinte aux fiches locales avec mention (ENT-02-S2) ; collecte retentée par `RetryPolicy`, état visible dans la santé des sources.
- Entité disparue de TMDB : copie locale conservée, abonnement signalé « entité indisponible », aucun élément tiré.
- Flux d'un média en erreur : articles déjà collectés conservés ; état du flux dans la santé des sources.
- Liste d'univers ou fiche de média invalide : refus au démarrage avec fichier et champ (ENT-04-S2, ENT-08-S1).

## Observabilité

- Collecte : nombre d'entités collectées, d'événements créés, reportés ou retirés, durée ; aucun identifiant de compte.
- Santé du connecteur TMDB et des flux de médias dans l'état des sources existant ; réponses 429 comptées.

## Performance et stratégie de mesure

- Collecte bornée par le nombre d'entités distinctes suivies, pas par le nombre d'abonnés (ENT-10-S1).
- Recherche : un appel TMDB par recherche, résultats mis en cache 10 minutes par texte.
- « Actualités » : une requête de plus pour les événements des entités suivies ; « Ma veille », que ces éléments ne composent pas, garde la cible PRF-07, mesurée par le test existant.

## Compatibilité, migration et retour arrière

1. Migration Flyway additive ; aucun abonnement existant modifié.
2. Retour arrière : retirer la page et le profil ; les abonnements `ENTITE` restants ne retiennent plus rien et sont signalés « entité indisponible ».

## Décisions, alternatives et compromis

### D1 — Identifiants externes plutôt qu'un référentiel propre

Les sources ouvertes tiennent déjà des identifiants pérennes qui distinguent les homonymes. Alternative écartée : un référentiel d'entités saisi par l'exploitant, trop coûteux à tenir. Compromis : dépendance à TMDB, atténuée par la copie locale minimale. Détail : ADR-0045.

### D2 — Univers en listes éditoriales

Aucune source ne fournit un identifiant fiable de « Marvel » ou du MCU ; le champ société de production manque les adaptations. L'exploitant tient donc la liste des œuvres, collections, séries et sociétés de chaque univers, comme les fiches de sujets.

### D3 — Presse par flux seulement

Décision DE-3 : les flux sont publiés pour être lus ; le moissonnage casse au moindre changement de page et contrevient souvent aux conditions des sites. Un média sans flux n'est pas proposé.

### D4 — Rattachement par deux indices, explicable

Un seul nom confond les homonymes (ENT-09-S2). Deux indices réduisent les faux rattachements, et le motif affiché permet de comprendre une erreur ; l'exploitant corrige par la règle de sélection du média (SUJ-09).

### D5 — Source TMDB : transport, conditions d'usage et bandes-annonces

Source consultée le 2026-12-09 dans sa documentation publique (https://developer.themoviedb.org/reference), sans appeler l'API : API v3, authentification par jeton de lecture dans l'en-tête `Authorization: Bearer`, recherche multiple (`/search/multi`), détails d'un film ou d'une série avec `append_to_response=release_dates,videos,watch/providers`, crédits combinés d'une personne, collection et découverte par société. Les sorties d'un film portent un type de 1 à 6 (avant-première, salle limitée, salle, numérique, physique, télévision) par pays : seuls les types 2 et 3 sont des sorties en salle (ENT-05) ; une série est datée par sa première diffusion dans chacun de ses pays d'origine.

- **Conditions d'usage relevées** : usage non commercial ; mention de TMDB (« Ce produit utilise l'API de TMDB mais n'est ni approuvé ni certifié par TMDB ») ; le logo de TMDB est demandé par les conditions, alors que le lot 1 a décidé de n'afficher que du texte (question D-Q25) ; les disponibilités viennent de JustWatch et exigent son attribution (ENT-06) ; les données ne doivent pas être conservées plus de six mois sans être rafraîchies (la règle de conservation des entités est de 90 jours, question Q-5 de la tranche C). Le débit annoncé est d'environ 40 requêtes par seconde, sans garantie : Argos s'impose 20 requêtes par seconde (`argos.entites.tmdb.debit-par-seconde`, valeur provisoire, question D-Q23).
- **Clé d'API** : jeton de lecture du compte TMDB du porteur, fourni par la variable d'environnement `ARGOS_ENTITES_TMDB_CLE`, sans valeur par défaut ; sans elle, aucune requête ne part, la recherche rend les fiches locales seules et la collecte est inactive. Elle ne figure ni dans le dépôt, ni dans un journal, ni dans un message d'erreur, ni dans une adresse.
- **Bandes-annonces (tâche 3.5, question Q-2)** : TMDB fournit, par œuvre, une liste de vidéos (`site`, `key`, `name`, `type`, `published_at`, `official`) hébergées par YouTube ou Vimeo ; ni miniature ni lecteur ne sont fournis par l'API. Décision du porteur du 2026-12-08 : simple lien externe. Argos garde seulement les vidéos de type `Trailer` ou `Teaser` dont l'hébergeur est YouTube ou Vimeo et la clé un identifiant simple, et construit le lien lui-même (`https://www.youtube.com/watch?v=<clé>`, `https://vimeo.com/<clé>`) ; la base refuse tout autre lien. Aucune intégration, aucune image : la politique `img-src 'self' data:` reste inchangée (ENT-10-S2).
- **Collecte** : une tâche planifiée (`argos.entites.tmdb.cadence`, 6 h) lit chaque entité désignée par au moins un abonnement, une fois pour toute l'instance (ENT-10-S1) ; une œuvre atteinte par plusieurs chemins n'est lue qu'une fois par passage, au plus 100 œuvres par entité. Un changement de date d'une sortie est un report : l'ancienne date entre dans l'historique et le statut devient « reportée » tant que la date est future. Une sortie qui disparaît de la réponse est retirée (DC-4). Une offre de visionnage garde sa première observation (« repéré le ») ; une offre disparue est supprimée, et sa réapparition est une nouvelle première observation. Une réponse qui n'a pas un bloc (sorties, offres ou vidéos) ne retire rien de ce bloc ; seule une liste présente, même vide, retire ce qui ne s'y trouve plus. Les sorties d'un même pays et type gardent la date la plus ancienne. La lecture des offres est bornée par pays (60) et celle des crédits par liste (acteurs, équipe), jamais pour toute la réponse ; le plafond de 500 liens garde l'équipe avant les rôles. Un identifiant de TMDB tient en dix chiffres au plus, sans quoi il est refusé dès l'abonnement. Une erreur imprévue sur une entité est comptée en échec, les entités suivantes sont collectées, puis l'erreur est relancée en fin de passage.

## Risques

- Changement des conditions de TMDB ou passage d'Argos à un usage commercial → accès à renégocier (ADR-0045).
- Faux rattachements d'articles → deux indices, motifs visibles, signalements de l'exploitant.
- Listes d'univers incomplètes → tenues dans le dépôt, corrigées par une nouvelle version.

## Écarts code / tests / specs / documentation

- Aucun connecteur TMDB ni module d'entités n'existe ; le profil `culture` n'est pas au catalogue.

## Stratégie de vérification

| Exigence / scénario | Niveau de test | Moyen de preuve | État |
|---|---|---|---|
| ENT-01-S1 à S3 | intégration | `RegistreEntitesTest` | à écrire |
| ENT-02-S1 à S3 | intégration | `EntitesResourceTest` (TMDB simulé, panne simulée) | à écrire |
| ENT-03-S1 à S4 | intégration | `EntitesResourceTest` | à écrire |
| ENT-04-S1 à S3 | unitaire et intégration | `ValidateurUniversTest` ; `VeilleAbonnementsPersonnelsTest` | à écrire |
| ENT-05-S1 à S3 | intégration | `CollecteEntitesTest` | à écrire |
| ENT-06-S1 | intégration | `CollecteEntitesTest` | à écrire |
| ENT-07-S1 | intégration | `EvenementsEntitesTest` | à écrire |
| ENT-08-S1 à S3 | unitaire et intégration | `ValidateurMediasTest` ; `CollecteEntitesTest` | à écrire |
| ENT-09-S1 à S4 | intégration | `RattachementArticlesTest` ; `EntitesResourceTest` | à écrire |
| ENT-10-S1 | intégration | `CollecteEntitesTest` (comptage des appels) | à écrire |
| ENT-10-S2 | E2E | entites.spec.ts (à créer) | à écrire |
| ENT-11-S1, S2 | intégration | `EntitesResourceTest` (seuil en base) | à écrire |
| ABO-11-S1 à S3 | intégration | `SubscriptionTest` ; `VeilleAbonnementsPersonnelsTest` | à écrire |
| PRF-16-S1 à S4 | intégration, composant | `ActualitesParThemeTest` étendu et test de la vue « Actualités » | à écrire |

## Documentation durable impactée

- Nouvelle fiche entites-suivies.md (à créer) ; registre des capacités de `/docs/specifications/README.md`.
- `/docs/specifications/abonnements-veille.md` (filtre `ENTITE`) et `/docs/specifications/profils-veille.md` (profil `culture`).
- `/docs/architecture/arc42/05-vue-blocs.md` (module `entites`) ; inventaire des diagrammes (DC-1 à DC-4).
- Guide d'exploitation : rédiger une liste d'univers, ajouter un média et son flux, traiter un signalement.
- Mentions TMDB et JustWatch dans la page « À propos ».
- ADR-0045 et index.

## Questions ouvertes

- Q-1 à Q-3 de la proposition (titres de presse de départ, liens de bandes-annonces, présentation des rubriques du profil `culture` dans « Actualités »).
