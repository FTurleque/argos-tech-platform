# Fiche capacité : `abonnements-veille`

| Élément | Valeur |
|---|---|
| Préfixe d'exigences | `ABO` |
| Spec de référence | [`/openspec/specs/abonnements-veille/spec.md`](/openspec/specs/abonnements-veille/spec.md) |
| Changements archivés | [`2026-11-20-formaliser-chaine-securite-poc`](/openspec/changes/archive/2026-11-20-formaliser-chaine-securite-poc/specs/abonnements-veille/spec.md) (ABO-01 à ABO-06) ; [`2026-11-20-automatiser-chaine-veille`](/openspec/changes/archive/2026-11-20-automatiser-chaine-veille/specs/abonnements-veille/spec.md) (ABO-07, ABO-08) |
| Changement archivé du 2026-12-07 | [`revoir-navigation-et-veille`](/openspec/changes/archive/2026-12-07-revoir-navigation-et-veille/proposal.md) (ABO-13) |
| Changement archivé du 2026-12-10 | [`suivre-des-entites-cinema`](/openspec/changes/archive/2026-12-10-suivre-des-entites-cinema/proposal.md) (ABO-11) |
| Changement archivé du 2026-12-11 | [`suivre-des-sujets`](/openspec/changes/archive/2026-12-11-suivre-des-sujets/proposal.md) (ABO-10) |
| Changement archivé du 2026-12-12 | [`afficher-un-profil-a-la-fois`](/openspec/changes/archive/2026-12-12-afficher-un-profil-a-la-fois/proposal.md) (ABO-14) |
| Changements en cours | [`barometres-emploi`](/openspec/changes/barometres-emploi/proposal.md) (ABO-12, [PROPOSITION]) |
| Changement archivé du 2026-12-27 | [`aligner-libelle-et-refus-des-abonnements`](/openspec/changes/archive/2026-12-27-aligner-libelle-et-refus-des-abonnements/proposal.md) (ABO-06 et ABO-13 modifiées, [EXIGENCE]) |
| Statut de la capacité | **livrée**, implémentée dans `argos-server` : paquet `io.argos.workspace.subscription`, autorisations dans `io.argos.api` |
| Composants (arc42 §5) | `workspace`, `API & Security`, `alerting` (canal et fréquence) |
| Autres changements archivés | [`2026-12-01-appliquer-arbitrages-sprints-2-3`](/openspec/changes/archive/2026-12-01-appliquer-arbitrages-sprints-2-3/proposal.md) (ABO-09, archivé) |

Les exigences ABO-01 à ABO-11 et ABO-13 à ABO-15 de cette fiche portent le statut [EXIGENCE] dans la spec de référence ; ABO-01 à ABO-06 viennent du changement `formaliser-chaine-securite-poc`, ABO-10 du changement archivé `2026-12-11-suivre-des-sujets`, ABO-11 du changement archivé `2026-12-10-suivre-des-entites-cinema`, ABO-14 et ABO-15 du changement archivé `2026-12-12-afficher-un-profil-a-la-fois`. ABO-12 n'a pas de ligne dans la spec de référence : son changement `barometres-emploi` est actif et ses lignes restent [PROPOSITION]. ABO-10 est [EXISTANT] dans le code (filtre `SUJET`, voir « Règles métier » et la fiche [`catalogue-sujets`](catalogue-sujets.md)), comme ABO-11 (filtre `ENTITE`, fiche [`entites-suivies`](entites-suivies.md)). La capacité est livrée, et chaque ligne porte son classement et sa preuve.

## Objectif

Donner à chaque utilisateur la veille utile à son équipe et lui permettre d'élargir sa veille à titre personnel, pour apprendre ou préparer un besoin futur, sans que cette personnalisation modifie ses droits. Source : baseline v2.4 §1 et §4 ; arc42 §8.2.

## Acteurs

| Acteur | Interaction | Statut |
|---|---|---|
| Utilisateur (développeur) | hérite du socle ; crée sa veille personnelle | [EXIGENCE] — ABO-03, ABO-04 ; baseline v2.4 §4 |
| Administrateur d'espace (rôle `ADMINISTRATEUR`) | seul à créer un abonnement `TEAM` (ABO-06) ; seul à le suspendre, le réactiver ou le supprimer (ABO-07, ABO-08) | [DÉCISION] — Q-5, 2026-11-16 ; gestion de l'état : [EXIGENCE] — ABO-07, ABO-08 (P-8 du changement `automatiser-chaine-veille`) |

## Périmètre et exclusions

- **Inclus** : portées `TEAM` / `PERSONAL`, attributs obligatoires, héritage du socle, veille personnelle libre, absence d'effet sur les droits.
- **Exclu** : diffusion des alertes et digests (canal et fréquence sont enregistrés, leur exécution relève du lot 2), gestion des rôles (SEC-0055).
- **API seule** : [DÉCISION — porteur du projet, 2026-11-29, Q-2 de [`typer-contrat-ihm-openapi`](/openspec/changes/archive/2026-12-02-typer-contrat-ihm-openapi/design.md)] `/api/v1/me/watch` est une API seule, sans client de l'IHM ; le préfixe figure dans la liste « API seule » du test de contrat [`argos-ui/tests/contrat-api.test.mjs`](/argos-ui/tests/contrat-api.test.mjs), qui échoue si l'IHM l'appelle.

## Préconditions et déclencheurs

- L'utilisateur est authentifié (SEC-0057) et appartient à une équipe.
- Déclencheurs : création d'un abonnement ; arrivée d'un utilisateur dans une équipe.

## Entrées, sorties et validations

| Entrée / sortie | Contenu | Validation ou contrainte | Statut |
|---|---|---|---|
| Entrée : demande d'abonnement | portée, propriétaire, filtres, canal, fréquence, obligatoire/facultatif | tous obligatoires (ABO-01, ABO-02) | [EXIGENCE] — ABO-01, ABO-02 |
| Sortie : abonnement | attributs, date de création, état | état `actif` ou `suspendu` [DÉCISION — porteur du projet, 2026-11-19 ; J7, Q-ABO-1] (ABO-07) ; dans le code `ACTIVE` / `SUSPENDED` [EXISTANT — `V18__automatisation_collecte_et_abonnements.sql`, contrainte `subscription_state_check`] | [EXIGENCE] — ABO-07 |
| Sortie : veille de l'utilisateur | éléments filtrés par ses abonnements et par ses droits | ABO-05 | [EXIGENCE] — ABO-05 |
| Page de la veille par abonnements (`GET /api/v1/me/watch?page=&size=`) | `{items, page, size, total}` : avis retenus triés par date de modification décroissante puis identifiant, avec les abonnements qui les ont retenus et les impacts visibles | 50 par défaut, de 1 à 200 ; valeur non entière : 400 `DONNEE_INVALIDE` (PERF-04) | [EXIGENCE] — PERF-04 ; `paginer-listes-restantes` |
| Signaux retenus par abonnement | les critères `TECHNOLOGY`, `PACKAGE` et `SOURCE` d'un abonnement retiennent ensemble au plus 100 signaux ; chaque filtre `PROJECT` en retient au plus 100, les plus récemment modifiés parmi ceux qui impactent activement le projet | un projet hors des espaces de l'appelant ne retient rien (PERF-05) | [EXIGENCE] — PERF-05 ; `paginer-listes-restantes` |
| Profil d'un abonnement `PERSONAL` (`POST /api/v1/subscriptions`, `PATCH /api/v1/subscriptions/{id}` `{"profil": "<profil>"}`, champ `profil` de l'abonnement restitué) | à la création, profil demandé ; sans lui, celui de l'objet suivi (sujet : son profil ; entité : `culture` ; baromètre : `emploi`), même inactif, sinon `developpeur` s'il est actif, sinon le premier profil actif | profil publié au catalogue, sinon 400 `DONNEE_INVALIDE` (ABO-14-S3) ; abonnement d'un tiers : 404 (ABO-14-S5) ; un abonnement `TEAM` n'a pas de profil et en refuse un par un 400 | [EXIGENCE] — `2026-12-12-afficher-un-profil-a-la-fois` (archivé) — `io.argos.api.ProfilsDesAbonnements`, `api/veille/VeilleParProfilTest`, contrainte `subscription_profil_ck` (V57) |
| Profil dans « Mes abonnements » | sur la ligne d'un abonnement `PERSONAL`, une liste « Profil » : les profils actifs et le sien ; un abonnement dont le profil est inactif est signalé « Masqué », avec le geste qui le rend visible | aucune liste pour un abonnement `TEAM` ou quand les profils actifs ne se lisent pas ; un refus garde le profil enregistré | [EXIGENCE] — `2026-12-12-afficher-un-profil-a-la-fois` (archivé) — `argos-ui/tests/vues/abonnements.spec.ts` |
| Filtre `SUJET` (`POST /api/v1/subscriptions`, `GET /api/v1/subscriptions`) | `{"type":"SUJET","value":"<identifiant>"}` ; chaque abonnement listé porte `sujetsRetires`, la liste des sujets de ses filtres que le catalogue ne publie plus (vide sinon) | un sujet absent du catalogue est refusé par un 400 nommant le filtre (ABO-10-S2) ; un sujet retiré après la création laisse l'abonnement, qui ne retient aucun élément (ABO-10-S4, SUJ-08) | [EXISTANT] — `argos-server/src/main/java/io/argos/workspace/subscription/SubscriptionService.java` (`verifierSujets`, `Subscription.sujetsRetires`), port `SujetsConnus` implémenté par `argos-server/src/main/java/io/argos/api/SujetsConnusDuCatalogue.java` ; `SubscriptionTest#abo10S2FiltreSujetAccepteSiLeSujetEstConnu`, `SubscriptionServiceTest#abo10S2SujetInconnuRefuse` ; exigence [EXIGENCE] (`suivre-des-sujets`, archivé) |
| Filtre `ENTITE` (`POST /api/v1/subscriptions`, `POST /api/v1/entites/{id}/suivi`) | `{"type":"ENTITE","value":"<source>:<identifiant>"}` avec ses options : types d'événements, territoire (code ISO 3166-1) et, pour une personne, fonctions | un abonnement d'équipe est refusé par un 400 nommant le filtre (ABO-11-S2) ; un identifiant mal formé aussi (ABO-11-S3) ; une option inconnue est refusée en la nommant ; les options et la copie locale de l'entité sont conservées | [EXISTANT] — `argos-server/src/main/java/io/argos/workspace/subscription/SubscriptionService.java` ; `SubscriptionTest#abo11FiltreEntiteAvecSesOptions`, `#abo11S2AbonnementDEquipeRefuse`, `#abo11S3IdentifiantMalFormeRefuse`, `#abo11OptionInconnueRefusee`, `SubscriptionServiceTest`, `IdentifiantEntiteTest#abo11S3IdentifiantMalForme` ; exigence [EXIGENCE] ([spec de référence](/openspec/specs/abonnements-veille/spec.md)) |
| Filtre `BAROMETRE` (`POST /api/v1/emploi/barometres`, `DELETE /api/v1/emploi/barometres/{barometre}`) | `{"type":"BAROMETRE","value":"<code ROME>:<territoire>"}`, unique filtre de l'abonnement | abonnement `PERSONAL` seulement ; métier du ROME connu ; territoire `FR`, `REG-<code>` ou `DEP-<code>` du catalogue de France ; un seul abonnement par compte et par baromètre | [PROPOSITION — `barometres-emploi`] ABO-12 ; `SubscriptionTest`, `SubscriptionServiceTest`, `BarometresResourceTest` |

## Règles métier

| Règle | Exigence(s) | Source | Statut |
|---|---|---|---|
| Portée unique `TEAM` ou `PERSONAL` | ABO-01 | baseline v2.4 §4 ; arc42 §8.2 | [EXIGENCE] |
| Attributs minimaux obligatoires | ABO-02 | arc42 §8.2 | [EXIGENCE] |
| Le socle d'équipe s'applique sans action | ABO-03 | baseline v2.4 §4 | [EXIGENCE] |
| Seul un administrateur de l'espace crée un `TEAM` (403 journalisé à un membre non administrateur, rien n'est créé : `chain/SubscriptionTest#abo06SeulLAdministrateurDeLEspaceCreeUnAbonnementTeam`) ; un `TEAM` obligatoire ne peut pas être quitté, un `TEAM` facultatif peut l'être | ABO-06 | décision du 2026-11-16 (Q-5) | [EXIGENCE] |
| Veille personnelle libre de lien avec l'équipe | ABO-04 | baseline v2.4 §4 ; arc42 §8.2 (exemple RH / Rust) | [EXIGENCE] |
| Un abonnement n'accorde aucun droit | ABO-05 | baseline v2.4 §4 ; arc42 §5.5 règle 6 | [EXIGENCE] |
| Un abonnement est actif ou suspendu ; suspendre conserve les critères et arrête les notifications ; réactiver les rétablit sans rejouer la période de suspension ; propriétaire d'un `PERSONAL`, administrateur de l'espace d'un `TEAM` | ABO-07 | décision J7 du porteur du projet, 2026-11-19 ; droits et absence de rejeu : ABO-07-S2, ABO-07-S3 | [EXIGENCE] — `automatiser-chaine-veille` ; implémentée et vérifiée le 2026-11-19 (`chain/SubscriptionTest`) |
| La suppression est distincte de la suspension : définitive, critères et retraits compris | ABO-08 | décision J7 du porteur du projet, 2026-11-19 | [EXIGENCE] — `automatiser-chaine-veille` ; implémentée et vérifiée le 2026-11-19 (`chain/SubscriptionTest`) |
| La création d'un abonnement `TEAM` répond 404 à un non-membre de l'espace, que l'espace existe ou non, et 403 à un membre non administrateur ; refus journalisé, rien n'est créé | ABO-09 | convention des refus (`comptes-acces`) ; [DÉCISION — porteur du projet, 2026-12-01] | [EXIGENCE] — [`appliquer-arbitrages-sprints-2-3`](/openspec/changes/archive/2026-12-01-appliquer-arbitrages-sprints-2-3/proposal.md) |
| La page « Mes abonnements » (`#/abonnements`) liste les abonnements avec leur état et les actions permises ; « Ma veille » n'en montre aucune liste ; la suppression se confirme dans la page ; la page « Mes abonnements » ne crée pas d'abonnement : le suivi d'un sujet se crée depuis « Gérer ma veille » (`#/abonner/veille`, ABO-10, fiche [`catalogue-sujets`](catalogue-sujets.md)) | ABO-13 | porteur, 2026-12-05 ; ABO-07 ; ABO-08 | [EXIGENCE] — [`revoir-navigation-et-veille`](/openspec/changes/archive/2026-12-07-revoir-navigation-et-veille/proposal.md) ; implémentée (`argos-ui/src/views/AbonnementsView.vue`) |
| Un abonnement au filtre `SUJET` est déplié à chaque restitution selon la fiche courante du sujet : technologies, paquets et sources comme les filtres `TECHNOLOGY`, `PACKAGE` et `SOURCE`, sous la règle de sélection de la fiche (SUJ-09), et produits du calendrier pour les versions et fins de support (PRF-15) ; l'abonnement ne stocke que l'identifiant du sujet, n'accorde aucun droit (ABO-05) et ne retient plus rien si le sujet est retiré | ABO-10 | demande du porteur du projet, 2026-11-29 ; ABO-04 ; SUJ-03, SUJ-08 ; ARCH-0060 (Accepté) | [EXISTANT] — `argos-server/src/main/java/io/argos/api/SignauxAbonnements.java` (`retenirSujet`, `signauxDuSujet`), `argos-server/src/main/java/io/argos/api/veille/EcheancesDesSujets.java` ; `VeilleAbonnementsPersonnelsTest#abo10S1LaFicheCouranteFaitFoi`, `#abo10S3CriteresEquivalentsAUnFiltreTechnologie`, `#abo10S4SujetRetireNeRetientRien`, `SubscriptionTest#abo10S2FiltreSujetAccepteSiLeSujetEstConnu` ; exigence [EXIGENCE] ([spec de référence](/openspec/specs/abonnements-veille/spec.md), `suivre-des-sujets` archivé) |
| Un abonnement au filtre `ENTITE` est déplié à chaque restitution en événements et articles rattachés à l'entité, selon ses options : « Sorties » retient les sorties en salle du territoire choisi, jamais la sortie numérique ; ces éléments paraissent dans « Actualités », jamais dans « Ma veille » (PRF-21) ; l'abonnement n'accorde aucun droit (ABO-05) | ABO-11 | catalogue étendu du 2026-11-29 ; ENT-03, ENT-05 ; ABO-04 ; ADR-0045 (Accepté) | [EXISTANT] — `argos-server/src/main/java/io/argos/api/SignauxAbonnements.java`, `argos-server/src/main/java/io/argos/api/DepliageEntites.java` ; `ElementsEntitesAbonnementsTest#abo11S1OptionsAppliquees`, `EvenementsEntitesTest`, `VeilleAbonnementsPersonnelsTest#abo11PrfUnFiltreEntiteNAjouteRienAMaVeille` ; exigence [EXIGENCE] ([spec de référence](/openspec/specs/abonnements-veille/spec.md)) |
| Un abonnement au filtre `BAROMETRE` ne retient aucun signal ni élément d'entité et ne donne aucun motif de veille : il désigne seulement les couples métier-territoire que la collecte lit et les éléments du thème « Emploi » de « Actualités » (fiche [`profil-emploi`](profil-emploi.md)) ; refusé dans un abonnement d'équipe (ABO-12-S2) | ABO-12, EMP-08 | changement `barometres-emploi` | [PROPOSITION — `barometres-emploi`] ; `BarometresHorsSignauxTest`, `SubscriptionTest` |
| Un abonnement `PERSONAL` est rattaché à exactement un profil et ne paraît qu'avec lui quand un profil est affiché ; rattaché à un profil inactif, il est conservé et masqué jusqu'à la réactivation ; un abonnement `TEAM` est commun à tous les profils dans « Actualités » et n'entre pas dans « Ma veille », hormis les versions et fins de support des sujets suivis par l'équipe, que le profil `developpeur` range dans ses rubriques (PRF-15-S4). Les abonnements antérieurs à V57 ont reçu le profil que leur donnerait une création sans profil | ABO-14, ABO-15 ; PRF-22 | porteur, 2026-12-11 et 2026-12-12 ; [ARCH-0060](../architecture/adr/ARCH-0060-profils-de-veille-et-catalogue-de-sujets.md) | [EXIGENCE] — `2026-12-12-afficher-un-profil-a-la-fois` (archivé) ; `api/veille/VeilleParProfilTest`, `chain/MigrationV57Test` |

## Droits d'accès et restrictions

La règle centrale de la capacité est une restriction : la veille est un **filtre de pertinence** appliqué à l'intérieur du périmètre autorisé, jamais une source d'autorisation (arc42 §5.4, §8.2). L'autorisation reste déterminée par RBAC + RLS (SEC-0055) et par les rôles d'espace `LECTEUR`, `CONTRIBUTEUR`, `ADMINISTRATEUR` ; l'administrateur plateforme est un attribut du compte, sans accès implicite aux espaces (arc42 §8.1, `io.argos.workspace.Role`) [EXISTANT].

## Effets de bord observables

- création, suspension, réactivation ou suppression d'un abonnement ;
- modification du contenu de la veille de l'utilisateur ;
- arrêt puis reprise des alertes et des mentions dans les résumés au titre d'un abonnement suspendu puis réactivé ;
- aucune modification des rôles ni des autorisations (ABO-05-S2).

## Qualités mesurables

Non applicable — aucune cible chiffrée n'est documentée pour cette capacité.

## Diagrammes

### DF-ABO-1 — Abonnements, équipes et autorisations

- **Question** : comment les abonnements se rattachent-ils aux équipes et aux utilisateurs, et pourquoi n'influencent-ils pas l'autorisation ?
- **Type** : UML classes (modèle conceptuel)
- **Portée** : existant vérifié (`io.argos.workspace.subscription.SubscriptionService` ; `chain/SubscriptionTest`, `architecture/SubscriptionIsolationTest`)
- **Exigences** : ABO-01, ABO-02, ABO-03, ABO-05

```mermaid
classDiagram
    class Subscription {
        scope : TEAM ou PERSONAL
        filtres
        canal
        frequence
        obligatoire : booléen
        dateCreation
        etat
        profil : PERSONAL seulement
    }
    class Espace
    class Utilisateur
    class Role {
        LECTEUR, CONTRIBUTEUR, ADMINISTRATEUR
    }

    Espace "1" o-- "0..*" Subscription : socle TEAM
    Utilisateur "1" o-- "0..*" Subscription : veille PERSONAL
    Espace "0..*" o-- "1..*" Utilisateur : membres
    Utilisateur "1" -- "0..*" Role : détient, par espace
    Role "0..*" --> "1" Espace : s'applique à
```

Aucune relation ne relie `Subscription` à `Role` : c'est la traduction structurelle d'ABO-05. Le propriétaire d'un abonnement est soit un espace (`TEAM`), soit un utilisateur (`PERSONAL`), jamais les deux. Une équipe est un espace (SEC-0055, « espace d'équipe »). Le terme `Subscription` vient d'arc42 §5.4 ; `Utilisateur` et `Role` sont des noms de travail. L'administrateur plateforme est un attribut du compte, non un rôle d'espace.

### DF-ABO-2 — Restitution de la veille d'un utilisateur

- **Question** : dans quel ordre les droits et les abonnements s'appliquent-ils quand un utilisateur consulte sa veille ?
- **Type** : UML séquence
- **Portée** : [EXISTANT] `argos-server/src/main/java/io/argos/api/WatchResource.java` (`GET /api/v1/me/watch`), `argos-server/src/main/java/io/argos/api/SignauxAbonnements.java`, `io.argos.workspace.subscription.SubscriptionService#activeFor` ; `chain/SubscriptionTest#abo05S1EtS2AucunDroitAccordeParUnAbonnement`
- **Exigences** : ABO-03, ABO-04, ABO-05, COR-08

```mermaid
%%{init: {"sequence": {"wrap": true, "width": 120, "actorMargin": 24}}}%%
sequenceDiagram
    actor U as Utilisateur
    participant API as WatchResource (API & Security)
    participant Work as SubscriptionService (workspace)
    participant Sig as SignauxAbonnements (API & Security)
    participant Imp as ImpactQueries (impact)
    participant DB as PostgreSQL (RLS)

    U->>API: GET /api/v1/me/watch
    API->>API: authentifier, relire les espaces et les rôles de l'appelant
    API->>Work: activeFor(compte, espaces)
    Work->>DB: lire les abonnements ACTIVE, TEAM de ses espaces et PERSONAL du compte
    DB-->>Work: abonnements applicables, hors facultatifs quittés
    API->>Sig: pour(abonnements, appelant)
    Sig->>DB: lire les signaux publics que les filtres retiennent
    API->>Imp: forSignals(signaux de la page, compte, espaces)
    Imp->>DB: lire les impacts des seuls espaces de l'appelant
    Note over DB: la RLS limite les données d'espace aux espaces autorisés, quel que soit le filtre
    API-->>U: page de la veille, signaux, motifs et impacts visibles
```

Le filtre d'abonnement réduit le résultat, la RLS borne le périmètre : un filtre visant un projet non autorisé ne produit aucune donnée interne de ce projet (ABO-05-S2). Le module `workspace` ne lit que les abonnements : les signaux sont lus par `SignauxAbonnements` (par `io.argos.signal.SignalQueries`) et les impacts par `io.argos.impact.ImpactQueries`, pour les seuls signaux de la page.

### DF-ABO-3 — État d'un abonnement

- **Question** : quels états un abonnement connaît-il, et qu'est-ce qui distingue la suspension de la suppression ?
- **Type** : UML états (stateDiagram-v2)
- **Portée** : implémenté dans `argos-server` (changement `automatiser-chaine-veille`, volet A, décision J7 du 2026-11-19) : `actif` vaut `ACTIVE`, `suspendu` vaut `SUSPENDED` ; `POST /api/v1/subscriptions/{id}/suspension`, `POST /api/v1/subscriptions/{id}/reactivation`, `DELETE /api/v1/subscriptions/{id}` [EXISTANT]
- **Exigences** : ABO-07, ABO-08

```mermaid
stateDiagram-v2
    state "actif" as Actif
    state "suspendu" as Suspendu

    [*] --> Actif: création (ABO-01, ABO-02)
    Actif --> Suspendu: suspension, critères conservés
    Suspendu --> Actif: réactivation
    Actif --> [*]: suppression définitive
    Suspendu --> [*]: suppression définitive
```

Un abonnement suspendu garde ses critères, son canal et sa fréquence, et ne produit plus de notification (J7) ; sa réactivation ne rejoue pas la période de suspension (ABO-07-S2) [EXIGENCE]. Il ne contribue plus non plus à « Ma veille » : `SubscriptionService#activeFor` ne lit que l'état `ACTIVE` [EXISTANT]. La suppression n'est pas un état : l'abonnement et ses retraits disparaissent (ABO-08). Suspendre, réactiver et supprimer relèvent du propriétaire d'un `PERSONAL` et d'un administrateur de l'espace d'un `TEAM` (ABO-07, ABO-08) [EXIGENCE] ; l'API répond 403 journalisé à un membre non administrateur et 404 à qui ne voit pas l'abonnement, et les politiques RLS `subscription_mise_a_jour` et `subscription_suppression` (V18) appliquent la même règle sous `argos_app` [EXISTANT]. Le retrait (`/leave`) d'un `PERSONAL` est une suspension (P-8 du changement) [EXISTANT — `SubscriptionService#leave`, `chain/SubscriptionTest`]. `GET /api/v1/subscriptions` restitue les abonnements actifs et suspendus, chacun avec son état ; seuls les actifs alimentent les alertes, les résumés et la veille (`activeFor`). La page « Mes abonnements » (`#/abonnements`) affiche l'état et propose suspendre, réactiver et supprimer (avec confirmation) sur les abonnements personnels ; les abonnements d'équipe y sont affichés sans action (`argos-ui/src/contenu/abonnements.ts`, `actionsAbonnement`) [EXISTANT]. « Ma veille » ne liste aucun abonnement (ABO-13).

### DF-ABO-4 — Création d'un abonnement et ses refus

- **Question** : dans quel ordre l'autorisation, le choix du profil et la validation s'appliquent-ils à une demande de création, et quel refus chacun produit-il ?
- **Type** : UML séquence
- **Portée** : [EXISTANT] `argos-server/src/main/java/io/argos/api/SubscriptionResource.java` (`create`), `argos-server/src/main/java/io/argos/api/security/Access.java`, `argos-server/src/main/java/io/argos/api/ProfilsDesAbonnements.java`, `argos-server/src/main/java/io/argos/workspace/subscription/SuivisUniques.java`, `ValidationAbonnement.java` et `StockageAbonnements.java` du même paquet ; `chain/SubscriptionTest` (`abo01S1AbonnementSansPorteeRefuse`, `abo02S1AbonnementComplet`, `abo06SeulLAdministrateurDeLEspaceCreeUnAbonnementTeam`, `abo09S1NonMembreRecoitIntrouvable`), `api/veille/VeilleParProfilTest`
- **Exigences** : ABO-01, ABO-02, ABO-06, ABO-09, ABO-10, ABO-11, ABO-14

```mermaid
%%{init: {"sequence": {"wrap": true, "width": 120, "actorMargin": 24}}}%%
sequenceDiagram
    actor U as Utilisateur
    participant Res as SubscriptionResource
    participant Acc as Access
    participant Pro as ProfilsDesAbonnements
    participant Svc as SubscriptionService
    participant Val as ValidationAbonnement
    participant DB as PostgreSQL (RLS)

    U->>Res: POST /api/v1/subscriptions
    Res->>Acc: authenticated(), puis administrator(espace) pour un TEAM
    alt TEAM demandé par un non-membre ou un non-administrateur
        Acc-->>Res: AccesRefuse
        Res-->>U: 404 ou 403, refus journalisé
    else appelant autorisé
        Res->>Pro: aLaCreation(profil, filtres, compte) pour un PERSONAL
        Res->>Svc: create(demande, compte)
        Svc->>Val: validate, puis contrôle des filtres
        alt attribut manquant ou filtre refusé
            Val-->>Res: SubscriptionRejectedException
            Res-->>U: 400 ABONNEMENT_INVALIDE, attribut nommé
        else demande valide
            Svc->>DB: INSERT subscription, state ACTIVE, sous le compte
            Res-->>U: 201 abonnement créé
        end
    end
```

L'autorisation précède toute validation : un non-membre qui demande un `TEAM` reçoit 404 sans apprendre si sa demande était valide (ABO-09). Le module `workspace` ne décide d'aucun droit, il reçoit le compte de l'appelant et écrit sous lui, la politique RLS de `subscription` refaisant le contrôle. `SubscriptionService#create` délègue à `SuivisUniques#creer`, qui enchaîne les contrôles du tableau.

| Étape | Refus | Réponse | Exigence |
|---|---|---|---|
| `Access#authenticated` | aucun jeton valide | 401 | ACC-01 |
| `Access#administrator`, seulement pour un `TEAM` qui nomme son espace | non-membre, que l'espace existe ou non | 404 `INTROUVABLE`, journalisé | ABO-09-S1 |
| `Access#administrator` | membre lecteur ou contributeur | 403 `INTERDIT`, journalisé | ABO-06-S1, ABO-09-S2 |
| `ProfilsDesAbonnements#aLaCreation` | profil nommé absent du catalogue | 400 `DONNEE_INVALIDE` | ABO-14-S3 |
| `ValidationAbonnement#validate` | portée, propriétaire, filtres, canal, fréquence ou caractère obligatoire manquant ; type de filtre ou gravité inconnus ; profil donné à un `TEAM` | 400 `ABONNEMENT_INVALIDE` | ABO-01-S1, ABO-02-S2 |
| `ValidationAbonnement#verifierSujets` | sujet absent du catalogue | 400 `ABONNEMENT_INVALIDE` | ABO-10-S2 |
| `ValidationAbonnement#verifierEntites` | filtre `ENTITE` dans un `TEAM`, identifiant mal formé, option inconnue | 400 `ABONNEMENT_INVALIDE` | ABO-11-S2, ABO-11-S3 |
| `ValidationAbonnement#verifierBarometres` | filtre `BAROMETRE` dans un `TEAM`, combiné à un autre filtre, métier ou territoire inconnu | 400 `ABONNEMENT_INVALIDE` | [PROPOSITION — `barometres-emploi`] ABO-12 |
| `SuivisUniques#creer` | sujet ou baromètre déjà suivi par un abonnement personnel du compte | 400 `ABONNEMENT_INVALIDE` | SUJ-03 (fiche [`catalogue-sujets`](catalogue-sujets.md)) |
| `StockageAbonnements#enregistrer` | espace propriétaire inconnu (clé étrangère) | 400 `ABONNEMENT_INVALIDE` | ABO-02 |

Un `TEAM` sans espace nommé n'atteint pas `Access#administrator` : la validation le refuse par un 400 qui nomme l'espace propriétaire manquant. Sans profil nommé, un `PERSONAL` reçoit celui de l'objet suivi, sinon `developpeur` s'il est actif, sinon le premier profil actif (ABO-14).

## Critères d'acceptation

- Scénarios `ABO-01-S1` à `ABO-06-S3` de la spec.
- Scénarios `ABO-07-S1` à `ABO-07-S4` (suspension et réactivation) et `ABO-08-S1` à `ABO-08-S3` (suppression) du changement [`automatiser-chaine-veille`](/openspec/changes/archive/2026-11-20-automatiser-chaine-veille/specs/abonnements-veille/spec.md), vérifiés par `argos-server/src/test/java/io/argos/chain/SubscriptionTest.java` et `argos-server/src/test/java/io/argos/chain/MigrationV18Test.java`.
- Scénarios `ABO-09-S1` et `ABO-09-S2` de [`appliquer-arbitrages-sprints-2-3`](/openspec/changes/archive/2026-12-01-appliquer-arbitrages-sprints-2-3/specs/abonnements-veille/spec.md).
- Scénarios `ABO-13-S1` à `ABO-13-S4` (vue « Mes abonnements ») du changement [`revoir-navigation-et-veille`](/openspec/changes/archive/2026-12-07-revoir-navigation-et-veille/proposal.md), vérifiés par `argos-ui/tests/vues/abonnements.spec.ts`.
- Scénarios `ABO-10-S1` à `ABO-10-S4` (filtre `SUJET`) de la [spec de référence](/openspec/specs/abonnements-veille/spec.md) (changement `suivre-des-sujets`, archivé), vérifiés par `argos-server/src/test/java/io/argos/api/veille/VeilleAbonnementsPersonnelsTest.java` et `argos-server/src/test/java/io/argos/chain/SubscriptionTest.java`.
- Scénarios `ABO-11-S1` à `ABO-11-S3` (filtre `ENTITE`) de la [spec de référence](/openspec/specs/abonnements-veille/spec.md) (changement archivé `2026-12-10-suivre-des-entites-cinema`), vérifiés par `argos-server/src/test/java/io/argos/api/ElementsEntitesAbonnementsTest.java`, `argos-server/src/test/java/io/argos/chain/SubscriptionTest.java` et `argos-server/src/test/java/io/argos/entites/IdentifiantEntiteTest.java` ([EXIGENCE]).
- Scénarios `ABO-12-S1` à `ABO-12-S4` (filtre `BAROMETRE`) du changement [`barometres-emploi`](/openspec/changes/barometres-emploi/specs/abonnements-veille/spec.md), vérifiés par `argos-server/src/test/java/io/argos/chain/SubscriptionTest.java`, `argos-server/src/test/java/io/argos/api/BarometresResourceTest.java` et `argos-server/src/test/java/io/argos/api/BarometresHorsSignauxTest.java`.
- Scénarios `ABO-14-S1` à `ABO-14-S6` (profil d'un abonnement) du changement [`afficher-un-profil-a-la-fois`](/openspec/changes/archive/2026-12-12-afficher-un-profil-a-la-fois/proposal.md), vérifiés par `argos-server/src/test/java/io/argos/api/veille/VeilleParProfilTest.java`, `argos-server/src/test/java/io/argos/chain/MigrationV57Test.java` et, pour le choix dans « Mes abonnements », `argos-ui/tests/vues/abonnements.spec.ts`.
- Test automatisé inter-espaces demandé par SEC-0055 (méthode de validation).

## Interprétations introduites par un changement

Interprétations validées par le porteur du projet le 2026-11-16 [DÉCISION].

- ABO-01-S1 et ABO-02-S2 : refus de création avec message nommant l'attribut manquant ;
- ABO-05-S1 : un signal de sécurité public reste restitué à un abonné personnel, l'impact projet hors périmètre ne l'est pas.

Interprétations de `suivre-des-sujets` à faire valider par le porteur ([PROPOSITION]) : un suivi crée l'abonnement avec le canal `in_app` et la fréquence `daily` (Q-8) ; la règle de sélection d'une fiche prend la source du signal pour rubrique (Q-5) ; voir les questions de la fiche [`catalogue-sujets`](catalogue-sujets.md#questions-ouvertes).

## Écarts constatés

- Le code de `argos-server` implémente les règles de cette fiche (`io.argos.workspace.subscription`, `io.argos.api.SubscriptionResource`, `io.argos.api.WatchResource` ; tests `argos-server/src/test/java/io/argos/chain/SubscriptionTest.java` et `architecture/SubscriptionIsolationTest.java`), avec des comptes et des espaces réels (capacité `comptes-acces`) : le propriétaire d'un abonnement `TEAM` est un espace de la table `espace`, celui d'un abonnement `PERSONAL` un compte de la table `compte`.
- Sous le rôle applicatif `argos_app`, la RLS de `subscription` n'expose un abonnement `PERSONAL` qu'à son propriétaire et un abonnement `TEAM` qu'aux membres de l'espace ; seul un administrateur de l'espace en crée, en suspend, en réactive ou en supprime un (politiques V18) ; seules les colonnes `state` et `profil` (V57) sont modifiables. Le module des abonnements ne lit aucune donnée d'autorisation : il transmet seulement le compte courant à la base.
- Les signaux retenus par les abonnements `PERSONAL` actifs de l'utilisateur s'ajoutent aussi à sa veille par profils (`GET /api/v1/me/veille`, décision Q-3 de la fiche [`profils-veille`](profils-veille.md)), avec les mêmes critères et la même limite de droits (`io.argos.api.SignauxAbonnements`, partagé avec `WatchResource` ; test `argos-server/src/test/java/io/argos/api/veille/VeilleAbonnementsPersonnelsTest.java`). Le socle `TEAM` n'y figure pas.
- [EXISTANT] Le filtre `SUJET` est interprété (ABO-10) ; `GET /api/v1/subscriptions` restitue `sujetsRetires` et la page « Mes abonnements » signale un abonnement à un sujet retiré par une phrase, en gardant ses actions (`argos-ui/tests/vues/abonnements.spec.ts`, `argos-ui/tests/abonnements.test.mjs`) ; `GET /api/v1/me/veille` restitue `motifs` et « Ma veille » affiche les sujets suivis (`argos-ui/tests/vues/veille.spec.ts`) ; `GET /api/v1/me/watch` restitue ses motifs sans client dans l'IHM (Q-12 de la fiche [`catalogue-sujets`](catalogue-sujets.md#questions-ouvertes), tranchée).
- Les critères `VENDOR`, `THEME` et `DOMAIN` sont acceptés mais ne sélectionnent encore aucun signal (aucune taxonomie des signaux de sécurité dans ce lot).
- Le critère `SEVERITY` porte la gravité minimale d'une règle d'alerte immédiate (`LOW`, `MODERATE`, `MEDIUM`, `HIGH` ou `CRITICAL` ; toute autre valeur est refusée) ; le canal et la fréquence d'un abonnement sont exécutés par le module `alerting` (fiche [`alertes-digests`](alertes-digests.md), changement `diffuser-alertes-et-digests`).

## Questions ouvertes

| ID | Question | Impact | Destinataire |
|---|---|---|---|
| Q-5 (changement) | Qui crée un abonnement `TEAM` ? Peut-on se désabonner d'un `TEAM` obligatoire ? | répondue le 2026-11-16 : seul un administrateur de l'espace crée un abonnement `TEAM` ; un `TEAM` obligatoire ne peut pas être quitté, un `TEAM` facultatif peut l'être [DÉCISION] | Product Owner |
| Q-ABO-1 | Quelles valeurs pour l'état d'un abonnement ? | levée le 2026-11-19 : actif ou suspendu ; suspendre conserve les critères et arrête les notifications ; la suppression reste distincte [DÉCISION — porteur du projet, 2026-11-19 ; J7] ; voir DF-ABO-3, ABO-07 et ABO-08 du changement [`automatiser-chaine-veille`](/openspec/changes/archive/2026-11-20-automatiser-chaine-veille/design.md) | Product Owner |
| Q-ABO-2 | Une équipe correspond-elle à un espace (workspace) ? | levée : oui ; abonnements et impacts appartiennent à un « espace d'équipe » (SEC-0055, Accepté) et le propriétaire d'un abonnement `TEAM` est un espace [EXISTANT] | architecte |
| Q-ABO-3 | Un abonnement `PERSONAL` est-il visible d'autres utilisateurs ? | répondue par le code : non, la politique RLS `subscription_lecture` (V6) le réserve à son propriétaire sous `argos_app` [EXISTANT] ; aucune décision du DPO ou du Product Owner n'est consignée | DPO / Product Owner |

## Traçabilité

Les scénarios ABO-01-S1 à ABO-06-S3 de la [spec de référence](/openspec/specs/abonnements-veille/spec.md) sont vérifiés par `argos-server/src/test/java/io/argos/chain/SubscriptionTest.java` ; l'invariant INV-D7 par `argos-server/src/test/java/io/argos/architecture/SubscriptionIsolationTest.java`. Dans le code, une équipe est un espace (SEC-0055, « espace d'équipe ») et l'état d'un abonnement vaut `ACTIVE` ou `SUSPENDED` depuis la migration V18 (décision J7 du 2026-11-19, Q-ABO-1 levée ; Q-ABO-2 levée). ABO-07 et ABO-08 : matrice du changement [`automatiser-chaine-veille`](/openspec/changes/archive/2026-11-20-automatiser-chaine-veille/tasks.md#matrice-de-traçabilité) ; vérifiés le 2026-11-19 par `argos-server/src/test/java/io/argos/chain/SubscriptionTest.java` (ABO-07-S1 à S4, ABO-08-S1 à S3, RLS sous `argos_app`), `architecture/SubscriptionIsolationTest.java`, `chain/MigrationV18Test.java` et `argos-ui/tests/abonnements.test.mjs`.

ABO-09 : `argos-server/src/test/java/io/argos/chain/SubscriptionTest.java` (non-membre et membre non administrateur) et `argos-server/src/test/resources/securite/matrice-isolation.tsv`.

ABO-14 : `api/veille/VeilleParProfilTest` (S1 à S3, S5, S6), `chain/MigrationV57Test` (S4), `argos-ui/tests/vues/abonnements.spec.ts` (S2). ABO-15 : `api/veille/VeilleParProfilTest#abonnementDUnProfilInactifMasqueJusquALaReactivation` (S1, S2), `argos-ui/tests/vues/abonnements.spec.ts` (S1, signalement) ; la lecture sans profil demandé n'a pas de test cité.

ABO-13 : `argos-ui/tests/vues/abonnements.spec.ts` (S1 à S4), `argos-ui/tests/navigation-entrees.test.mjs` (libellé du menu) et `argos-ui/tests/vues/veille.spec.ts` (S1, aucune liste dans « Ma veille ») ; E2E `e2e/tests/chaine-automatisee.spec.ts` (suspension et réactivation) et `accessibilite-ecrans.spec.ts`.
