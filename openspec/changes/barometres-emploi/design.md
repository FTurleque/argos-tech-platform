# Conception : baromètres du marché du travail (profil emploi)

**Niveau de conception** : complète — nouvelle capacité ; nouveau module et nouveau connecteur externe authentifié ; nouveau filtre interprété ; exclusion d'un profil des canaux de diffusion existants.

## Contexte technique

- [PROPOSITION] Lot 1 (changement `suivre-des-sujets`) : page « Découvrir », comptage avec seuil de 5 par fonction privilégiée (SUJ-06). Ce changement s'appuie sur ces mécanismes.
- [EXISTANT] Abonnements `PERSONAL` sous RLS ; `SignauxAbonnements` ; « Ma veille » par profils (`VeilleProfilsResource`).
- [EXISTANT] Digests et alertes par courriel (`alerting`, capacité `alertes-digests`) ; notifications du poste (capacité `notifications-poste`).
- [EXISTANT] API Marché du travail : accès sur demande via francetravail.io, sept ressources, mise à jour trimestrielle, 10 appels par seconde (fiche data.gouv.fr consultée le 2026-11-29).

## Exigences couvertes

| Exigence | Section(s) de conception | Diagramme(s) |
|---|---|---|
| EMP-01 | Composants ; Traitements et interactions | DC-7, DC-11 |
| EMP-02 | Modèle de domaine ; Persistance | DC-8 |
| EMP-03 | Traitements et interactions ; Contrats d'interface ; Acteurs et cas d'utilisation | DC-7, DC-9, DC-13 |
| EMP-04 | Traitements et interactions ; Performance | DC-7, DC-10 |
| EMP-05 | Traitements et interactions ; D8 | DC-8, DC-11 |
| EMP-06 | D8 ; Traitements et interactions | DC-11 |
| EMP-07 | Sécurité et isolation ; Composants (paquets) | DC-12 |
| EMP-08 | Traitements et interactions ; D9 | DC-7 |
| EMP-09 | Sécurité et isolation ; Observabilité ; Traitements et interactions | DC-10, DC-13 |
| ABO-12 | Contrats d'interface ; Traitements et interactions ; Composants (paquets) | DC-7, DC-9, DC-12 |

## Vues du changement

Les vues dessinées sont dans la section du gabarit qui leur correspond. Une vue reportée garde son numéro `DC` ici et prend, dans la fiche [`profil-emploi`](/docs/specifications/profil-emploi.md), le numéro `DF-EMP-n` libre à la date du report.

| Vue | Type réel | DC | Question traitée | Parties montrées | Exigences | Destination durable |
|---|---|---|---|---|---|---|
| Composants | flowchart (composants) | DC-7 | Quels modules participent au suivi et à la restitution d'un baromètre ? | IHM, Surfaces (`api`), Veilles spécialisées (`emploi`), Collecte et signaux (`ingestion`), Comptes, espaces, abonnements (`workspace`), Alertes et diffusion (`alerting`) | EMP-01, EMP-03, EMP-04, EMP-08, ABO-12 | D-04.3 et tableau du module `emploi`, [arc42 §5](/docs/architecture/arc42/05-vue-blocs.md) : reporté (tâche 4.2) |
| Séquence nominale et refus | sequenceDiagram (UML) | DC-9 | Que se passe-t-il quand un compte suit un baromètre, et quand est-ce refusé ? | IHM, Surfaces, Comptes, espaces, abonnements, Données | EMP-03, EMP-07, ABO-12 | DF-EMP-n, fiche `profil-emploi` (tâche 2.5) |
| Séquence nominale et refus | sequenceDiagram (UML) | DC-10 | Comment un passage collecte-t-il les couples suivis, et quand s'arrête-t-il ? | Veilles spécialisées, Collecte et signaux, Données, France Travail | EMP-04, EMP-09 | DF-EMP-n, fiche `profil-emploi` (tâche 3.6) |
| Séquence nominale et refus | sequenceDiagram (UML) | DC-11 | Comment le thème « Emploi » d'« Actualités » est-il composé pour un seul compte ? | IHM, Surfaces, Comptes, espaces, abonnements, Veilles spécialisées, Données | EMP-01, EMP-05, EMP-06 | DF-EMP-n, fiche `profil-emploi` (tâche 3.7) |
| Activité ou décision | flowchart (activité) | — | Non applicable — le parcours du suivi à l'élément est DF-EMP-1 de la fiche, et les embranchements de la collecte sont les `alt` de DC-10 | — | — | — |
| Domaine | classDiagram (UML) | DC-8 | Comment se rattachent métier, territoire, publication et abonnement ? | Veilles spécialisées, Comptes, espaces, abonnements | EMP-02, EMP-05 | DF-EMP-n, fiche `profil-emploi` (tâche 1.6) |
| États | stateDiagram-v2 (UML) | — | Non applicable — une publication n'a pas de cycle de vie, et un suivi porte l'état actif ou suspendu de son abonnement, déjà dessiné en DF-ABO-3 et inchangé | — | — | — |
| Persistance | erDiagram (entité-relation) | — | Non applicable — `rome_metier`, `rome_appellation` et `emploi_publication` (V51) sont dessinées dans D-13.8 de [`d-13-modele-physique.md`](/docs/architecture/diagrams/d-13-modele-physique.md) : un `DC` en serait la copie | — | — | — |
| Paquets | flowchart (paquets) | DC-12 | Quels paquets dépendent l'un de l'autre, et `ModuleBoundariesTest` le permet-il ? | Surfaces, Veilles spécialisées, Catalogue et profils, Collecte et signaux, Comptes, espaces, abonnements | ABO-12, EMP-07 | DF-EMP-n, fiche `profil-emploi` (tâche 1.7) ; les arêtes de module sont déjà en arc42 §5.6 |
| Cas d'utilisation | flowchart (cas d'utilisation) | DC-13 | Qui peut faire quoi sur un baromètre, par quelle surface ? | IHM, Client desktop, Surfaces, Exploitation et livraison | EMP-02, EMP-03, EMP-09 | DF-EMP-n, fiche `profil-emploi` (tâche 2.6) |
| Déploiement | flowchart (déploiement) | — | Non applicable — aucun conteneur, réseau, volume ni port : le service `argos` de `compose.yaml` reçoit seulement les variables `ARGOS_EMPLOI_*` | — | — | — |
| Contexte externe | flowchart (contexte) | — | Non applicable — France Travail figure dans D-01.2 ([arc42 §3.4](/docs/architecture/arc42/03-contexte-perimetre.md)) et dans D-12 (franchissement B15) : un `DC` en serait la copie | — | — | — |

## Objectifs et non-objectifs

**Objectifs :**
- suivre l'évolution d'un métier sur un territoire de France à partir des seuls chiffres officiels ;
- ne jamais révéler qu'une personne s'intéresse au marché de l'emploi.

**Non-objectifs :**
- offres d'emploi et employeurs (M2, M3) ; territoires étrangers ; courriel ; événements emploi.

## Composants impactés, responsabilités et frontières

**DC-7 — Type : C4, diagramme de composants. Question : quels modules participent au suivi et à la restitution d'un baromètre ? Statut : cible. Exigences : EMP-01, EMP-03, EMP-04, EMP-08, ABO-12.**

```mermaid
flowchart LR
    UI["IHM : Découvrir, vignette de baromètre"] -->|"métiers, suivi"| API["api : BarometresResource"]
    UI -->|"GET /api/v1/me/actualites"| ACTU["api : ActualitesResource"]
    API --> ROME["emploi : ReferentielMetiers"]
    API --> SUB["workspace : SubscriptionService"]
    ACTU --> SA["api : SignauxAbonnements"]
    SA --> IND["emploi : IndicateursMarche"]
    TACHE["tâche planifiée"] --> COL["emploi : CollecteIndicateurs"]
    COL --> FT["ingestion : ClientMarcheTravail"]
    COL --> IND
    DIG["alerting : digests"] -.->|"exclut le profil emploi"| SA
```

| Composant | Responsabilité dans ce changement | Ne doit pas | Statut |
|---|---|---|---|
| `ingestion` — `ClientMarcheTravail` | jeton d'accès, appels aux sept ressources, débit borné, santé | journaliser un métier ou un territoire | nouveau |
| `emploi` — `ReferentielMetiers` | copie versionnée du ROME, recherche par intitulé ou appellation | — | nouveau module |
| `emploi` — `CollecteIndicateurs` | collecter une fois par couple suivi ; conserver chaque publication | restituer à un compte | nouveau |
| `emploi` — `IndicateursMarche` | dernière publication et période précédente comparable | calculer une statistique propre | nouveau |
| `workspace` — `SubscriptionService` | accepter `BAROMETRE` dans un abonnement personnel ; refus pour une équipe | interpréter un baromètre | modifié |
| `api` — `BarometresResource` | recherche de métiers, vignettes, suivre, ne plus suivre | — | nouveau |
| `api` — `SignauxAbonnements`, `ActualitesResource` | déplier `BAROMETRE` ; restituer la rubrique « Marché du travail » dans « Actualités », thème « Emploi » | restituer un baromètre dans « Ma veille » (PRF-21) | modifié |
| `alerting` | exclure les éléments du profil `emploi` des digests et alertes | — | modifié |
| IHM | choix du métier et du territoire, vignette, mention France Travail | — | nouveau |

Nouvelles arêtes dans `ModuleBoundariesTest` : `emploi → catalog`, `emploi → ingestion`, `api → emploi`.

### DC-12 — Quels paquets dépendent l'un de l'autre, et `ModuleBoundariesTest` le permet-il ?

Type : flowchart (paquets) · Portée : existant · Exigences : ABO-12, EMP-07

```mermaid
flowchart LR
    subgraph api["io.argos.api"]
        suivi["BarometresResource<br/>SuiviDesBarometres"]
        pont["ControleBarometresDuModule"]
        elements["api.veille<br/>ElementsEmploi"]
    end
    subgraph workspace["io.argos.workspace"]
        port["subscription<br/>«interface» ControleBarometres"]
    end
    subgraph emploi["io.argos.emploi"]
        metier["ReferentielMetiers<br/>IndicateursMarche<br/>CollecteIndicateurs"]
    end
    subgraph catalog["io.argos.catalog"]
        territoires["territoire<br/>CatalogueTerritoires"]
        texte["TexteCherche"]
    end
    subgraph ingestion["io.argos.ingestion"]
        client["francetravail<br/>ClientMarcheTravail"]
    end

    suivi -->|api → workspace| port
    suivi -->|api → emploi| metier
    elements -->|api → emploi| metier
    pont -->|réalise| port
    pont -->|api → emploi| metier
    pont -->|api → catalog| territoires
    metier -->|emploi → catalog| texte
    metier -->|emploi → ingestion| client
```

Chaque flèche est une arête de `ALLOWED` dans `ModuleBoundariesTest` : `emploi` dépend de `catalog` et d'`ingestion`, `api` dépend des trois autres. `workspace` ne dépend ni d'`emploi` ni de `catalog` pour valider un filtre `BAROMETRE` : il publie le port `ControleBarometres`, que `api` réalise par `ControleBarometresDuModule`.

Le diagramme ne montre pas les lectures SQL. `emploi` lit la table `subscription`, propriété de `workspace`, par les seules fonctions `argos_barometres_a_collecter()` et `argos_suiveurs_barometres(text[])` de V51, qui ne rendent que des couples et des totaux (EMP-07, EMP-09) : cette lecture remonte de `emploi` vers `workspace` sans dépendance Java.

## Modèle de domaine et invariants

**DC-8 — Type : UML, diagramme de classes. Question : comment se rattachent métier, territoire, publication et abonnement ? Statut : cible. Exigences : EMP-02, EMP-05.**

```mermaid
classDiagram
    class Metier {
      codeRome
      intitule
      appellations
    }
    class Territoire {
      code : FR, REG-xx, DEP-xx
      libelle
    }
    class Publication {
      indicateur
      periode
      valeur
      unite
      publieLe
    }
    class Abonnement {
      filtre BAROMETRE
    }
    Metier "1" --> "0..*" Publication
    Territoire "1" --> "0..*" Publication
    Abonnement "0..*" --> "1" Metier
    Abonnement "0..*" --> "1" Territoire
```

- INV-8 : une publication est unique par métier, territoire, indicateur et période ; une nouvelle période n'efface pas les précédentes (EMP-04-S2).
- INV-9 : deux publications ne sont comparées que si elles ont même indicateur, même territoire et même durée de période (EMP-05).
- INV-10 : un abonnement `BAROMETRE` est toujours `PERSONAL` et désigne un territoire de France (EMP-03, ABO-12).

## Traitements et interactions

### DC-9 — Que se passe-t-il quand un compte suit un baromètre, et quand est-ce refusé ?

Type : sequenceDiagram (UML) · Portée : existant · Exigences : EMP-03, EMP-07, ABO-12

```mermaid
%%{init: {"sequence": {"wrap": true, "width": 120, "actorMargin": 24}}}%%
sequenceDiagram
    autonumber
    actor U as Utilisateur
    participant R as BarometresResource
    participant S as SuiviDesBarometres
    participant P as SuivisPersonnels
    participant A as SubscriptionService
    participant C as ControleBarometresDuModule
    participant B as PostgreSQL
    U->>R: POST /api/v1/emploi/barometres
    R->>S: suivre(caller, codeRome, territoire)
    S->>P: suivre(filtre BAROMETRE, profil emploi)
    P->>A: suivreBarometre(demande PERSONAL)
    A->>C: refus(filtre)
    alt forme, métier ou territoire refusé
        C-->>A: raison du refus
        A-->>R: SubscriptionRejectedException
        R-->>U: 400 ABONNEMENT_INVALIDE, rien n'est créé
    else baromètre connu
        A->>B: verrou consultatif, lecture du suivi existant
        alt déjà suivi par ce compte
            A-->>P: suivi existant, réactivé s'il est suspendu
            R-->>U: 200 et BarometreVue
        else 50 baromètres déjà suivis
            A-->>R: SubscriptionRejectedException
            R-->>U: 400, plafond de 50
        else nouveau suivi
            A->>B: INSERT subscription sous RLS
            P->>B: profil emploi activé
            R-->>U: 201 et BarometreVue
        end
    end
```

`SubscriptionService` délègue à `SuivisUniques`, qui valide la demande, prend le verrou du triplet propriétaire, type et valeur, puis le verrou du plafond du compte avant de compter les suivis actifs et suspendus (EMP-03-S5). Le profil `emploi` est activé aussi quand le suivi existait. `BarometreVue` porte le nombre de personnes lu par `SuiveursBarometres` (`argos_suiveurs_barometres`), absent sous 5 (EMP-07).

| Refus hors diagramme | Réponse |
|---|---|
| Appelant non authentifié | 401 |
| `codeRome` ou `territoire` absent | 400 `DONNEE_INVALIDE`, levé par `SuiviDesBarometres` |
| Limite `argos.emploi.debit.requetes-par-minute` atteinte | 429 avec `Retry-After` |

### DC-10 — Comment un passage collecte-t-il les couples suivis, et quand s'arrête-t-il ?

Type : sequenceDiagram (UML) · Portée : existant · Exigences : EMP-04, EMP-09

```mermaid
%%{init: {"sequence": {"wrap": true, "width": 120, "actorMargin": 24}}}%%
sequenceDiagram
    autonumber
    participant T as Tâche emploi-collecte-indicateurs
    participant K as CollecteIndicateurs
    participant B as PostgreSQL
    participant M as ClientMarcheTravail
    participant F as France Travail
    participant X as StockPublications
    T->>K: planifier()
    K->>M: configure()
    alt accès non réglé
        K-->>T: Rapport NON_CONFIGUREE, aucun appel
    else accès réglé
        K->>B: argos_barometres_a_collecter()
        B-->>K: couples métier-territoire, sans compte
        loop chaque couple, sept indicateurs
            K->>M: publications(indicateur, codeRome, territoire)
            M->>F: jeton client_credentials, puis ressource
            alt périodes publiées
                F-->>M: publications
                K->>X: enregistrer(couple, publication)
                X->>B: INSERT ON CONFLICT emploi_publication
            else REFUSEE, JETON_REFUSE ou LIMITEE
                M-->>K: ErreurMarcheTravail
                K->>K: passage interrompu
            else autre erreur
                M-->>K: ErreurMarcheTravail
                K->>K: échec compté, appel suivant
            end
        end
        K-->>T: Rapport en totaux
    end
```

Un couple suivi par plusieurs comptes n'est rendu qu'une fois par la fonction de la base (EMP-04-S1), et les couples lus le moins récemment passent en tête, dans la limite de `argos.emploi.collecte.couples-max`. `StockPublications` ajoute une période nouvelle, remplace la valeur d'une période corrigée et date seulement la lecture d'une publication inchangée (INV-8, EMP-04-S2). Aucune transaction n'entoure un appel réseau, et le journal ne porte que les totaux du `Rapport` (EMP-09-S2).

| Motif d'`ErreurMarcheTravail` | Effet sur le passage |
|---|---|
| `REFUSEE`, `JETON_REFUSE`, `LIMITEE`, `NON_CONFIGUREE` | arrêt, le reste est collecté au passage suivant |
| `DEBIT_LOCAL` | attente d'une seconde puis reprise, trois fois au plus, puis arrêt |
| tout autre motif | échec compté pour l'appel, le passage continue |

### DC-11 — Comment le thème « Emploi » d'« Actualités » est-il composé pour un seul compte ?

Type : sequenceDiagram (UML) · Portée : existant · Exigences : EMP-01, EMP-05, EMP-06

```mermaid
%%{init: {"sequence": {"wrap": true, "width": 120, "actorMargin": 24}}}%%
sequenceDiagram
    autonumber
    actor U as Utilisateur
    participant R as ActualitesResource
    participant E as ElementsEmploi
    participant S as SuiviDesBarometres
    participant A as SubscriptionService
    participant I as IndicateursMarche
    participant B as PostgreSQL
    U->>R: GET /api/v1/me/actualites?theme=Emploi
    R->>E: elements(caller, périmètre, bornes)
    E->>S: barometresActifs(caller)
    S->>A: listFor(compte, espaces)
    A->>B: SELECT subscription sous RLS
    B-->>A: abonnements de l'appelant seul
    alt aucun suivi actif
        E-->>R: liste vide
        R-->>U: 200, page vide
    else suivis actifs
        E->>I: lire(couples)
        I->>B: SELECT emploi_publication
        B-->>I: publications des couples
        I-->>E: dernière valeur et période précédente de même durée
        E-->>R: un élément par baromètre
        R-->>U: 200 et page d'éléments
    end
```

La RLS de `subscription` borne la lecture aux abonnements de l'appelant : un autre compte, même administrateur du même espace, n'obtient aucun baromètre d'autrui (EMP-09-S1). Un suivi suspendu est écarté par `barometresActifs` (EMP-03-S6). `IndicateursMarche` ne compare que deux périodes de même durée, du même indicateur et du même territoire (INV-9) ; un couple sans publication donne un élément sans indicateur, jamais un zéro. Un appelant non authentifié reçoit 401. `GET /api/v1/me/veille` ne passe pas par `ElementsEmploi` (EMP-01-S3).

Les règles qui suivent complètent ces trois vues.

- Suivre : `BarometresResource` vérifie métier et territoire, crée l'abonnement `PERSONAL` et active le profil `emploi` (même enchaînement que SUJ-03).
- Collecte : la tâche planifiée obtient les couples suivis par une fonction privilégiée qui ne renvoie que des couples métier-territoire, appelle les sept ressources pour chacun, enregistre les nouvelles périodes. Fréquence hebdomadaire, suffisante pour une publication trimestrielle.
- Restitution : un élément par baromètre et par nouvelle publication, avec la valeur de la période précédente comparable (INV-9) ; regroupement avec motifs selon SUJ-10.
- Diffusion : les digests et alertes ignorent tout élément dont le motif est un abonnement `BAROMETRE` ; les notifications du poste ne le reçoivent pas (D9).

## Acteurs et cas d'utilisation

### DC-13 — Qui peut faire quoi sur un baromètre, par quelle surface ?

Type : flowchart (cas d'utilisation) · Portée : existant · Exigences : EMP-02, EMP-03, EMP-09

```mermaid
flowchart LR
    utilisateur["«Person»<br/>Utilisateur connecté"]
    exploitant["«Person»<br/>Exploitant"]
    subgraph argos["ARGOS"]
        chercher(["Chercher un métier du ROME"])
        territoire(["Choisir un territoire de France"])
        suivre(["Suivre un baromètre"])
        lister(["Lister ses baromètres"])
        arreter(["Ne plus suivre"])
        lire(["Lire le thème Emploi d'Actualités"])
        importer(["Importer le fichier du ROME"])
        acces(["Régler l'accès France Travail"])
    end
    utilisateur -->|IHM, desktop| suivre
    utilisateur -->|IHM, desktop| lister
    utilisateur -->|IHM, desktop| arreter
    utilisateur -->|IHM, desktop| lire
    suivre -.->|include| chercher
    suivre -.->|include| territoire
    exploitant -->|fichier et variables| importer
    exploitant -->|variables| acces
```

Les six cas de l'utilisateur passent par les routes de `/api/v1/emploi` et par `GET /api/v1/me/actualites`, ouvertes à toute personne connectée, chacune sur ses propres suivis. Aucun outil MCP ne porte sur un baromètre. L'administrateur d'espace n'a aucun cas : un suivi est un abonnement `PERSONAL`, absent des vues d'administration (EMP-09-S1). L'exploitant agit hors de l'API, par `ARGOS_EMPLOI_ROME_FICHIER`, `ARGOS_EMPLOI_ROME_VERSION` et les variables `ARGOS_EMPLOI_FRANCETRAVAIL_*` ; `ImportReferentielMetiers` lit le fichier au démarrage.

## États et transitions

Non applicable — une publication n'évolue pas ; une correction de France Travail remplace la valeur de la même période et garde la date de correction.

## Contrats d'interface

| Opération | Entrée | Sortie | Erreurs |
|---|---|---|---|
| `GET /api/v1/emploi/metiers` | `q` (2 caractères au moins), `page`, `size` | `{items, page, size, total}` ; un item : `codeRome`, `intitule`, `appellation` | 401 ; 400 |
| `GET /api/v1/emploi/territoires` | `q` | régions et départements de France, et `FR` | 401 |
| `POST /api/v1/emploi/barometres` | `{codeRome, territoire}` | 201 ou 200 si déjà suivi ; vignette avec `comptes` (absent sous 5) | 401 ; 400 métier ou territoire inconnu, territoire hors de France |
| `DELETE /api/v1/emploi/barometres/{codeRome}:{territoire}` | — | 204, y compris sans suivi | 401 |
| `POST /api/v1/subscriptions` | filtre `{"type":"BAROMETRE","value":"<code>:<territoire>"}` | inchangé | 400 (ABO-12) |

Les éléments d'« Actualités » (`GET /api/v1/me/actualites`) portent `indicateurs` (valeur, unité, période, valeur précédente) et `attribution: France Travail`. Contrat ajouté à `argos-ui/src/api/openapi.json`.

## Persistance et intégrité

- Migration Flyway : tables `rome_metier`, `rome_appellation` (version du référentiel), `emploi_publication` (unicité INV-8).
- Ces tables ne contiennent aucune donnée de compte ; seuls les abonnements sont sous RLS.
- Conservation : publications gardées deux ans pour permettre la comparaison annuelle ; règle déclarée par le module (DATA-0056, Accepté).

## Transactions, concurrence et idempotence

- Suivre : unicité par compte, métier et territoire ; second suivi renvoie 200.
- Collecte rejouée : aucune écriture sans nouvelle période (unicité).

## Sécurité et isolation

- Abonnements `PERSONAL` sous RLS, absents des vues d'administration d'espace (EMP-09-S1).
- Couples à collecter et nombre de personnes : fonctions `SECURITY DEFINER` qui ne renvoient que des couples ou des totaux, seuil de 5 appliqué en base (EMP-07).
- Journaux : aucun code ROME ni territoire associé à un compte ; la collecte journalise des totaux (EMP-09-S2).
- Identifiants de l'API France Travail : secret de configuration.
- Aucune donnée de demandeur d'emploi ; France Travail Connect écarté.

## Gestion des erreurs et reprise

- API indisponible ou jeton refusé : publications connues conservées, santé de la source en erreur, nouvel essai au passage suivant.
- Couple sans donnée publiée (secret statistique, petit effectif) : la vignette l'indique « aucune donnée publiée pour ce territoire » au lieu d'un zéro.

## Observabilité

- Nombre de couples collectés, de publications nouvelles, durée ; aucun lien avec un compte.
- Fraîcheur des indicateurs dans l'état des sources.

## Performance et stratégie de mesure

- Sept appels par couple suivi et par passage, sous la limite de 10 appels par seconde ; pour 300 couples, environ 3,5 minutes par semaine.
- « Actualités » : une requête de plus pour les publications des baromètres suivis ; « Ma veille », que ces éléments ne composent pas, garde la cible PRF-07.

## Compatibilité, migration et retour arrière

1. Migration additive ; aucune donnée existante modifiée.
2. Retour arrière : retirer le profil et la page ; les abonnements `BAROMETRE` restants ne retiennent plus rien.

## Décisions, alternatives et compromis

### D8 — Indicateurs officiels seulement

Argos ne collecte pas d'offres dans ce lot ; tout chiffre restitué vient de France Travail, avec sa période et son territoire. Calculer des tendances à partir d'un échantillon d'annonces donnerait une fausse précision. Détail : ARCH-0046.

### D9 — Exclusion des canaux de diffusion

Décision DM-5 : un courriel ou une notification système peut être vu par un tiers (messagerie professionnelle, écran partagé). Le profil `emploi` reste donc dans l'application, dans « Actualités » (thème « Emploi », PRF-21). L'exclusion est portée par le motif de l'élément, pour qu'un élément aussi retenu par un autre abonnement ne fuie pas par lui.

## Risques

- Fermeture ou restriction de l'API Marché du travail, comme l'API Offres → publications conservées, vignettes marquées « source indisponible ».
- Territoires trop fins sans données → message explicite, pas de zéro.

## Écarts code / tests / specs / documentation

- Aucun connecteur France Travail ni profil `emploi` n'existe.
- DC-7 relie `SignauxAbonnements` à `IndicateursMarche` et `alerting` à `SignauxAbonnements` ; dans le code, « Actualités » lit les baromètres par `ElementsEmploi` (DC-11), et `SignauxAbonnements` écarte le filtre `BAROMETRE`, qui ne retient aucun signal. DC-12 et DC-11 font foi pour ces deux chemins.
- Le client desktop 0.3.0 publié embarque une IHM qui ignore le champ `etat` de `BarometreVue` : un baromètre suspendu y paraît « Suivi », son bouton fait « Ne plus suivre », et sa reprise passe par « Abonnements ». Accepté sans code ; la prochaine version du desktop embarque l'IHM à jour (G-Q84). [DÉCISION] porteur du projet, 2026-12-10
- La vignette d'un suivi suspendu n'a qu'un bouton, « Reprendre le suivi » : arrêter ce suivi passe par sa reprise ou par « Abonnements » (G-Q85). [DÉCISION] porteur du projet, 2026-12-10

## Stratégie de vérification

| Exigence / scénario | Niveau de test | Moyen de preuve | État |
|---|---|---|---|
| EMP-01-S1 | intégration, composant | `ActualitesParThemeTest` étendu et test du filtre de la page « Actualités » | à écrire |
| EMP-02-S1 | intégration | `ReferentielMetiersTest` | à écrire |
| EMP-03-S1 à S4 | intégration | `BarometresResourceTest` | à écrire |
| EMP-04-S1 à S3 | intégration | `CollecteIndicateursTest` (API simulée, comptage des appels) | à écrire |
| EMP-05-S1, S2 | intégration | `IndicateursMarcheTest` ; `ActualitesParThemeTest` étendu | à écrire |
| EMP-06-S1 | intégration | `IndicateursMarcheTest` | à écrire |
| EMP-07-S1 | intégration | `BarometresResourceTest` (seuil en base) | à écrire |
| EMP-08-S1 | intégration | test des digests du module `alerting` | à écrire |
| EMP-09-S1, S2 | intégration | `SubscriptionTest` ; test de capture des journaux | à écrire |
| ABO-12-S1 à S4 | intégration | `SubscriptionTest` | à écrire |

## Documentation durable impactée

- Nouvelle fiche profil-emploi.md (à créer) ; registre des capacités de `/docs/specifications/README.md`.
- `/docs/specifications/abonnements-veille.md` (filtre `BAROMETRE`) ; `/docs/specifications/alertes-digests.md` (exclusion du profil).
- `/docs/architecture/arc42/05-vue-blocs.md` (module `emploi`) ; inventaire des diagrammes (DC-7, DC-8).
- Guide d'exploitation : demande d'accès francetravail.io, secrets.
- ARCH-0046 et index.

## Questions ouvertes

- Q-1 à Q-3 de la proposition.
