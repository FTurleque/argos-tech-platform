# D-13 — Modèle physique

Modèle physique de la base PostgreSQL d'Argos, tel que le produisent les migrations Flyway V1 à V60 ([`argos-server/src/main/resources/db/migration/`](/argos-server/src/main/resources/db/migration/)). La définition complète (types exacts, contraintes `CHECK`, index, fonctions, politiques RLS) reste celle des migrations. Le modèle métier conceptuel est D-05 (arc42 [§5.7](../arc42/05-vue-blocs.md)).

**Comment lire ces diagrammes.** Chaque diagramme décrit un sous-domaine de quelques tables.

- `PK` clé primaire, `FK` clé étrangère, `UK` unicité.
- Un type suffixé `_arr` est un tableau PostgreSQL (`varchar(64)[]`, `integer[]`).
- Une ligne pointillée est une référence logique, sans clé étrangère.
- Une table réduite à sa clé primaire appartient à un autre diagramme, où elle est décrite.
- Une précision trop longue pour le schéma est dans le tableau qui le suit.

## Vue d'ensemble

Les domaines et leurs liens par clé étrangère. `espace` et `compte` portent le cloisonnement : presque tout ce qui n'est pas une donnée de référence y mène.

```mermaid
flowchart TB
    COMPTES["«database»<br/>D-13.1<br/>comptes, espaces,<br/>préférences"]
    AVIS["«database»<br/>D-13.2.1 à 2.3<br/>collecte et avis"]
    INV["«database»<br/>D-13.2.4<br/>projets et inventaire"]
    IMP["«database»<br/>D-13.2.5<br/>impacts"]
    ALERTES["«database»<br/>D-13.3.1<br/>alertes et résumés"]
    WEB["«database»<br/>D-13.4.1<br/>veille web"]
    RADAR["«database»<br/>D-13.4.2 et 4.3<br/>standards, dette de version"]
    ACTIVITE["«database»<br/>D-13.4.4<br/>activité des projets"]
    REG["«database»<br/>D-13.5.2 et 5.3<br/>domaines métier, fiches"]

    INV -->|espace| COMPTES
    WEB -->|espace ou compte| COMPTES
    REG -->|espace| COMPTES
    RADAR -->|espace| COMPTES
    IMP -->|espace| COMPTES
    IMP -->|avis cité| AVIS
    IMP -->|composant touché| INV
    ALERTES -->|avis signalé| AVIS
    ALERTES -->|destinataire| COMPTES
    WEB -->|projet rapproché| INV
    RADAR -->|composant daté| INV
    ACTIVITE -->|projet mesuré| INV
```

Une flèche va de la table qui porte la clé étrangère vers celle qu'elle désigne. Les abonnements (D-13.2.6) et le profil artiste (D-13.5.1) ne désignent que des comptes et des espaces. Les journaux et la passerelle IA (D-13.3.2), les statistiques des sujets (D-13.6), les entités suivies (D-13.7) et les baromètres (D-13.8) n'ont aucune clé étrangère vers un autre domaine.

| Vous cherchez… | Diagramme | Créées par |
|---|---|---|
| Comptes, espaces et invitations : `compte`, `espace`, `appartenance`, `invitation`, `refus_acces` | D-13.1.1 | V2 |
| Préférences du compte : `workspace_preference_utilisateur`, `workspace_vue`, `suivi_profil`, `suivi_rappels` | D-13.1.2 | V7, V11, V15 |
| Collecte des sources d'avis : `source`, `sync_cursor`, `sync_run`, `sync_attempt`, `ingestion_failure`, `ops_event` | D-13.2.1 | V3 |
| Avis et versions : `signal`, `signal_version`, `signal_alias`, `signal_package` | D-13.2.2 | V3 |
| Enrichissement et files d'attente : `enrichment`, `enrichissement_attente`, `correlation_attente` | D-13.2.3 | V3, V25, V30 |
| Projets, dépôts et inventaire : `project`, `project_repository`, `repository_inventory`, `inventory`, `component`, `component_occurrence`, `inventory_import_failure` | D-13.2.4 | V4, V19 |
| Impacts : `project_impact`, `project_impact_transition` | D-13.2.5 | V5, V20 |
| Abonnements : `subscription`, `subscription_opt_out` | D-13.2.6 | V6 |
| Alertes et résumés périodiques : `alerte`, `resume_element` | D-13.3.1 | V8 |
| Journaux d'appels et passerelle IA : `mcp_appel`, `ia_prompt`, `ia_appel`, `ia_quota_jour`, `ia_resume` | D-13.3.2 | V9, V13, V49 |
| Veille web : `source_web`, `actualite`, `actualite_source`, `actualite_impact` | D-13.4.1 | V10 |
| Référentiel des standards : `standard_technologie`, `standard_historique`, `standard_suggestion`, `radar_parametres` | D-13.4.2 | V12 |
| Calendrier des produits et dette de version : `cycle_vie_produit`, `cycle_vie`, `dette_version` | D-13.4.3 | V12 |
| Activité des projets : `activite_compteur`, `activite_jalon`, `activite_collecte` | D-13.4.4 | V14 |
| Sources et opportunités du profil artiste : `source_profil`, `opportunite` | D-13.5.1 | V15 |
| Domaines métier et dictionnaire : `domaine_metier`, `expert_domaine`, `regle_dictionnaire`, `reg_parametres` | D-13.5.2 | V16 |
| Textes officiels et fiches : `texte_officiel`, `fiche_reglementaire`, `fiche_domaine`, `fiche_historique`, `reg_source`, `reg_collecte_jour` | D-13.5.3 | V16 |
| Statistiques des sujets suivables : `sujet_statistique` | D-13.6 | V42 |
| Entités, événements et liens : `entite`, `entite_evenement`, `entite_evenement_historique`, `entite_lien` | D-13.7.1 | V43 |
| Disponibilités et bandes-annonces : `entite_disponibilite`, `entite_video` | D-13.7.2 | V43 |
| Articles des médias et cache : `entite_article`, `entite_signalement`, `media_article`, `cache_musicbrainz` | D-13.7.3 | V43, V44 |
| Baromètres du marché du travail : `rome_metier`, `rome_appellation`, `emploi_publication` | D-13.8 | V51 |

## D-13.1 — Comptes, espaces et préférences

### D-13.1.1 — Comptes, espaces et invitations

Qui a accès à quoi. Le rôle se lit dans `appartenance`, jamais dans une préférence.

```mermaid
erDiagram
    direction TB
    compte ||--o{ espace : "crée"
    espace ||--o{ appartenance : "regroupe"
    compte ||--o{ appartenance : "est membre"
    espace ||--o{ invitation : "émet"
    compte ||--o{ invitation : "invite ou reçoit"
    compte |o..o{ refus_acces : "journalisé"

    compte {
        uuid id PK
        text sujet_oidc UK
        text nom_affiche
        text email
        boolean admin_plateforme
        timestamptz cree_le
    }

    espace {
        uuid id PK
        text nom
        uuid cree_par FK
        timestamptz cree_le
    }

    appartenance {
        uuid espace_id PK, FK
        uuid compte_id PK, FK
        text role
        timestamptz depuis
    }

    invitation {
        uuid id PK
        uuid espace_id FK
        text email
        text role
        text etat
        uuid invite_par FK
        uuid destinataire_id FK
        timestamptz expire_le
    }

    refus_acces {
        bigserial id PK
        uuid compte_id "sans clé étrangère"
        text sujet_oidc
        text ressource
        text motif
        timestamptz horodatage
    }
```

| Colonne | Précision |
|---|---|
| `compte.email` | adresse vérifiée, posée à la connexion (V24) |
| `appartenance.role` | LECTEUR, CONTRIBUTEUR, ADMINISTRATEUR |
| `invitation.etat` | EN_ATTENTE, ACCEPTEE, REVOQUEE |

### D-13.1.2 — Préférences du compte

Ce que le compte choisit de voir. Aucune de ces tables ne donne un droit.

```mermaid
erDiagram
    direction LR
    compte ||--o| workspace_preference_utilisateur : "choisit"
    compte ||--o{ workspace_vue : "enregistre"
    compte ||--o{ suivi_profil : "suit"
    compte ||--o{ suivi_rappels : "paramètre"

    workspace_preference_utilisateur {
        uuid compte_id PK, FK
        varchar mise_en_page
        varchar_arr profils_actifs
        varchar presentation_veille
        varchar contenu_veille
        varchar theme
        varchar profil_affiche
    }

    workspace_vue {
        uuid id PK
        uuid compte_id FK "UK avec nom"
        varchar nom
        jsonb criteres
    }

    suivi_profil {
        uuid compte_id PK, FK
        varchar profil PK
        varchar type_objet PK
        varchar_arr valeurs
    }

    suivi_rappels {
        uuid compte_id PK, FK
        varchar profil PK
        integer_arr jours
    }

    compte {
        uuid id PK
    }
```

## D-13.2 — Chaîne de sécurité

### D-13.2.1 — Collecte des sources d'avis

Une synchronisation (`sync_run`) avance par tentatives et reprend depuis le curseur de sa source.

```mermaid
erDiagram
    direction TB
    source ||--o| sync_cursor : "reprend depuis"
    source ||--o{ sync_run : "exécute"
    sync_run ||--o{ sync_attempt : "tente"
    source ||--o{ ingestion_failure : "rejette"
    sync_run |o--o{ ingestion_failure : "pendant"
    source |o--o{ ops_event : "signale"

    source {
        varchar id PK
        varchar label
        varchar state "NOMINAL, FAILING, DEGRADED"
        integer consecutive_failures
        timestamptz last_success_at
    }

    sync_cursor {
        varchar source_id PK, FK
        varchar position
        timestamptz updated_at
    }

    sync_run {
        uuid id PK
        varchar source_id FK "un seul RUNNING par source"
        varchar state
        integer attempts
        timestamptz heartbeat_at
        timestamptz next_attempt_at
    }

    sync_attempt {
        uuid id PK
        uuid run_id FK
        integer attempt_no
        integer http_status
        varchar error_kind "TRANSIENT, PERMANENT"
        bigint retry_after_seconds
    }

    ingestion_failure {
        uuid id PK
        varchar source_id FK
        uuid run_id FK
        varchar external_id
        varchar reason
        text raw_content
    }

    ops_event {
        uuid id PK
        varchar kind
        varchar source_id FK
        timestamptz occurred_at
    }
```

| Colonne | Précision |
|---|---|
| `sync_run.state` | RUNNING, RETRYABLE, SUCCEEDED, FAILED |

### D-13.2.2 — Avis et versions

Un avis garde toutes ses versions, ses autres identifiants (`signal_alias`) et les paquets qu'il touche.

```mermaid
erDiagram
    direction TB
    source ||--o{ signal : "publie"
    signal ||--|{ signal_version : "historise"
    signal ||--o{ signal_alias : "alias"
    signal ||--o{ signal_package : "affecte"

    signal {
        uuid id PK
        varchar source FK "UK avec external_id"
        varchar external_id
        varchar title
        text summary_reduit
        char content_hash
        char normalized_hash "empreinte normalisée (V18)"
        jsonb affected
        uuid current_version_id FK
        tsvector recherche "V11"
    }

    signal_version {
        uuid id PK
        uuid signal_id FK
        integer version_no
        char content_hash
        char normalized_hash "V18"
        text raw_content
    }

    signal_alias {
        uuid signal_id PK, FK
        varchar alias PK
    }

    signal_package {
        uuid signal_id PK, FK
        varchar package_key PK
        varchar ecosystem
    }

    source {
        varchar id PK
    }
```

| Colonne | Précision |
|---|---|
| `signal.summary_reduit` | texte réduit du résumé (V37) |
| `signal_version.signal_id` | UK avec version_no, UK avec content_hash, UK partielle avec normalized_hash (V18) |

`signal.current_version_id` référence la version courante dans `signal_version` (contrainte `signal_current_version_fk`, différée).

### D-13.2.3 — Enrichissement et files d'attente

Les deux files (`*_attente`) portent le travail restant sur un avis : l'enrichir, le corréler. Une ligne disparaît quand le travail aboutit.

```mermaid
erDiagram
    direction LR
    signal ||--o{ enrichment : "enrichi par"
    signal ||--o| enrichissement_attente : "en attente d'enrichissement"
    signal ||--o| correlation_attente : "en attente de corrélation"

    enrichment {
        uuid signal_id PK, FK
        varchar source PK "NVD, KEV, EPSS, CERTFR"
        varchar reference PK
        jsonb data
    }

    enrichissement_attente {
        uuid signal_id PK, FK
        timestamptz demande_le
        integer tentatives
        timestamptz prochain_essai_le
        text derniere_erreur "1 000 caractères au plus"
        timestamptz abandonne_le "V30, nul si actif"
    }

    correlation_attente {
        uuid signal_id PK, FK "file de corrélation (V30)"
        timestamptz demande_le
        integer tentatives
        timestamptz prochain_essai_le
        text derniere_erreur "1 000 caractères au plus"
        timestamptz abandonne_le "V36, nul si actif"
    }

    signal {
        uuid id PK
    }
```

| Colonne | Précision |
|---|---|
| `enrichissement_attente.signal_id` | file d'enrichissement (V25) |

### D-13.2.4 — Projets, dépôts et inventaire

Un projet regroupe des dépôts. Son inventaire est l'union des composants de ces dépôts ; `component_occurrence` dit de quel dépôt vient chaque composant.

```mermaid
erDiagram
    direction TB
    espace ||--o{ project : "suit"
    project ||--o| inventory : "inventaire de référence"
    inventory ||--o{ component : "liste"
    project ||--o{ inventory_import_failure : "refus d'import"
    project ||--o{ project_repository : "regroupe (V19)"
    project_repository ||--o| repository_inventory : "dernier import"
    project_repository |o--o{ component_occurrence : "contient"
    component ||--|{ component_occurrence : "présent dans"
    project_repository |o--o{ inventory_import_failure : "échec du dépôt"

    project {
        uuid id PK
        uuid workspace_id FK
        varchar name
        varchar scm_provider "GITLAB, GITHUB"
        varchar scm_repository
        varchar scm_branch
        varchar sbom_job
        varchar sbom_path
        varchar manifest_paths
    }

    project_repository {
        uuid id PK
        uuid project_id FK
        varchar provider "GITLAB, GITHUB"
        varchar repository
        varchar branch
        boolean principal "au plus un par projet"
    }

    repository_inventory {
        uuid repository_id PK, FK
        uuid project_id FK
        varchar origin "SBOM, MANIFEST"
        timestamptz source_date
        timestamptz imported_at
        varchar empreinte
    }

    inventory {
        uuid project_id PK, FK
        varchar origin "SBOM, MANIFEST"
        timestamptz source_date
        varchar spec_version
        uuid import_id
        integer ignored_count "composants sans PURL (V17)"
        jsonb ignored_components "100 au plus (V17)"
        boolean recorrelation_pending "marqueur (V19)"
    }

    component {
        uuid id PK
        uuid project_id FK
        varchar package_key
        varchar purl
        varchar version
        boolean transitive
    }

    component_occurrence {
        uuid component_id FK "UK avec repository_id"
        uuid repository_id FK
        uuid project_id FK
        boolean transitive
    }

    inventory_import_failure {
        uuid id PK
        uuid project_id FK
        uuid repository_id FK "dépôt (V19)"
        varchar reason
        varchar source_ref
    }

    espace {
        uuid id PK
    }
```

| Colonne | Précision |
|---|---|
| `project_repository.project_id` | UK avec provider et repository |
| `repository_inventory.empreinte` | empreinte du dernier import (V26) |
| `component.project_id` | UK avec package_key et version |
| `component_occurrence.repository_id` | nul : import manuel sans dépôt |

### D-13.2.5 — Impacts

Un impact relie une version d'avis au composant d'un projet. Chaque changement d'état ajoute une transition.

```mermaid
erDiagram
    direction TB
    signal ||--o{ project_impact : "cause"
    signal_version ||--o{ project_impact : "version corrélée"
    project ||--o{ project_impact : "concerne"
    component |o--o{ project_impact : "via"
    espace ||--o{ project_impact : "cloisonne"
    project_impact ||--o{ project_impact_transition : "historise (V20)"

    project_impact {
        uuid id PK
        uuid signal_id FK
        uuid signal_version_id FK
        uuid project_id FK
        uuid workspace_id FK
        uuid component_id FK
        varchar level
        varchar state
        varchar package_key "instantané (V20)"
        varchar method
        jsonb provenance
    }

    project_impact_transition {
        uuid id PK
        uuid impact_id FK
        uuid workspace_id FK
        varchar from_state
        varchar to_state
        uuid actor_account_id FK "nul si système"
        boolean actor_system
        varchar reason
        timestamptz occurred_at
    }

    signal {
        uuid id PK
    }

    signal_version {
        uuid id PK
    }

    project {
        uuid id PK
    }

    component {
        uuid id PK
    }

    espace {
        uuid id PK
    }
```

| Colonne | Précision |
|---|---|
| `project_impact.signal_id` | UK avec project_id et component_id |
| `project_impact.component_id` | nul si retiré (V20, SET NULL) |
| `project_impact.level` | EXACT, PROBABLE, A_VERIFIER |
| `project_impact.state` | OUVERT, CONFIRME, ECARTE, RESOLU (V20) |

### D-13.2.6 — Abonnements

Un abonnement appartient à un espace (`TEAM`) ou à un compte (`PERSONAL`), jamais aux deux.

```mermaid
erDiagram
    direction TB
    espace |o--o{ subscription : "socle TEAM"
    compte |o--o{ subscription : "PERSONAL"
    subscription ||--o{ subscription_opt_out : "quittée par"
    compte ||--o{ subscription_opt_out : "quitte"

    subscription {
        uuid id PK
        varchar scope "TEAM, PERSONAL"
        uuid owner_workspace_id FK
        uuid owner_user_id FK
        jsonb filters
        boolean mandatory
        varchar profil "PERSONAL seulement (V57)"
        varchar state "ACTIVE, SUSPENDED (V18)"
    }

    subscription_opt_out {
        uuid subscription_id PK, FK
        uuid user_id PK, FK
    }

    espace {
        uuid id PK
    }

    compte {
        uuid id PK
    }
```

## D-13.3 — Alertes, journaux d'appels et passerelle IA

### D-13.3.1 — Alertes et résumés périodiques

```mermaid
erDiagram
    direction TB
    compte ||--o{ alerte : "destinataire"
    signal |o--o{ alerte : "alerte immédiate"
    compte ||--o{ resume_element : "attend"
    signal ||--o{ resume_element : "à résumer"
    alerte |o--o{ resume_element : "regroupe"

    alerte {
        uuid id PK
        varchar nature
        uuid compte_id FK
        varchar canal "EMAIL, DESKTOP"
        uuid signal_id FK
        timestamptz fin_periode
        varchar cle_radar "V12"
        varchar etat
        integer tentatives
        timestamptz prochain_essai
    }

    resume_element {
        uuid compte_id PK, FK
        uuid signal_id PK, FK
        varchar frequence PK "DAILY, WEEKLY"
        varchar canal PK
        uuid alerte_id FK
    }

    compte {
        uuid id PK
    }

    signal {
        uuid id PK
    }
```

| Colonne | Précision |
|---|---|
| `alerte.nature` | IMMEDIATE, DAILY, WEEKLY, RAPPEL, ANNONCE |
| `alerte.etat` | EN_ATTENTE, ENVOYEE, EN_ECHEC, ANNULEE (V20) |

### D-13.3.2 — Journaux d'appels et passerelle IA

Les journaux n'ont pas de clé étrangère : ils survivent à la suppression du compte ou de l'espace qu'ils citent.

```mermaid
erDiagram
    direction LR
    compte |o..o{ mcp_appel : "journalisé"
    ia_prompt |o..o{ ia_appel : "tache et version"

    mcp_appel {
        bigserial id PK
        uuid compte_id "sans clé étrangère"
        varchar outil
        jsonb parametres
        varchar issue
        timestamptz horodatage
    }

    ia_prompt {
        varchar tache PK
        integer version PK
        varchar empreinte
    }

    ia_appel {
        bigserial id PK
        varchar tache
        integer version_prompt
        varchar modele
        uuid espace_id "sans clé étrangère"
        varchar issue
        numeric cout_eur
        varchar empreinte_entrees
    }

    ia_quota_jour {
        date jour PK
        varchar portee PK
        integer appels
    }

    ia_resume {
        varchar nature PK
        uuid element_id PK "sans clé étrangère"
        integer version_prompt PK
        text resume
        varchar modele
        timestamptz cree_le
    }

    compte {
        uuid id PK
    }
```

## D-13.4 — Veille web, radar des standards et activité des projets

### D-13.4.1 — Veille web

Une actualité peut être citée par plusieurs sources (`actualite_source`) et rapprochée de plusieurs projets.

```mermaid
erDiagram
    direction TB
    espace |o--o{ source_web : "source d'espace"
    compte |o--o{ source_web : "source personnelle"
    source_web ||--o{ actualite_source : "reçoit"
    actualite ||--o{ actualite_source : "citée par"
    espace |o--o{ actualite : "périmètre"
    compte |o--o{ actualite : "périmètre"
    actualite ||--o{ actualite_impact : "rapprochée"
    project ||--o{ actualite_impact : "concerne"

    source_web {
        uuid id PK
        varchar portee
        uuid espace_id FK "UK avec adresse"
        uuid proprietaire_id FK
        varchar type "FLUX, PAGE"
        varchar adresse
        varchar etat "ACTIVE, EN_ERREUR"
        varchar theme
        varchar theme_provenance
        timestamptz prochaine_collecte_le
        uuid cree_par FK "nul pour CATALOGUE"
        varchar cle_catalogue UK "V55, CATALOGUE seulement"
        text_arr sujets
    }

    actualite {
        uuid id PK "UK avec espace_id"
        uuid espace_id FK "UK avec empreinte"
        uuid proprietaire_id FK
        varchar empreinte
        varchar type "ARTICLE, CHANGEMENT_PAGE"
        varchar titre
        tsvector recherche "V11"
    }

    actualite_source {
        uuid actualite_id PK, FK
        uuid source_id PK, FK
    }

    actualite_impact {
        uuid id PK
        uuid actualite_id FK
        uuid project_id FK
        uuid workspace_id FK
        varchar technologie
        varchar niveau "A_VERIFIER"
    }

    espace {
        uuid id PK
    }

    compte {
        uuid id PK
    }

    project {
        uuid id PK
    }
```

| Colonne | Précision |
|---|---|
| `source_web.portee` | ESPACE, PERSONNELLE, CATALOGUE |
| `source_web.theme` | 40 caractères au plus, nul sans thème |
| `source_web.theme_provenance` | V58, A_RANGER, AUTOMATIQUE, CHOISI |
| `source_web.sujets` | V55, sujets publiés qui désignent la source |
| `actualite.empreinte` | UK sans espace ni propriétaire, V55 |
| `actualite_impact.actualite_id` | FK composée avec workspace_id |

### D-13.4.2 — Référentiel des standards

```mermaid
erDiagram
    direction TB
    espace ||--o{ standard_technologie : "référentiel"
    standard_technologie ||--o{ standard_historique : "historise"
    espace ||--o{ standard_suggestion : "reçoit"
    espace ||--o| radar_parametres : "paramètre"
    standard_technologie }o..o| cycle_vie_produit : "produit_cycle_vie"

    standard_technologie {
        uuid id PK
        uuid espace_id FK "UK avec cle"
        varchar cle
        varchar statut "ADOPT, TRIAL, ASSESS, HOLD"
        varchar version_recommandee
        varchar produit_cycle_vie
        uuid modifie_par FK
    }

    standard_historique {
        uuid id PK
        uuid standard_id FK
        uuid espace_id FK
        varchar statut
        varchar origine "SAISIE, SUGGESTION"
        uuid modifie_par FK
    }

    standard_suggestion {
        uuid id PK
        uuid espace_id FK
        varchar cle
        varchar statut
        varchar etat
        uuid decide_par FK
    }

    radar_parametres {
        uuid espace_id PK, FK
        integer_arr rappels_jours
        uuid modifie_par FK
    }

    espace {
        uuid id PK
    }

    cycle_vie_produit {
        varchar produit PK
    }
```

| Colonne | Précision |
|---|---|
| `standard_suggestion.etat` | EN_ATTENTE, ACCEPTEE, REJETEE |

### D-13.4.3 — Calendrier des produits et dette de version

```mermaid
erDiagram
    direction TB
    cycle_vie_produit ||--o{ cycle_vie : "cycles"
    project ||--o{ dette_version : "dette"
    component ||--o| dette_version : "version en fin de support"

    cycle_vie_produit {
        varchar produit PK
        varchar etat "A_JOUR, EN_ERREUR"
    }

    cycle_vie {
        varchar produit PK, FK
        varchar cycle PK
        date fin_support_le
        boolean en_fin_support
    }

    dette_version {
        uuid id PK
        uuid project_id FK "UK avec component_id"
        uuid workspace_id FK
        uuid component_id FK
        varchar cle
        varchar version
        date fin_support_le
    }

    project {
        uuid id PK
    }

    component {
        uuid id PK
    }
```

### D-13.4.4 — Activité des projets

```mermaid
erDiagram
    direction TB
    project ||--o{ activite_compteur : "compte"
    project ||--o{ activite_jalon : "jalons"
    project ||--o| activite_collecte : "état de collecte"

    activite_compteur {
        uuid project_id PK, FK
        date jour PK
        varchar type PK
        integer valeur
    }

    activite_jalon {
        uuid project_id PK, FK
        varchar reference PK
        varchar etat "OUVERT, FERME"
        date echeance
    }

    activite_collecte {
        uuid project_id PK, FK
        varchar etat
        timestamptz prochaine_collecte
    }

    project {
        uuid id PK
    }
```

| Colonne | Précision |
|---|---|
| `activite_collecte.etat` | A_JOUR, REPORTEE_QUOTA, ECHEC |

## D-13.5 — Profil artiste et veille réglementaire

### D-13.5.1 — Sources et opportunités du profil artiste

```mermaid
erDiagram
    direction TB
    source_profil ||--o{ opportunite : "publie"
    compte |o--o{ source_profil : "vérifie les conditions"

    source_profil {
        uuid id PK
        varchar profil "UK avec adresse"
        varchar type "DATA_CULTURE, FLUX"
        varchar adresse
        varchar etat
        uuid conditions_verifiees_par FK
        uuid cree_par FK
    }

    opportunite {
        uuid id PK
        uuid source_id FK "UK avec empreinte"
        varchar empreinte
        varchar titre
        date date_limite
    }

    compte {
        uuid id PK
    }
```

| Colonne | Précision |
|---|---|
| `source_profil.etat` | CONDITIONS_A_VERIFIER, ACTIVE, EN_ERREUR |

### D-13.5.2 — Domaines métier et dictionnaire

Chaque espace définit ses domaines, leurs experts et les règles qui y rattachent un texte.

```mermaid
erDiagram
    direction TB
    espace ||--o{ domaine_metier : "définit"
    domaine_metier ||--o{ expert_domaine : "expertisé par"
    compte ||--o{ expert_domaine : "expert"
    domaine_metier ||--o{ regle_dictionnaire : "règles"
    espace ||--o| reg_parametres : "paramètre"

    domaine_metier {
        uuid espace_id PK, FK
        varchar code PK
        varchar libelle
        uuid modifie_par FK
    }

    expert_domaine {
        uuid espace_id PK, FK
        varchar domaine PK, FK
        uuid compte_id PK, FK
    }

    regle_dictionnaire {
        uuid espace_id PK, FK
        varchar domaine PK, FK
        varchar type PK
        varchar valeur PK
    }

    reg_parametres {
        uuid espace_id PK, FK
        integer_arr rappels_jours
    }

    espace {
        uuid id PK
    }

    compte {
        uuid id PK
    }
```

| Colonne | Précision |
|---|---|
| `regle_dictionnaire.type` | NATURE, MINISTERE, NOR, CODE, MOT_CLE |

### D-13.5.3 — Textes officiels et fiches

Un texte est commun à tous les espaces ; la fiche qui l'analyse appartient à un espace.

```mermaid
erDiagram
    direction TB
    texte_officiel ||--o{ fiche_reglementaire : "analysé dans"
    espace ||--o{ fiche_reglementaire : "cloisonne"
    fiche_reglementaire ||--o{ fiche_domaine : "rattachée à"
    domaine_metier ||--o{ fiche_domaine : "qualifie"
    fiche_reglementaire ||--o{ fiche_historique : "historise"

    texte_officiel {
        uuid id PK
        varchar identifiant UK
        varchar source "JORF"
        varchar nor
        varchar titre
        date date_publication
        date date_effet
    }

    fiche_reglementaire {
        uuid id PK "UK avec espace_id"
        uuid texte_id FK "UK avec espace_id"
        uuid espace_id FK
        varchar etat_validation
        varchar etat_suivi
        varchar resume_origine "IA, EXPERT, AUCUN"
        date date_effet
        uuid decide_par FK
    }

    fiche_domaine {
        uuid fiche_id PK, FK
        varchar domaine PK, FK
        uuid espace_id FK
        varchar origine "REGLE, IA, EXPERT"
        integer confiance
    }

    fiche_historique {
        uuid id PK
        uuid fiche_id FK
        uuid espace_id FK
        varchar action
        jsonb detail
        uuid auteur FK
    }

    reg_source {
        varchar id PK
        varchar etat "NOMINAL, DEGRADE"
        integer echecs_consecutifs
    }

    reg_collecte_jour {
        date jour PK
        varchar etat
        integer tentatives
    }

    espace {
        uuid id PK
    }

    domaine_metier {
        uuid espace_id PK, FK
    }
```

| Colonne | Précision |
|---|---|
| `fiche_reglementaire.etat_validation` | EN_ATTENTE_VALIDATION, VALIDEE, REJETEE |
| `reg_collecte_jour.etat` | COLLECTE, EN_ECHEC, ABANDONNE |

## D-13.6 — Statistiques des sujets suivables

```mermaid
erDiagram
    direction TB
    subscription }o..o| sujet_statistique : "comptés par la fonction de recalcul"

    sujet_statistique {
        text sujet PK
        integer elements_30j
        integer comptes "0 ou au moins 5"
        timestamptz calcule_le
    }

    subscription {
        uuid id PK
    }
```

`sujet_statistique` compte une ligne par sujet publié du catalogue :

- elle porte les éléments des 30 derniers jours et le nombre de comptes qui suivent le sujet par un abonnement personnel actif à filtre unique `SUJET`, remplacés à chaque recalcul ;
- elle est une donnée de référence globale, sans RLS, lue par `argos_app` seul ;
- la fonction `SECURITY DEFINER` `argos_recalculer_statistiques_sujets`, exécutable par `argos_technique` seul, la remplit et écrit `comptes = 0` sous le seuil de 5 (SUJ-06) ;
- le lien avec `subscription` est une référence logique, sans clé étrangère : le filtre `SUJET` vit dans le champ `filters` ;
- l'index unique partiel `subscription_suivi_sujet_uk` (compte et sujet, abonnements personnels à filtre unique `SUJET`, tous états) garantit en base un seul suivi par compte et par sujet (INV-2).

## D-13.7 — Entités suivies

### D-13.7.1 — Entités, événements et liens

```mermaid
erDiagram
    direction TB
    entite ||--o{ entite_evenement : "date"
    entite_evenement ||--o{ entite_evenement_historique : "historise"
    entite ||--o{ entite_lien : "regroupe (parent)"
    entite ||--o{ entite_lien : "est regroupée (enfant)"

    entite {
        text identifiant PK "source:identifiant"
        text source
        text type
        text nom
        text_arr alias
        text nom_normalise
        text_arr alias_normalises
        jsonb identifiants_externes
        timestamptz mis_a_jour_le
        timestamptz suivie_le
        timestamptz parutions_collectees_le
    }

    entite_evenement {
        uuid id PK
        text entite FK
        text pays
        text type_sortie
        date date_sortie
        text statut
        timestamptz observe_le
        text type_evenement
        text reference
        text titre
        text format
        text label
        text role
        text precision_date "JOUR, MOIS, ANNEE"
        boolean restitue
    }

    entite_evenement_historique {
        uuid id PK
        uuid evenement_id FK
        date date_avant
        date date_apres
        timestamptz observe_le
    }

    entite_lien {
        text parent PK, FK
        text enfant PK, FK
        text fonction PK
        timestamptz observe_le
    }
```

| Colonne | Précision |
|---|---|
| `entite.nom_normalise` | V60, nom passé par TexteComparable.normaliser, nul tant que la copie n'est pas reprise |
| `entite.alias_normalises` | V60, nul avec nom_normalise, un alias normalisé par alias |
| `entite.suivie_le` | dernier passage d'un abonnement, conservation 90 jours |
| `entite.parutions_collectees_le` | dernière collecte des parutions musicales |
| `entite_evenement.pays` | 2 lettres majuscules, XW pour le monde |
| `entite_evenement.type_sortie` | UK avec entite, type_evenement, reference, role et pays |
| `entite_evenement.statut` | ANNONCE, REPORTE, PASSE, RETIRE |
| `entite_evenement.type_evenement` | SORTIE, PARUTION, EDITION, PARTICIPATION |
| `entite_evenement.reference` | MBID du groupe ou de l'édition, vide pour une sortie |
| `entite_evenement.format` | VINYLE, CD, CASSETTE, NUMERIQUE, AUTRE |
| `entite_evenement.role` | INVITE, PRODUCTION, COMPOSITION, ARRANGEMENT, ou vide |
| `entite_evenement.restitue` | faux pour la première collecte |
| `entite_lien.fonction` | INTERPRETATION, REALISATION, SCENARIO, COMPOSITION, DOUBLAGE, ou vide |

- **`entite`** porte la copie locale minimale d'une entité suivie, identifiée par `<source>:<identifiant>` (INV-1), avec son nom et ses alias normalisés pour la recherche. La source et le type sont des codes que Java valide, sans liste fermée en base. L'index `entite_nom_normalise` suit l'ordre des noms en collation « C » ; l'index partiel `entite_nom_a_normaliser` désigne les copies à reprendre par la tâche `entites-reprise-noms`.
- **`entite.suivie_le`** date le dernier passage d'un abonnement, actif ou suspendu (fonction `argos_marquer_entites_suivies`) ; la règle `entites-non-suivies` supprime la copie d'une entité sans abonnement depuis 90 jours.
- **`entite_evenement`** est unique par entité, type d'événement, référence, rôle, pays et type de sortie (INV-2, INV-5, INV-6) : un report modifie la ligne et ajoute une ligne d'historique. La table porte les sorties du cinéma (`SORTIE`, référence vide) et les parutions de la musique (`PARUTION`, `EDITION`, `PARTICIPATION`). `restitue` est faux pour ce que la première collecte d'une entité enregistre ; `precision_date` dit si la date de MusicBrainz était complète.
- **`entite_lien`** relie une collection, une société ou une personne à ses œuvres observées chez TMDB, une ligne par fonction (ENT-07) ; l'index `entite_lien_enfant` sert le sens inverse.

### D-13.7.2 — Disponibilités et bandes-annonces

```mermaid
erDiagram
    direction TB
    entite ||--o{ entite_disponibilite : "disponible"
    entite ||--o{ entite_video : "bande-annonce"

    entite_disponibilite {
        uuid id PK
        text entite FK
        text pays "2 lettres majuscules"
        integer fournisseur
        text offre "FLATRATE, ADS, RENT, BUY"
        text plateforme
        text lien "page de TMDB, http(s)"
        timestamptz repere_le "première observation"
        timestamptz vu_le "dernière observation"
    }

    entite_video {
        uuid id PK
        text entite FK "UK avec site et cle"
        text site "YouTube ou Vimeo"
        text cle "identifiant simple"
        text nom
        text lien "construit par Argos"
        timestamptz publie_le
        timestamptz observe_le
    }

    entite {
        text identifiant PK
    }
```

| Colonne | Précision |
|---|---|
| `entite_disponibilite.entite` | UK avec pays, fournisseur et offre |

- **`entite_disponibilite`** garde chaque offre de visionnage par pays, fournisseur et offre, avec sa première observation `repere_le` (ENT-06).
- **`entite_video`** garde les liens externes de bandes-annonces, que la base limite à YouTube et Vimeo.

### D-13.7.3 — Articles des médias et cache

```mermaid
erDiagram
    direction LR
    entite ||--o{ entite_article : "rattache"
    entite ||--o{ entite_signalement : "signalée"

    entite_article {
        uuid element_id PK "avec entite"
        text entite PK, FK
        text_arr indices "deux au moins"
        timestamptz rattache_le
    }

    entite_signalement {
        uuid id PK
        uuid element_id
        text entite FK
        text media "média de l'article signalé"
        text titre
        text motif "1 à 200 caractères"
        timestamptz signale_le
    }

    media_article {
        uuid id PK
        text media
        text cle
        text titre
        text extrait "300 caractères au plus"
        text lien "http(s)"
        timestamptz publie_le
        text rapporte_par "nom du média"
        timestamptz collecte_le
    }

    cache_musicbrainz {
        uuid id PK
        text mbid "UK avec ressource"
        text ressource
        text reponse
        timestamptz lu_le "purge à 30 jours"
    }

    entite {
        text identifiant PK
    }
```

| Colonne | Précision |
|---|---|
| `entite_signalement.titre` | titre signalé, gardé après la purge de l'article |
| `media_article.media` | identifiant de la fiche locale, UK avec cle |
| `media_article.cle` | empreinte de l'élément du flux |

- **`media_article`** garde l'article d'un média collecté par son flux (ENT-08) : unique par média et clé, extrait borné à 300 caractères, lien http(s), nom du média qui le rapporte. L'index `media_article_media_collecte` sert la lecture des articles d'un média.
- **`entite_article.element_id`** désigne l'article collecté (`media_article.id`), sans clé étrangère : l'article peut être purgé avant son rattachement.
- **`entite_signalement`** copie le média et le titre de l'article signalé : la liste des titres signalés d'un média survit à la purge de l'article (`articles-medias`, 90 jours).
- **`cache_musicbrainz`** garde la réponse de MusicBrainz par identifiant et par ressource, remplacée à chaque lecture et purgée à 30 jours (ENT-17) ; elle ne porte aucun lien avec les autres tables et appartient à `ingestion`.

Quatre fonctions `SECURITY DEFINER`, exécutables par le seul rôle technique, lisent les abonnements sans rendre aucun compte : `argos_entites_a_collecter`, `argos_suiveurs_entites` (seuil de 5 comptes distincts, univers et médias seulement), `argos_marquer_entites_suivies` et `argos_entites_non_suivies`. Ces tables ne portent ni espace ni compte : elles sont hors RLS, et `argos_app` n'a aucun droit sur elles ; le module `entites` les lit et les écrit sous le rôle technique.

## D-13.8 — Baromètres du marché du travail

```mermaid
erDiagram
    direction TB
    rome_metier ||--o{ rome_appellation : "code_rome"

    rome_metier {
        text code_rome PK
        text intitule
        text intitule_recherche "sans accent ni majuscule"
        text version "version du fichier importé"
    }

    rome_appellation {
        bigint id PK
        text code_rome FK
        text appellation
        text appellation_recherche
        text version
    }

    emploi_publication {
        uuid id PK
        text code_rome
        text territoire "FR, REG-code ou DEP-code"
        text indicateur "sept indicateurs publiés"
        date periode_debut
        date periode_fin
        numeric valeur_nombre "ou valeur_texte"
        text valeur_texte
        text unite "salaire seulement"
        date publie_le
        timestamptz corrige_le
        timestamptz collecte_le
    }
```

| Colonne | Précision |
|---|---|
| `rome_metier.code_rome` | une lettre et quatre chiffres |
| `emploi_publication.code_rome` | unique avec territoire, indicateur et période |
| `emploi_publication.collecte_le` | dernière lecture, conservation |

- **`rome_metier`** et **`rome_appellation`** portent la copie versionnée du ROME, remplacée en une transaction à chaque import (EMP-02).
- **`emploi_publication`** garde un indicateur publié par France Travail pour un couple métier-territoire et une période : une nouvelle période ajoute une ligne, une correction de la source remplace la valeur de la même période et date `corrige_le` (INV-8, EMP-04). `collecte_le` est l'instant de la dernière lecture et sert la conservation de deux ans (G-Q73).
- Aucune clé étrangère ne relie une publication au référentiel, pour qu'un métier retiré du ROME garde ses publications.

Deux fonctions `SECURITY DEFINER`, exécutables par le seul rôle technique, lisent les abonnements sans rendre aucun compte : `argos_barometres_a_collecter` (couples désignés par un abonnement personnel actif) et `argos_suiveurs_barometres` (seuil de 5 comptes distincts, EMP-07). Les trois tables ne portent ni espace ni compte : elles sont hors RLS, `argos_app` n'a aucun droit sur elles et le module `emploi` les lit et les écrit sous le rôle technique.

## Ce que les migrations ajoutent aux tables

Colonnes, index, vues, droits et fonctions ajoutés à une table existante. Les numéros V29, V32, V38, V39, V45 et V52 n'existent pas.

| Migration | Apport |
|---|---|
| V11 | `signal.recherche` et `actualite.recherche` (recherche plein texte) |
| V17 | `inventory.ignored_count` et `ignored_components` |
| V18 | `normalized_hash` de `signal` et `signal_version`, contrainte `subscription_state_check` |
| V19 | `inventory.recorrelation_pending` et `inventory_import_failure.repository_id` |
| V20 | état et instantané du composant dans `project_impact`, état `ANNULEE` d'une alerte |
| V21, V27, V34, V35 | index seulement |
| V22 | rôles, droits, politiques et fonction `argos_hors_contexte_utilisateur` |
| V23 | vue `compte_nom_public` |
| V24 | droits, une politique, reprise qui efface les adresses non vérifiées de `compte.email` |
| V26 | `repository_inventory.empreinte` |
| V28 | une fonction de recherche |
| V30 | `enrichissement_attente.abandonne_le` |
| V31 | index et vue `impact_version_citee_public` |
| V33 | vues publiées de lecture |
| V36 | `correlation_attente.abandonne_le` et son index partiel |
| V37 | `signal.summary_reduit` et un index partiel |
| V40 | politique `invitation_lecture` et fonction `argos_compte_visible` |
| V41 | `source_web.theme`, son droit de colonne et sa politique de modification |
| V44 | type, référence, titre, format, label, rôle et précision de date d'`entite_evenement` |
| V46 | `gravite_rang` de la vue `signal_public` |
| V47, V50, V56 | `presentation_veille`, `contenu_veille` et `theme` de `workspace_preference_utilisateur` |
| V48 | politiques de lecture des actualités et deux fonctions de visibilité |
| V53 | contrainte `ia_appel_issue_ck` de `ia_appel` |
| V54 | chemin de recherche `public, pg_temp` des fonctions `SECURITY DEFINER` |
| V55 | portée `CATALOGUE` de `source_web`, colonnes `cle_catalogue` et `sujets`, périmètre d'actualité du catalogue |
| V57 | `subscription.profil` et `workspace_preference_utilisateur.profil_affiche` |
| V58 | `source_web.theme_provenance` et son droit de colonne |
| V59 | politique `appartenance_depart` et fonction `argos_nom_espace_invite` |
| V60 | `entite.nom_normalise`, `entite.alias_normalises` et leurs index |

## Cloisonnement

Les politiques RLS s'appliquent sous le rôle `argos_app` (SEC-0055, migration V2). Elles couvrent ces tables :

| Domaine | Tables sous RLS | Migration |
|---|---|---|
| Comptes et espaces | `compte`, `espace`, `appartenance`, `invitation` | V2 |
| Préférences | `workspace_preference_utilisateur`, `workspace_vue`, `suivi_profil`, `suivi_rappels` | V7, V11, V15 |
| Projets et inventaire | `project`, `inventory`, `component`, `inventory_import_failure`, `project_repository`, `repository_inventory`, `component_occurrence` | V4, V19 |
| Impacts | `project_impact`, `project_impact_transition` | V5, V20 |
| Abonnements et alertes | `subscription`, `subscription_opt_out`, `alerte`, `resume_element` | V6, V8 |
| Veille web | `source_web`, `actualite`, `actualite_source`, `actualite_impact` | V10 ; les politiques des trois dernières sont réécrites en V48 sur des tableaux d'espaces et de sources lisibles calculés une fois par requête |
| Standards et dette | `standard_technologie`, `standard_historique`, `standard_suggestion`, `radar_parametres`, `dette_version` | V12 |
| Activité | `activite_compteur`, `activite_jalon`, `activite_collecte` | V14 |
| Réglementaire | `domaine_metier`, `expert_domaine`, `regle_dictionnaire`, `reg_parametres`, `fiche_reglementaire`, `fiche_domaine`, `fiche_historique` | V16 |
| Résumés de l'IA | `ia_resume`, en lecture seule pour `argos_app`, alignée sur l'actualité visible ou l'avis public | V49 |

Les autres tables ne sont pas cloisonnées par espace :

| Nature | Tables | Accès d'`argos_app` |
|---|---|---|
| Collecte des avis | `source`, `sync_*`, `ingestion_failure`, `ops_event`, `signal*`, `enrichment`, `enrichissement_attente`, `correlation_attente` | données communes à tous les espaces |
| Références et collectes communes | `cycle_vie*`, `sujet_statistique`, `source_profil`, `opportunite`, `texte_officiel`, `reg_source`, `reg_collecte_jour` | données communes à tous les espaces |
| Entités, médias, emploi, cache | `entite*`, `media_article`, `cache_musicbrainz`, `rome_*`, `emploi_publication` | aucun droit |
| Journaux et compteurs internes | `refus_acces`, `mcp_appel`, `ia_prompt`, `ia_appel`, `ia_quota_jour` | aucun droit : écrits sous l'utilisateur de connexion |
