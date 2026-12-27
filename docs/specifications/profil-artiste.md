# Fiche capacité : `profil-artiste`

| Élément | Valeur |
|---|---|
| Préfixe d'exigences | `ART` |
| Spec de référence | [`/openspec/specs/profil-artiste/spec.md`](/openspec/specs/profil-artiste/spec.md) |
| Changements archivés | [`2026-11-17-ajouter-profil-artiste`](/openspec/changes/archive/2026-11-17-ajouter-profil-artiste/proposal.md) ; [`2026-11-26-alimenter-inventaire-et-completer-ihm`](/openspec/changes/archive/2026-11-26-alimenter-inventaire-et-completer-ihm/proposal.md) (ART-07) ; [`2026-11-27-retenir-importer-et-paginer`](/openspec/changes/archive/2026-11-27-retenir-importer-et-paginer/proposal.md) (ART-08) |
| Changement archivé du 2026-12-07 | [`revoir-navigation-et-veille`](/openspec/changes/archive/2026-12-07-revoir-navigation-et-veille/proposal.md) (ART-07 modifiée) |
| Changement archivé du 2026-12-27 | [`corriger-resume-d-opportunite-du-profil-artiste`](/openspec/changes/archive/2026-12-27-corriger-resume-d-opportunite-du-profil-artiste/proposal.md) (ART-07 modifiée, [EXIGENCE]) |
| Statut de la capacité | livrée ; vue du profil artiste dans `argos-ui` (ART-07, [EXIGENCE]) |
| Composants (arc42 §5) | `catalog` (pack), `workspace` (suivis sous RLS), `signal` (registre des sources et opportunités), `impact-engine` (stratégie), `source-ingestion`, `alerting`, `API & Security`, IHM `argos-ui` |

## Objectif

[EXIGENCE — `ajouter-profil-artiste` ; but de la spec de référence] Montrer qu'Argos sert d'autres publics que les équipes techniques, en offrant aux artistes une veille des opportunités adaptées à leur discipline et à leur territoire.

## Acteurs

| Acteur | Interaction | Statut |
|---|---|---|
| Artiste | active le profil, choisit ses disciplines, ses territoires et ses jours de rappel ; consulte dans l'IHM ses suivis, les opportunités rapprochées, leur résumé et les rubriques de sa veille | [EXISTANT] — ART-02 ; [EXIGENCE] — ART-07 pour l'IHM |
| Administrateur plateforme | déclare les sources du pack, enregistre leurs conditions d'usage, lance une collecte | [EXISTANT] — ART-05 |
| data.culture.gouv.fr | publie des jeux de données sous Licence Ouverte Etalab, lus par l'API Opendatasoft « explore v2.1 » | [DÉCISION] — Q-1 |
| Organismes publics et sociétés de gestion | publient appels, aides et informations par des flux RSS/Atom publics | [DÉCISION] — Q-1 |

## Périmètre et exclusions

Inclus :

- le pack `artiste` du catalogue (cinq rubriques, listes de disciplines et de territoires, trois garde-fous) ;
- les suivis de l'utilisateur, la stratégie discipline + territoire + date limite, les rappels J-30, J-7 et J-1 paramétrables ;
- le registre des sources du pack et la collecte des seules sources vérifiées ;
- le gabarit de résumé sans avis d'éligibilité ;
- les sections du profil artiste de la page « Profils » d'`argos-ui`, web et desktop : choix des disciplines et des territoires suivis, opportunités rapprochées, résumé d'une opportunité à une adresse stable, sources vérifiées, rubriques de la veille (ART-07).

Exclus :

- les profils `comedien` et `politique` : changements dédiés ;
- la candidature en ligne aux appels ;
- l'administration des sources du pack dans l'IHM (déclaration, conditions d'usage, collecte) : API seule, écart voulu (voir « Écarts constatés ») ;
- le réglage des jours de rappel dans l'IHM : il passe par `PUT /api/v1/profils/artiste/suivis` ;
- toute source hors data.culture.gouv.fr et flux RSS/Atom publics tant que ses conditions d'usage ne sont pas vérifiées (Q-1) ;
- un périmètre géographique hors de France (Q-2).

## Préconditions et déclencheurs

- Profil `artiste` publié au catalogue (`argos.catalogue.profils.manifestes`) et actif dans les préférences de l'utilisateur ; sinon les suivis et la restitution répondent `409 PROFIL_INACTIF`.
- Au moins une discipline et un territoire suivis ; sinon la restitution répond `suivisRequis: true` avec une liste vide.
- Collecte quotidienne (`argos.profil-artiste.collecte.cron`, 05:00) ou à la demande de l'administrateur plateforme ; rappels quotidiens (`argos.profil-artiste.rappels.cron`, 07:00), fuseau `argos.alerting.fuseau`.

## Entrées, sorties et validations

| Entrée / sortie | Contenu | Validation ou contrainte | Statut |
|---|---|---|---|
| Suivis de l'utilisateur | disciplines, territoires, jours de rappel facultatifs | identifiants des listes du pack, au moins une valeur, 50 au plus ; valeur hors liste refusée `400` avec la liste disponible ; jours : 1 à 10 valeurs entre 0 et 365 | [EXISTANT] — ART-02, Q-4 |
| Déclaration d'une source | type `DATA_CULTURE` ou `FLUX`, adresse, libellé, rubrique, disciplines et territoires par défaut | adresse http(s) sans identifiants ; `DATA_CULTURE` limité aux hôtes de `argos.profil-artiste.data-culture.hotes` (data.culture.gouv.fr) ; rubrique et valeurs des listes du pack ; état initial `CONDITIONS_A_VERIFIER` | [EXISTANT] — ART-05 |
| Conditions d'usage | licence, texte des conditions, lien facultatif | licence et texte obligatoires ; vérificateur et date enregistrés | [EXISTANT] — ART-05 |
| Opportunité collectée | rubrique, titre, organisme, critères, lien officiel, disciplines, territoires, date limite | texte brut (balises retirées, longueurs bornées) ; lien http(s) seulement ; valeurs ramenées aux listes du pack, à défaut celles déclarées pour la source ; date absente ou illisible : « date à confirmer » | [EXISTANT] — ART-03 |
| Opportunité restituée | champs ci-dessus, explication de la décision, résumé | ordre : date limite la plus proche, « date à confirmer » en dernier | [EXISTANT] — ART-03, ART-06 |

API REST `/api/v1/profils/artiste/` : `listes` (GET), `suivis` (GET, PUT), `opportunites` (GET), `opportunites/{id}/resume` (GET) ; pour l'administrateur plateforme : `sources` (GET, POST), `sources/{id}/conditions-usage` (PUT), `collectes` (POST, limité à 10 par minute et par compte). Rubriques de la veille : `GET /api/v1/preferences/rubriques` (union des rubriques des profils actifs). IHM : sections « Profil artiste » de la page « Profils » (`argos-ui/src/views/profil/BlocArtiste.vue`), aux adresses `/#/profil` et `/#/profils/artiste/opportunites/{id}` (`/#/profils/artiste` y mène), affichées quand le profil artiste est actif ou qu'une adresse d'opportunité est ouverte ; l'opportunité de l'adresse est mise en avant avec son résumé (cible des liens des rappels, ALR-09) ; module `argos-ui/src/api/artiste.ts`.

### Appel par l'exploitant

[DÉCISION — porteur du projet, 2026-11-29] La déclaration d'une source, l'enregistrement de ses conditions d'usage et la collecte à la demande s'appellent par l'API, avec le jeton d'accès OIDC d'un compte administrateur plateforme (arc42 §8.1), en en-tête `Authorization: Bearer`. Les champs des corps et des réponses sont ceux du contrat servi sur `/q/openapi`.

| Appel (sous `/api/v1/profils/artiste`) | Corps (schéma) | Réponse | Refus |
|---|---|---|---|
| `POST /sources` | `DeclarationSourceArtiste` | `201`, la source `SourceProfil` à l'état `CONDITIONS_A_VERIFIER` | `400` saisie, adresse ou valeur invalide ; `401` ; `403` compte non administrateur plateforme ; `409` adresse déjà déclarée |
| `PUT /sources/{id}/conditions-usage` | `ConditionsUsageSource` | `200`, la source `SourceProfil` | `400` licence ou conditions absentes ou trop longues ; `401` ; `403` ; `404` source inconnue du profil |
| `POST /collectes` | aucun | `200`, un rapport par source ; une source non vérifiée n'est pas collectée | `401` ; `403` ; `429` avec `Retry-After: 60` au-delà de 10 collectes par minute et par compte |

[EXISTANT] — `ProfilArtisteResource` (`argos-server/src/main/java/io/argos/api/artiste/ProfilArtisteResource.java`).

## Règles métier

| Règle | Exigence(s) | Source | Statut |
|---|---|---|---|
| Pack `artiste` au catalogue, rubriques appels à projets et résidences, aides à la création, droits et rémunérations, statut social et fiscal, événements | ART-01 | ARCH-0060 (Accepté) | [EXISTANT] |
| Disciplines (arts visuels, musique, spectacle vivant, littérature, cinéma et audiovisuel, design et métiers d'art) et territoires (France entière, 13 régions métropolitaines, 5 régions d'outre-mer) choisis dans les listes du pack | ART-02 | Q-2, Q-3 | [EXISTANT] |
| Restitution si une discipline et un territoire de l'appel sont suivis (un appel `france` vaut pour tout territoire) et si la date limite n'est pas dépassée ; le jour même reste ouvert ; sans date connue, restitution « date à confirmer » | ART-03 | ARCH-0060 ; BE-0058 | [EXISTANT] |
| Rappel aux jours de rappel du compte (J-30, J-7, J-1 par défaut), avec la date limite, le lien officiel et la mention « aucun avis d'éligibilité » ; aucun rappel pour une date à confirmer | ART-04 | ALR-04 ; Q-4 | [EXISTANT] |
| Aucune requête vers une source dont les conditions d'usage ne sont pas enregistrées ; état « conditions d'usage à vérifier » | ART-05 | ADR-0024 point 8 ; GEN-0062 | [EXISTANT] |
| Résumé composé sans IA : critères tels qu'énoncés, date limite, lien vers le texte officiel, mention fixe ; aucun champ ni aucune formule sur l'éligibilité | ART-06 | ADR-0024 point 7 | [EXISTANT] |
| Page « Profils » de l'IHM, web et desktop : choix des disciplines et territoires suivis, opportunités rapprochées, résumé d'une opportunité (gabarit composé sans IA, ART-06) suivi de la mention qui renvoie au texte officiel pour l'éligibilité, sources vérifiées et rubriques de la veille, à une adresse stable par opportunité ; sans suivi, message « suivis requis » sans liste | ART-07 | AUD-ARC-15 ; ART-02, ART-03, ART-05 ; AUD-ARC-22 | [EXIGENCE] — ART-07 ; [`alimenter-inventaire-et-completer-ihm`](/openspec/changes/archive/2026-11-26-alimenter-inventaire-et-completer-ihm/proposal.md) ; vérifiée par `argos-ui/tests/vues/profil-artiste.spec.ts` ; place dans la page « Profils » : [`revoir-navigation-et-veille`](/openspec/changes/archive/2026-12-07-revoir-navigation-et-veille/proposal.md) |
| Une opportunité sans date limite (élément de flux) n'est restituée que tant que sa première collecte date de moins de `argos.profil-artiste.opportunites.age-max` (90 jours par défaut) ; la liste des opportunités est paginée (PERF-03) | ART-08 | AUD-PER-18 | [EXIGENCE — ART-08 ; `2026-11-27-retenir-importer-et-paginer`] |

## Droits d'accès et restrictions

- Aucun droit nouveau (PRF-05) : activer le profil ou choisir des suivis ne donne accès à aucune donnée d'espace.
- Suivis et jours de rappel visibles du seul compte : tables `suivi_profil` et `suivi_rappels` (migration `V15`) sous RLS, lues et écrites sous `argos_app` avec le compte courant (SEC-0055).
- Sources et opportunités : données publiques de la plateforme, sans espace ; registre des sources réservé à l'administrateur plateforme (`403` sinon, refus journalisé dans `refus_acces`).
- Activer le profil n'a aucun effet sur les autres utilisateurs (PRF-04) ; désactiver le profil arrête la restitution et les rappels.

## Effets de bord observables

- Lignes `opportunite` dédupliquées par source et empreinte de l'identifiant ; une nouvelle collecte met à jour l'existante.
- État de chaque source (`CONDITIONS_A_VERIFIER`, `ACTIVE`, `EN_ERREUR` avec le motif générique du dernier échec, date de dernière collecte).
- Messages `RAPPEL` dans la table `alerte`, canal `EMAIL` si le compte a une adresse, sinon `DESKTOP`, consultables par `/api/v1/alertes` ; clé d'idempotence (opportunité, date limite, jour de rappel).

## Sécurité

- Récupération par le collecteur de la veille web (`RecuperateurWeb`) : réseaux privés refusés, redirections vérifiées, durée et taille bornées (SSRF) ; aucune adresse lue dans un contenu n'est récupérée.
- [DÉCISION — porteur du projet, 2026-12-04] La lecture du contenu d'une source occupe la place d'analyse unique des contenus web, sa récupération n'en occupe aucune ([`veille-rss-web`](veille-rss-web.md), risque R-19, [DÉCISION — porteur du projet, 2026-12-05]) ; sans place après 20 s d'attente une fois le contenu reçu, la source n'est pas collectée, son état reste inchangé, son rapport porte `ANALYSES_OCCUPEES` et la collecte suivante la reprend. La récupération et la lecture tiennent une des deux places de contenu web ouvertes, communes à la veille web (WEB-12, WEB-13) : sans place libre, la source n'est pas récupérée, avec le même rapport et la même reprise [EXIGENCE — [`borner-contenus-web-en-attente`](/openspec/changes/archive/2026-12-18-borner-contenus-web-en-attente/proposal.md), [`reserver-place-collecte-planifiee`](/openspec/changes/archive/2026-12-18-reserver-place-collecte-planifiee/proposal.md) ; `chain/ProfilArtisteTest#web12SourceNonRecupereeSansContenuWebLibre`]. Un flux de plus de 10 000 éléments est refusé `FLUX_TROP_LONG`, un flux imbriqué sur plus de 512 niveaux `FLUX_TROP_PROFOND`.
- Contenu externe traité comme non fiable : JSON analysé sans doublon de clé, texte brut sans balises ni scripts, longueurs bornées, nombre d'éléments par collecte borné (`argos.profil-artiste.elements-max`) ; liens `javascript:` ou `data:` écartés (XSS).
- Requêtes SQL paramétrées ; aucun contenu externe envoyé à un modèle d'IA (le résumé est un gabarit).
- Vue de l'IHM : titres, critères et organismes, issus des sources, sont rendus comme texte ; seuls les liens `http(s)` sont rendus cliquables (`urlSure`).

## Qualités mesurables

[QUESTION] Aucune cible chiffrée dans les sources.

## Diagrammes

### DF-ART-1 — Un appel est-il proposé à l'artiste ?

- **Question** : à quelles conditions un appel est-il présenté comme une opportunité ?
- **Type** : organigramme
- **Portée** : implémenté (`StrategieDisciplineTerritoire`)
- **Exigences** : ART-03, ART-05

```mermaid
flowchart TD
    A["Appel collecté<br/>source vérifiée"] --> B{"Discipline suivie ?"}
    B -- "non" --> X["Non proposé"]
    B -- "oui" --> C{"Territoire suivi<br/>ou France entière ?"}
    C -- "non" --> X
    C -- "oui" --> D{"Date limite connue ?"}
    D -- "non" --> F["Proposé<br/>date à confirmer"]
    D -- "oui" --> E{"Date limite<br/>non dépassée ?"}
    E -- "non" --> X
    E -- "oui" --> G["Proposé avec sa date limite<br/>et ses rappels"]
```

Trois critères structurés suffisent à décider, sans IA ; le résumé ne juge jamais l'éligibilité.

### DF-ART-2 — Lecture des opportunités par l'artiste

- **Question** : par quelles étapes la page « Profils » obtient-elle les opportunités d'un compte, et quand la liste reste-t-elle vide ?
- **Type** : UML séquence
- **Portée** : [EXISTANT] — `argos-ui/src/views/profil/BlocArtiste.vue`, `argos-ui/src/api/artiste.ts`, `ProfilArtisteResource` (`opportunites`, `compteActif`), `SuivisProfil` (`lire`), `RapprochementOpportunites` (`restituer`), `Opportunites` (`candidates`), `StrategieDisciplineTerritoire` (`evaluer`) ; `chain/ProfilArtisteTest#art03RapprochementParDisciplineTerritoireEtDateLimite`, `lesSuivisExigentLeProfilActif`, `art08OpportuniteSansDateLimiteRestitueePendantLAgeMaximal`, `argos-ui/tests/vues/profil-artiste.spec.ts`
- **Exigences** : ART-02, ART-03, ART-06, ART-07, ART-08

```mermaid
%%{init: {"sequence": {"wrap": true, "width": 120, "actorMargin": 24}}}%%
sequenceDiagram
    actor Artiste
    participant Ihm as BlocArtiste.vue
    participant Api as ProfilArtisteResource
    participant Suivis as SuivisProfil
    participant Rappro as RapprochementOpportunites
    participant Opp as Opportunites
    participant Base as PostgreSQL

    Artiste->>Ihm: ouvre la page « Profils »
    Ihm->>Api: GET /api/v1/profils/artiste/opportunites
    Api->>Api: profil publié et actif pour le compte
    alt profil artiste inactif
        Api-->>Ihm: 409 PROFIL_INACTIF
    else profil actif
        Api->>Suivis: lire(compte, artiste)
        Suivis->>Base: suivi_profil du compte, sous RLS
        alt aucune discipline ou aucun territoire suivi
            Api-->>Ihm: 200, suivisRequis vrai, liste vide
            Ihm-->>Artiste: message « suivis requis »
        else suivis complets
            Api->>Rappro: restituer(disciplines, territoires, aujourd'hui)
            Rappro->>Opp: candidates(artiste, disciplines, aujourd'hui)
            Opp->>Base: opportunite des sources vérifiées, encore ouvertes
            Base-->>Opp: candidates, date limite la plus proche d'abord
            Rappro->>Rappro: StrategieDisciplineTerritoire.evaluer pour chacune
            Rappro-->>Api: restitutions avec décision et résumé
            Api-->>Ihm: 200, page d'opportunités
            Ihm-->>Artiste: liste, date limite ou « date à confirmer »
        end
    end
```

La base présélectionne par discipline et par échéance ; la stratégie décide ensuite du territoire et de la date (DF-ART-1). Le résumé joint à chaque opportunité est le gabarit sans avis d'éligibilité (ART-06), composé sans appel à un modèle.

| Étape | Règle | Preuve |
|---|---|---|
| Pagination | `page` et `size` sont lus avant le contrôle du profil : une valeur non entière donne 400 | `ProfilArtisteResource` (`opportunites`) |
| Profil | profil absent du catalogue : 404 ; profil inactif pour le compte : 409 `PROFIL_INACTIF` | `chain/ProfilArtisteTest#lesSuivisExigentLeProfilActif` |
| Suivis | lus sous `argos_app` avec le compte courant ; un autre compte ne les lit pas | `chain/ProfilArtisteTest#lesSuivisSontCloisonnesParCompteSousArgosApp` |
| Présélection | source aux conditions enregistrées, une discipline commune, date limite du jour ou à venir, ou sans date limite et première collecte depuis moins de `argos.profil-artiste.opportunites.age-max` | `Opportunites` (`candidates`) |
| Décision | `OUVERTE` ou `DATE_A_CONFIRMER` : restituée ; `DISCIPLINE_NON_SUIVIE`, `TERRITOIRE_NON_SUIVI`, `DATE_LIMITE_DEPASSEE` : écartée | `impact/StrategieDisciplineTerritoireTest` |

### DF-ART-3 — État d'une source du profil

- **Question** : quand une source du profil devient-elle collectable, et que devient son état après une collecte ?
- **Type** : UML états (stateDiagram-v2)
- **Portée** : [EXISTANT] — `source_profil.etat` et contrainte `source_profil_etat_ck` (migration `V15__profil_artiste.sql`), `SourcesProfil` (`declarer`, `enregistrerConditions`), `CollecteOpportunites` (`collecter`, `etat`) ; `chain/ProfilArtisteTest#art05S1SourceNonVerifieeNonCollectee`, `r19SourceSansPlaceNonCollecteeEtEtatInchange`, `web12SourceNonRecupereeSansContenuWebLibre`
- **Exigences** : ART-05

```mermaid
stateDiagram-v2
    state "CONDITIONS_A_VERIFIER" as AVerifier
    state "ACTIVE" as Active
    state "EN_ERREUR" as EnErreur

    [*] --> AVerifier: source déclarée
    AVerifier --> AVerifier: collecte, aucune requête
    AVerifier --> Active: conditions d'usage enregistrées
    Active --> Active: collecte réussie
    Active --> EnErreur: collecte en échec
    EnErreur --> Active: collecte réussie
    EnErreur --> EnErreur: collecte en échec
```

Seul l'administrateur plateforme déclare une source et enregistre ses conditions d'usage (`403` sinon). Aucune transition ne ramène à `CONDITIONS_A_VERIFIER` : la base refuse l'état `ACTIVE` ou `EN_ERREUR` sans date de vérification, et une collecte n'écrit l'état que d'une source vérifiée. Enregistrer de nouveau les conditions d'une source `EN_ERREUR` ne change pas son état.

| Issue d'une collecte | État | Motif enregistré |
|---|---|---|
| Conditions d'usage absentes | inchangé, aucune requête émise | aucun |
| Contenu lu et opportunités enregistrées | `ACTIVE` | effacé |
| Récupération refusée (adresse, redirection, délai, taille, flux illisible) | `EN_ERREUR` | motif générique du refus, sans hôte ni adresse |
| Réponse qui n'est pas celle de l'API data.culture.gouv.fr | `EN_ERREUR` | `REPONSE_INVALIDE` |
| Panne d'accès aux données ou erreur imprévue | `EN_ERREUR` | `ERREUR_INTERNE` |
| Aucune place de contenu web ou d'analyse (`ANALYSES_OCCUPEES`) | inchangé, reprise à la collecte suivante | aucun, le rapport porte le motif |
| Profil absent du catalogue | inchangé | aucun, le rapport le dit |

### DF-ART-4 — Sources, opportunités et suivis

- **Question** : quelles données le profil artiste relie-t-il, et lesquelles appartiennent à un compte ?
- **Type** : UML classes (modèle conceptuel, pas un schéma de base)
- **Portée** : [EXISTANT] — tables `source_profil`, `opportunite`, `suivi_profil` et `suivi_rappels` (migration `V15__profil_artiste.sql`) ; records `SourceProfil`, `Opportunite`, `SuivisProfil.Suivis`, `RapprochementOpportunites.Restitution`, `StrategieDisciplineTerritoire.Decision`, `ResumeOpportunite.Resume` ; `chain/ProfilArtisteTest#lesSuivisSontCloisonnesParCompteSousArgosApp`
- **Exigences** : ART-02, ART-03, ART-04, ART-05, ART-06

```mermaid
classDiagram
    class SourceProfil {
        type : DATA_CULTURE ou FLUX
        adresse
        rubrique
        licence
        conditionsVerifieesLe
        etat
    }
    class Opportunite {
        empreinte
        titre
        criteres
        lien
        disciplines
        territoires
        dateLimite
        recuLe
    }
    class Suivis {
        disciplines : 1 à 50
        territoires : 1 à 50
        rappelsJours : 1 à 10
    }
    class Compte
    class Restitution
    class Decision {
        issue
        explication
    }
    class Resume {
        criteres
        texteOfficiel
        mention
    }

    SourceProfil "1" *-- "0..*" Opportunite : collecte
    Compte "1" *-- "0..1" Suivis : sous RLS
    Restitution "0..*" --> "1" Opportunite
    Restitution "1" *-- "1" Decision
    Restitution "1" *-- "1" Resume
    Restitution ..> Suivis : calculée pour
```

Sources et opportunités sont des données publiques de la plateforme, sans espace ; seuls les suivis et les jours de rappel appartiennent à un compte, lus et écrits sous RLS. Une restitution n'est pas enregistrée : elle est recalculée à chaque lecture et à chaque passage des rappels (ART-04), à partir des suivis du compte.

| Élément | Invariant | Preuve |
|---|---|---|
| `SourceProfil` | une adresse par profil (`source_profil_adresse_uk`) ; licence, texte et date de vérification enregistrés ensemble | migration V15 |
| `Opportunite` | une ligne par source et par empreinte de l'identifiant : une nouvelle collecte met à jour l'existante ; supprimée avec sa source | `CollecteOpportunites` (`enregistrer`), `opportunite_source_empreinte_uk` |
| `Opportunite.dateLimite` | absente : « date à confirmer », aucun rappel | `RappelsOpportunites` (`rappeler`) |
| `Suivis` | valeurs des listes du pack, 1 à 50 par liste ; jours de rappel entre 0 et 365, valeurs par défaut `argos.profil-artiste.rappels-jours` sans choix du compte | `ProfilArtisteResource` (`valider`), `RappelsOpportunites` (`valider`) |
| `Resume.mention` | texte fixe, sans avis d'éligibilité | `ResumeOpportunite` (`MENTION`), `impact/StrategieDisciplineTerritoireTest#art06LeGabaritDeResumeNeSePrononcePasSurLEligibilite` |

## Critères d'acceptation

Scénarios ART-01-S1 à ART-06-S1 du changement ; ART-07-S1 et ART-07-S2 du changement [`alimenter-inventaire-et-completer-ihm`](/openspec/changes/archive/2026-11-26-alimenter-inventaire-et-completer-ihm/specs/profil-artiste/spec.md), ART-07-S3 du changement [`corriger-resume-d-opportunite-du-profil-artiste`](/openspec/changes/archive/2026-12-27-corriger-resume-d-opportunite-du-profil-artiste/specs/profil-artiste/spec.md) [EXIGENCE] ; aucun scénario qualité transverse supplémentaire.

## Interprétations introduites par un changement

- Un appel à date limite passée n'est pas présenté comme opportunité (ART-03-S2) [EXIGENCE] ; le jour de la date limite reste ouvert [EXISTANT — `StrategieDisciplineTerritoire`, `impact/StrategieDisciplineTerritoireTest#leJourDeLaDateLimiteResteOuvert`].
- [EXISTANT] Un appel sans date limite lisible est restitué « date à confirmer » (`StrategieDisciplineTerritoire`, `impact/StrategieDisciplineTerritoireTest#sansDateLimiteLAppelEstRestitueDateAConfirmer`) et ne produit aucun rappel (`RappelsOpportunites`, qui ignore une restitution sans date limite) ; ART-08-S1 [EXIGENCE] pose « date à confirmer » pour un élément de flux.
- [EXISTANT] Un appel dont le territoire est « France entière » correspond à tout territoire suivi (`StrategieDisciplineTerritoire`, territoire `france` ; `impact/StrategieDisciplineTerritoireTest#unAppelNationalVautPourTousLesTerritoires`).
- Les jours de rappel sont réglables par chaque utilisateur dans ses suivis : Q-4 « paramétrables » [DÉCISION] du 2026-11-16 ; [EXISTANT] — `RappelsOpportunites`, `alerting/RappelsOpportunitesTest#lesJoursDeRappelSontParametrables`.
- [EXIGENCE] Rubriques du pack reprises de l'exemple de la fiche `profils-veille` : ART-01 de la spec de référence en fixe la liste.
- [EXISTANT] Noms des champs d'un jeu de données data.culture.gouv.fr fixés par configuration (`argos.profil-artiste.data-culture.champ.*` de `application.properties`) : chaque jeu a les siens.

## Écarts constatés

- [DÉCISION — porteur du projet, 2026-11-29, Q-1 de [`consigner-api-administration-artiste`](/openspec/changes/archive/2026-12-02-consigner-api-administration-artiste/design.md)] La déclaration d'une source, l'enregistrement de ses conditions d'usage et la collecte à la demande n'ont aucun écran : ces trois opérations sont réservées à l'exploitant par l'API (« Appel par l'exploitant »). C'est un écart voulu. Elles figurent dans la liste « API seule » de [`argos-ui/tests/contrat-api.test.mjs`](/argos-ui/tests/contrat-api.test.mjs), qui échoue si l'IHM les appelle.
- Aucun jeu de données data.culture.gouv.fr n'est encore déclaré en exploitation : la correspondance des champs est à confirmer pour chaque jeu retenu par l'administrateur plateforme.
- La tâche 5.2 du changement archivé est vérifiée par un parcours de bout en bout au niveau de l'API (`chain/ParcoursArtisteTest`) ; les sections artiste de la page « Profils » le sont par des tests de composants (Vitest), sans parcours E2E.
- ART-07 (sources vérifiées) : la section « Sources vérifiées » n'apparaît qu'à l'administrateur plateforme dont le profil artiste est actif, ou qui ouvre une opportunité (PRF-19), car `GET /api/v1/profils/artiste/sources` lui est réservé (`403` sinon) ; les autres utilisateurs ne voient pas les sources vérifiées.
- [EXISTANT] Le résumé d'une opportunité est un gabarit composé sans IA (ART-06). La vue garde un champ facultatif `mentionIa` (`argos-ui/src/api/artiste.ts`, `argos-ui/src/views/profil/BlocArtiste.vue`) que le serveur n'envoie pas et qu'aucune exigence ne demande : aucune mention de l'IA n'apparaît.
- Un flux RSS/Atom ne porte pas de date limite structurée : ses éléments sont restitués « date à confirmer », sans rappel.
- Un rappel n'est calculé que pour le jour exact (aujourd'hui + N), comme les rappels du radar : un jour sans exécution n'est pas rattrapé.
- Un `PUT /suivis` sans `rappelsJours` conserve les jours déjà enregistrés ; aucun appel ne rétablit les jours par défaut, qu'il faut renvoyer explicitement (`[30, 7, 1]`).
- La restriction d'hôte des sources `DATA_CULTURE` porte sur l'adresse initiale : une redirection vers un autre hôte public reste acceptée, sous le garde SSRF de la veille web.
- ART-01-S1 est prouvé par `GET /api/v1/preferences/rubriques`, lu par la page « Profils » (section « Rubriques de ma veille », présente quand le profil artiste est actif ou qu'une opportunité est ouverte, et relue à chaque changement de profils) mais pas par `/api/v1/me/watch` ; les opportunités paraissent sous `/api/v1/profils/artiste/opportunites`, pas dans la veille principale.

## Questions ouvertes

| ID | Question | Impact | Destinataire |
|---|---|---|---|
| Q-1 | Quelles sources prioritaires (ministère de la Culture, centres nationaux, régions, sociétés de gestion) et leurs conditions d'usage ? | répondue le 2026-11-16 : data.culture.gouv.fr (Licence Ouverte Etalab) et flux RSS publics déclarés comme sources de la veille web ; toute autre source après vérification de ses conditions d'usage [DÉCISION] | porteur du projet |
| Q-2 | Quel périmètre géographique au démarrage (France, Europe) ? | répondue le 2026-11-16 : France [DÉCISION] | porteur du projet |
| Q-3 | Quelle liste de disciplines ? | répondue le 2026-11-16 : arts visuels, musique, spectacle vivant, littérature, cinéma et audiovisuel, design et métiers d'art [DÉCISION] | porteur du projet |
| Q-4 | À quelles échéances rappeler une date limite de candidature ? | répondue le 2026-11-16 : J-30, J-7 et J-1, paramétrables [DÉCISION] | Product Owner |

## Traçabilité

| Exigence | Scénarios | Conception / diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| ART-01 | ART-01-S1 | Composants | 2.1 | `catalog/profil/ManifesteArtisteTest`, `chain/ProfilArtisteTest#art01S1ActivationAjouteLesCinqRubriquesArtiste` |
| ART-02 | ART-02-S1, ART-02-S2 | Composants | 1.1, 2.2 | `chain/ProfilArtisteTest#art02S1ChoixEnregistres`, `art02S2DisciplineHorsListeRefusee`, `lesSuivisSontCloisonnesParCompteSousArgosApp` |
| ART-03 | ART-03-S1, ART-03-S2 | DC-1, DF-ART-1 | 2.3 | `impact/StrategieDisciplineTerritoireTest`, `chain/ProfilArtisteTest#art03RapprochementParDisciplineTerritoireEtDateLimite` |
| ART-04 | ART-04-S1 | DC-1 | 2.4 | `alerting/RappelsOpportunitesTest#art04S1RappelALEcheanceAvecDateLimiteEtLienOfficiel`, `lesJoursDeRappelSontParametrables` |
| ART-05 | ART-05-S1 | Composants | 1.1, 3.1 | `chain/ProfilArtisteTest#art05S1SourceNonVerifieeNonCollectee`, `lesAdressesDesSourcesSontControlees` |
| ART-06 | ART-06-S1 | Composants | 3.2 | `impact/StrategieDisciplineTerritoireTest#art06LeGabaritDeResumeNeSePrononcePasSurLEligibilite` |
| ART-07 | ART-07-S1 à ART-07-S3 | `alimenter-inventaire-et-completer-ihm` design.md D6 ; `revoir-navigation-et-veille`, D3 ; `corriger-resume-d-opportunite-du-profil-artiste`, D1 | 3.1 ; 2.3 ; 1.1 | `argos-ui/tests/vues/profil-artiste.spec.ts` (suivis, « suivis requis », opportunité de l'adresse mise en avant, résumé suivi de la mention sur l'éligibilité et sans mention de l'IA, sources réservées à l'administrateur plateforme) |
| ART-08 | S1, S2 | `2026-11-27-retenir-importer-et-paginer` design.md D5 | 4.1, 4.3 | `chain/ProfilArtisteTest` (`art08*`, `art03*`) |
| ART-05, constat AUD-ARC-15 (administration par l'API seule) | aucun | `consigner-api-administration-artiste` design.md D1, D2 | 2.1 à 2.3 | « Appel par l'exploitant » ; liste « API seule » de `argos-ui/tests/contrat-api.test.mjs` |
